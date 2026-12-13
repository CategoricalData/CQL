package catdata.provers;

import catdata.Chc;
import catdata.Pair;
import catdata.RuntimeInterruptedException;
import catdata.Triple;
import catdata.cql.Algebra;
import catdata.cql.Constraints;
import catdata.cql.CqlOptions;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.CqlProver;
import catdata.cql.CqlProver.ProverName;
import catdata.cql.DP;
import catdata.cql.ED;
import catdata.cql.Head;
import catdata.cql.Instance;
import catdata.cql.Schema;
import catdata.cql.Term;
import catdata.cql.exp.Att;
import catdata.cql.exp.Fk;
import catdata.cql.exp.Sym;
import catdata.cql.fdm.InitialAlgebra;
import catdata.cql.fdm.SaturatedInstance;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.lang.ref.Cleaner;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.AbstractList;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.RandomAccess;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;

/**
 * CQL's use of egglog (https://github.com/egraphs-good/egglog), a program that CQL starts and talks
 * to: as a prover ({@code prover = egglog}) and as a chase ({@code use_egglog_for_chase = true}).
 * Written for egglog 3.0.0.
 *
 * <p><b>Names.</b> No name of CQL's reaches egglog. A sort, and a symbol that takes arguments, gets
 * an egglog name made of a letter for its kind, a number, and at most 24 letters and digits of the
 * CQL name, as in {@code F3_first_name}: the number tells two names apart, and the rest is there
 * for a person who reads the program. A symbol without arguments (a generator, a value, a constant
 * of the type side, a labelled null) is a number: the term {@code (C2_Person 17)} is the constant
 * 17 of that sort. So a name is never an egglog keyword, sort, primitive or literal, has no
 * character that egglog reads as punctuation, and is short whatever the CQL name was; and egglog
 * keeps a table for each sort and each symbol with arguments, not one for each constant, which is
 * what its speed depends on. {@link Names} leads back from every name and number to the CQL symbol.
 *
 * <p><b>Conversation.</b> egglog runs with {@code --mode interactive}: for each line of commands it
 * prints what they print and then {@code (done)}, or {@code (error)} alone if one of them failed,
 * on standard output. CQL sends one command a line and reads standard output up to that mark. It
 * reads nothing from egglog's log; standard error is only kept to quote when a command is refused.
 * The facts of a program, which are most of an instance, go another way: CQL writes them to files
 * as rows of numbers, and egglog reads each file with {@code input} ({@link Session#load}). So do
 * the tables that a chase reads back, the other way: egglog writes them to files ({@link Model}).
 *
 * <p><b>Program.</b> A theory becomes a sort for each sort, with a relation that holds its
 * universe, and a constructor for each symbol with arguments. Every constant is in the universe of
 * its sort, and so is every term that egglog comes to hold. A symbol that takes a row of an entity
 * (a foreign key, an attribute) is applied to every row; a function of the type side is applied
 * only where the theory, a constraint or a question applies it, since a universe closed under, say,
 * addition has no end. An equation without variables is a {@code union}. One whose variables are
 * rows of entities, as a schema's are, is a {@code rule} that unites its two sides on every row.
 * One with a variable of a type, as a type side's are, is a {@code birewrite} over the universes of
 * its variables, which egglog applies, either way, to the terms that it holds. A constraint is a
 * {@code rule}.
 */
public class EgglogProver<T, C, V> extends DPKB<T, C, V> {

  /** Ends the egglog of a prover that nothing uses any more. */
  private static final Cleaner CLEANER = Cleaner.create();

  /**
   * The costs that make egglog print, for a value, a term of the type side when it has one, then a
   * labelled null of the instance, and an attribute of a row only when the value is nothing else.
   */
  private static final int LABELLED_NULL_COST = 1_000;

  private static final int ATTRIBUTE_COST = 1_000_000;

  /** The ruleset of the rules that fill the tables of {@link Model}. */
  private static final String TABLES = "R0";

  /** The ruleset of the rules that add the facts that egglog reads from files. */
  private static final String FACTS = "R1";

  /** The ruleset of the rules that number the rows of {@link Model}, from files too. */
  private static final String NUMBERS = "R2";

  private final Program program;
  private final Session egglog;
  private final int runLevel;

  public EgglogProver(String exePath, KBTheory<T, C, V> th, int r) {
    super(th);
    runLevel = r;
    program = program(th);
    egglog = Session.start(exePath);
    CLEANER.register(this, egglog.stopper());
    egglog.load(program);
  }

  /**
   * Whether the theory proves lhs = rhs, as far as {@code egglog_bound} rounds of its rules show.
   * Both terms are put into egglog first, so the answer does not depend on their being there. A
   * variable of the question is a constant that lasts for the question only.
   */
  @Override
  public synchronized boolean eq(Map<V, T> ctx, KBExp<C, V> lhs, KBExp<C, V> rhs) {
    Names names = program.names;
    Map<V, String> vars = new LinkedHashMap<>();
    List<String> commands = new ArrayList<>();
    if (ctx != null && !ctx.isEmpty()) {
      commands.add("(push)");
      for (Map.Entry<V, T> v : ctx.entrySet()) {
        String constant = names.unusedConstant(v.getValue(), vars.size());
        commands.add("(" + names.universe(v.getValue()) + " " + constant + ")");
        vars.put(v.getKey(), constant);
      }
    }
    String l = term(names, lhs, vars);
    String r = term(names, rhs, vars);
    commands.add(l);
    commands.add(r);
    commands.add("(run " + runLevel + " :until (= " + l + " " + r + "))");
    egglog.run(commands);
    boolean equal = egglog.holds("(check (= " + l + " " + r + "))");
    if (!vars.isEmpty()) {
      egglog.run(List.of("(pop)"));
    }
    return equal;
  }

  @Override
  public synchronized String toString() {
    String text = program.text();
    return "Egglog prover\n\n" + text.substring(0, Integer.min(text.length(), 4096 * 4096));
  }

  /** Adds a constant, such as a value that a question mentions and the theory does not. */
  @Override
  public synchronized void add(C c, T t) {
    if (kb.syms.containsKey(c)) {
      return;
    }
    Names names = program.names;
    List<String> commands = new ArrayList<>(names.declareConstant(c, t));
    commands.add(names.member(c, t).text());
    egglog.run(commands);
    program.later.addAll(commands);
    kb.syms.put(c, new Pair<>(Collections.emptyList(), t));
  }

  @Override
  public boolean supportsTrivialityCheck() {
    return false;
  }

  /** The egglog program of a theory. */
  public static <T, C, V> String toEgglog(KBTheory<T, C, V> th) {
    return program(th).text();
  }

  /** The egglog program whose saturation is the chase of an instance with constraints. */
  @SuppressWarnings({"rawtypes", "unchecked"})
  public static String toEgglog(Constraints eds, Instance I) {
    return chaseProgram(eds, I.collage().toKB()).text();
  }

  /** The egglog program of a schema and constraints on it. The second argument is not used. */
  public static String toEgglog(Constraints eds, Constraints c2) {
    return chaseProgram(eds, eds.schema.collage().toKB()).text();
  }

  /**
   * Not written yet, and nothing calls it: it answers false whatever the constraints are, after
   * checking that egglog is there.
   */
  public static boolean entails(Constraints eds1, Constraints eds2, String exePath) {
    toEgglog(eds1, eds2);
    Session.requireFile(exePath);
    return false;
  }

  /**
   * The chase of an instance with constraints, computed by egglog. egglog runs the program of
   * {@link #toEgglog(Constraints, Instance)} to saturation, which does not end when the chase is
   * infinite; the rows of the result are then read back as tables of row numbers ({@link Model}),
   * the result is made from those tables ({@link Result}), and egglog is ended before this method
   * returns. What the result is asked after that, CQL answers without egglog: whether two rows are
   * one by their numbers, and whether two values are equal by the prover that the option {@code
   * second_prover} names, as for any instance.
   *
   * <p><b>What the result is.</b> Each step of egglog's is a step of a chase, so the result maps
   * into every instance that satisfies the constraints and that the given instance maps into. It is
   * the chase as soon as it satisfies the constraints itself, and it does when egglog has found
   * every equation between the values that it holds. egglog applies an equation of the type side,
   * either way, to the terms that it holds. When each variable of the equation is on both of its
   * sides, that finds those equations once egglog ends (Suciu, Wang and Zhang, Semantic foundations
   * of equality saturation, ICDT 2025, Corollary 25); a type side without equations is the plain
   * case, congruence closure. Two things are outside that. egglog computes no function that the
   * type side computes in Java, so an instance, a schema, a type side or a constraint that applies
   * one is refused ({@link #chaseProgram}). And with a variable on one side only, egglog can end
   * with two values apart that the type side proves equal: where the type side has such an
   * equation, CQL asks the result whether it satisfies the constraints, as its {@code check}
   * command does, and refuses one that does not; one that does is the chase. With equations in the
   * type side egglog can also go on without end where the chase is finite: one such as {@code
   * pred(succ(x)) = x} gives every value that egglog holds a successor.
   *
   * <p>egglog applies an existential constraint to every row that matches its premise, whether a
   * witness is there already or not. With {@code exists unique}, whose second half is a constraint
   * of its own by the time it reaches this method, the result is that of CQL's own chase, up to the
   * names of its rows. With {@code exists} alone the result satisfies the constraints, and it and
   * the result of CQL's own chase map into each other, but it can have rows that CQL's own chase
   * does not add, and egglog can go on without end where CQL's own chase ends. So a constraint
   * written with {@code exists} and without {@code unique} is refused, unless the option {@code
   * egglog_allow_exists_without_unique} is true.
   *
   * <p><b>Contradictions.</b> egglog itself does not stop when a constraint makes two constants of
   * the type side one value, such as 1 = 2: it merges them and goes on. So CQL asks the result, as
   * it asks each instance that its own chase makes: one whose type algebra has equations of its own
   * is refused unless the option {@code require_consistency} is false, at any size, and an equation
   * between two terms without labelled nulls is named as what the chase has made equal. An equation
   * that defines a labelled null, such as x = 2, is solved and is not one of them.
   */
  @SuppressWarnings("unchecked")
  public static <Ty, En, Sym, Fk, Att, Gen, Sk, X, Y>
      SaturatedInstance<
              Ty, En, Sym, Fk, Att, String, String, Integer, Chc<String, Pair<Integer, Att>>>
          egglogChase(
              String exePath,
              Constraints eds,
              Instance<Ty, En, Sym, Fk, Att, Gen, Sk, X, Y> I,
              CqlOptions ops) {
    // Constraints are over CQL's own names for types, entities and symbols, so the instance is too.
    return (SaturatedInstance<
            Ty, En, Sym, Fk, Att, String, String, Integer, Chc<String, Pair<Integer, Att>>>)
        (Object)
            chase(
                exePath,
                eds,
                (Instance<
                        String,
                        String,
                        catdata.cql.exp.Sym,
                        catdata.cql.exp.Fk,
                        catdata.cql.exp.Att,
                        Gen,
                        Sk,
                        X,
                        Y>)
                    (Object) I,
                ops);
  }

