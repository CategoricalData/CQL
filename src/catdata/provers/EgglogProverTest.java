package catdata.provers;

import static catdata.PathTestHelpers.inCqlString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import catdata.Chc;
import catdata.Pair;
import catdata.RuntimeInterruptedException;
import catdata.cql.Head;
import catdata.cql.Instance;
import catdata.cql.Term;
import catdata.cql.TypeSide;
import catdata.cql.exp.Att;
import catdata.cql.exp.CqlMultiDriver;
import catdata.cql.exp.CqlParserFactory;
import catdata.cql.exp.Fk;
import catdata.cql.exp.Sym;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

/**
 * Unit tests for {@link EgglogProver}, run against stand-ins for egglog and, in {@link
 * AgainstEgglog}, against a real egglog. CQL starts egglog with {@code --mode interactive}, writes
 * one command a line, and reads its standard output up to the {@code (done)} or {@code (error)}
 * that ends each line; the facts of a program it writes to files, which egglog reads with {@code
 * input}, and the tables that a chase reads back egglog writes to files. A stand-in is a shell
 * script that records the lines it reads, and the files that a line has it read, writes the files
 * that a line has it write, and ends each line with a mark.
 */
class EgglogProverTest {

  @TempDir Path dir;

  /**
   * What a stand-in does with a line that has egglog read a file: it copies the file, after the
   * name of the relation, to a file named after it with {@code .rows} added.
   */
  private static final String READ =
      """
          case "$line" in
            "(input "*)
              set -- $line
              echo "$2" >> "$0.rows"
              file=${line#*\\"}
              cat "${file%\\"*}" >> "$0.rows" ;;
          esac
      """;

  /**
   * A stand-in that records what it reads in a file named after it, with {@code .input} added, and
   * answers every check the same way: {@code (done)}, which says that it holds, or {@code (error)}.
   */
  private String stub(String name, String check) throws Exception {
    return script(
        name,
        """
        while IFS= read -r line; do
          printf '%%s\\n' "$line" >> "$0.input"
        %s
          case "$line" in
            "(check"*) echo "%s" ;;
            *) echo "(done)" ;;
          esac
        done
        """
            .formatted(READ, check));
  }

  private String script(String name, String body) throws Exception {
    assumeFalse(OS.WINDOWS.isCurrentOs(), "the stand-in for egglog is a POSIX shell script");
    var p = dir.resolve(name);
    Files.writeString(p, "#!/bin/sh\n" + body);
    assertTrue(p.toFile().setExecutable(true));
    return p.toString();
  }

  /** A stand-in that writes its process id to a file and never answers. */
  private String silent() throws Exception {
    return script("silent", "echo $$ > \"$0.pid\"\nwhile IFS= read -r line; do :; done\n");
  }

  /** The process id of {@link #silent()}, once it has started. */
  private long silentProcess() throws Exception {
    var pid = dir.resolve("silent.pid");
    for (int n = 0; n < 500 && !(Files.exists(pid) && Files.size(pid) > 1); n++) {
      Thread.sleep(10);
    }
    return Long.parseLong(Files.readString(pid).trim());
  }

  private static boolean isRunning(long pid) {
    return ProcessHandle.of(pid).map(ProcessHandle::isAlive).orElse(false);
  }

  private static void assertEnds(long pid) throws Exception {
    for (int n = 0; n < 500 && isRunning(pid); n++) {
      Thread.sleep(10);
    }
    assertFalse(isRunning(pid), "the stand-in for egglog is still running");
  }

  private String input(String name) throws Exception {
    return Files.readString(dir.resolve(name + ".input"));
  }

  /**
   * What a stand-in read, with the path of each file that a line has it read or write shown as
   * FILE.
   */
  private String sent(String name) throws Exception {
    return input(name)
        .replaceAll("\\(input ([LM][0-9]+) \"[^\"\n]*\"\\)", "(input $1 FILE)")
        .replaceAll(" :file \"[^\"\n]*\"", " :file FILE");
  }

  /** The files that a stand-in was told to read or write. */
  private List<Path> files(String name) throws Exception {
    List<Path> files = new ArrayList<>();
    var m = Pattern.compile("(?:\\(input [LM][0-9]+|:file) \"([^\"\n]*)\"").matcher(input(name));
    while (m.find()) {
      files.add(Path.of(m.group(1)));
    }
    return files;
  }

  /**
   * egglog matches a premise against the terms it holds, and holds a function of the type side only
   * where something applied it. So CQL writes a rule that applies what a premise applies to every
   * row the premise speaks of.
   */
  @Test
  @SuppressWarnings({})
  void appliesWhatAPremiseApplies() throws Exception {
    var d = new CqlMultiDriver(CqlParserFactory.getParser().parseProgram(INITIALS), null);
    d.start();
    assertNull(d.env.exn);
    var text = EgglogProver.toEgglog(d.env.defs.eds.get("C"), d.env.defs.insts.get("I"));
    assertTrue(text.contains("(constructor F0_initial (S0_Name) S0_Name)\n"), text);
    assertTrue(
        text.matches(
            "(?s).*\\(rule \\(\\(U1_Person (V[01]_p)\\)\\) \\(\\(F0_initial \\(F1_name"
                + " \\1\\)\\)\\)\\)\n"
                + ".*"),
        text);
    assertTrue(
        text.matches(
            "(?s).*\\(rule \\(\\(U1_Person (V[01]_q)\\)\\) \\(\\(F0_initial \\(F1_name"
                + " \\1\\)\\)\\)\\)\n"
                + ".*"),
        text);
  }

  /** People whose names have the same initial are one person; initial is a function with no law. */
  private static final String INITIALS =
      """
      typeside Ty = literal {
        types Name constants Alice Bob : Name functions initial : Name -> Name }
      schema S = literal : Ty { entities Person attributes name : Person -> Name }
      instance I = literal : S {
        generators a b c : Person equations a.name = Alice b.name = Alice c.name = Bob }
      constraints C = literal : S {
        forall p q : Person where initial(p.name) = initial(q.name) -> where p = q }
      """;

  /** Every row has f(a) = g(b), by an equation of the schema. Nothing else applies f or g. */
  private static final String LAW =
      """
      typeside Ty = literal { types D constants c : D functions f g : D -> D }
      schema S = literal : Ty {
        entities P attributes a b : P -> D observation_equations forall x. f(x.a) = g(x.b) }
      instance I = literal : S { generators p q : P options require_consistency = false }
      constraints C = literal : S { forall x y : P where x.a = y.a -> where x = y }
      constraints E = literal : S { forall x : P -> where f(x.a) = g(x.b) }
      """;

  /**
   * An equation of a schema holds of every row, so CQL writes it as a rule over the rows. egglog
   * applies a rewrite only where it holds one of the two sides, and it holds neither f(x.a) nor
   * g(x.b) unless something else applied f or g to that row.
   */
  @Test
  @SuppressWarnings({})
  void appliesAnEquationOfTheSchemaToEveryRow() throws Exception {
    var d = new CqlMultiDriver(CqlParserFactory.getParser().parseProgram(LAW), null);
    d.start();
    assertNull(d.env.exn);
    var text = EgglogProver.toEgglog(d.env.defs.eds.get("C"), d.env.defs.insts.get("I"));
    assertTrue(
        text.contains("(rule ((U1_P V0_x)) ((union (F2_f (F0_a V0_x)) (F3_g (F1_b V0_x)))))\n"),
        text);
    assertFalse(text.contains("birewrite"), text);
  }

  /**
   * Two constraints whose premises apply succ to the age of a row, and the second of them given
   * twice.
   */
  private static final String SUCCESSORS =
      """
      typeside Ty = literal { types Int constants one two : Int functions succ : Int -> Int }
      schema S = literal : Ty { entities P attributes age next : P -> Int }
      instance I = literal : S {
        generators a b : P equations a.age = one b.next = succ(one) b.age = two }
      constraints C = literal : S {
        forall p q : P where succ(p.age) = q.next -> where p.next = q.age
        forall p q : P where succ(p.age) = q.age -> where p = q
        forall p q : P where succ(p.age) = q.age -> where p = q }
      """;

  /**
   * egglog refuses a rule that it has already. Two premises that apply one function to one
   * attribute need the same rule for it, and a constraint can be given twice, so CQL sends each
   * rule once.
   */
  @Test
  @SuppressWarnings({})
  void sendsEachRuleOnce() throws Exception {
    var d = new CqlMultiDriver(CqlParserFactory.getParser().parseProgram(SUCCESSORS), null);
    d.start();
    assertNull(d.env.exn);
    var text = EgglogProver.toEgglog(d.env.defs.eds.get("C"), d.env.defs.insts.get("I"));
    var rules = text.lines().filter(line -> line.startsWith("(rule ")).toList();
    assertEquals(rules.stream().distinct().count(), rules.size(), text);
    assertEquals(
        1,
        rules.stream()
            .filter(
                r ->
                    r.matches(
                        "\\(rule \\(\\(U1_P (V[01]_p)\\)\\) "
                            + "\\(\\(F2_succ \\(F0_age \\1\\)\\)\\)\\)"))
            .count(),
        text);
    assertEquals(
        1,
        rules.stream().filter(r -> r.matches(".* \\(\\(union V[01]_p V[01]_q\\)\\)\\)")).count(),
        text);
  }

  /** The typeside has the constants a b : T, f : T -> T, a = b and f(x) = x. */
  private KBTheory<Chc<String, Void>, Head<String, Void, Sym, Void, Void, Void, Void>, String> kb()
      throws Exception {
    return kb(
        "typeside Ty = literal { types T constants a b : T functions f : T -> T"
            + " equations a = b forall x. f(x) = x options prover = completion }\n");
  }

  /** The theory of the typeside Ty of a program. */
  @SuppressWarnings("unchecked")
  private static KBTheory<
          Chc<String, Void>, Head<String, Void, Sym, Void, Void, Void, Void>, String>
      kb(String program) throws Exception {
    return (KBTheory<Chc<String, Void>, Head<String, Void, Sym, Void, Void, Void, Void>, String>)
        (Object) typeside(program).collage().toKB();
  }

  private static TypeSide<String, Sym> typeside(String program) throws Exception {
    var d = new CqlMultiDriver(CqlParserFactory.getParser().parseProgram(program), null);
    d.start();
    return d.env.defs.tys.get("Ty");
  }

  private static KBExp<Head<String, Void, Sym, Void, Void, Void, Void>, String> c(String name) {
    return kbExp(constant(name));
  }

  /** The constant of that name, of type T. */
  private static Term<String, Void, Sym, Void, Void, Void, Void> constant(String name) {
    return constant(name, "T");
  }

  private static Term<String, Void, Sym, Void, Void, Void, Void> constant(
      String name, String type) {
    return Term.Sym(Sym.Sym(name, new Pair<>(List.of(), type)), List.of());
  }

  /** The term f(t), for the function f : T -> T. */
  private static Term<String, Void, Sym, Void, Void, Void, Void> f(
      Term<String, Void, Sym, Void, Void, Void, Void> t) {
    return Term.Sym(Sym.Sym("f", new Pair<>(List.of("T"), "T")), List.of(t));
  }

  /** A term of the typeside, as the prover takes it. */
  @SuppressWarnings("unchecked")
  private static KBExp<Head<String, Void, Sym, Void, Void, Void, Void>, String> kbExp(
      Term<String, Void, Sym, Void, Void, Void, Void> t) {
    return (KBExp<Head<String, Void, Sym, Void, Void, Void, Void>, String>) (Object) t;
  }