  private static <Gen, Sk, X, Y>
      SaturatedInstance<
              String,
              String,
              Sym,
              Fk,
              Att,
              String,
              String,
              Integer,
              Chc<String, Pair<Integer, Att>>>
          chase(
              String exePath,
              Constraints eds,
              Instance<String, String, Sym, Fk, Att, Gen, Sk, X, Y> I,
              CqlOptions ops) {
    Session.requireFile(exePath);
    if (!(Boolean) ops.getOrDefault(CqlOption.egglog_allow_exists_without_unique)) {
      refuseExistsWithoutUnique(eds, ops);
    }
    Schema<String, String, Sym, Fk, Att> schema = I.schema();
    Program program = chaseProgram(eds, I.collage().toKB());
    boolean consistent = (Boolean) ops.getOrDefault(CqlOption.require_consistency);
    // Where the type side has no equations, two different terms without labelled nulls are never
    // equal, so egglog can find a contradiction itself, in the round that makes it.
    Stops stops = consistent ? Stops.of(program.names, schema) : null;
    if (stops != null) {
      program.lines.addAll(stops.lines);
    }
    Model model;
    try (Session egglog = Session.start(exePath)) {
      egglog.load(program);
      egglog.run(
          List.of(
              stops == null
                  ? "(run-schedule (saturate (run)))"
                  : "(run-schedule (saturate (run :until (" + Stops.FLAG + "))))"));
      if (stops != null) {
        stops.refuse(egglog);
      }
      model = new Model(egglog, program.names, schema);
    }
    Result ret = new Result(model, ops, (ProverName) ops.getOrDefault(CqlOption.second_prover));
    // As CQL's own chase makes each instance on its way: one whose type algebra has equations of
    // its own, such as 1 = 2, is refused unless require_consistency = false. An instance checks
    // this only below 16,384 cells, so the result is asked here, whatever its size. Where egglog
    // stopped the chase itself, this is not reached; it stays for what egglog does not see: an
    // equation left between labelled nulls, and the cases that Stops leaves out.
    if (consistent) {
      ret.refuseEquationsOfItsOwn();
    }
    var result =
        new SaturatedInstance<>(
            ret,
            ret,
            consistent,
            (Boolean) ops.getOrDefault(CqlOption.allow_java_eqs_unsafe),
            true,
            new HashMap<>());
    // egglog's result maps into every instance that satisfies the constraints, so it is the chase
    // if it satisfies them itself. Only with an equation that egglog may not have applied wherever
    // it holds can it fail to, and then CQL asks it, as the check command does.
    if (program.oneSided != null && !eds.triggers(result, ops).isEmpty()) {
      throw new RuntimeException(
          "egglog ended, and its result does not satisfy the constraints. The type side has the"
              + " equation "
              + program.oneSided
              + ", whose variables are not all on both of its sides, and egglog applies an"
              + " equation only to the terms that it holds. CQL's own chase does not have this"
              + " limit.");
    }
    return result;
  }

  /**
   * Refuses a constraint written with {@code exists} and without {@code unique}. egglog gives every
   * row that matches the premise of an existential constraint a witness of its own, a function of
   * that row. That is the chase when any two witnesses are one row, which the second half of {@code
   * exists unique} says; with {@code exists} alone CQL's own chase adds a witness only where none
   * is there, and egglog's result can have rows that it does not add.
   */
  private static void refuseExistsWithoutUnique(Constraints eds, CqlOptions ops) {
    for (ED ed : eds.eds) {
      if (!ed.Es.isEmpty() && !eds.eds.contains(Constraints.uniqueness(ed, ops))) {
        throw new RuntimeException(
            "A constraint is written with exists and without unique:\n\n"
                + ed
                + "\n\negglog gives every row that matches such a constraint a witness of its"
                + " own, whether one is there already or not. Its result and that of CQL's own"
                + " chase map into each other, but it can have rows that CQL's own chase does not"
                + " add, and egglog can run without end where CQL's own chase ends. Write exists"
                + " unique, or set egglog_allow_exists_without_unique = true to chase it with"
                + " egglog as it is written.");
      }
    }
  }

  /**
   * A theory as an egglog program, with the names it gave: commands, one a line; facts; and the
   * commands that come after the facts, which add constants. Facts of one shape are kept as rows of
   * numbers, one row a fact, which is how egglog reads them ({@link Session#load}).
   */
  static final class Program {
    final Names names = new Names();
    final List<String> lines = new ArrayList<>();

    /** For each shape, the numbers of each of its facts. */
    final Map<List<String>, List<int[]>> facts = new LinkedHashMap<>();

    final List<String> later = new ArrayList<>();

    /**
     * An equation of the type side with a variable that is not on both of its sides, if the theory
     * has one, and otherwise null. With one, egglog can end before the chase is done.
     */
    String oneSided;

    void add(Fact fact) {
      facts.computeIfAbsent(fact.shape(), s -> new ArrayList<>()).add(fact.numbers());
    }

    /** The program as commands alone: each fact is the command that it stands for. */
    String text() {
      StringBuilder sb = new StringBuilder();
      for (String line : lines) {
        sb.append(line).append('\n');
      }
      for (Map.Entry<List<String>, List<int[]>> shape : facts.entrySet()) {
        for (int[] numbers : shape.getValue()) {
          sb.append(new Fact(shape.getKey(), numbers).text()).append('\n');
        }
      }
      for (String line : later) {
        sb.append(line).append('\n');
      }
      return sb.toString();
    }

    /** Writes the facts to temporary files, and returns the commands that have egglog read them. */
    List<String> input(TempFiles files) throws IOException {
      return input(facts, files, FACTS, Names::facts);
    }

    /**
     * Writes the facts of each shape to a temporary file, a line of numbers separated by tabs for
     * each fact, and returns the commands that have egglog read them: a ruleset; for each shape a
     * relation, which {@code input} fills from the file, and a rule of the ruleset that adds the
     * fact of each of its rows; then a single run of the ruleset.
     */
    static List<String> input(
        Map<List<String>, List<int[]>> facts,
        TempFiles files,
        String ruleset,
        IntFunction<String> relations)
        throws IOException {
      List<String> commands = new ArrayList<>();
      commands.add("(ruleset " + ruleset + ")");
      int n = 0;
      for (Map.Entry<List<String>, List<int[]>> shape : facts.entrySet()) {
        String relation = relations.apply(n++);
        Path file = files.file(relation, ".tsv");
        try (Writer out = Files.newBufferedWriter(file, StandardCharsets.US_ASCII)) {
          for (int[] numbers : shape.getValue()) {
            for (int i = 0; i < numbers.length; i++) {
              if (i > 0) {
                out.write('\t');
              }
              out.write(Integer.toString(numbers[i]));
            }
            out.write('\n');
          }
        }
        int columns = shape.getKey().size() - 1;
        StringBuilder row = new StringBuilder(relation);
        for (int i = 0; i < columns; i++) {
          row.append(" V").append(i);
        }
        commands.add("(relation " + relation + " (" + "i64 ".repeat(columns).trim() + "))");
        commands.add(
            "(rule (("
                + row
                + ")) ("
                + Fact.fill(shape.getKey(), i -> "V" + i)
                + ") :ruleset "
                + ruleset
                + ")");
        commands.add("(input " + relation + " " + Session.quoted(file.toString()) + ")");
      }
      commands.add("(run " + ruleset + " 1)");
      return commands;
    }
  }

  /**
   * An action without variables, as two parts: its shape, which is the text before, between and
   * after the numbers of its constants, and those numbers. The shape of {@code (union (F0_f (C1_E
   * 2)) (C0_T 5))} is {@code "(union (F0_f (C1_E "}, {@code ")) (C0_T "} and {@code "))"}.
   */
  record Fact(List<String> shape, int[] numbers) {

    String text() {
      return fill(shape, i -> Integer.toString(numbers[i]));
    }

    /** The shape with the i-th number replaced by what is given for it. */
    static String fill(List<String> shape, IntFunction<String> number) {
      StringBuilder sb = new StringBuilder(shape.get(0));
      for (int i = 1; i < shape.size(); i++) {
        sb.append(number.apply(i - 1)).append(shape.get(i));
      }
      return sb.toString();
    }
  }

  /** Writes a fact: its text, with each constant's number kept apart. */
  private static final class FactWriter {
    private final Names names;
    private final List<String> shape = new ArrayList<>();
    private final List<Integer> numbers = new ArrayList<>();
    private final StringBuilder text = new StringBuilder();

    FactWriter(Names names) {
      this.names = names;
    }

    FactWriter text(String s) {
      text.append(s);
      return this;
    }

    <C, V> FactWriter term(KBExp<C, V> e) {
      if (e.isVar()) {
        throw new RuntimeException("The variable " + e.getVar() + " is not in the context.");
      }
      Names.Constant constant = names.constantOf(e.f());
      if (constant != null) {
        text.append('(').append(constant.constructor()).append(' ');
        return number(constant.number()).text(")");
      }
      text.append('(').append(names.symbol(e.f()));
      for (KBExp<C, V> arg : e.getArgs()) {
        text.append(' ');
        term(arg);
      }
      text.append(')');
      return this;
    }

    /** A term as egglog printed it. */
    FactWriter term(Sexp term) {
      if (term.bare) {
        text.append(term.text());
        return this;
      }
      text.append('(').append(term.head);
      if (names.isConstant(term) && term.args.size() == 1) {
        text.append(' ');
        return number(term.args.get(0).number()).text(")");
      }
      for (Sexp arg : term.args) {
        text.append(' ');
        term(arg);
      }
      text.append(')');
      return this;
    }

    /** A number, which is kept apart. */
    FactWriter number(int n) {
      shape.add(text.toString());
      text.setLength(0);
      numbers.add(n);
      return this;
    }

    Fact fact() {
      List<String> parts = new ArrayList<>(shape);
      parts.add(text.toString());
      return new Fact(List.copyOf(parts), numbers.stream().mapToInt(Integer::intValue).toArray());
    }
  }

  private static <T, C, V> Program program(KBTheory<T, C, V> th) {
    Program program = new Program();
    Names names = program.names;
    List<String> lines = program.lines;

    // Sorts and symbols in the order of their CQL names, and equations in the order of their
    // text, so that the same theory is the same program in every run.
    List<T> sorts = new ArrayList<>(th.tys);
    sorts.sort(Comparator.comparing((T t) -> String.valueOf(t)));
    List<C> symbols = new ArrayList<>(th.syms.keySet());
    symbols.sort(
        Comparator.comparing((C c) -> String.valueOf(c))
            .thenComparing(c -> String.valueOf(th.syms.get(c))));

    for (T sort : sorts) {
      lines.addAll(names.declareSort(sort));
    }
    for (C c : symbols) {
      Pair<List<T>, T> type = th.syms.get(c);
      if (!type.first.isEmpty()) {
        int cost = c instanceof Head<?, ?, ?, ?, ?, ?, ?> h && h.att() != null ? ATTRIBUTE_COST : 1;
        String f = names.declareSymbol(c, type.second);
        lines.add(constructor(names, f, type.first, type.second, cost));
      }
    }
    for (C c : symbols) {
      Pair<List<T>, T> type = th.syms.get(c);
      if (type.first.isEmpty()) {
        lines.addAll(names.declareConstant(c, type.second));
        program.add(names.member(c, type.second));
      }
    }
    for (C c : symbols) {
      Pair<List<T>, T> type = th.syms.get(c);
      if (type.first.isEmpty()) {
        continue;
      }
      StringBuilder applied = new StringBuilder("(").append(names.symbol(c));
      List<String> arguments = new ArrayList<>();
      for (int i = 0; i < type.first.size(); i++) {
        String v = "V" + (i + 1);
        applied.append(' ').append(v);
        arguments.add("(" + names.universe(type.first.get(i)) + " " + v + ")");
      }
      applied.append(')');
      lines.add("(rule ((= V0 " + applied + ")) ((" + names.universe(type.second) + " V0)))");
      if (type.first.stream().anyMatch(EgglogProver::isEntity)) {
        lines.add("(rule (" + String.join(" ", arguments) + ") (" + applied + "))");
      }
    }
    List<String> rewrites = new ArrayList<>();
    List<Pair<String, Fact>> unions = new ArrayList<>();
    for (Triple<Map<V, T>, KBExp<C, V>, KBExp<C, V>> eq : th.eqs) {
      if (eq.first == null || eq.first.isEmpty()) {
        Fact union =
            new FactWriter(names)
                .text("(union ")
                .term(eq.second)
                .text(" ")
                .term(eq.third)
                .text(")")
                .fact();
        unions.add(new Pair<>(union.text(), union));
        continue;
      }
      Map<V, String> vars = new LinkedHashMap<>();
      List<String> universes = new ArrayList<>();
      for (Map.Entry<V, T> v : eq.first.entrySet()) {
        String name = Names.variable(vars.size(), v.getKey());
        vars.put(v.getKey(), name);
        universes.add("(" + names.universe(v.getValue()) + " " + name + ")");
      }
      String lhs = term(names, eq.second, vars);
      String rhs = term(names, eq.third, vars);
      if (eq.first.values().stream().allMatch(EgglogProver::isEntity)) {
        // An equation of a schema holds of every row. A birewrite reaches a row only where
        // egglog holds one of its sides, and egglog holds neither side of f(x.a) = g(x.b) unless
        // something else applied f or g to that row.
        rewrites.add(
            "(rule (" + String.join(" ", universes) + ") ((union " + lhs + " " + rhs + ")))");
      } else {
        rewrites.add(
            "(birewrite " + lhs + " " + rhs + " :when (" + String.join(" ", universes) + "))");
      }
    }
    Collections.sort(rewrites);
    lines.addAll(rewrites);
    unions.sort(Comparator.comparing((Pair<String, Fact> u) -> u.first));
    for (Pair<String, Fact> union : unions) {
      program.add(union.second);
    }
    return program;
  }

  /**
   * The program of a theory and constraints on it. A constraint is a rule: its premise is the
   * universes of its universal variables and its equations, and its conclusion puts a witness for
   * each existential variable into the universe of its sort and unites the two sides of each
   * equation. The witness is a constructor of the constraint, applied to the universal variables;
   * unlike the symbols of the theory it is applied nowhere else, so a witness exists only where the
   * premise holds. A function of the type side that the premise applies is applied, by a rule of
   * its own, to every row the premise speaks of: egglog matches a premise against the terms it
   * holds, and would otherwise hold none of these.
   *
   * <p>A function that the type side computes in Java is refused wherever a constraint, the
   * instance, its schema or its type side applies it: egglog knows a function by its name and the
   * theory's equations, and does not compute it, so its chase could end with an instance that is
   * not the chase. An equation of the type side with a variable that is not on both of its sides is
   * noted in the program: egglog applies an equation to the terms that it holds, which finds every
   * equation between them when each variable is on both sides, and not always otherwise.
   */
  private static <Gen, Sk> Program chaseProgram(
      Constraints eds,
      KBTheory<Chc<String, String>, Head<String, String, Sym, Fk, Att, Gen, Sk>, String> kb) {
    // egglog does not run the Java that computes a function of the type side. A constraint that
    // uses one would be chased as if the function had no definition, so it is refused.
    Map<Sym, String> computed = eds.schema.typeSide.js.java_fns;
    // A value that only a constraint mentions is a constant of the theory too.
    for (ED ed : eds.eds) {
      for (Set<
              Pair<
                  Term<String, String, Sym, Fk, Att, Void, Void>,
                  Term<String, String, Sym, Fk, Att, Void, Void>>>
          eqs : List.of(ed.Awh, ed.Ewh)) {
        for (Pair<
                Term<String, String, Sym, Fk, Att, Void, Void>,
                Term<String, String, Sym, Fk, Att, Void, Void>>
            eq : eqs) {
          for (Term<String, String, Sym, Fk, Att, Void, Void> side : List.of(eq.first, eq.second)) {
            for (Sym f : side.syms()) {
              if (computed.containsKey(f)) {
                throw new RuntimeException(
                    "A constraint uses "
                        + f
                        + ", which the type side computes in Java. egglog does not compute it,"
                        + " so egglog cannot chase this constraint; CQL's own chase can.");
              }
            }
            for (Pair<Object, String> value : side.objs()) {
              kb.syms.putIfAbsent(
                  Head.ObjHead(value.first, value.second),
                  new Pair<>(Collections.emptyList(), Chc.inLeft(value.second)));
            }
          }
        }
      }
    }
    String oneSided = null;
    for (Triple<
            Map<String, Chc<String, String>>,
            KBExp<Head<String, String, Sym, Fk, Att, Gen, Sk>, String>,
            KBExp<Head<String, String, Sym, Fk, Att, Gen, Sk>, String>>
        eq : kb.eqs) {
      for (KBExp<Head<String, String, Sym, Fk, Att, Gen, Sk>, String> side :
          List.of(eq.second, eq.third)) {
        Sym f = computedIn(side, computed);
        if (f != null) {
          throw new RuntimeException(
              "The instance, its schema or its type side applies "
                  + f
                  + ", which the type side computes in Java. egglog does not compute it, so"
                  + " egglog cannot chase this instance; CQL's own chase can.");
        }
      }
      if (eq.first == null || oneSided != null) {
        continue;
      }
      for (Map.Entry<String, Chc<String, String>> v : eq.first.entrySet()) {
        if (!isEntity(v.getValue())
            && !(eq.second.occurs(v.getKey()) && eq.third.occurs(v.getKey()))) {
          oneSided = eq.second + " = " + eq.third;
        }
      }
    }
    Program program = program(kb);
    program.oneSided = oneSided;
    Names names = program.names;
    // egglog refuses a rule that it has already: two constraints whose premises apply one function
    // to one attribute make the same rule for it, and a constraint can be given twice.
    Set<String> sent = new HashSet<>(program.lines);
    int constraint = 0;
    for (ED ed : eds.eds) {
      constraint++;
      Map<String, String> vars = new LinkedHashMap<>();
      List<Chc<String, String>> universals = new ArrayList<>();
      List<String> premise = new ArrayList<>();
      StringBuilder applied = new StringBuilder();
      for (Map.Entry<String, Chc<String, String>> v : ed.As.entrySet()) {
        String name = Names.variable(vars.size(), v.getKey());
        vars.put(v.getKey(), name);
        universals.add(v.getValue());
        applied.append(' ').append(name);
        premise.add("(" + names.universe(v.getValue()) + " " + name + ")");
      }
      // egglog matches a premise against the terms it holds. It holds every foreign key and
      // attribute of every row, and a function of the type side only where something applied
      // it, so what the premise applies is applied here, to the rows the premise speaks of.
      List<Term<String, String, Sym, Fk, Att, Void, Void>> applications = new ArrayList<>();
      for (Pair<
              Term<String, String, Sym, Fk, Att, Void, Void>,
              Term<String, String, Sym, Fk, Att, Void, Void>>
          eq : ed.Awh) {
        applications(eq.first, applications);
        applications(eq.second, applications);
      }
      Set<String> made = new LinkedHashSet<>();
      for (Term<String, String, Sym, Fk, Att, Void, Void> application : applications) {
        List<String> rows = new ArrayList<>();
        for (String v : new LinkedHashSet<>(application.vars())) {
          rows.add("(" + names.universe(ed.As.get(v)) + " " + vars.get(v) + ")");
        }
        String text = term(names, application, vars);
        made.add(rows.isEmpty() ? text : "(rule (" + String.join(" ", rows) + ") (" + text + "))");
      }
      for (String line : made) {
        if (sent.add(line)) {
          program.lines.add(line);
        }
      }
      List<String> witnesses = new ArrayList<>();
      for (Map.Entry<String, Chc<String, String>> v : ed.Es.entrySet()) {
        String witness = names.declareWitness(constraint, v.getKey(), v.getValue());
        int cost = v.getValue().left ? ATTRIBUTE_COST : 1;
        program.lines.add(constructor(names, witness, universals, v.getValue(), cost));
        vars.put(v.getKey(), "(" + witness + applied + ")");
        witnesses.add("(" + names.universe(v.getValue()) + " (" + witness + applied + "))");
      }
      List<String> equal = new ArrayList<>();
      for (Pair<
              Term<String, String, Sym, Fk, Att, Void, Void>,
              Term<String, String, Sym, Fk, Att, Void, Void>>
          eq : ed.Awh) {
        equal.add("(= " + term(names, eq.first, vars) + " " + term(names, eq.second, vars) + ")");
      }
      Collections.sort(equal);
      premise.addAll(equal);
      List<String> unions = new ArrayList<>();
      for (Pair<
              Term<String, String, Sym, Fk, Att, Void, Void>,
              Term<String, String, Sym, Fk, Att, Void, Void>>
          eq : ed.Ewh) {
        unions.add(
            "(union " + term(names, eq.first, vars) + " " + term(names, eq.second, vars) + ")");
      }
      Collections.sort(unions);
      List<String> conclusion = new ArrayList<>(witnesses);
      conclusion.addAll(unions);
      if (conclusion.isEmpty()) {
        continue;
      }
      if (premise.isEmpty()) {
        program.lines.addAll(conclusion);
      } else {
        String rule =
            "(rule (" + String.join(" ", premise) + ") (" + String.join(" ", conclusion) + "))";
        if (sent.add(rule)) {
          program.lines.add(rule);
        }
      }
    }
    return program;
  }

  /**
   * What has egglog end a chase itself when the chase makes two terms without labelled nulls one
   * value, such as 1 = 2. Where the type side has no equations, two different such terms are never
   * equal, so a class of egglog's that holds two of them is a contradiction, and nothing else is
   * one. A rule finds it in the round that makes it, notes the two terms, and sets a flag; the run
   * goes on {@code :until} the flag holds, so it ends there even where the chase has no end.
   *
   * <p>With no function of the type side that takes arguments, such a term is a constant, and the
   * rule compares the numbers of two constants of one class. With one, each such term has a tag: a
   * term of a sort of its own, which nothing unites, built as the term is built; the rule compares
   * the tags of one class. A labelled null has no tag, so an equation between labelled nulls, such
   * as succ(x) = succ(y), stops nothing.
   */
  private static final class Stops {
    /** The relation without columns that holds once egglog has found a contradiction. */
    static final String FLAG = "Z";

    /** The sort of the tags. */
    private static final String TAGS = "Q";

    final List<String> lines = new ArrayList<>();
    private final Names names;

    /** The relation of the pairs found in each type, with the constructor of its constants. */
    private final Map<String, String> found = new LinkedHashMap<>();

    /** The egglog name that the name of each tag stands for. */
    private final Map<String, String> tagged = new HashMap<>();

    private Stops(Names names) {
      this.names = names;
    }