  /** Both terms are put into egglog before its rules run, and the mark of the check answers. */
  @Test
  void answersByTheMarkThatEndsTheCheck() throws Exception {
    var kb = kb();
    var yes = new EgglogProver<>(stub("yes", "(done)"), kb, 3);
    assertTrue(yes.eq(Map.of(), c("a"), c("b")));
    var no = new EgglogProver<>(stub("no", "(error)"), kb, 3);
    assertFalse(no.eq(Map.of(), c("a"), c("b")));
    assertTrue(yes.toString().startsWith("Egglog prover\n\n(sort S0_T)\n"), yes.toString());
    assertFalse(yes.supportsTrivialityCheck());
    var asked =
        """
        (C0_T 0)
        (C0_T 1)
        (run 3 :until (= (C0_T 0) (C0_T 1)))
        (check (= (C0_T 0) (C0_T 1)))
        """;
    assertTrue(input("yes").endsWith(asked), input("yes"));
  }

  /** A variable is a constant of its own inside a push, and the answer pops it again. */
  @Test
  void makesAConstantOfEachVariableOfAQuestion() throws Exception {
    var kb = kb();
    Map<String, Chc<String, Void>> ctx = Map.of("v", Chc.inLeft("T"));
    @SuppressWarnings("unchecked")
    var v = (KBExp<Head<String, Void, Sym, Void, Void, Void, Void>, String>) (Object) Term.Var("v");
    assertTrue(new EgglogProver<>(stub("yes", "(done)"), kb, 3).eq(ctx, v, c("a")));
    assertFalse(new EgglogProver<>(stub("no", "(error)"), kb, 3).eq(ctx, v, c("a")));
    var asked =
        """
        (push)
        (U0_T (C0_T 2))
        (C0_T 2)
        (C0_T 0)
        (run 3 :until (= (C0_T 2) (C0_T 0)))
        (check (= (C0_T 2) (C0_T 0)))
        (pop)
        """;
    assertTrue(input("yes").endsWith(asked), input("yes"));
    assertTrue(input("no").endsWith(asked), input("no"));
    RuntimeException e =
        assertThrows(
            RuntimeException.class,
            () -> new EgglogProver<>(stub("yes", "(done)"), kb, 3).eq(Map.of(), v, c("a")));
    assertEquals("The variable v is not in the context.", e.getMessage());
  }

  @Test
  void refusesAMissingExecutable() throws Exception {
    var kb = kb();
    var missing = dir.resolve("none").toString();
    RuntimeException e =
        assertThrows(RuntimeException.class, () -> new EgglogProver<>(missing, kb, 3));
    assertEquals("File does not exist: " + missing, e.getMessage());
  }

  /** A value that a question mentions and the theory does not becomes the next constant, once. */
  @Test
  void addsAConstant() throws Exception {
    var kb = kb();
    var p = new EgglogProver<>(stub("yes", "(done)"), kb, 3);
    Head<String, Void, Sym, Void, Void, Void, Void> e =
        Head.SymHead(Sym.Sym("e", new Pair<>(List.of(), "T")));
    p.add(e, Chc.inLeft("T"));
    p.add(e, Chc.inLeft("T"));
    assertTrue(input("yes").endsWith("(run R1 1)\n(U0_T (C0_T 2))\n"), input("yes"));
    var added = "(union (C0_T 0) (C0_T 1))\n(U0_T (C0_T 2))\n";
    assertTrue(p.toString().endsWith(added), p.toString());
    assertTrue(p.kb.syms.containsKey(e));
    assertTrue(p.eq(Map.of(), c("e"), c("a")));
    assertTrue(input("yes").endsWith("(check (= (C0_T 2) (C0_T 0)))\n"), input("yes"));
  }

  /**
   * The theory becomes a sort for each sort, with its constants and its universe, a constructor for
   * each symbol with arguments, and a rewrite or a union for each axiom. A function of the type
   * side is not applied to the whole universe: only what takes a row of an entity is. The facts,
   * that each constant is in its universe and the unions, come last.
   */
  @Test
  void writesTheTheoryInEgglog() throws Exception {
    assertEquals(
        """
        (sort S0_T)
        (constructor C0_T (i64) S0_T)
        (relation U0_T (S0_T))
        (constructor F0_f (S0_T) S0_T)
        (rule ((= V0 (F0_f V1))) ((U0_T V0)))
        (birewrite (F0_f V0_x) V0_x :when ((U0_T V0_x)))
        (U0_T (C0_T 0))
        (U0_T (C0_T 1))
        (union (C0_T 0) (C0_T 1))
        """,
        EgglogProver.toEgglog(kb()));
  }

  /**
   * egglog reads the facts from files, one file for each shape of fact, with a row of numbers for
   * each fact; a rule for each shape adds the facts, in one run. The files are temporary files of
   * Java's, in its temporary directory, and they are gone once egglog has read them.
   */
  @Test
  void hasEgglogReadTheFactsFromFiles() throws Exception {
    new EgglogProver<>(stub("yes", "(done)"), kb(), 3);
    assertEquals(
        """
        (sort S0_T)
        (constructor C0_T (i64) S0_T)
        (relation U0_T (S0_T))
        (constructor F0_f (S0_T) S0_T)
        (rule ((= V0 (F0_f V1))) ((U0_T V0)))
        (birewrite (F0_f V0_x) V0_x :when ((U0_T V0_x)))
        (ruleset R1)
        (relation L0 (i64))
        (rule ((L0 V0)) ((U0_T (C0_T V0))) :ruleset R1)
        (input L0 FILE)
        (relation L1 (i64 i64))
        (rule ((L1 V0 V1)) ((union (C0_T V0) (C0_T V1))) :ruleset R1)
        (input L1 FILE)
        (run R1 1)
        """,
        sent("yes"));
    assertEquals("L0\n0\n1\nL1\n0\t1\n", Files.readString(dir.resolve("yes.rows")));
    var files = files("yes");
    assertEquals(2, files.size());
    var tmp = Path.of(System.getProperty("java.io.tmpdir")).toAbsolutePath();
    for (var file : files) {
      assertEquals(tmp, file.getParent(), file.toString());
      assertTrue(file.getFileName().toString().startsWith("cql-egglog-L"), file.toString());
      assertFalse(Files.exists(file), file.toString());
      assertFalse(EgglogProver.TempFiles.inUse(file), file.toString());
    }
  }

  /**
   * A temporary file is in use from when it is made until it is deleted, and then forgotten, so the
   * files that the shutdown hook would delete are those of the loads under way.
   */
  @Test
  void forgetsAFileOnceItIsDeleted() throws Exception {
    List<Path> made = new ArrayList<>();
    try (var files = new EgglogProver.TempFiles()) {
      made.add(files.file("L0", ".tsv"));
      made.add(files.file("L1", ".tsv"));
      for (var file : made) {
        assertTrue(Files.exists(file), file.toString());
        assertTrue(EgglogProver.TempFiles.inUse(file), file.toString());
      }
    }
    for (var file : made) {
      assertFalse(Files.exists(file), file.toString());
      assertFalse(EgglogProver.TempFiles.inUse(file), file.toString());
    }
  }

  /** A file that cannot be deleted when its load is done stays in use, for the shutdown hook. */
  @Test
  void keepsInUseAFileItCannotDelete() throws Exception {
    Path file;
    try (var files = new EgglogProver.TempFiles()) {
      file = files.file("L0", ".tsv");
      Files.delete(file);
      Files.createDirectory(file);
      Files.writeString(file.resolve("row"), "0\n");
    }
    try {
      assertTrue(Files.exists(file), file.toString());
      assertTrue(EgglogProver.TempFiles.inUse(file), file.toString());
    } finally {
      Files.delete(file.resolve("row"));
      Files.delete(file);
    }
  }

  /**
   * A session loads one program: egglog would refuse to declare the program a second time, so a
   * second load is refused before anything is sent.
   */
  @Test
  void loadsOneProgramASession() throws Exception {
    var program = new EgglogProver.Program();
    program.lines.add("(relation R (i64))");
    program.add(new EgglogProver.Fact(List.of("(R ", ")"), new int[] {7}));
    try (var s = EgglogProver.Session.start(stub("once", "(done)"))) {
      s.load(program);
      IllegalStateException e = assertThrows(IllegalStateException.class, () -> s.load(program));
      assertEquals(
          "An egglog session loads one program, and this one has loaded its program already.",
          e.getMessage());
    }
    assertEquals(
        """
        (relation R (i64))
        (ruleset R1)
        (relation L0 (i64))
        (rule ((L0 V0)) ((R V0)) :ruleset R1)
        (input L0 FILE)
        (run R1 1)
        """,
        sent("once"));
  }

  /**
   * A path goes to egglog in quotes, with a backslash before each backslash and quote, and a tab
   * and a newline written as egglog reads them.
   */
  @Test
  void quotesAPathAsEgglogReadsIt() {
    assertEquals("\"/tmp/a b/x.tsv\"", EgglogProver.Session.quoted("/tmp/a b/x.tsv"));
    assertEquals(
        "\"C:\\\\Users\\\\a \\\"b\\\"\\\\x.tsv\"",
        EgglogProver.Session.quoted("C:\\Users\\a \"b\"\\x.tsv"));
    assertEquals("\"a\\tb\\nc\"", EgglogProver.Session.quoted("a\tb\nc"));
  }

  /**
   * Whatever the names of CQL are, egglog gets its own words, numbers, and names made of a letter,
   * a number and at most 24 letters, digits and underscores, all different. A constant is a number.
   */
  @Test
  void givesEveryNameAnEgglogName() throws Exception {
    var longName = "a_name_that_goes_on_".repeat(40);
    String s =
        EgglogProver.toEgglog(
            kb(
                "typeside Ty = literal { types \"String\" \"i64\" \"a b\" constants \"rule\""
                    + " \"(done)\" \"1\" \"true\" \"two words\" \"a;b\" \"naïve\" \"é\""
                    + " \"+\" \""
                    + longName
                    + "\" : \"String\" \"union\" \"-inf\" : \"i64\" \"(\" \")\" : \"a b\""
                    + " functions \"set!\" : \"String\" -> \"i64\" \""
                    + longName
                    + "\" : \"i64\", \"a b\" -> \"a b\" }\n"));
    List<String> names = new ArrayList<>();
    for (var line : s.split("\n")) {
      for (var word : line.split("[ ()]+")) {
        if (!List.of("", "sort", "constructor", "relation", "rule", "i64", "=").contains(word)
            && !word.matches("[0-9]+")) {
          assertTrue(word.matches("[SCUFV][0-9]+(_[A-Za-z0-9_]{1,24})?"), line);
          names.add(word);
        }
      }
    }
    assertEquals(
        List.of(
            "S0_String",
            "C0_String",
            "U0_String",
            "S1_a_b",
            "C1_a_b",
            "U1_a_b",
            "S2_i64",
            "C2_i64",
            "U2_i64",
            "F0_a_name_that_goes_on_a_na",
            "F1_set",
            "V0",
            "V1",
            "V2"),
        names.stream().distinct().toList(),
        s);
    assertTrue(s.contains("(constructor F0_a_name_that_goes_on_a_na (S2_i64 S1_a_b) S1_a_b)\n"), s);
    assertTrue(s.contains("(constructor F1_set (S0_String) S2_i64)\n"), s);
    assertTrue(s.contains("(rule ((= V0 (F1_set V1))) ((U2_i64 V0)))\n"), s);
    assertEquals(10, s.split("\\(U0_String \\(C0_String [0-9]\\)\\)\n", -1).length - 1, s);
    assertEquals(2, s.split("\\(U1_a_b \\(C1_a_b [01]\\)\\)\n", -1).length - 1, s);
    assertEquals(2, s.split("\\(U2_i64 \\(C2_i64 [01]\\)\\)\n", -1).length - 1, s);
  }