    /** The rules for a schema, or null where egglog cannot tell a contradiction: see the class. */
    static Stops of(Names names, Schema<String, String, Sym, Fk, Att> schema) {
      if (!schema.typeSide.eqs.isEmpty()) {
        return null;
      }
      Stops stops = new Stops(names);
      List<String> lines = stops.lines;
      lines.add("(relation " + FLAG + " ())");
      // A type in which two constants are one value once computed, or the same number written
      // differently, such as 1.0 and 1.00, is left out: CQL's type algebra holds those as one value
      // (TalgSimplifier), so the check once egglog has ended decides, as before.
      Set<String> types = new LinkedHashSet<>();
      for (String ty : schema.typeSide.tys) {
        if (!twins(names, schema, ty)) {
          types.add(ty);
        }
      }
      boolean functions = false;
      for (Map.Entry<Sym, Pair<List<String>, String>> f : schema.typeSide.syms.entrySet()) {
        functions =
            functions
                || (!f.getValue().first.isEmpty()
                    && !schema.typeSide.js.java_fns.containsKey(f.getKey()));
      }
      if (!functions) {
        for (String ty : types) {
          Chc<String, String> sort = Chc.inLeft(ty);
          if (names.constantsOf(sort) < 2) {
            continue;
          }
          String constants = names.constants(sort);
          String pairs = "D" + constants.substring(1);
          stops.found.put(pairs, constants);
          lines.add("(relation " + pairs + " (i64 i64))");
          lines.add(
              "(rule ((= ("
                  + constants
                  + " V0) ("
                  + constants
                  + " V1)) (< V0 V1)) (("
                  + pairs
                  + " V0 V1) ("
                  + FLAG
                  + ")))");
        }
        return stops.found.isEmpty() ? null : stops;
      }
      lines.add("(sort " + TAGS + ")");
      for (String ty : types) {
        Chc<String, String> sort = Chc.inLeft(ty);
        String constants = names.constants(sort);
        String tag = TAGS + constants;
        String has = "G" + constants.substring(1);
        String pairs = "D" + constants.substring(1);
        stops.found.put(pairs, constants);
        stops.tagged.put(tag, constants);
        lines.add("(constructor " + tag + " (i64) " + TAGS + ")");
        lines.add("(relation " + has + " (" + names.sort(sort) + " " + TAGS + "))");
        lines.add("(relation " + pairs + " (" + TAGS + " " + TAGS + "))");
        lines.add("(rule ((= V0 (" + constants + " V1))) ((" + has + " V0 (" + tag + " V1))))");
        lines.add(
            "(rule (("
                + has
                + " V0 V1) ("
                + has
                + " V0 V2) (!= V1 V2)) (("
                + pairs
                + " V1 V2) ("
                + FLAG
                + ")))");
      }
      for (Map.Entry<Sym, Pair<List<String>, String>> f : schema.typeSide.syms.entrySet()) {
        List<String> arguments = f.getValue().first;
        if (arguments.isEmpty()
            || schema.typeSide.js.java_fns.containsKey(f.getKey())
            || !types.contains(f.getValue().second)
            || !types.containsAll(arguments)) {
          continue;
        }
        String name = names.symbol(Head.SymHead(f.getKey()));
        String tag = TAGS + name;
        stops.tagged.put(tag, name);
        StringBuilder applied = new StringBuilder("(").append(name);
        StringBuilder tags = new StringBuilder("(").append(tag);
        StringBuilder premise = new StringBuilder();
        for (int i = 0; i < arguments.size(); i++) {
          String has = "G" + names.constants(Chc.inLeft(arguments.get(i))).substring(1);
          applied.append(" V").append(2 * i + 1);
          tags.append(" V").append(2 * i + 2);
          premise.append(" (").append(has).append(" V").append(2 * i + 1);
          premise.append(" V").append(2 * i + 2).append(")");
        }
        String has = "G" + names.constants(Chc.inLeft(f.getValue().second)).substring(1);
        lines.add(
            "(constructor "
                + tag
                + " ("
                + (TAGS + " ").repeat(arguments.size()).trim()
                + ") "
                + TAGS
                + ")");
        lines.add(
            "(rule ((= V0 " + applied + "))" + premise + ") ((" + has + " V0 " + tags + "))))");
      }
      return stops;
    }

    /**
     * Whether two constants of a type are one value once CQL has computed them, or the same decimal
     * number written differently.
     */
    private static boolean twins(
        Names names, Schema<String, String, Sym, Fk, Att> schema, String ty) {
      Set<Object> values = new HashSet<>();
      for (Object constant : names.numbered.get(names.constants(Chc.inLeft(ty)))) {
        Head<?, ?, ?, ?, ?, ?, ?> h = (Head<?, ?, ?, ?, ?, ?, ?>) constant;
        Term<String, String, Sym, Fk, Att, Void, Void> term =
            h.obj() != null
                ? Term.Obj(h.obj(), ty)
                : Term.Sym((Sym) h.sym(), Collections.emptyList());
        term = schema.typeSide.js.reduce(term);
        Object value = term.obj() instanceof BigDecimal d ? d.stripTrailingZeros() : term;
        if (!values.add(value)) {
          return true;
        }
      }
      return false;
    }

    /** Refuses the chase if egglog has found a contradiction, naming the two terms. */
    void refuse(Session egglog) {
      if (!egglog.holds("(check (" + FLAG + "))")) {
        return;
      }
      String first = null;
      try (TempFiles files = new TempFiles()) {
        for (Map.Entry<String, String> pairs : found.entrySet()) {
          Path file = files.file(pairs.getKey(), ".csv");
          egglog.run(
              List.of(
                  "(print-function "
                      + pairs.getKey()
                      + " :file "
                      + Session.quoted(file.toString())
                      + " :mode csv)"));
          for (Sexp row : Sexp.rows(file, pairs.getKey(), 2)) {
            String text =
                shown(row.args.get(0), pairs.getValue())
                    + " = "
                    + shown(row.args.get(1), pairs.getValue());
            if (first == null || text.compareTo(first) < 0) {
              first = text;
            }
          }
        }
      } catch (IOException e) {
        throw new RuntimeException("CQL cannot exchange files with egglog: " + e.getMessage(), e);
      }
      throw new RuntimeException(
          "The chase makes "
              + first
              + ": two terms without labelled nulls, which the type side does not prove equal."
              + " egglog stopped the chase when it found them. Set require_consistency = false to"
              + " proceed.");
    }

    /**
     * A term that egglog found, written as CQL's check once egglog has ended writes the values of a
     * result: a constant of the type side by its name, a value of a Java type as CQL shows it.
     */
    private String shown(Sexp term, String constants) {
      return term(term, constants).toString(false);
    }

    /** The CQL term of a constant, given by its number, or of a tag. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private Term<?, ?, ?, ?, ?, ?, ?> term(Sexp term, String constants) {
      if (term.bare) {
        return Term.Head((Head) names.numbered.get(constants).get(term.number()), List.of());
      }
      String name = tagged.get(term.head);
      if (names.numbered.containsKey(name)) {
        return Term.Head((Head) names.numbered.get(name).get(term.args.get(0).number()), List.of());
      }
      List arguments = new ArrayList<>();
      for (Sexp argument : term.args) {
        arguments.add(term(argument, null));
      }
      return Term.Head((Head) names.named.get(name), arguments);
    }
  }

  /** A function that the type side computes in Java and that a term applies, or null. */
  private static <C, V> Sym computedIn(KBExp<C, V> term, Map<Sym, String> computed) {
    if (term.isVar()) {
      return null;
    }
    if (term.f() instanceof Head<?, ?, ?, ?, ?, ?, ?> h
        && h.sym() instanceof Sym f
        && computed.containsKey(f)) {
      return f;
    }
    for (KBExp<C, V> arg : term.getArgs()) {
      Sym f = computedIn(arg, computed);
      if (f != null) {
        return f;
      }
    }
    return null;
  }

  /** The largest parts of a term that apply a function of the type side to arguments. */
  private static void applications(
      Term<String, String, Sym, Fk, Att, Void, Void> term,
      List<Term<String, String, Sym, Fk, Att, Void, Void>> found) {
    if (term.sym() != null && !term.args.isEmpty()) {
      found.add(term);
    } else if (term.att() != null || term.fk() != null) {
      applications(term.arg, found);
    }
  }

  private static String constructor(
      Names names, String name, List<?> arguments, Object result, int cost) {
    StringBuilder sb = new StringBuilder("(constructor ").append(name).append(" (");
    for (int i = 0; i < arguments.size(); i++) {
      sb.append(i == 0 ? "" : " ").append(names.sort(arguments.get(i)));
    }
    sb.append(") ").append(names.sort(result));
    if (cost != 1) {
      sb.append(" :cost ").append(cost);
    }
    return sb.append(')').toString();
  }

  /** Whether a sort of a theory of CQL is an entity, and not a type. */
  private static boolean isEntity(Object sort) {
    return sort instanceof Chc<?, ?> c && !c.left;
  }

  /** A term in egglog's syntax; vars gives the text that stands for each variable. */
  private static <C, V> String term(Names names, KBExp<C, V> e, Map<V, String> vars) {
    StringBuilder sb = new StringBuilder();
    term(sb, names, e, vars);
    return sb.toString();
  }

  private static <C, V> void term(
      StringBuilder sb, Names names, KBExp<C, V> e, Map<V, String> vars) {
    if (e.isVar()) {
      String v = vars.get(e.getVar());
      if (v == null) {
        throw new RuntimeException("The variable " + e.getVar() + " is not in the context.");
      }
      sb.append(v);
      return;
    }
    String constant = names.constant(e.f());
    if (constant != null) {
      sb.append(constant);
      return;
    }
    sb.append('(').append(names.symbol(e.f()));
    for (KBExp<C, V> arg : e.getArgs()) {
      sb.append(' ');
      term(sb, names, arg, vars);
    }
    sb.append(')');
  }

  /**
   * The egglog names of the sorts and symbols of a theory, and the way back from them. A name is a
   * letter, a number, and after an underscore the first letters and digits of the CQL name. For a
   * sort: S, with C for the constructor of its constants, N for that of its labelled nulls, U for
   * the relation that holds its universe and I for the function that numbers its rows. F for a
   * symbol with arguments and T for the table of its values; K for the witness of an existential
   * variable of a constraint; V for a variable of a rule; L for the relation that egglog reads the
   * facts of one shape into, and M for the one that it reads the numbers of rows of one shape into.
   */
  static final class Names {

    /** How many letters and digits of a CQL name its egglog name keeps. */
    private static final int KEPT = 24;

    /** A constant: the constructor of its sort's constants or labelled nulls, and its number. */
    record Constant(String constructor, int number) {

      String term() {
        return "(" + constructor + " " + number + ")";
      }
    }

    private final Map<Object, String> sorts = new HashMap<>();
    private final Map<Object, String> symbols = new HashMap<>();
    private final Map<Object, Constant> constants = new HashMap<>();

    /** The CQL symbol of each name F, and the CQL symbols of each name C or N, by number. */
    private final Map<String, Object> named = new HashMap<>();

    private final Map<String, List<Object>> numbered = new HashMap<>();

    /** The name R2x, as CQL showed it before, of each name K. */
    private final Map<String, String> witnesses = new HashMap<>();

    /** The CQL sort of what each name C, N, F or K makes. */
    private final Map<String, Object> results = new HashMap<>();

    /** Names a sort, and returns the commands that declare it, its constants and its universe. */
    List<String> declareSort(Object sort) {
      String name = "S" + sorts.size() + kept(sort);
      sorts.put(sort, name);
      numbered.put(constants(sort), new ArrayList<>());
      results.put(constants(sort), sort);
      return List.of(
          "(sort " + name + ")",
          "(constructor " + constants(sort) + " (i64) " + name + ")",
          "(relation " + universe(sort) + " (" + name + "))");
    }

    String declareSymbol(Object symbol, Object result) {
      String name = "F" + symbols.size() + kept(symbol);
      symbols.put(symbol, name);
      named.put(name, symbol);
      results.put(name, result);
      return name;
    }

    /**
     * Numbers a constant. The labelled nulls of a sort are numbered apart, under a constructor that
     * costs more, so that egglog prints a value as a constant when it is equal to one; for the
     * first labelled null of a sort, this returns the command that declares that constructor, and
     * otherwise nothing.
     */
    List<String> declareConstant(Object constant, Object sort) {
      boolean labelledNull = constant instanceof Head<?, ?, ?, ?, ?, ?, ?> h && h.sk() != null;
      String constructor = labelledNull ? "N" + sort(sort).substring(1) : constants(sort);
      List<String> commands = new ArrayList<>();
      if (!numbered.containsKey(constructor)) {
        numbered.put(constructor, new ArrayList<>());
        results.put(constructor, sort);
        commands.add(
            "(constructor "
                + constructor
                + " (i64) "
                + sort(sort)
                + " :cost "
                + LABELLED_NULL_COST
                + ")");
      }
      List<Object> others = numbered.get(constructor);
      constants.put(constant, new Constant(constructor, others.size()));
      others.add(constant);
      return commands;
    }

    /** The fact that a constant is in the universe of its sort. */
    Fact member(Object constant, Object sort) {
      Constant c = constants.get(constant);
      return new Fact(
          List.of("(" + universe(sort) + " (" + c.constructor() + " ", "))"),
          new int[] {c.number()});
    }

    /** The relation that egglog reads the facts of the n-th shape into. */
    static String facts(int n) {
      return "L" + n;
    }

    /** The relation that egglog reads the numbers of the rows of the n-th shape into. */
    static String numbers(int n) {
      return "M" + n;
    }

    /** The witness of an existential variable of the n-th constraint, shown as CQL did: R2x. */
    String declareWitness(int constraint, String variable, Object result) {
      String name = "K" + witnesses.size() + kept(variable);
      witnesses.put(name, "R" + constraint + variable);
      results.put(name, result);
      return name;
    }

    static String variable(int position, Object variable) {
      return "V" + position + kept(variable);
    }

    String sort(Object sort) {
      String name = sorts.get(sort);
      if (name == null) {
        throw new RuntimeException("The sort " + sort + " is not in the theory given to egglog.");
      }
      return name;
    }

    private String constants(Object sort) {
      return "C" + sort(sort).substring(1);
    }

    String universe(Object sort) {
      return "U" + sort(sort).substring(1);
    }

    String rowNumber(Object sort) {
      return "I" + sort(sort).substring(1);
    }

    /** How many constants of a sort there are, labelled nulls apart. */
    int constantsOf(Object sort) {
      return numbered.get(constants(sort)).size();
    }

    /** The term of a constant, or null for a symbol that takes arguments. */
    String constant(Object symbol) {
      Constant c = constants.get(symbol);
      return c == null ? null : c.term();
    }

    /** A constant, or null for a symbol that takes arguments. */
    Constant constantOf(Object symbol) {
      return constants.get(symbol);
    }

    /** A constant of a sort that no symbol of the theory is: the n-th such. */
    String unusedConstant(Object sort, int n) {
      return "(" + constants(sort) + " " + (numbered.get(constants(sort)).size() + n) + ")";
    }

    String symbol(Object symbol) {
      String name = symbols.get(symbol);
      if (name == null) {
        throw new RuntimeException(
            "The symbol " + symbol + " is not in the theory given to egglog.");
      }
      return name;
    }

    String table(Object symbol) {
      return "T" + symbol(symbol).substring(1);
    }

    /** Whether a term that egglog printed is a constant: a number under the name C or N. */
    boolean isConstant(Sexp term) {
      return numbered.containsKey(term.head);
    }

    /** The CQL symbol at the head of a term that egglog printed; null for a witness. */
    Object cql(Sexp term) {
      if (isConstant(term)) {
        List<Object> others = numbered.get(term.head);
        int n = term.args.size() == 1 ? term.args.get(0).number() : -1;
        if (n >= 0 && n < others.size()) {
          return others.get(n);
        }
      } else if (named.containsKey(term.head)) {
        return named.get(term.head);
      } else if (witnesses.containsKey(term.head)) {
        return null;
      }
      throw new RuntimeException("egglog printed a name that CQL did not give it: " + term.text());
    }

    /** A term that egglog printed, as CQL writes it: a, works(a), R2m(d). */
    String shown(Sexp term) {
      Object symbol = cql(term);
      if (isConstant(term)) {
        return String.valueOf(symbol);
      }
      StringBuilder sb = new StringBuilder(symbol == null ? witnesses.get(term.head) : "" + symbol);
      for (int i = 0; i < term.args.size(); i++) {
        sb.append(i == 0 ? "(" : ", ").append(shown(term.args.get(i)));
      }
      return term.args.isEmpty() ? sb.toString() : sb.append(')').toString();
    }

    /** The CQL sort of a term that egglog printed. */
    Object result(Sexp term) {
      return results.get(term.head);
    }

    /** An underscore and the letters and digits that tell a person which CQL name this was. */
    private static String kept(Object named) {
      String s =
          String.valueOf(named instanceof Chc<?, ?> sort ? (sort.left ? sort.l : sort.r) : named);
      StringBuilder sb = new StringBuilder("_");
      for (int i = 0; i < s.length() && sb.length() <= KEPT; i++) {
        char ch = s.charAt(i);
        if (ch < 128 && Character.isLetterOrDigit(ch)) {
          sb.append(ch);
        } else if (sb.charAt(sb.length() - 1) != '_') {
          sb.append('_');
        }
      }
      while (sb.length() > 0 && sb.charAt(sb.length() - 1) == '_') {
        sb.setLength(sb.length() - 1);
      }
      return sb.toString();
    }
  }

  /**
   * What egglog holds after saturation, as tables of row numbers. egglog writes the universe of
   * each sort, which has one row for each element of the sort, to a file; CQL numbers the rows and
   * has egglog read the numbers from files; egglog then fills, for each foreign key and attribute,
   * a table from the number of a row to the number of the row it is sent to, and writes it to a
   * file too. Which row a row is sent to is therefore egglog's answer, and not a comparison of
   * printed terms. A term is read only for the name of a row of an entity, and for the value of a
   * row of a type. The files are temporary files, deleted once they are read.
   */
  private static final class Model {
    private final Names names;
    private final Schema<String, String, Sym, Fk, Att> schema;

    /** For each sort, a term for each row, as egglog printed them; a row's place is its number. */
    private final Map<Chc<String, String>, List<Sexp>> rows = new LinkedHashMap<>();

    /** For each foreign key and attribute, the number of the row each row is sent to. */
    private final Map<Object, int[]> cells = new HashMap<>();

    /** For each entity, the number of the row that a term stands for, by the term's text. */
    private final Map<String, Map<String, Integer>> rowOf = new HashMap<>();

    /** For each entity, its generators by row number. */
    private final Map<String, String[]> generators = new HashMap<>();

    /**
     * The equations between values that the values as egglog prints them do not show: an
     * application of a function of the type side, or a constant, and the term printed for its
     * value.
     */
    private final List<Sexp[]> equations = new ArrayList<>();

    Model(Session egglog, Names names, Schema<String, String, Sym, Fk, Att> schema) {
      this.names = names;
      this.schema = schema;
      try (TempFiles files = new TempFiles()) {
        read(egglog, files);
      } catch (IOException e) {
        throw new RuntimeException("CQL cannot exchange files with egglog: " + e.getMessage(), e);
      }
    }

    private void read(Session egglog, TempFiles files) throws IOException {
      Map<String, Path> tableFiles = new HashMap<>();
      List<Chc<String, String>> sorts = new ArrayList<>();
      for (String ty : schema.typeSide.tys) {
        sorts.add(Chc.inLeft(ty));
      }
      for (String en : schema.ens) {
        sorts.add(Chc.inRight(en));
      }

      // The rows of each sort, and a number for each.
      List<String> commands = new ArrayList<>();
      for (Chc<String, String> sort : sorts) {
        commands.add(write(names.universe(sort), files, tableFiles));
      }
      egglog.run(commands);
      commands = new ArrayList<>();
      Map<List<String>, List<int[]>> numbered = new LinkedHashMap<>();
      for (Chc<String, String> sort : sorts) {
        List<Sexp> terms = new ArrayList<>();
        for (Sexp row : Sexp.rows(tableFiles.get(names.universe(sort)), names.universe(sort), 1)) {
          if (row.args.get(0).bare) {
            throw new RuntimeException("egglog has no term for a row of " + sort + ".");
          }
          terms.add(row.args.get(0));
        }
        terms.sort(Comparator.comparing(Sexp::text));
        rows.put(sort, terms);
        String number = names.rowNumber(sort);
        commands.add("(function " + number + " (" + names.sort(sort) + ") i64 :no-merge)");
        Map<String, Integer> numbers = new HashMap<>();
        for (int i = 0; i < terms.size(); i++) {
          Fact fact =
              new FactWriter(names)
                  .text("(set (" + number + " ")
                  .term(terms.get(i))
                  .text(") ")
                  .number(i)
                  .text(")")
                  .fact();
          numbered.computeIfAbsent(fact.shape(), s -> new ArrayList<>()).add(fact.numbers());
          numbers.put(terms.get(i).text(), i);
        }
        if (!sort.left) {
          rowOf.put(sort.r, numbers);
        }
      }
      if (!numbered.isEmpty()) {
        commands.addAll(Program.input(numbered, files, NUMBERS, Names::numbers));
      }
      egglog.run(commands);

      // The table of each foreign key and attribute.
      Map<Object, Pair<Chc<String, String>, Chc<String, String>>> functions = new LinkedHashMap<>();
      for (Map.Entry<Fk, Pair<String, String>> fk : schema.fks.entrySet()) {
        Object head = Head.FkHead(fk.getKey());
        functions.put(
            head, new Pair<>(Chc.inRight(fk.getValue().first), Chc.inRight(fk.getValue().second)));
      }
      for (Map.Entry<Att, Pair<String, String>> att : schema.atts.entrySet()) {
        Object head = Head.AttHead(att.getKey());
        functions.put(
            head, new Pair<>(Chc.inRight(att.getValue().first), Chc.inLeft(att.getValue().second)));
      }
      commands = new ArrayList<>();
      commands.add("(ruleset " + TABLES + ")");
      for (Map.Entry<Object, Pair<Chc<String, String>, Chc<String, String>>> f :
          functions.entrySet()) {
        String table = names.table(f.getKey());
        commands.add("(relation " + table + " (i64 i64))");
        commands.add(
            "(rule ((= V1 ("
                + names.symbol(f.getKey())
                + " V0)) (= V2 ("
                + names.rowNumber(f.getValue().first)
                + " V0)) (= V3 ("
                + names.rowNumber(f.getValue().second)
                + " V1))) (("
                + table
                + " V2 V3)) :ruleset "
                + TABLES
                + ")");
      }
      commands.add("(run " + TABLES + " 1)");
      for (Object f : functions.keySet()) {
        commands.add(write(names.table(f), files, tableFiles));
      }
      egglog.run(commands);
      for (Map.Entry<Object, Pair<Chc<String, String>, Chc<String, String>>> f :
          functions.entrySet()) {
        int[] to = new int[rows.get(f.getValue().first).size()];
        Arrays.fill(to, -1);
        int targets = rows.get(f.getValue().second).size();
        String table = names.table(f.getKey());
        for (Sexp row : Sexp.rows(tableFiles.get(table), table, 2)) {
          int from = row.args.get(0).number();
          int target = row.args.get(1).number();
          if (from < 0 || from >= to.length || target < 0 || target >= targets || to[from] != -1) {
            throw new RuntimeException("CQL cannot read what egglog printed: " + row.text());
          }
          to[from] = target;
        }
        for (int target : to) {
          if (target == -1) {
            throw new RuntimeException("egglog gave no value for " + f.getKey() + " on a row.");
          }
        }
        cells.put(f.getKey(), to);
      }

      // Each application of a function of the type side, and each constant of a type with two or
      // more, whose value egglog prints as some other term: an equation between values.
      Map<String, Integer> applied = new LinkedHashMap<>();
      for (Map.Entry<Sym, Pair<List<String>, String>> sym : schema.typeSide.syms.entrySet()) {
        if (!sym.getValue().first.isEmpty()) {
          applied.put(names.symbol(Head.SymHead(sym.getKey())), sym.getValue().first.size());
        }
      }
      for (String ty : schema.typeSide.tys) {
        if (names.constantsOf(Chc.inLeft(ty)) > 1) {
          applied.put(names.constants(Chc.inLeft(ty)), 1);
        }
      }
      commands = new ArrayList<>();
      for (String table : applied.keySet()) {
        commands.add(write(table, files, tableFiles));
      }
      egglog.run(commands);
      for (Map.Entry<String, Integer> table : applied.entrySet()) {
        for (Sexp[] row :
            Sexp.values(tableFiles.get(table.getKey()), table.getKey(), table.getValue())) {
          if (!row[0].text().equals(row[1].text())) {
            equations.add(row);
          }
        }
      }

      // The rows that the terms inside the values of attributes, and of those equations, stand for.
      Map<String, Set<String>> asked = new LinkedHashMap<>();
      for (Map.Entry<Att, Pair<String, String>> att : schema.atts.entrySet()) {
        List<Sexp> values = rows.get(Chc.inLeft(att.getValue().second));
        BitSet seen = new BitSet();
        for (int value : cells.get(Head.AttHead(att.getKey()))) {
          if (!seen.get(value)) {
            seen.set(value);
            rowsInside(values.get(value), asked);
          }
        }
      }
      for (Sexp[] equation : equations) {
        rowsInside(equation[0], asked);
        rowsInside(equation[1], asked);
      }
      commands = new ArrayList<>();
      for (Map.Entry<String, Set<String>> en : asked.entrySet()) {
        for (String term : en.getValue()) {
          commands.add(
              "(extract (" + names.rowNumber(Chc.inRight(en.getKey())) + " " + term + "))");
        }
      }
      List<List<String>> printed = egglog.ask(commands);
      int n = 0;
      for (Map.Entry<String, Set<String>> en : asked.entrySet()) {
        for (String term : en.getValue()) {
          List<String> answer = printed.get(n++);
          if (answer.size() != 1) {
            throw new RuntimeException("CQL cannot read what egglog printed: " + answer);
          }
          rowOf.get(en.getKey()).put(term, Sexp.read(answer.get(0)).number());
        }
      }

      // A generator for each row of each entity, named by its term.
      Set<String> used = new HashSet<>();
      for (String en : schema.ens) {
        List<Sexp> terms = rows.get(Chc.inRight(en));
        String[] gens = new String[terms.size()];
        for (int i = 0; i < gens.length; i++) {
          gens[i] = unused(names.shown(terms.get(i)), used);
        }
        generators.put(en, gens);
      }
    }