  /** egglog's own words go into the message when it refuses a command. */
  @Test
  void quotesEgglogWhenItRefusesACommand() throws Exception {
    var kb = kb();
    var refusing =
        script(
            "refusing",
            "while IFS= read -r line; do echo 'Unbound function' >&2; echo '(error)'; done\n");
    RuntimeException e =
        assertThrows(RuntimeException.class, () -> new EgglogProver<>(refusing, kb, 3));
    assertTrue(
        e.getMessage().startsWith("egglog refused a command of CQL's: (sort S0_T)\n"),
        e.getMessage());
    assertTrue(e.getMessage().contains("Unbound function"), e.getMessage());
  }

  /** An egglog from before 3.0.0 does not know --mode interactive, and ends at once. */
  @Test
  void saysWhichEgglogItNeedsWhenEgglogEnds() throws Exception {
    var kb = kb();
    var old = script("old", "echo \"error: unexpected argument '--mode' found\" >&2\nexit 2\n");
    RuntimeException e = assertThrows(RuntimeException.class, () -> new EgglogProver<>(old, kb, 3));
    assertTrue(e.getMessage().contains("ended before it answered"), e.getMessage());
    assertTrue(e.getMessage().contains("CQL needs egglog 3.0.0 or later"), e.getMessage());
    assertTrue(e.getMessage().contains("unexpected argument '--mode' found"), e.getMessage());
  }

  /** The thread that waits for egglog can be interrupted, and the interrupt ends egglog. */
  @Test
  void endsEgglogWhenTheThreadThatWaitsIsInterrupted() throws Exception {
    var kb = kb();
    var silent = silent();
    AtomicReference<Throwable> thrown = new AtomicReference<>();
    var asking =
        new Thread(
            () -> {
              try {
                new EgglogProver<>(silent, kb, 3);
              } catch (Throwable t) {
                thrown.set(t);
              }
            });
    asking.start();
    long egglog = silentProcess();
    assertTrue(isRunning(egglog));
    asking.interrupt();
    asking.join(5000);
    assertTrue(thrown.get() instanceof RuntimeInterruptedException, String.valueOf(thrown.get()));
    assertEnds(egglog);
  }

  /**
   * The chase of {@code use_egglog_for_chase = true}, run against a stand-in that writes, for the
   * commands that write a table to a file, the lines that egglog 3.0.0 writes for it.
   */
  @Nested
  class Chase {

    private int stubs = 0;

    /** The two rows of Person, in the order egglog happens to write them. */
    private static final String PERSONS =
        """
        U1_Person,(C1_Person 1),(U1_Person (C1_Person 1))
        U1_Person,(C1_Person 0),(U1_Person (C1_Person 0))
        """;

    /** The table of name: the row of each person, and the row of its name. */
    private static final String NAMES =
        """
        T0_name,1,1,(T0_name 1 1)
        T0_name,0,0,(T0_name 0 0)
        """;

    /** The two constants of String, Alice and Bob, each its own value. */
    private static final String CONSTANTS =
        """
        C0_String,0,(C0_String 0)
        C0_String,1,(C0_String 1)
        """;

    private String tables(String persons, String names) throws Exception {
      return tables(persons, names, CONSTANTS);
    }

    private String tables(String persons, String names, String constants) throws Exception {
      return tables(persons, names, constants, "");
    }

    /**
     * A stand-in that writes the two names, the rows of Person, the rows of the table of name and
     * the values of the constants of String as given, each to the file that the line names, that
     * prints the sizes of its tables as given, and that finds no check to hold. It is named chase1,
     * chase2 and so on.
     */
    private String tables(String persons, String names, String constants, String sizes)
        throws Exception {
      return script(
          "chase" + (++stubs),
          """
          while IFS= read -r line; do
            printf '%%s\\n' "$line" >> "$0.input"
          %s
            file=${line#*\\"}
            file=${file%%\\"*}
            case "$line" in
              "(print-function U0_String :file "*)
                printf '%%s\\n' 'U0_String,(C0_String 0),(U0_String (C0_String 0))' \\
                  'U0_String,(C0_String 1),(U0_String (C0_String 1))' > "$file" ;;
              "(print-function U1_Person :file "*) printf '%%s' '%s' > "$file" ;;
              "(print-function T0_name :file "*) printf '%%s' '%s' > "$file" ;;
              "(print-function C0_String :file "*) printf '%%s' '%s' > "$file" ;;
              "(print-size)") printf '%%s' '%s' ;;
              "(check"*) echo "(error)"; continue ;;
            esac
            echo "(done)"
          done
          """
              .formatted(READ, persons, names, constants, sizes));
    }

    private CqlMultiDriver run(String path) throws Exception {
      return run(path, "");
    }

    private CqlMultiDriver run(String path, String options) throws Exception {
      var program =
          """
          typeside Ty = literal { types String constants Alice Bob : String }
          schema S = literal : Ty { entities Person attributes name : Person -> String }
          instance I = literal : S {
            generators a b : Person equations a.name = Alice b.name = Bob }
          constraints C = literal : S {
            forall p q : Person where p.name = q.name -> where p = q
            forall p : Person -> exists q : Person where q.name = p.name }
          instance J = chase C I {
            options use_egglog_for_chase = true egglog_path = "%s"
              egglog_allow_exists_without_unique = true %s }
          """
              .formatted(inCqlString(path), options);
      var d = new CqlMultiDriver(CqlParserFactory.getParser().parseProgram(program), null);
      d.start();
      return d;
    }

    /** The rows of Person in J, each as the instance shows where it comes from. */
    private <X, Y> List<String> shown(CqlMultiDriver d) {
      Instance<String, String, Sym, Fk, Att, String, String, X, Y> j = d.env.defs.insts.get("J");
      List<String> ret = new ArrayList<>();
      for (var x : j.algebra().en("Person")) {
        ret.add(j.algebra().printX("Person", x).toString());
      }
      Collections.sort(ret);
      return ret;
    }

    /**
     * CQL writes the program, with its facts in files, has egglog run it and write the rows of each
     * sort to a file, numbers the rows in the order of their terms, has egglog read the numbers
     * from files, and has it write the table that it fills for the attribute to a file. The files,
     * temporary files of Java's, are gone afterwards.
     */
    @Test
    void readsTheRowsAndTheirAttributesFromEgglog() throws Exception {
      var d = run(tables(PERSONS, NAMES));
      assertNull(d.env.exn);
      var j = d.env.defs.insts.get("J").toString();
      assertTrue(j.contains(".name = Alice"), j);
      assertTrue(j.contains(".name = Bob"), j);
      assertEquals(List.of("a", "b"), shown(d));
      var input = sent("chase1");
      assertTrue(
          input.startsWith(
              """
              (sort S0_String)
              (constructor C0_String (i64) S0_String)
              (relation U0_String (S0_String))
              (sort S1_Person)
              (constructor C1_Person (i64) S1_Person)
              (relation U1_Person (S1_Person))
              (constructor F0_name (S1_Person) S0_String :cost 1000000)
              (rule ((= V0 (F0_name V1))) ((U0_String V0)))
              (rule ((U1_Person V1)) ((F0_name V1)))
              (rule ((U1_Person V\
              """),
          input);
      assertTrue(
          input.matches(
              "(?s).*\\(rule \\(\\(U1_Person V0_[pq]\\) \\(U1_Person V1_[pq]\\)"
                  + " \\(= \\(F0_name V[01]_p\\) \\(F0_name V[01]_q\\)\\)\\)"
                  + " \\(\\(union V[01]_p V[01]_q\\)\\)\\)\n.*"),
          input);
      var witness =
          "(rule ((U1_Person V0_p))"
              + " ((U1_Person (K0_q V0_p)) (union (F0_name (K0_q V0_p)) (F0_name V0_p))))\n";
      var table =
          "(rule ((= V1 (F0_name V0)) (= V2 (I1_Person V0)) (= V3 (I0_String V1)))"
              + " ((T0_name V2 V3)) :ruleset R0)\n";
      assertTrue(
          input.contains(
              "(constructor K0_q (S1_Person) S1_Person)\n"
                  + witness
                  + """
                  (relation Z ())
                  (relation D0_String (i64 i64))
                  (rule ((= (C0_String V0) (C0_String V1)) (< V0 V1)) ((D0_String V0 V1) (Z)))
                  (ruleset R1)
                  (relation L0 (i64))
                  (rule ((L0 V0)) ((U0_String (C0_String V0))) :ruleset R1)
                  (input L0 FILE)
                  (relation L1 (i64))
                  (rule ((L1 V0)) ((U1_Person (C1_Person V0))) :ruleset R1)
                  (input L1 FILE)
                  (relation L2 (i64 i64))
                  (rule ((L2 V0 V1)) ((union (F0_name (C1_Person V0)) (C0_String V1))) \
                  :ruleset R1)
                  (input L2 FILE)
                  (run R1 1)
                  (run-schedule (saturate (run :until (Z))))
                  (check (Z))
                  (print-size)
                  (print-function U0_String :file FILE :mode csv)
                  (print-function U1_Person :file FILE :mode csv)
                  (function I0_String (S0_String) i64 :no-merge)
                  (function I1_Person (S1_Person) i64 :no-merge)
                  (ruleset R2)
                  (relation M0 (i64 i64))
                  (rule ((M0 V0 V1)) ((set (I0_String (C0_String V0)) V1)) :ruleset R2)
                  (input M0 FILE)
                  (relation M1 (i64 i64))
                  (rule ((M1 V0 V1)) ((set (I1_Person (C1_Person V0)) V1)) :ruleset R2)
                  (input M1 FILE)
                  (run R2 1)
                  (ruleset R0)
                  (relation T0_name (i64 i64))
                  """
                  + table
                  + "(run R0 1)\n(print-function T0_name :file FILE :mode csv)\n"
                  + "(print-function C0_String :file FILE :mode csv)\n"),
          input);
      assertEquals(
          "L0\n0\n1\nL1\n0\n1\nL2\n0\t0\n1\t1\nM0\n0\t0\n1\t1\nM1\n0\t0\n1\t1\n",
          Files.readString(dir.resolve("chase1.rows")));
      var files = files("chase1");
      assertEquals(9, files.size(), files.toString());
      var tmp = Path.of(System.getProperty("java.io.tmpdir")).toAbsolutePath();
      for (var file : files) {
        assertEquals(tmp, file.getParent(), file.toString());
        assertTrue(file.getFileName().toString().startsWith("cql-egglog-"), file.toString());
        assertFalse(Files.exists(file), file.toString());
      }
    }

    /** CQL does not ask for the terms of a table that holds nothing, which cost egglog the most. */
    @Test
    void asksOnlyForTheTablesThatHoldSomething() throws Exception {
      var sizes =
          """
          ((C0_String 2)
           (C1_Person 0)
           (U0_String 2)
           (U1_Person 0))
          """;
      var d = run(tables(PERSONS, "", CONSTANTS, sizes));
      assertNull(d.env.exn);
      assertEquals(List.of(), shown(d));
      var sent = input("chase1");
      assertTrue(sent.contains("(print-function U0_String "), sent);
      assertTrue(sent.contains("(print-function C0_String "), sent);
      assertFalse(sent.contains("(print-function U1_Person "), sent);
    }

    /** A row that is the witness of a constraint is named as CQL named it before: R2q(a). */
    @Test
    void namesARowByItsTerm() throws Exception {
      var persons =
          """
          U1_Person,(K0_q (C1_Person 0)),(U1_Person (K0_q (C1_Person 0)))
          U1_Person,(C1_Person 0),(U1_Person (C1_Person 0))
          """;
      var d = run(tables(persons, NAMES));
      assertNull(d.env.exn);
      assertEquals(List.of("R2q(a)", "a"), shown(d));
    }