    /**
     * The command that has egglog write the rows of a table, as CSV, to a temporary file, which is
     * noted as the table's.
     */
    private static String write(String table, TempFiles files, Map<String, Path> tableFiles)
        throws IOException {
      Path file = files.file(table, ".csv");
      tableFiles.put(table, file);
      return "(print-function "
          + table
          + " :file "
          + Session.quoted(file.toString())
          + " :mode csv)";
    }

    /** Notes the terms for rows inside a value whose row numbers are not known yet. */
    private void rowsInside(Sexp value, Map<String, Set<String>> asked) {
      if (!names.isConstant(value) && names.cql(value) instanceof Head<?, ?, ?, ?, ?, ?, ?> h) {
        if (h.att() != null) {
          String en = schema.atts.get(h.att()).first;
          String row = value.args.get(0).text();
          if (!rowOf.get(en).containsKey(row)) {
            asked.computeIfAbsent(en, x -> new LinkedHashSet<>()).add(row);
          }
        } else {
          for (Sexp arg : value.args) {
            rowsInside(arg, asked);
          }
        }
      }
    }

    private static String unused(String name, Set<String> used) {
      String ret = name;
      for (int i = 2; used.contains(ret); i++) {
        ret = name + "#" + i;
      }
      used.add(ret);
      return ret;
    }
  }

  /**
   * The result of a chase by egglog, made from the tables of a {@link Model} and nothing else. A
   * row of an entity is its number, counted through the entities in the order of the schema, and is
   * shown by the generator named after its term; a foreign key and an attribute give what their
   * tables give. A value is a term of the type side over labelled nulls and over the attributes of
   * the rows whose value is nothing else, so the values need no equations: those that CQL's {@link
   * InitialAlgebra} would make of the same rows, it would solve, one value at a time. Whether two
   * values are equal is answered, as for any instance, by the prover that the option {@code
   * second_prover} names.
   */
  private static final class Result
      extends Algebra<
          String, String, Sym, Fk, Att, String, String, Integer, Chc<String, Pair<Integer, Att>>>
      implements DP<String, String, Sym, Fk, Att, String, String> {

    private final Schema<String, String, Sym, Fk, Att> schema;

    /** For each entity, the number of its first row, and its generators by row. */
    private final Map<String, Integer> first = new HashMap<>();

    private final Map<String, String[]> generators;

    private final Map<String, Integer> rowOfGenerator = new HashMap<>();

    /** For each foreign key, the number of the row that each row is sent to. */
    private final Map<Fk, int[]> fks = new HashMap<>();

    /** For each attribute, the value of each row. */
    private final Map<
            Att, List<Term<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>>>>
        atts = new HashMap<>();

    /** The labelled nulls of the result, by the text of the term that each stands for. */
    private final Map<String, String> nulls = new HashMap<>();

    private final Set<String> nullsUsed = new HashSet<>();

    private final TAlg<String, Sym, Chc<String, Pair<Integer, Att>>> talg =
        new TAlg<>(new LinkedHashMap<>(), new ArrayList<>());

    /**
     * The term that each value defined by an equation is ({@link #define}), and, once it is asked
     * for, the same term with the values defined in it substituted.
     */
    private final Map<
            Chc<String, Pair<Integer, Att>>,
            Term<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>>>
        defined = new HashMap<>();

    private final Map<
            Chc<String, Pair<Integer, Att>>,
            Term<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>>>
        substituted = new HashMap<>();

    private final DP<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>> values;

    Result(Model model, CqlOptions ops, ProverName prover) {
      schema = model.schema;
      generators = model.generators;
      int rowsBefore = 0;
      for (String en : schema.ens) {
        String[] gens = generators.get(en);
        first.put(en, rowsBefore);
        for (int i = 0; i < gens.length; i++) {
          rowOfGenerator.put(gens[i], rowsBefore + i);
        }
        rowsBefore += gens.length;
      }
      for (Map.Entry<Fk, Pair<String, String>> fk : schema.fks.entrySet()) {
        int[] to = model.cells.get(Head.FkHead(fk.getKey()));
        int offset = first.get(fk.getValue().second);
        int[] rows = new int[to.length];
        for (int i = 0; i < to.length; i++) {
          rows[i] = offset + to[i];
        }
        fks.put(fk.getKey(), rows);
      }
      // The value of each row of a type that is the value of an attribute, as a term.
      Map<String, List<Term<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>>>>
          made = new HashMap<>();
      for (Map.Entry<Att, Pair<String, String>> att : schema.atts.entrySet()) {
        List<Sexp> terms = model.rows.get(Chc.inLeft(att.getValue().second));
        var done =
            made.computeIfAbsent(
                att.getValue().second,
                type -> new ArrayList<>(Collections.nCopies(terms.size(), null)));
        for (int v : model.cells.get(Head.AttHead(att.getKey()))) {
          if (done.get(v) == null) {
            done.set(v, value(model, terms.get(v)));
          }
        }
      }

      // A labelled null of the instance that is the value of no attribute is a value of the result
      // all the same, as in CQL's own chase, and so is the witness of a constraint: every row of a
      // type that egglog prints as one or the other.
      for (String ty : schema.typeSide.tys) {
        for (Sexp term : model.rows.get(Chc.inLeft(ty))) {
          Object head = model.names.cql(term);
          if (head == null || (head instanceof Head<?, ?, ?, ?, ?, ?, ?> h && h.sk() != null)) {
            value(model, term);
          }
        }
      }

      // The equations that the values do not show, as CQL's own chase keeps them: one that defines
      // a labelled null, or the attribute of a row, by a term without it puts that term in its
      // place, as the type algebra of an instance does.
      List<
              Pair<
                  Term<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>>,
                  Term<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>>>>
          equations = new ArrayList<>();
      for (Sexp[] equation : model.equations) {
        equations.add(new Pair<>(value(model, equation[0]), value(model, equation[1])));
      }
      define(equations);
      for (var done : made.values()) {
        for (int i = 0; i < done.size(); i++) {
          if (done.get(i) != null) {
            var t = substitute(done.get(i));
            done.set(i, schema.typeSide.js.java_tys.isEmpty() ? t : schema.typeSide.js.reduce(t));
          }
        }
      }
      for (Map.Entry<Att, Pair<String, String>> att : schema.atts.entrySet()) {
        var done = made.get(att.getValue().second);
        int[] to = model.cells.get(Head.AttHead(att.getKey()));
        List<Term<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>>> column =
            new ArrayList<>(to.length);
        for (int v : to) {
          column.add(done.get(v));
        }
        atts.put(att.getKey(), column);
      }

      // The other equations are the type algebra's, apart from those that the type side proves.
      CqlOptions options =
          new CqlOptions(
              new CqlOptions(ops, CqlOption.prover, prover), CqlOption.completion_precedence, null);
      var free =
          CqlProver.createInstance(
              options, talg.toCollage(schema.typeSide, true), Schema.terminal(schema.typeSide));
      var left = remaining(equations, free);
      if (left.isEmpty()) {
        values = free;
      } else {
        talg.eqsNoDefns().addAll(left);
        values =
            CqlProver.createInstance(
                options, talg.toCollage(schema.typeSide, true), Schema.terminal(schema.typeSide));
      }
    }

    /**
     * Solves the equations that define a labelled null or the attribute of a row by a term in which
     * it does not occur, one at a time until none is left, as CQL's type algebras are simplified.
     */
    private void define(
        List<
                Pair<
                    Term<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>>,
                    Term<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>>>>
            equations) {
      for (boolean changed = true; changed; ) {
        changed = false;
        for (var equation : equations) {
          var l = substitute(equation.first);
          var r = substitute(equation.second);
          if (l.sk() != null && talg.sks.containsKey(l.sk()) && !r.contains(Head.SkHead(l.sk()))) {
            define(l.sk(), r);
            changed = true;
          } else if (r.sk() != null
              && talg.sks.containsKey(r.sk())
              && !l.contains(Head.SkHead(r.sk()))) {
            define(r.sk(), l);
            changed = true;
          }
        }
      }
    }

    private void define(
        Chc<String, Pair<Integer, Att>> y,
        Term<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>> term) {
      talg.sks.remove(y);
      defined.put(y, term);
      substituted.clear();
    }

    /**
     * A term with each value that an equation defines replaced by its definition, and so on in that
     * definition. A definition is substituted once until the next value is defined, so that many
     * definitions take time in proportion to their number.
     */
    private Term<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>> substitute(
        Term<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>> term) {
      if (defined.isEmpty()) {
        return term;
      } else if (term.sk() != null) {
        var definition = defined.get(term.sk());
        if (definition == null) {
          return term;
        }
        var ret = substituted.get(term.sk());
        if (ret == null) {
          ret = substitute(definition);
          substituted.put(term.sk(), ret);
        }
        return ret;
      } else if (term.sym() == null || term.args.isEmpty()) {
        return term;
      }
      List<Term<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>>> args =
          new ArrayList<>(term.args.size());
      boolean changed = false;
      for (var arg : term.args) {
        var s = substitute(arg);
        args.add(s);
        changed = changed || s != arg;
      }
      return changed ? Term.Sym(term.sym(), args) : term;
    }

    /**
     * The equations left once those that define a value are solved: those of the type algebra. An
     * equation that holds once the values are substituted, or that the type side proves, is
     * dropped; one between two different values computed in Java is refused, as CQL refuses it.
     */
    private List<
            Pair<
                Term<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>>,
                Term<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>>>>
        remaining(
            List<
                    Pair<
                        Term<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>>,
                        Term<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>>>>
                equations,
            DP<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>> free) {
      List<
              Pair<
                  Term<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>>,
                  Term<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>>>>
          ret = new ArrayList<>();
      Set<String> contradictions = new LinkedHashSet<>();
      for (var equation : equations) {
        var l = substitute(equation.first);
        var r = substitute(equation.second);
        var a = schema.typeSide.js.reduce(l);
        var b = schema.typeSide.js.reduce(r);
        if (l.equals(r) || a.equals(b) || equalNumbers(a, b)) {
          continue;
        }
        if (a.obj() != null && b.obj() != null) {
          contradictions.add(a + " = " + b);
        } else if (!free.eq(null, l, r)) {
          ret.add(new Pair<>(l, r));
        }
      }
      if (!contradictions.isEmpty()) {
        throw new RuntimeException("Contradictions: \n" + String.join("\n", contradictions));
      }
      return ret;
    }

    /**
     * Refuses a result whose type algebra has equations of its own, as CQL refuses an instance that
     * is not known to be conservative over its type side. An equation between two terms without
     * labelled nulls is named first: the chase has made one value of two that the type side does
     * not prove equal, such as 1 = 2. The others are between labelled nulls, such as succ(x) =
     * succ(y), which need not contradict anything.
     */
    void refuseEquationsOfItsOwn() {
      if (hasFreeTypeAlgebra()) {
        return;
      }
      String closed = null;
      String first = null;
      int count = 0;
      for (var equation : talg.eqsNoDefns()) {
        count++;
        if (closed != null) {
          continue;
        }
        String text = shown(equation.first) + " = " + shown(equation.second);
        if (first == null) {
          first = text;
        }
        if (equation.first.sks().isEmpty() && equation.second.sks().isEmpty()) {
          closed = text;
        }
      }
      String size = count == 1 ? "1 equation" : count + " equations";
      throw new RuntimeException(
          (closed != null
                  ? "The chase makes "
                      + closed
                      + ": two terms without labelled nulls, which the type side does not prove"
                      + " equal. Not necessarily conservative over the typeside: the type algebra"
                      + " of the result has "
                      + size
                      + " of its own."
                  : "Not necessarily conservative over the typeside: the type algebra of the"
                      + " result has "
                      + size
                      + " of its own, none between two terms without labelled nulls; the first"
                      + " is "
                      + first
                      + ".")
              + " Set require_consistency = false to proceed.");
    }

    /** A value as CQL shows it: a labelled null by its name, the attribute of a row as such. */
    private String shown(
        Term<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>> value) {
      return value.toString(y -> String.valueOf(printY(null, y)), String::valueOf, false);
    }

    /** Whether two values are the same decimal number, written differently. */
    private static boolean equalNumbers(Term<?, ?, ?, ?, ?, ?, ?> a, Term<?, ?, ?, ?, ?, ?, ?> b) {
      return a.obj() instanceof BigDecimal x
          && b.obj() instanceof BigDecimal y
          && x.compareTo(y) == 0;
    }

    /**
     * A value as a term of the type side. A labelled null of the instance and the witness of a
     * constraint are labelled nulls; an attribute of a row is that attribute of that row.
     */
    @SuppressWarnings("unchecked")
    private Term<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>> value(
        Model model, Sexp value) {
      Head<String, String, Sym, Fk, Att, ?, ?> h =
          (Head<String, String, Sym, Fk, Att, ?, ?>) model.names.cql(value);
      if (h == null || h.sk() != null) {
        String sk = nulls.get(value.text());
        if (sk == null) {
          sk = Model.unused(model.names.shown(value), nullsUsed);
          nulls.put(value.text(), sk);
          talg.sks.put(Chc.inLeft(sk), ((Chc<String, String>) model.names.result(value)).l);
        }
        return Term.Sk(Chc.inLeft(sk));
      } else if (h.obj() != null) {
        return Term.Obj(h.obj(), h.ty());
      } else if (h.sym() != null) {
        List<Term<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>>> args =
            new ArrayList<>();
        for (Sexp arg : model.names.isConstant(value) ? List.<Sexp>of() : value.args) {
          args.add(value(model, arg));
        }
        return Term.Sym(h.sym(), args);
      } else if (h.att() != null) {
        String en = schema.atts.get(h.att()).first;
        Integer row = model.rowOf.get(en).get(value.args.get(0).text());
        Chc<String, Pair<Integer, Att>> y = Chc.inRight(new Pair<>(first.get(en) + row, h.att()));
        talg.sks.put(y, schema.atts.get(h.att()).second);
        return Term.Sk(y);
      }
      throw new RuntimeException("egglog printed, as a value, " + model.names.shown(value));
    }

    @Override
    public Schema<String, String, Sym, Fk, Att> schema() {
      return schema;
    }

    /** As in CQL's {@link InitialAlgebra}. */
    @Override
    public boolean hasNulls() {
      return talg().sks.isEmpty();
    }

    @Override
    public Collection<Integer> en(String en) {
      return new Numbers(first.get(en), generators.get(en).length);
    }

    @Override
    public Integer gen(String gen) {
      Integer x = rowOfGenerator.get(gen);
      if (x == null) {
        throw new RuntimeException("The result of the chase has no generator " + gen + ".");
      }
      return x;
    }

    @Override
    public Integer fk(Fk fk, Integer x) {
      return fks.get(fk)[x - first.get(schema.fks.get(fk).first)];
    }

    @Override
    public Term<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>> att(
        Att att, Integer x) {
      return atts.get(att).get(x - first.get(schema.atts.get(att).first));
    }

    @Override
    public Term<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>> sk(
        String sk) {
      return Term.Sk(Chc.inLeft(sk));
    }

    @Override
    public Term<Void, String, Void, Fk, Void, String, Void> repr(String en, Integer x) {
      return Term.Gen(generators.get(en)[x - first.get(en)]);
    }

    @Override
    public int size(String en) {
      return generators.get(en).length;
    }

    @Override
    protected TAlg<String, Sym, Chc<String, Pair<Integer, Att>>> talg0() {
      return talg;
    }

    @Override
    public Chc<String, Pair<Integer, Att>> reprT_prot(Chc<String, Pair<Integer, Att>> y) {
      return y;
    }

    @Override
    public Object printX(String en, Integer x) {
      return generators.get(en)[x - first.get(en)];
    }

    @Override
    public Object printY(String ty, Chc<String, Pair<Integer, Att>> y) {
      return y.left ? y.l : printX(schema.atts.get(y.r.second).first, y.r.first) + "." + y.r.second;
    }

    @Override
    public synchronized boolean eq(
        Map<String, Chc<String, String>> ctx,
        Term<String, String, Sym, Fk, Att, String, String> lhs,
        Term<String, String, Sym, Fk, Att, String, String> rhs) {
      if (ctx != null && !ctx.isEmpty()) {
        throw new RuntimeException("Cannot answer a non-ground equation");
      } else if (lhs.hasTypeType()) {
        return values.eq(null, intoY(lhs), intoY(rhs));
      }
      return intoX(lhs).equals(intoX(rhs));
    }

    @Override
    public String toStringProver() {
      return "Egglog-chase\n\n-------------\n\n" + values.toStringProver();
    }
  }

  /** The numbers from one number on, which are the rows of an entity. */
  private static final class Numbers extends AbstractList<Integer> implements RandomAccess {
    private final int from;
    private final int size;

    Numbers(int from, int size) {
      this.from = from;
      this.size = size;
    }

    @Override
    public Integer get(int i) {
      return from + Objects.checkIndex(i, size);
    }

    @Override
    public int size() {
      return size;
    }

    @Override
    public boolean contains(Object o) {
      return o instanceof Integer i && i >= from && i < from + size;
    }

    @Override
    public int indexOf(Object o) {
      return contains(o) ? (Integer) o - from : -1;
    }

    @Override
    public int lastIndexOf(Object o) {
      return indexOf(o);
    }
  }

  /**
   * What egglog prints for a term: a name applied to terms, as in {@code (F2_f (F0_a))}, or a bare
   * word, such as a number.
   */
  private static final class Sexp {
    final String head;
    final List<Sexp> args;
    final boolean bare;
    private final String line;
    private final int from;
    private final int to;
    private String text;

    private Sexp(String head, List<Sexp> args, boolean bare, String line, int from, int to) {
      this.head = head;
      this.args = args;
      this.bare = bare;
      this.line = line;
      this.from = from;
      this.to = to;
    }

    /** As egglog printed it, which egglog also reads. */
    String text() {
      if (text == null) {
        text = line.substring(from, to);
      }
      return text;
    }

    int number() {
      try {
        return Integer.parseInt(head);
      } catch (NumberFormatException e) {
        throw unreadable(line);
      }
    }

    /** The first term of a line. */
    static Sexp read(String line) {
      return read(line, new int[] {0});
    }

    /**
     * The rows of a table as {@code print-function} writes them to a file with {@code :mode csv}: a
     * record for each row, with the name of the table, a term for each column, and what the row
     * makes, which for a relation is the row itself. Each row is read as the table applied to its
     * columns, as in {@code (T0_name 3 1)}.
     */
    static List<Sexp> rows(Path file, String table, int columns) throws IOException {
      List<Sexp> ret = new ArrayList<>();
      for (Sexp[] row : table(file, table, columns, false)) {
        ret.add(row[0]);
      }
      return ret;
    }

    /**
     * The rows of the table of a function, as {@link #rows} reads them, each with what egglog
     * printed for its value: the function applied to its columns, as in {@code (F2_succ (F0_age
     * (C1_P 0)))}, and that value, as in {@code (F1_next (C1_P 0))}.
     */
    static List<Sexp[]> values(Path file, String table, int columns) throws IOException {
      return table(file, table, columns, true);
    }