    /**
     * CQL starts egglog once for a chase and ends it when the rows are read. What the instance is
     * asked after that, about its rows or about their values, CQL answers without egglog: the
     * values have the prover that CQL gives any instance (the option {@code second_prover}).
     */
    @Test
    void asksEgglogNothingOnceTheRowsAreRead() throws Exception {
      var d = run(tables(PERSONS, NAMES));
      assertNull(d.env.exn);
      var sent = input("chase1");
      assertEquals(2, sent.split("\\(sort S0_String\\)", -1).length, sent);
      askAboutItsTwoRows(d);
      assertEquals(sent, input("chase1"));
    }

    /**
     * The result is made from egglog's tables alone: a row is its number, in the order of the rows'
     * terms, it is shown by its generator, and a value is what the table gives, with no equations.
     */
    @Test
    void makesTheResultFromTheNumbersOfTheRows() throws Exception {
      var d = run(tables(PERSONS, NAMES));
      assertNull(d.env.exn);
      Instance<String, String, Sym, Fk, Att, Integer, Object, Integer, Object> j =
          d.env.defs.insts.get("J");
      List<Integer> rows = new ArrayList<>();
      j.algebra().en("Person").forEach(rows::add);
      assertEquals(List.of(0, 1), rows);
      assertEquals("a", j.algebra().printX("Person", 0));
      assertEquals("b", j.algebra().printX("Person", 1));
      var name = Att.Att("Person", "name");
      assertEquals("Alice", j.algebra().att(name, 0).toString());
      assertEquals("Bob", j.algebra().att(name, 1).toString());
      assertTrue(j.algebra().talg().sks.isEmpty());
      assertTrue(j.algebra().talg().eqsNoDefns().isEmpty());
    }

    /**
     * Where egglog holds two constants as one value, which it prints as the first, the result keeps
     * the equation, as CQL's own chase does where {@code require_consistency = false} lets a chase
     * end with one: the value of b's name is Bob, and Bob = Alice.
     */
    @Test
    void keepsAnEquationThatTheValuesDoNotShow() throws Exception {
      var names =
          """
          T0_name,1,0,(T0_name 1 0)
          T0_name,0,0,(T0_name 0 0)
          """;
      var constants =
          """
          C0_String,0,(C0_String 0)
          C0_String,1,(C0_String 0)
          """;
      var d = run(tables(PERSONS, names, constants), "require_consistency = false");
      assertNull(d.env.exn);
      Instance<String, String, Sym, Fk, Att, Integer, Object, Integer, Object> j =
          d.env.defs.insts.get("J");
      var name = Att.Att("Person", "name");
      assertEquals("Alice", j.algebra().att(name, 1).toString());
      assertEquals(
          "[(Bob, Alice)]", String.valueOf(new ArrayList<>(j.algebra().talg().eqsNoDefns())));
      assertFalse(j.algebra().hasFreeTypeAlgebra());
      Term<String, String, Sym, Fk, Att, Integer, Object> bob =
          Term.Sym(Sym.Sym("Bob", new Pair<>(List.of(), "String")), List.of());
      assertTrue(j.dp().eq(null, Term.Att(name, Term.Gen(1)), bob));
    }

    /** Asks J whether its two rows are equal, and whether their names are. */
    private <X, Y> void askAboutItsTwoRows(CqlMultiDriver d) {
      Instance<String, String, Sym, Fk, Att, X, Y, X, Y> j = d.env.defs.insts.get("J");
      List<X> rows = new ArrayList<>();
      for (var x : j.algebra().en("Person")) {
        rows.add(x);
      }
      assertEquals(2, rows.size());
      var name = Att.Att("Person", "name");
      Term<String, String, Sym, Fk, Att, X, Y> a = Term.Gen(rows.get(0));
      Term<String, String, Sym, Fk, Att, X, Y> b = Term.Gen(rows.get(1));
      assertTrue(j.dp().eq(null, a, a));
      assertFalse(j.dp().eq(null, a, b));
      assertTrue(j.dp().eq(null, Term.Att(name, a), Term.Att(name, a)));
      assertFalse(j.dp().eq(null, Term.Att(name, a), Term.Att(name, b)));
      assertFalse(j.dp().toStringProver().contains("Egglog prover"), j.dp().toStringProver());
    }

    /** What a run says when the stand-in prints these rows of Person and of the table of name. */
    private String refusal(String persons, String names) throws Exception {
      return run(tables(persons.stripTrailing() + "\n", names.stripTrailing() + "\n"))
          .env
          .exn
          .getMessage();
    }

    @Test
    void refusesWhatItCannotRead() throws Exception {
      var one = "T0_name,0,0,(T0_name 0 0)";
      var msg = refusal(PERSONS, one);
      assertTrue(msg.contains("egglog gave no value for name on a row."), msg);
      msg = refusal(PERSONS, "T0_name,0,7,(T0_name 0 7)");
      assertTrue(msg.contains("CQL cannot read what egglog printed: (T0_name 0 7)"), msg);
      msg = refusal(PERSONS, "T0_name,zero,0,(T0_name zero 0)");
      assertTrue(msg.contains("CQL cannot read what egglog printed: (T0_name zero 0)"), msg);
      msg = refusal(PERSONS, "T0_name,0,0");
      assertTrue(msg.contains("egglog gave no value for name on a row."), msg);
      msg = refusal(PERSONS, "T0_name,0");
      assertTrue(msg.contains("CQL cannot read what egglog printed: (T0_name 0)"), msg);
      msg = refusal(PERSONS, "T1_nick,0,0,(T1_nick 0 0)");
      assertTrue(msg.contains("CQL cannot read what egglog printed: (T1_nick 0 0)"), msg);
      msg = refusal(PERSONS, "T0_name,0 0,0,(T0_name 0 0 0)");
      assertTrue(msg.contains("CQL cannot read what egglog printed: (T0_name 0 0 0)"), msg);
      msg = refusal("U1_Person,Unextractable,(U1_Person Unextractable)", one);
      assertTrue(msg.contains("egglog has no term for a row of inr Person."), msg);
      msg = refusal("U1_Person,(F9_z),(U1_Person (F9_z))", one);
      assertTrue(msg.contains("egglog printed a name that CQL did not give it: (F9_z)"), msg);
      msg = refusal("U1_Person,(C1_Person 9),(U1_Person (C1_Person 9))", one);
      assertTrue(msg.contains("CQL did not give it: (C1_Person 9)"), msg);
      msg = refusal("U1_Person,(C1_Person 0,(U1_Person (C1_Person 0)", one);
      assertTrue(msg.contains("cannot read what egglog printed: (U1_Person (C1_Person 0)"), msg);
    }

    @Test
    void refusesAMissingExecutable() throws Exception {
      var missing = dir.resolve("none").toString();
      var msg = run(missing).env.exn.getMessage();
      assertTrue(msg.contains("File does not exist: " + missing), msg);
    }

    /**
     * egglog knows a function of the type side by its name and the theory's equations. It does not
     * run the Java that computes one, so a constraint that uses one is refused before egglog
     * starts.
     */
    @Test
    void refusesAConstraintThatUsesAFunctionComputedInJava() throws Exception {
      var program =
          """
          typeside Ty = literal {
            external_types Int -> "java.lang.Integer"
            external_parsers Int -> "x => java.lang.Integer.parseInt(x)"
            external_functions plus : Int, Int -> Int = "(x, y) => x + y" }
          schema S = literal : Ty { entities Person attributes age : Person -> Int }
          instance I = literal : S { generators a b : Person equations a.age = 30 b.age = 30 }
          constraints C = literal : S {
            forall p q : Person where plus(p.age, 0) = q.age -> where p = q }
          instance J = chase C I { options use_egglog_for_chase = true egglog_path = "%s" }
          """
              .formatted(inCqlString(stub("computed", "(done)")));
      var d = new CqlMultiDriver(CqlParserFactory.getParser().parseProgram(program), null);
      d.start();
      var msg = d.env.exn.getMessage();
      assertTrue(msg.contains("A constraint uses plus, which the type side computes in Java"), msg);
      assertFalse(Files.exists(dir.resolve("computed.input")));
    }

    /** What a chase says that is refused before egglog starts: the stand-in reads nothing. */
    private String refusedBeforeEgglogStarts(String name, String program) throws Exception {
      var d =
          new CqlMultiDriver(
              CqlParserFactory.getParser()
                  .parseProgram(program.formatted(inCqlString(stub(name, "(done)")))),
              null);
      d.start();
      assertFalse(Files.exists(dir.resolve(name + ".input")));
      return d.env.exn.getMessage();
    }

    /**
     * So is an instance that applies such a function, and one whose schema applies it in an
     * equation: egglog would take plus(29, 1) and 30 for two values, and leave apart two rows that
     * the chase makes one.
     */
    @Test
    void refusesAnInstanceOrASchemaThatAppliesAFunctionComputedInJava() throws Exception {
      var typeside =
          """
          typeside Ty = literal {
            external_types Int -> "java.lang.Integer"
            external_parsers Int -> "x => java.lang.Integer.parseInt(x)"
            external_functions plus : Int, Int -> Int = "(x, y) => x + y" }
          """;
      var msg =
          refusedBeforeEgglogStarts(
              "applied",
              typeside
                  + """
                  schema S = literal : Ty { entities Person attributes age : Person -> Int }
                  instance I = literal : S {
                    generators a b : Person equations a.age = plus(29, 1) b.age = 30 }
                  constraints C = literal : S {
                    forall p q : Person where p.age = q.age -> where p = q }
                  instance J = chase C I {
                    options use_egglog_for_chase = true egglog_path = "%s" }
                  """);
      assertTrue(msg.contains("applies plus, which the type side computes in Java"), msg);
      msg =
          refusedBeforeEgglogStarts(
              "law",
              typeside
                  + """
                  schema S = literal : Ty {
                    entities Person attributes age next : Person -> Int
                    observation_equations forall p. p.next = plus(p.age, 1) }
                  instance I = literal : S {
                    generators a b : Person equations a.age = 30 b.age = 30 }
                  constraints C = literal : S {
                    forall p q : Person where p.next = q.next -> where p = q }
                  instance J = chase C I {
                    options use_egglog_for_chase = true egglog_path = "%s" }
                  """);
      assertTrue(msg.contains("applies plus, which the type side computes in Java"), msg);
    }

    /**
     * A constraint written with exists and without unique is refused before egglog starts, unless
     * the option that allows it is set: egglog would give every row that matches it a witness of
     * its own, where CQL's own chase adds one only if none is there.
     */
    @Test
    void refusesAConstraintWrittenWithExistsAndWithoutUnique() throws Exception {
      var msg =
          refusedBeforeEgglogStarts(
              "alone",
              """
              typeside Ty = literal { types String constants Alice Bob : String }
              schema S = literal : Ty { entities Person attributes name : Person -> String }
              instance I = literal : S {
                generators a b : Person equations a.name = Alice b.name = Bob }
              constraints C = literal : S {
                forall p : Person -> exists q : Person where q.name = p.name }
              instance J = chase C I { options use_egglog_for_chase = true egglog_path = "%s" }
              """);
      assertTrue(msg.contains("A constraint is written with exists and without unique"), msg);
      assertTrue(msg.contains("set egglog_allow_exists_without_unique = true"), msg);
    }