    @SuppressWarnings("resource")
	private static List<Sexp[]> table(Path file, String table, int columns, boolean valued)
        throws IOException {
      List<Sexp[]> ret = new ArrayList<>();
      try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
        for (CSVRecord record : CSVFormat.RFC4180.parse(in)) {
          List<String> fields = record.toList();
          List<String> row = fields.subList(0, Math.min(fields.size(), columns + 1));
          String line = "(" + String.join(" ", row) + ")";
          if (fields.size() != columns + 2 && (valued || fields.size() != columns + 1)) {
            throw unreadable(line);
          }
          Sexp parsed = read(line);
          if (!parsed.head.equals(table) || parsed.args.size() != columns) {
            throw unreadable(line);
          }
          for (int i = 0; i < columns; i++) {
            if (!parsed.args.get(i).text().equals(row.get(i + 1))) {
              throw unreadable(line);
            }
          }
          Sexp value = null;
          if (valued) {
            String column = fields.get(columns + 1);
            value = read(column);
            if (!value.text().equals(column)) {
              throw unreadable(line + " -> " + column);
            }
          }
          ret.add(new Sexp[] {parsed, value});
        }
      }
      return ret;
    }

    private static Sexp read(String line, int[] at) {
      int from = skipSpaces(line, at[0]);
      if (from == line.length() || line.charAt(from) == ')') {
        throw unreadable(line);
      }
      boolean bare = line.charAt(from) != '(';
      int start = bare ? from : skipSpaces(line, from + 1);
      int end = start;
      while (end < line.length() && " ()\t\"".indexOf(line.charAt(end)) < 0) {
        end++;
      }
      if (end == start) {
        throw unreadable(line);
      }
      String head = line.substring(start, end);
      at[0] = end;
      if (bare) {
        return new Sexp(head, List.of(), true, line, from, end);
      }
      List<Sexp> args = new ArrayList<>();
      while (true) {
        int next = skipSpaces(line, at[0]);
        if (next == line.length()) {
          throw unreadable(line);
        } else if (line.charAt(next) == ')') {
          at[0] = next + 1;
          return new Sexp(head, args, false, line, from, next + 1);
        }
        at[0] = next;
        args.add(read(line, at));
      }
    }

    private static int skipSpaces(String line, int at) {
      int i = at;
      while (i < line.length() && (line.charAt(i) == ' ' || line.charAt(i) == '\t')) {
        i++;
      }
      return i;
    }

    private static RuntimeException unreadable(String line) {
      return new RuntimeException("CQL cannot read what egglog printed: " + line);
    }
  }

  /**
   * The files that CQL and egglog give each other, each a temporary file of Java's, made in Java's
   * temporary directory. CQL deletes them once egglog is done with them. Until then each is in the
   * set of files in use, which one shutdown hook deletes when Java ends, as when it ends during a
   * load. A file leaves the set once it is deleted, so the set holds the files of the loads under
   * way, where {@link File#deleteOnExit()} would keep the path of every file until Java ends.
   */
  static final class TempFiles implements AutoCloseable {
    private static final Set<Path> IN_USE = ConcurrentHashMap.newKeySet();

    static {
      try {
        Runtime.getRuntime()
            .addShutdownHook(new Thread(TempFiles::deleteInUse, "cql-egglog-files"));
      } catch (IllegalStateException e) {
        // Java is ending already, and close() deletes the files
      }
    }

    private final List<Path> files = new ArrayList<>();

    /** A new, empty temporary file, whose name begins with that of what it will hold. */
    Path file(String name, String suffix) throws IOException {
      Path file = Files.createTempFile("cql-egglog-" + name + "-", suffix).toAbsolutePath();
      IN_USE.add(file);
      files.add(file);
      return file;
    }

    /**
     * Deletes the files; one that cannot be deleted now stays in use, and is deleted when Java
     * ends.
     */
    @Override
    public void close() {
      for (Path file : files) {
        try {
          Files.deleteIfExists(file);
          IN_USE.remove(file);
        } catch (IOException e) {
          // deleted when Java ends
        }
      }
      files.clear();
    }

    /** Whether a file is in use: made and not yet deleted. */
    static boolean inUse(Path file) {
      return IN_USE.contains(file);
    }

    /** Deletes the files in use, when Java ends. */
    private static void deleteInUse() {
      for (Path file : IN_USE) {
        try {
          Files.deleteIfExists(file);
        } catch (IOException e) {
          // left in Java's temporary directory
        }
      }
    }
  }

  /**
   * An egglog that CQL started with {@code --mode interactive}. CQL writes commands to its standard
   * input, one a line, in UTF-8, and for each line egglog writes what the command prints to its
   * standard output, and then {@code (done)}, or {@code (error)} alone. Two threads follow egglog's
   * standard output and standard error, so that egglog never waits for CQL to read, and so that the
   * thread that waits for an answer can be interrupted: an interrupt, such as the timeout of a
   * definition, ends egglog.
   */
  static final class Session implements AutoCloseable {
    private static final String DONE = "(done)";
    private static final String ERROR = "(error)";

    /** How many commands are sent before their answers are read. */
    private static final int BATCH = 512;

    /** Marks the end of egglog's standard output. */
    private static final Object END = new Object();

    private final String path;
    private final Process process;
    private final Writer commands;
    private final BlockingQueue<Object> answers = new LinkedBlockingQueue<>();
    private final Complaints complaints = new Complaints();
    private boolean loaded = false;

    static void requireFile(String exePath) {
      if (!new File(exePath).exists()) {
        throw new RuntimeException("File does not exist: " + exePath);
      }
    }

    static Session start(String exePath) {
      requireFile(exePath);
      try {
        return new Session(exePath, new ProcessBuilder(exePath, "--mode", "interactive").start());
      } catch (IOException e) {
        throw new RuntimeException("Cannot start egglog (" + exePath + "): " + e.getMessage(), e);
      }
    }

    @SuppressWarnings("resource")
	private Session(String path, Process process) {
      this.path = path;
      this.process = process;
      commands =
          new BufferedWriter(
              new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8));
      BlockingQueue<Object> out = answers;
      Complaints err = complaints;
      follow(process.getInputStream(), "egglog-output", out::add, () -> out.add(END));
      follow(process.getErrorStream(), "egglog-errors", err::add, err::end);
    }

    /** Neither thread refers to the session, so a prover that nothing uses can be collected. */
    private static void follow(InputStream in, String name, Consumer<String> each, Runnable end) {
      Thread thread =
          new Thread(
              () -> {
                try (BufferedReader reader =
                    new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                  for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                    each.accept(line);
                  }
                } catch (IOException e) {
                  // egglog has ended
                } finally {
                  end.run();
                }
              },
              name);
      thread.setDaemon(true);
      thread.start();
    }

    /**
     * Has egglog run a program: its commands, and then its facts, which egglog reads from temporary
     * files that CQL writes and deletes once egglog has read them. A session loads one program:
     * egglog would refuse to declare its sorts, functions and rules, or the ruleset and relations
     * of its facts, a second time, so another program needs another session.
     */
    void load(Program program) {
      if (loaded) {
        throw new IllegalStateException(
            "An egglog session loads one program, and this one has loaded its program already.");
      }
      loaded = true;
      run(program.lines);
      if (program.facts.isEmpty()) {
        return;
      }
      try (TempFiles files = new TempFiles()) {
        run(program.input(files));
      } catch (IOException e) {
        throw new RuntimeException("CQL cannot write the facts for egglog: " + e.getMessage(), e);
      }
    }

    /**
     * A string in egglog's syntax: in quotes, with a backslash before each backslash and quote, and
     * a newline and a tab written {@code \n} and {@code \t}.
     */
    static String quoted(String s) {
      StringBuilder sb = new StringBuilder("\"");
      for (int i = 0; i < s.length(); i++) {
        char ch = s.charAt(i);
        switch (ch) {
          case '\\', '"' -> sb.append('\\').append(ch);
          case '\n' -> sb.append("\\n");
          case '\t' -> sb.append("\\t");
          default -> sb.append(ch);
        }
      }
      return sb.append('"').toString();
    }

    /** Sends commands and waits until egglog has run each. One that egglog refuses ends it. */
    void run(List<String> lines) {
      ask(lines, false);
    }

    /** Sends commands and returns what egglog printed for each. */
    List<List<String>> ask(List<String> lines) {
      return ask(lines, true);
    }

    private List<List<String>> ask(List<String> lines, boolean keep) {
      List<List<String>> ret = new ArrayList<>(keep ? lines.size() : 0);
      for (int from = 0; from < lines.size(); from += BATCH) {
        List<String> batch = lines.subList(from, Math.min(from + BATCH, lines.size()));
        long before = complaints.count();
        send(batch);
        for (String command : batch) {
          List<String> printed = keep ? new ArrayList<>() : null;
          if (!answer(printed)) {
            String said = complaints.since(before);
            close();
            throw new RuntimeException(
                "egglog refused a command of CQL's: "
                    + command
                    + (said.isEmpty() ? "" : "\n" + said));
          }
          if (keep) {
            ret.add(printed);
          }
        }
      }
      return ret;
    }

    /** Sends a check, and says whether egglog finds that it holds. */
    boolean holds(String check) {
      send(List.of(check));
      return answer(null);
    }

    private void send(List<String> lines) {
      try {
        for (String line : lines) {
          commands.write(line);
          commands.write('\n');
        }
        commands.flush();
      } catch (IOException e) {
        throw ended();
      }
    }

    /** Reads up to the mark that ends a line of commands: true for (done), false for (error). */
    private boolean answer(List<String> printed) {
      while (true) {
        Object line;
        try {
          line = answers.take();
        } catch (InterruptedException e) {
          close();
          Thread.currentThread().interrupt();
          throw new RuntimeInterruptedException(e);
        }
        if (line == END) {
          answers.add(END);
          throw ended();
        } else if (DONE.equals(line)) {
          return true;
        } else if (ERROR.equals(line)) {
          return false;
        } else if (printed != null) {
          printed.add((String) line);
        }
      }
    }

    private RuntimeException ended() {
      String said = complaints.atEnd();
      close();
      return new RuntimeException(
          "egglog ("
              + path
              + ") ended before it answered. CQL needs egglog 3.0.0 or later, which it starts"
              + " with --mode interactive."
              + (said.isEmpty() ? "" : "\n" + said));
    }

    /** Ends egglog; what a prover that is no longer used runs. It does not refer to the session. */
    Runnable stopper() {
      Process p = process;
      return p::destroy;
    }

    @Override
    public void close() {
      process.destroy();
    }
  }

  /** The last lines of egglog's standard error, to quote when it refuses a command or ends. */
  private static final class Complaints {
    private static final int KEPT = 20;
    private final ArrayDeque<String> last = new ArrayDeque<>();
    private long count = 0;
    private boolean ended = false;

    synchronized void add(String line) {
      if (last.size() == KEPT) {
        last.removeFirst();
      }
      last.addLast(line);
      count++;
      notifyAll();
    }

    synchronized void end() {
      ended = true;
      notifyAll();
    }

    synchronized long count() {
      return count;
    }

    /** The lines that came after the first so-many, waiting a moment for them to arrive. */
    synchronized String since(long before) {
      await(() -> count > before || ended, 500);
      await(() -> ended, 50);
      int n = (int) Math.min(count - before, last.size());
      List<String> lines = new ArrayList<>(last);
      return String.join("\n", lines.subList(lines.size() - n, lines.size()));
    }

    /** All the lines kept, once standard error has ended or a moment has passed. */
    synchronized String atEnd() {
      await(() -> ended, 500);
      return String.join("\n", last);
    }

    private void await(BooleanSupplier reached, long millis) {
      long deadline = System.currentTimeMillis() + millis;
      while (!reached.getAsBoolean()) {
        long left = deadline - System.currentTimeMillis();
        if (left <= 0) {
          return;
        }
        try {
          wait(left);
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
          return;
        }
      }
    }
  }
}