    /**
     * A chase that egglog does not finish ends with the definition's timeout, and so does egglog.
     */
    @Test
    void endsEgglogAtTheTimeoutOfTheDefinition() throws Exception {
      var msg = run(silent(), "timeout = 2").env.exn.getMessage();
      assertTrue(msg.startsWith("Timeout after 2 seconds."), msg);
      assertEnds(silentProcess());
    }

    /** Nothing calls {@code entails}: it checks that egglog is there and answers false. */
    @Test
    @SuppressWarnings({})
    void neverEntails() throws Exception {
      var quiet = dir.resolve("quiet");
      Files.writeString(quiet, "#!/bin/sh\nexit 0\n");
      assertTrue(quiet.toFile().setExecutable(true));
      var d = run(tables(PERSONS, NAMES));
      var c = d.env.defs.eds.get("C");
      assertFalse(EgglogProver.entails(c, c, quiet.toString()));
      var missing = dir.resolve("none").toString();
      RuntimeException e =
          assertThrows(RuntimeException.class, () -> EgglogProver.entails(c, c, missing));
      assertEquals("File does not exist: " + missing, e.getMessage());
      var theory = EgglogProver.toEgglog(c, d.env.defs.insts.get("I"));
      assertTrue(theory.startsWith("(sort S0_String)\n"), theory);
      assertTrue(theory.contains("(U1_Person (C1_Person 1))\n"), theory);
      var schema = EgglogProver.toEgglog(c, c);
      assertTrue(schema.contains("(constructor K0_q (S1_Person) S1_Person)\n"), schema);
      assertFalse(schema.contains("(U1_Person (C1_Person "), schema);
    }
  }

  /**
   * The prover and the chase against a real egglog: the executable that the environment variable
   * {@code CQL_EGGLOG} names, which CI builds from egglog 3.0.0. Without the variable these tests
   * are skipped. They compare egglog with CQL's own provers and chase, so they keep their meaning
   * for any egglog release that CQL supports.
   */
  @Nested
  class AgainstEgglog {

    /** a = b, f is an involution, and c is equal to neither a nor b. */
    private static final String INVOLUTION =
        "typeside Ty = literal { types T constants a b c : T functions f : T -> T"
            + " equations a = b forall x. f(f(x)) = x options prover = completion }\n";

    /** The typeside of the chases. */
    private static final String NAMES =
        """
        typeside Ty = literal { types Name constants Alice Bob Sales Ops : Name }
        """;

    /**
     * CQL's own chase, and egglog's, which is let chase the constraints that the programs below
     * write with exists alone: what egglog makes of them is what several tests look at.
     */
    private static final String CHASES =
        """
        instance Native = chase C I
        instance Egg = chase C I {
          options use_egglog_for_chase = true egglog_path = "%s"
            egglog_allow_exists_without_unique = true }
        """;

    /** Two people with distinct names, and a constraint whose witness every person already is. */
    private static final String MERGE =
        NAMES
            + """
            schema S = literal : Ty { entities Person attributes name : Person -> Name }
            instance I = literal : S {
              generators a b : Person equations a.name = Alice b.name = Bob }
            constraints C = literal : S {
              forall p q : Person where p.name = q.name -> where p = q
              forall p : Person -> exists q : Person where q.name = p.name }
            """
            + CHASES;

    /** Sales has two members and Ops none. */
    private static final String DEPARTMENTS =
        NAMES
            + """
            schema S = literal : Ty {
              entities Person Dept
              foreign_keys works : Person -> Dept
              attributes name : Person -> Name dname : Dept -> Name }
            instance I = literal : S {
              generators a b : Person d e : Dept
              equations a.name = Alice b.name = Bob a.works = d b.works = d
                d.dname = Sales e.dname = Ops }
            """;

    /** Every department needs a member. */
    private static final String WITNESS =
        DEPARTMENTS
            + """
            constraints C = literal : S {
              forall p q : Person where p.name = q.name -> where p = q
              forall x : Dept -> exists m : Person where m.works = x }
            """
            + CHASES;

    /** Only the department named Ops needs a member. */
    private static final String PREMISE =
        DEPARTMENTS
            + """
            constraints C = literal : S {
              forall x : Dept where x.dname = Ops -> exists m : Person where m.works = x }
            """
            + CHASES;

    /**
     * Names that egglog reads as something else, or cannot read: its own sorts and commands,
     * brackets, a comment, numbers, a space, letters outside ASCII, a name on two entities, and a
     * long name.
     */
    private static final String NAMED =
        """
        typeside Ty = literal {
          types "String" "i64"
          constants "rule" "(done)" "1" "true" "a;b" "two words" "naïve" "%s" : "String"
            "union" "-inf" : "i64" }
        schema S = literal : Ty {
          entities "datatype" "Vec"
          foreign_keys "set" : "datatype" -> "Vec"
          attributes "extract" : "datatype" -> "String" "name" : "datatype" -> "String"
            "name" : "Vec" -> "String" "run" : "Vec" -> "i64" }
        instance I = literal : S {
          generators "(a" "b)" "check" "3.14" "NaN" : "datatype" "push" "pop" "x y" : "Vec"
          equations "(a".extract = "rule" "check".extract = "1" "3.14".extract = "true"
            "NaN".extract = "a;b" "(a".name = "two words" "b)".name = "two words"
            "check".name = "naïve" "3.14".name = "%s"
            "(a"."set" = "push" "b)"."set" = "pop" "check"."set" = "push" "3.14"."set" = "x y"
            "NaN"."set" = "x y" "push".name = "rule" "pop".name = "rule" "x y".name = "1"
            "push".run = "union" }
        constraints C = literal : S {
          forall p q : "datatype" where p.name = q.name -> where p = q
          forall v w : "Vec" where v.name = w.name -> where v = w
          forall v : "Vec" where v.run = "-inf" -> exists d : "datatype" where d."set" = v }
        """
                .formatted("long_".repeat(60), "long_".repeat(60))
            + CHASES;

    /** Values of SQL's types, a premise and a conclusion that name a value, and a merge. */
    private static final String SQL =
        """
        schema S = literal : sql {
          entities Person Dept
          foreign_keys works : Person -> Dept
          attributes name : Person -> String age : Person -> Integer dname : Dept -> String }
        instance I = literal : S {
          generators a b c : Person d e : Dept
          equations a.name = "Alice Smith" b.name = "Alice Smith" c.name = "Bob (the builder); x"
            a.age = 30 c.age = 41 a.works = d b.works = d c.works = e
            d.dname = "Sales & Marketing" e.dname = "Ops" }
        constraints C = literal : S {
          forall p q : Person where p.name = q.name -> where p = q
          forall x : Dept where x.dname = "Ops" -> exists m : Person
            where m.works = x m.name = "New hire" }
        """
            + CHASES;

    /**
     * A schema with a cycle and an equation, a labelled null n, two rows that merge, and a
     * constraint whose witness is a value: the department of Carol gets her nickname as its name.
     */
    private static final String NULLS =
        """
        typeside Ty = literal { types Name constants Alice Bob Carol : Name }
        schema S = literal : Ty {
          entities Person Dept
          foreign_keys works : Person -> Dept boss : Dept -> Person
          path_equations Dept.boss.works = Dept
          attributes name : Person -> Name nick : Person -> Name dname : Dept -> Name }
        instance I = literal : S {
          generators a b c : Person d e : Dept n : Name
          equations a.name = Alice b.name = Alice c.name = Carol a.nick = n
            a.works = d b.works = d c.works = e d.boss = a e.boss = c }
        constraints C = literal : S {
          forall p q : Person where p.name = q.name -> where p = q
          forall x : Dept where x.boss.name = Carol -> exists v : Name
            where x.dname = v x.boss.nick = v }
        """
            + CHASES;

    private final String egglog = System.getenv("CQL_EGGLOG");

    @BeforeEach
    void needsEgglog() {
      assumeTrue(
          egglog != null && Files.isExecutable(Path.of(egglog)),
          "CQL_EGGLOG names no egglog executable");
    }

    private CqlMultiDriver run(String program) throws Exception {
      var d =
          new CqlMultiDriver(
              CqlParserFactory.getParser().parseProgram(program.formatted(inCqlString(egglog))),
              null);
      d.start();
      return d;
    }

    private <X, Y> Instance<String, String, Sym, Fk, Att, String, String, X, Y> instance(
        CqlMultiDriver d, String name) {
      return d.env.defs.insts.get(name);
    }

    /**
     * The rows of an entity, sorted, each as its attributes and the rows its foreign keys reach,
     * three foreign keys deep, with a labelled null shown as null. Two instances whose rows differ
     * in these renderings are not isomorphic.
     */
    private <X, Y> List<String> rows(CqlMultiDriver d, String instance, String en) {
      Instance<String, String, Sym, Fk, Att, String, String, X, Y> i = instance(d, instance);
      List<String> rows = new ArrayList<>();
      for (var x : i.algebra().en(en)) {
        rows.add(row(i, en, x, 3));
      }
      Collections.sort(rows);
      return rows;
    }

    private <X, Y> String row(
        Instance<String, String, Sym, Fk, Att, String, String, X, Y> i, String en, X x, int deep) {
      List<String> parts = new ArrayList<>();
      for (var att : i.schema().attsFrom(en)) {
        var v = i.algebra().att(att, x);
        parts.add(att + " = " + (v.sk() != null ? "null" : v));
      }
      for (var fk : i.schema().fksFrom(en)) {
        var target = i.schema().fks.get(fk).second;
        String reached = deep == 0 ? "" : row(i, target, i.algebra().fk(fk, x), deep - 1);
        parts.add(fk + " -> (" + reached + ")");
      }
      Collections.sort(parts);
      return String.join(", ", parts);
    }

    /** Asserts that egglog's chase and CQL's own give the same rows in every entity. */
    private void assertSameRows(CqlMultiDriver d) {
      assertNull(d.env.exn);
      for (var en : instance(d, "Native").schema().ens) {
        assertFalse(rows(d, "Native", en).isEmpty(), en);
        assertEquals(rows(d, "Native", en), rows(d, "Egg", en), en);
      }
    }

    /** Whether an instance satisfies constraints, found as CQL's check command finds it. */
    @SuppressWarnings({"unchecked"})
    private boolean satisfies(CqlMultiDriver d, String instance, String constraints) {
      var c = d.env.defs.eds.get(constraints);
      return c.triggers(d.env.defs.insts.get(instance), d.env.defaults).isEmpty();
    }

    /** The answer of the prover; a question that egglog has not answered within 30 s fails. */
    private static <T, C, V> boolean answer(
        EgglogProver<T, C, V> prover, Map<V, T> ctx, KBExp<C, V> lhs, KBExp<C, V> rhs) {
      return assertTimeoutPreemptively(Duration.ofSeconds(30), () -> prover.eq(ctx, lhs, rhs));
    }

    /** On ground terms egglog answers as completion, the prover of the typeside, does. */
    @Test
    void answersGroundQuestionsAsCompletionDoes() throws Exception {
      var completion = typeside(INVOLUTION).semantics();
      var prover = new EgglogProver<>(egglog, kb(INVOLUTION), 8);
      var a = constant("a");
      var b = constant("b");
      var c = constant("c");
      List<List<Term<String, Void, Sym, Void, Void, Void, Void>>> questions =
          List.of(
              List.of(a, b),
              List.of(a, c),
              List.of(f(a), f(b)),
              List.of(f(f(c)), c),
              List.of(f(a), a),
              List.of(f(f(f(a))), f(b)));
      List<Boolean> answers = List.of(true, false, true, true, false, true);
      for (int n = 0; n < questions.size(); n++) {
        var lhs = questions.get(n).get(0);
        var rhs = questions.get(n).get(1);
        assertEquals(answers.get(n), completion.eq(Map.of(), lhs, rhs), lhs + " = " + rhs);
        assertEquals(
            answers.get(n), answer(prover, Map.of(), kbExp(lhs), kbExp(rhs)), lhs + " = " + rhs);
      }
    }

    /** A variable of a question is a constant of its own, so f(f(v)) = v holds and f(v) = v not. */
    @Test
    void answersAQuestionWithAVariable() throws Exception {
      var completion = typeside(INVOLUTION).semantics();
      var prover = new EgglogProver<>(egglog, kb(INVOLUTION), 8);
      Map<String, Chc<String, Void>> ctx = Map.of("v", Chc.inLeft("T"));
      Term<String, Void, Sym, Void, Void, Void, Void> v = Term.Var("v");
      assertTrue(completion.eq(ctx, f(f(v)), v));
      assertTrue(answer(prover, ctx, kbExp(f(f(v))), kbExp(v)));
      assertFalse(completion.eq(ctx, f(v), v));
      assertFalse(answer(prover, ctx, kbExp(f(v)), kbExp(v)));
      assertFalse(answer(prover, ctx, kbExp(v), c("a")));
      assertTrue(answer(prover, Map.of(), kbExp(f(constant("a"))), kbExp(f(constant("b")))));
    }

    /** egglog declares the sort String itself; CQL's type of that name gets a name of its own. */
    @Test
    void answersWhenATypeIsNamedLikeAnEgglogSort() throws Exception {
      var prover =
          new EgglogProver<>(
              egglog,
              kb(
                  "typeside Ty = literal { types String constants a b c : String"
                      + " equations a = b options prover = completion }\n"),
              8);
      var a = kbExp(constant("a", "String"));
      assertTrue(answer(prover, Map.of(), a, kbExp(constant("b", "String"))));
      assertFalse(answer(prover, Map.of(), a, kbExp(constant("c", "String"))));
    }

    /**
     * egglog reads a file whose path has spaces, brackets, a semicolon, a tab, quotes and a
     * backslash in it, as CQL quotes it. Windows allows only the spaces, brackets and semicolon.
     */
    @Test
    void readsAFileWhosePathItIsToldInQuotes() throws Exception {
      var name = OS.WINDOWS.isCurrentOs() ? "a b (c);d" : "a b (c);d\te \"f\" \\g";
      var file = Files.createDirectory(dir.resolve(name)).resolve("rows.tsv");
      Files.writeString(file, "7\t8\n");
      try (var s = EgglogProver.Session.start(egglog)) {
        s.run(
            List.of(
                "(relation R (i64 i64))",
                "(input R " + EgglogProver.Session.quoted(file.toString()) + ")"));
        assertTrue(s.holds("(check (R 7 8))"));
        assertFalse(s.holds("(check (R 8 7))"));
      }
    }

    /** A constant that is added later is equal to itself only. */
    @Test
    void answersAQuestionAboutAnAddedConstant() throws Exception {
      var prover = new EgglogProver<>(egglog, kb(INVOLUTION), 8);
      Head<String, Void, Sym, Void, Void, Void, Void> e =
          Head.SymHead(Sym.Sym("e", new Pair<>(List.of(), "T")));
      prover.add(e, Chc.inLeft("T"));
      assertTrue(answer(prover, Map.of(), c("e"), c("e")));
      assertFalse(answer(prover, Map.of(), c("e"), c("a")));
      assertTrue(answer(prover, Map.of(), kbExp(f(f(constant("e")))), c("e")));
    }

    @Test
    void mergesRowsAsTheNativeChaseDoes() throws Exception {
      var d = run(MERGE);
      assertSameRows(d);
      assertEquals(List.of("name = Alice", "name = Bob"), rows(d, "Egg", "Person"));
    }

    /**
     * egglog fires an existential constraint on every row, whether a witness exists or not, so with
     * exists alone, which it chases only when the option allows it, Sales gets a nameless member
     * that the native chase does not add. The two results are homomorphically equivalent but not
     * isomorphic.
     */
    @Test
    void addsAWitnessThatTheNativeChaseDoesNotNeed() throws Exception {
      var d = run(WITNESS);
      assertNull(d.env.exn);
      assertEquals(
          List.of(
              "name = Alice, works -> (dname = Sales)",
              "name = Bob, works -> (dname = Sales)",
              "name = null, works -> (dname = Ops)"),
          rows(d, "Native", "Person"));
      assertEquals(
          List.of(
              "name = Alice, works -> (dname = Sales)",
              "name = Bob, works -> (dname = Sales)",
              "name = null, works -> (dname = Ops)",
              "name = null, works -> (dname = Sales)"),
          rows(d, "Egg", "Person"));
    }

    /**
     * With exists unique the egglog chase needs no option, and its result is that of CQL's own
     * chase: the witness that egglog gives Sales is made one row with the member Sales has, by the
     * second half of the constraint, and Ops gets a member.
     */
    @Test
    void chasesExistsUniqueAsTheNativeChaseDoes() throws Exception {
      var d =
          run(
              NAMES
                  + """
                  schema S = literal : Ty {
                    entities Person Dept
                    foreign_keys works : Person -> Dept
                    attributes name : Person -> Name dname : Dept -> Name }
                  instance I = literal : S {
                    generators a : Person d e : Dept
                    equations a.name = Alice a.works = d d.dname = Sales e.dname = Ops }
                  constraints C = literal : S {
                    forall x : Dept -> exists unique m : Person where m.works = x }
                  instance Native = chase C I
                  instance Egg = chase C I {
                    options use_egglog_for_chase = true egglog_path = "%s" }
                  """);
      assertSameRows(d);
      assertEquals(
          List.of("name = Alice, works -> (dname = Sales)", "name = null, works -> (dname = Ops)"),
          rows(d, "Egg", "Person"));
    }

    /**
     * A witness is added only where the premise of its constraint holds: Ops gets a member, and
     * Sales, which is not named Ops, does not get a third.
     */
    @Test
    void addsAWitnessOnlyWhereThePremiseHolds() throws Exception {
      var d = run(PREMISE);
      assertSameRows(d);
      assertEquals(
          List.of(
              "name = Alice, works -> (dname = Sales)",
              "name = Bob, works -> (dname = Sales)",
              "name = null, works -> (dname = Ops)"),
          rows(d, "Egg", "Person"));
      assertEquals(List.of("dname = Ops", "dname = Sales"), rows(d, "Egg", "Dept"));
    }

    @Test
    void chasesNamesThatEgglogCannotRead() throws Exception {
      var d = run(NAMED);
      assertSameRows(d);
      assertEquals(4, rows(d, "Egg", "datatype").size());
      assertEquals(2, rows(d, "Egg", "Vec").size());
    }

    /** The functions of SQL's type side stay where a term applies them, so the chase ends. */
    @Test
    void chasesValuesOfTheSqlTypeSide() throws Exception {
      var d = run(SQL);
      assertSameRows(d);
      assertEquals(
          List.of(
              "age = 30, name = \"Alice Smith\", works -> (dname = \"Sales & Marketing\")",
              "age = 41, name = \"Bob (the builder); x\", works -> (dname = Ops)",
              "age = null, name = \"New hire\", works -> (dname = Ops)"),
          rows(d, "Egg", "Person"));
    }

    /**
     * For each person: the name, whether the nickname and the name of the person's department are
     * one value, and n where the nickname is the labelled null n of the instance.
     */
    private <X, Y> List<String> nicknames(CqlMultiDriver d, String instance) {
      Instance<String, String, Sym, Fk, Att, String, String, X, Y> i = instance(d, instance);
      List<String> ret = new ArrayList<>();
      for (var x : i.algebra().en("Person")) {
        var dept = i.algebra().fk(Fk.Fk("Person", "works"), x);
        var nick = i.algebra().att(Att.Att("Person", "nick"), x);
        var dname = i.algebra().att(Att.Att("Dept", "dname"), dept);
        var n = String.valueOf(nick.sk()).matches(".*\\bn\\b.*") ? " n" : "";
        ret.add(i.algebra().att(Att.Att("Person", "name"), x) + " " + nick.equals(dname) + n);
      }
      Collections.sort(ret);
      return ret;
    }

    @Test
    void keepsLabelledNullsAndTheValuesThatRowsShare() throws Exception {
      var d = run(NULLS);
      assertSameRows(d);
      assertEquals(2, rows(d, "Egg", "Person").size());
      assertEquals(List.of("Alice false n", "Carol true"), nicknames(d, "Native"));
      assertEquals(List.of("Alice false n", "Carol true"), nicknames(d, "Egg"));
    }

    @Test
    void chasesWhenATypeIsNamedLikeAnEgglogSort() throws Exception {
      var program =
          """
          typeside Ty = literal { types String constants Alice Bob : String }
          schema S = literal : Ty { entities Person attributes name : Person -> String }
          instance I = literal : S {
            generators a b c : Person equations a.name = Alice b.name = Bob c.name = Alice }
          constraints C = literal : S {
            forall p q : Person where p.name = q.name -> where p = q }
          """
              + CHASES;
      var d = run(program);
      assertSameRows(d);
      assertEquals(List.of("name = Alice", "name = Bob"), rows(d, "Egg", "Person"));
    }

    /**
     * An equation of the schema holds of every row of the result, as in CQL's own chase, though no
     * fact and no constraint applies the functions that it is about.
     */
    @Test
    void appliesAnEquationOfTheSchemaThatNothingElseApplies() throws Exception {
      var d =
          run(
              LAW
                  + """
                  instance Native = chase C I { options require_consistency = false }
                  instance Egg = chase C I {
                    options use_egglog_for_chase = true egglog_path = "%s"
                      require_consistency = false }
                  """);
      assertSameRows(d);
      for (var chase : List.of("Native", "Egg")) {
        assertEquals(2, rows(d, chase, "P").size(), chase);
        assertTrue(satisfies(d, chase, "E"), chase);
        assertEquals(2, instance(d, chase).algebra().talg().eqsNoDefns().size(), chase);
      }
    }

    /** Two premises that apply one function to one attribute, and a constraint given twice. */
    @Test
    void chasesPremisesThatApplyOneFunctionToOneAttribute() throws Exception {
      var d =
          run(
              SUCCESSORS
                  + """
                  instance Native = chase C I { options require_consistency = false }
                  instance Egg = chase C I {
                    options use_egglog_for_chase = true egglog_path = "%s"
                      require_consistency = false }
                  """);
      assertSameRows(d);
      assertEquals(
          List.of("age = one, next = two", "age = two, next = succ(one)"), rows(d, "Egg", "P"));
      assertTrue(satisfies(d, "Egg", "C"));
    }

    /**
     * A labelled null of the instance that is the value of no attribute is a value of the result
     * all the same, as in CQL's own chase: n, beside m and the name of q.
     */
    @Test
    void keepsALabelledNullThatNoAttributeHas() throws Exception {
      var d =
          run(
              """
              typeside Ty = literal { types Name constants Alice : Name }
              schema S = literal : Ty { entities P attributes name : P -> Name }
              instance I = literal : S { generators p q : P n m : Name equations p.name = m }
              constraints C = literal : S { forall x y : P where x.name = y.name -> where x = y }
              """
                  + CHASES);
      assertSameRows(d);
      for (var chase : List.of("Native", "Egg")) {
        assertEquals(3, instance(d, chase).algebra().talg().sks.size(), chase);
      }
      assertTrue(
          instance(d, "Egg").algebra().talg().sks.keySet().toString().matches(".*\\bn\\b.*"),
          instance(d, "Egg").algebra().talg().sks.keySet().toString());
    }

    /** A premise that applies a function of the type side holds of the rows it should. */
    @Test
    void chasesAPremiseThatAppliesAFunctionOfTheTypeSide() throws Exception {
      var d =
          run(
              INITIALS
                  + """
                  instance Native = chase C I { options require_consistency = false }
                  instance Egg = chase C I {
                    options use_egglog_for_chase = true egglog_path = "%s" }
                  """);
      assertSameRows(d);
      assertEquals(List.of("name = Alice", "name = Bob"), rows(d, "Egg", "Person"));
    }

    /**
     * A type side that egglog decides and CQL's own provers do not: addition commutes. The chase
     * takes the rows whose values are a + b and b + a for one row. The values of the result have
     * the prover that the option {@code second_prover} names: egglog, where the chase names it, and
     * otherwise one that CQL chooses, which for this type side it cannot.
     */
    @Test
    void chasesOnATypeSideThatOnlyEgglogDecides() throws Exception {
      var program =
          """
          typeside Ty = literal {
            types T constants a b : T functions plus : T, T -> T
            equations forall x y. plus(x, y) = plus(y, x)
            options prover = egglog egglog_path = "%1$s" }
          schema S = literal : Ty {
            entities E attributes v : E -> T options prover = egglog egglog_path = "%1$s" }
          instance I = literal : S {
            generators e1 e2 e3 : E equations e1.v = plus(a, b) e2.v = plus(b, a) e3.v = a
            options prover = egglog second_prover = egglog egglog_path = "%1$s" }
          constraints C = literal : S { forall x y : E where x.v = y.v -> where x = y }
          instance Egg = chase C I {
            options use_egglog_for_chase = true egglog_path = "%1$s" SECOND }
          """;
      var d = run(program.replace("SECOND", "second_prover = egglog"));
      assertNull(d.env.exn);
      assertEquals(3, rows(d, "I", "E").size());
      assertEquals(2, rows(d, "Egg", "E").size());
      d = run(program.replace("SECOND", ""));
      var msg = d.env.exn.getMessage();
      assertTrue(msg.contains("Cannot automatically"), msg);
    }

    /**
     * egglog applies an equation of the type side to the terms that it holds. With a variable on
     * one side only, that can leave apart two values that the type side proves equal: here c and d,
     * by way of g(h(z)), which egglog never holds. Where the type side has such an equation, CQL
     * asks the result whether it satisfies the constraints, and refuses this one, which has two
     * rows where the chase has one.
     */
    @Test
    void refusesAResultThatAOneSidedEquationLeftShortOfTheChase() throws Exception {
      var d =
          run(
              """
              typeside Ty = literal {
                types D constants c d : D functions g m h k : D -> D
                equations forall x. g(x) = c forall y. m(y) = d forall z. g(h(z)) = m(k(z)) }
              schema S = literal : Ty { entities P attributes v : P -> D }
              instance I = literal : S { generators p q : P equations p.v = c q.v = d }
              constraints C = literal : S { forall x y : P where x.v = y.v -> where x = y }
              instance Egg = chase C I {
                options use_egglog_for_chase = true egglog_path = "%s"
                  require_consistency = false }
              """);
      var msg = d.env.exn.getMessage();
      assertTrue(
          msg.contains("egglog ended, and its result does not satisfy the constraints"), msg);
      assertTrue(msg.contains("whose variables are not all on both of its sides"), msg);
    }

    /**
     * A result that does satisfy the constraints is the chase, and is returned: with f(x) = c, the
     * rows whose values are f(d) and c are one row, as in CQL's own chase.
     */
    @Test
    void chasesWithAOneSidedEquationWhereTheResultSatisfiesTheConstraints() throws Exception {
      var d =
          run(
              """
              typeside Ty = literal {
                types D constants c d : D functions f : D -> D equations forall x. f(x) = c }
              schema S = literal : Ty { entities P attributes v : P -> D }
              instance I = literal : S {
                generators p q r : P equations p.v = f(d) q.v = c r.v = d
                options require_consistency = false }
              constraints C = literal : S { forall x y : P where x.v = y.v -> where x = y }
              instance Native = chase C I { options require_consistency = false }
              instance Egg = chase C I {
                options use_egglog_for_chase = true egglog_path = "%s"
                  require_consistency = false }
              """);
      assertNull(d.env.exn);
      assertEquals(2, rows(d, "Native", "P").size());
      assertEquals(2, rows(d, "Egg", "P").size());
      assertTrue(satisfies(d, "Egg", "C"));
    }

    /**
     * Arithmetic given by equations in which each variable is on both sides: egglog then finds
     * every equation between the values that it holds, so the rows whose values are 1 + 1 and 2 are
     * one row, and so are those of 2 + 1, 1 + 2 and 3 + 0. The result satisfies the constraint by
     * CQL's own check. CQL's own chase is not run: its provers stop on the instances that it makes
     * on this type side.
     */
    @Test
    void chasesArithmeticGivenByEquations() throws Exception {
      var d =
          run(
              """
              options prover = completion second_prover = completion
              typeside Ty = literal {
                types Nat constants zero : Nat
                functions succ : Nat -> Nat plus : Nat, Nat -> Nat
                equations forall x. plus(zero, x) = x
                  forall x, y. plus(succ(x), y) = succ(plus(x, y)) }
              schema S = literal : Ty { entities P attributes v : P -> Nat }
              instance I = literal : S {
                generators a b c d e : P
                equations a.v = plus(succ(zero), succ(zero)) b.v = succ(succ(zero))
                  c.v = plus(succ(succ(zero)), succ(zero))
                  d.v = plus(succ(zero), succ(succ(zero)))
                  e.v = plus(succ(succ(succ(zero))), zero) }
              constraints C = literal : S { forall p q : P where p.v = q.v -> where p = q }
              instance Egg = chase C I { options use_egglog_for_chase = true egglog_path = "%s" }
              """);
      assertNull(d.env.exn);
      assertEquals(
          List.of("v = succ(succ(succ(zero)))", "v = succ(succ(zero))"), rows(d, "Egg", "P"));
      assertTrue(satisfies(d, "Egg", "C"));
    }

    /** The row of an instance that its generator names. */
    private <X, Y> X row(
        Instance<String, String, Sym, Fk, Att, String, String, X, Y> i, String gen) {
      for (var en : i.schema().ens) {
        for (var x : i.algebra().en(en)) {
          if (i.algebra().printX(en, x).toString().equals(gen)) {
            return x;
          }
        }
      }
      throw new AssertionError("no row " + gen);
    }

    private static Sym symbol(Instance<?, ?, Sym, ?, ?, ?, ?, ?, ?> i, String name) {
      for (var s : i.schema().typeSide.syms.keySet()) {
        if (s.toString().equals(name)) {
          return s;
        }
      }
      throw new AssertionError("no symbol " + name);
    }

    /**
     * A value that applies a function of the type side to another attribute of its row is that
     * application, as in CQL's own chase, though egglog prints the attribute itself for it, which
     * costs less: a.next is succ(a.age).
     */
    @Test
    void keepsAValueThatAppliesAFunctionToAnotherAttribute() throws Exception {
      var d =
          run(
              """
              typeside Ty = literal { types Int constants one : Int functions succ : Int -> Int }
              schema S = literal : Ty { entities P attributes age next : P -> Int }
              instance I = literal : S {
                generators a b : P equations a.next = succ(a.age) b.age = one b.next = succ(one) }
              constraints C = literal : S { forall p q : P where p.next = q.next -> where p = q }
              """
                  + CHASES);
      assertNull(d.env.exn);
      for (var chase : List.of("Native", "Egg")) {
        var i = instance(d, chase);
        var a = row(i, "a");
        var age = i.algebra().att(Att.Att("P", "age"), a);
        assertEquals(
            Term.Sym(symbol(i, "succ"), List.of(age)),
            i.algebra().att(Att.Att("P", "next"), a),
            chase);
        assertTrue(i.algebra().hasFreeTypeAlgebra(), chase);
      }
    }

    /** A chase that makes the constants Alice and Bob one value. */
    private static final String EQUATED =
        """
        typeside Ty = literal { types String constants Alice Bob : String }
        schema S = literal : Ty { entities P attributes name : P -> String }
        instance I = literal : S { generators a b : P equations a.name = Alice b.name = Bob }
        constraints C = literal : S { forall p q : P -> where p.name = q.name }
        """;

    /** The egglog chase of C on I, with the options that a chase has by default. */
    private static final String BY_EGGLOG =
        """
        instance J = chase C I { options use_egglog_for_chase = true egglog_path = "%s" }
        """;

    /**
     * A chase that makes two constants of the type side one value is refused, by egglog's chase as
     * by CQL's own, unless {@code require_consistency = false}. Where the type side has no
     * equations, egglog stops the chase itself, in the round that makes the two one value, and the
     * message names them.
     */
    @Test
    void refusesTwoConstantsMadeOneValueAsTheNativeChaseDoes() throws Exception {
      var own = run(EQUATED + "instance J = chase C I\n").env.exn.getMessage();
      assertTrue(own.contains("Not necessarily conservative over the typeside"), own);
      var egg = run(EQUATED + BY_EGGLOG).env.exn.getMessage();
      assertTrue(
          egg.contains("The chase makes Alice = Bob: two terms without labelled nulls")
              || egg.contains("The chase makes Bob = Alice: two terms without labelled nulls"),
          egg);
      assertTrue(egg.contains("egglog stopped the chase when it found them"), egg);
    }

    /**
     * An instance is asked whether its type algebra has equations of its own only below 16,384
     * cells, so the chase asks its result itself, whatever its size: here 130 rows of 128
     * attributes, on one of which the chase makes 1 = 2.
     */
    @Test
    void refusesTwoConstantsMadeOneValueAtAnySize() throws Exception {
      var attributes = new StringBuilder();
      for (int i = 0; i < 128; i++) {
        attributes.append(" a").append(i);
      }
      var rows = new StringBuilder();
      for (int i = 0; i < 130; i++) {
        rows.append(" p").append(i);
      }
      var program =
          """
          typeside Ty = literal { types Nat constants 1 2 : Nat }
          schema S = literal : Ty { entities P attributes%s : P -> Nat }
          instance I = literal : S { generators%s : P equations p0.a0 = 1 p0.a1 = 2 }
          constraints C = literal : S { forall p : P -> where p.a0 = p.a1 }
          """
              .formatted(attributes, rows);
      var msg = run(program + BY_EGGLOG).env.exn.getMessage();
      assertTrue(
          msg.contains("The chase makes 2 = 1: two terms without labelled nulls")
              || msg.contains("The chase makes 1 = 2: two terms without labelled nulls"),
          msg);
    }

    /**
     * A labelled null that the chase makes equal to a constant is that constant from then on, and
     * no equation is left: x = 2 stops neither chase.
     */
    @Test
    void solvesALabelledNullThatTheChaseMakesAConstant() throws Exception {
      var d =
          run(
              """
              typeside Ty = literal { types Nat constants 1 2 : Nat }
              schema S = literal : Ty { entities P attributes v : P -> Nat }
              instance I = literal : S { generators a b : P x : Nat equations a.v = x b.v = 2 }
              constraints C = literal : S { forall p q : P -> where p.v = q.v }
              """
                  + CHASES);
      assertNull(d.env.exn);
      for (var chase : List.of("Native", "Egg")) {
        assertEquals(List.of("v = 2", "v = 2"), rows(d, chase, "P"), chase);
        assertTrue(instance(d, chase).algebra().hasFreeTypeAlgebra(), chase);
      }
    }

    /**
     * An equation that is left between labelled nulls, here succ(a.age) = succ(b.age), is refused
     * too, as CQL's own chase refuses it, and is told apart from one between two constants: it need
     * not contradict anything.
     */
    @Test
    void refusesAnEquationLeftBetweenLabelledNullsAsTheNativeChaseDoes() throws Exception {
      var program =
          """
          typeside Ty = literal { types Int functions succ : Int -> Int }
          schema S = literal : Ty { entities P attributes age next : P -> Int }
          instance I = literal : S { generators a b : P equations a.next = b.next }
          constraints C = literal : S { forall x : P -> where x.next = succ(x.age) }
          """;
      var own = run(program + "instance J = chase C I\n").env.exn.getMessage();
      assertTrue(own.contains("Not necessarily conservative over the typeside"), own);
      var egg = run(program + BY_EGGLOG).env.exn.getMessage();
      assertTrue(egg.contains("Not necessarily conservative over the typeside"), egg);
      assertTrue(egg.contains("none between two terms without labelled nulls"), egg);
      assertFalse(egg.contains("The chase makes"), egg);
    }

    /**
     * Where several terms are one value, here k(k(h(a))) and g(a), and q(c, c, c) and p(c, a), CQL
     * keeps an equation of each with the smallest. The prover called program asks that an equation
     * makes a term smaller and that no two of them rewrite one term, and takes these as it takes
     * those of CQL's own chase.
     */
    @Test
    void keepsEquationsThatTheProgramProverTakes() throws Exception {
      var d =
          run(
              """
              typeside Ty = literal {
                types T functions h k g : T -> T q : T, T, T -> T p : T, T -> T }
              schema S = literal : Ty { entities E attributes x y z : E -> T }
              instance I = literal : S {
                generators e : E a c d : T
                equations e.x = a e.y = c e.z = d
                  c = k(k(h(a))) c = g(a) d = q(c, c, c) d = p(c, a)
                options require_consistency = false }
              constraints C = literal : S { forall u v : E where u.x = v.x -> where u = v }
              instance Native = chase C I {
                options require_consistency = false second_prover = program }
              instance Egg = chase C I {
                options use_egglog_for_chase = true egglog_path = "%s"
                  require_consistency = false second_prover = program }
              """);
      assertSameRows(d);
      for (var chase : List.of("Native", "Egg")) {
        assertEquals(2, instance(d, chase).algebra().talg().eqsNoDefns().size(), chase);
      }
      assertEquals(equations(instance(d, "Native")), equations(instance(d, "Egg")));
    }

    /** The equations of the type algebra of an instance, whichever side of one comes first. */
    private static <X, Y> Set<Set<String>> equations(
        Instance<String, String, Sym, Fk, Att, String, String, X, Y> i) {
      Set<Set<String>> ret = new HashSet<>();
      for (var equation : i.algebra().talg().eqsNoDefns()) {
        ret.add(Set.of(equation.first.toString(), equation.second.toString()));
      }
      return ret;
    }

    /**
     * A chase that has no end, and makes two constants one value in its first round: every
     * department has one office sited in it, and an office that the chase adds has an owner of its
     * own, which needs an office in turn. egglog stops it in that round, as CQL's own chase stops;
     * without the stop egglog would run to the timeout.
     */
    @Test
    void stopsAChaseWithoutEndThatMakesTwoConstantsOneValue() throws Exception {
      var program =
          """
          typeside Ty = literal { types Name constants Sales Ops : Name }
          schema S = literal : Ty {
            entities Dept Office
            foreign_keys owner : Office -> Dept site : Office -> Dept
            attributes name : Dept -> Name }
          instance I = literal : S {
            generators a b : Dept u : Office equations u.site = a a.name = Sales b.name = Ops }
          constraints C = literal : S {
            forall x : Dept -> exists unique y : Office where y.site = x
            forall x y : Dept -> where x.name = y.name }
          """;
      var own = run(program + "instance J = chase C I\n").env.exn.getMessage();
      assertTrue(own.contains("Not necessarily conservative over the typeside"), own);
      var egg =
          run(program
                  + """
                  instance J = chase C I {
                    options use_egglog_for_chase = true egglog_path = "%s" timeout = 60 }
                  """)
              .env
              .exn
              .getMessage();
      assertTrue(
          egg.contains("The chase makes Ops = Sales: two terms without labelled nulls")
              || egg.contains("The chase makes Sales = Ops: two terms without labelled nulls"),
          egg);
      assertTrue(egg.contains("egglog stopped the chase when it found them"), egg);
    }

    /**
     * With a function in the type side, each term without labelled nulls has a tag, and a class
     * that holds two different tags stops the chase: succ(1) = 2 does, succ(x) = y between labelled
     * nulls does not.
     */
    @Test
    void stopsAtTwoTermsWithoutLabelledNullsThatAFunctionMakesEqual() throws Exception {
      var typeSide =
          """
          typeside Ty = literal { types Nat constants 1 2 : Nat functions succ : Nat -> Nat }
          schema S = literal : Ty { entities P attributes v w : P -> Nat }
          constraints C = literal : S { forall p : P -> where p.v = p.w }
          """;
      var egg =
          run(typeSide
                  + """
                  instance I = literal : S {
                    generators a b : P x y : Nat
                    equations a.v = succ(1) a.w = 2 b.v = succ(x) b.w = y }
                  """
                  + BY_EGGLOG)
              .env
              .exn
              .getMessage();
      assertTrue(
          egg.contains("The chase makes 2 = succ(1): two terms without labelled nulls")
              || egg.contains("The chase makes succ(1) = 2: two terms without labelled nulls"),
          egg);
      assertTrue(egg.contains("egglog stopped the chase when it found them"), egg);
      var d =
          run(
              typeSide
                  + """
              instance I = literal : S {
                generators b : P x y : Nat equations b.v = succ(x) b.w = y }
              """
                  + BY_EGGLOG);
      assertNull(d.env.exn);
      assertEquals(1, instance(d, "J").algebra().size("P"));
    }

    /**
     * Where the type side has equations, two different terms without labelled nulls can be equal by
     * the type side, so egglog cannot tell a contradiction: the chase is checked once egglog has
     * ended, as before.
     */
    @Test
    void leavesATypeSideWithEquationsToTheCheckOnTheResult() throws Exception {
      var egg =
          run("""
                  typeside Ty = literal {
                    types Nat constants 1 2 : Nat functions succ : Nat -> Nat
                    equations forall x. succ(succ(x)) = x }
                  schema S = literal : Ty { entities P attributes v : P -> Nat }
                  instance I = literal : S { generators a b : P equations a.v = 1 b.v = 2 }
                  constraints C = literal : S { forall p q : P -> where p.v = q.v }
                  """
                  + BY_EGGLOG)
              .env
              .exn
              .getMessage();
      assertTrue(
          egg.contains("The chase makes 2 = 1: two terms without labelled nulls")
              || egg.contains("The chase makes 1 = 2: two terms without labelled nulls"),
          egg);
      assertTrue(egg.contains("Not necessarily conservative over the typeside"), egg);
      assertFalse(egg.contains("egglog stopped the chase"), egg);
    }

    /**
     * A type computed in Java: two of its constants that are two values by Java's equals stop the
     * chase, 1.0 and 1.00 as 1.0 and 2.0, since 1.0 and 1.00 are two BigDecimals (#201). Two equal
     * constants do not.
     */
    @Test
    void stopsAtTwoValuesOfAJavaType() throws Exception {
      var program =
          """
          typeside Ty = literal {
            external_types Dec -> "java.math.BigDecimal"
            external_parsers Dec -> "x => new java.math.BigDecimal(x)" }
          schema S = literal : Ty { entities P attributes v : P -> Dec }
          instance I = literal : S { generators a b : P equations a.v = "1.0" b.v = "OTHER" }
          constraints C = literal : S { forall p q : P -> where p.v = q.v }
          """
              + BY_EGGLOG;
      for (var other : List.of("2.0", "1.00")) {
        var egg = run(program.replace("OTHER", other)).env.exn.getMessage();
        assertTrue(
            egg.contains("The chase makes 1.0 = " + other + ": two terms without labelled nulls")
                || egg.contains(
                    "The chase makes " + other + " = 1.0: two terms without labelled nulls"),
            egg);
        assertTrue(egg.contains("egglog stopped the chase when it found them"), egg);
      }
      var d = run(program.replace("OTHER", "1.0"));
      assertNull(d.env.exn);
      assertEquals(2, instance(d, "J").algebra().size("P"));
      assertTrue(instance(d, "J").algebra().hasFreeTypeAlgebra());
    }

    /**
     * egglog's chase refuses the instances that CQL's own chase refuses, and gives the same rows
     * where both end: egglog numbers the values of a type by Java's equals, as CQL compares them,
     * not by how they print. 1.0 and 1.00 are two values (#201), and so are two dates a millisecond
     * apart, which print alike.
     */
    @Test
    void refusesWhatTheNativeChaseRefuses() throws Exception {
      var decimals = "java.math.BigDecimal|x => new java.math.BigDecimal(x)";
      var dates = "java.util.Date|x => new java.util.Date(java.lang.Long.parseLong(x))";
      List<String> cases =
          List.of(
              decimals + "|1.0|1.00",
              decimals + "|1.0|2.0",
              decimals + "|1.0|1.0",
              dates + "|0|1",
              dates + "|0|0");
      for (var c : cases) {
        var t = c.split("\\|");
        var program =
            """
            typeside Ty = literal { external_types V -> "TYPE" external_parsers V -> "PARSER" }
            schema S = literal : Ty { entities P attributes v : P -> V }
            instance I = literal : S { generators a b : P equations a.v = "A" b.v = "B" }
            constraints C = literal : S { forall p q : P -> where p.v = q.v }
            """
                .replace("TYPE", t[0])
                .replace("PARSER", t[1])
                .replace("\"A\"", "\"" + t[2] + "\"")
                .replace("\"B\"", "\"" + t[3] + "\"");
        var own = run(program + "instance J = chase C I\n");
        var egg = run(program + BY_EGGLOG);
        var name = t[0] + " " + t[2] + " = " + t[3];
        boolean twoValues = !t[2].equals(t[3]);
        assertEquals(twoValues, own.env.exn != null, name + ": " + own.env.exn);
        assertEquals(twoValues, egg.env.exn != null, name + ": " + egg.env.exn);
        if (twoValues) {
          assertTrue(egg.env.exn.getMessage().contains("The chase makes"), name);
        } else {
          assertEquals(
              instance(own, "J").algebra().size("P"), instance(egg, "J").algebra().size("P"), name);
        }
      }
    }

    /**
     * Two constants that the chase makes one value stay equal in the result, as in CQL's own chase,
     * though egglog prints one of them for both: Alice = Bob, in the type algebra.
     */
    @Test
    void keepsTwoConstantsThatTheChaseEquates() throws Exception {
      var d =
          run(
              EQUATED
                  + """
                  instance Native = chase C I { options require_consistency = false }
                  instance Egg = chase C I {
                    options use_egglog_for_chase = true egglog_path = "%s"
                      require_consistency = false }
                  """);
      assertNull(d.env.exn);
      for (var chase : List.of("Native", "Egg")) {
        var i = instance(d, chase);
        Term<String, String, Sym, Fk, Att, String, String> alice =
            Term.Sym(symbol(i, "Alice"), List.of());
        Term<String, String, Sym, Fk, Att, String, String> bob =
            Term.Sym(symbol(i, "Bob"), List.of());
        assertTrue(i.dp().eq(null, alice, bob), chase);
        assertEquals(1, i.algebra().talg().eqsNoDefns().size(), chase);
        assertFalse(i.algebra().hasFreeTypeAlgebra(), chase);
      }
    }
  }
}
