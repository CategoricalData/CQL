package catdata.provers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import catdata.Chc;
import catdata.Pair;
import catdata.cql.Head;
import catdata.cql.Term;
import catdata.cql.TypeSide;
import catdata.cql.exp.CqlMultiDriver;
import catdata.cql.exp.CqlParserFactory;
import catdata.cql.exp.Sym;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

/**
 * Unit tests for {@link EProver}, run against stub executables that print what E would: the prover
 * only scans the output for its proof lines.
 */
class EProverTest {

  @TempDir Path dir;

  private String stub(String name, String line) throws Exception {
    assumeFalse(OS.WINDOWS.isCurrentOs(), "the stand-in prover is a POSIX shell script");
    Path p = dir.resolve(name);
    Files.writeString(p, "#!/bin/sh\necho '" + line + "'\n");
    assertTrue(p.toFile().setExecutable(true));
    return p.toString();
  }

  /**
   * An executable that writes to {@code seen} the last argument it is given, the file of the
   * problem, and "there" if that file is there, and then prints the given line.
   */
  private String recorder(Path folder, String line, Path seen) throws Exception {
    assumeFalse(OS.WINDOWS.isCurrentOs(), "the stand-in prover is a POSIX shell script");
    Path p = folder.resolve("recorder");
    Files.writeString(
        p,
        "#!/bin/sh\nfor last; do :; done\n"
            + "{ echo \"$last\"; if [ -f \"$last\" ]; then echo there; fi; } > '"
            + seen
            + "'\necho '"
            + line
            + "'\n");
    assertTrue(p.toFile().setExecutable(true));
    return p.toString();
  }

  @SuppressWarnings("unchecked")
  private KBTheory<Chc<String, Void>, Head<String, Void, Sym, Void, Void, Void, Void>, String> kb()
      throws Exception {
    CqlMultiDriver d =
        new CqlMultiDriver(
            CqlParserFactory.getParser()
                .parseProgram("typeside Ty = literal { types T constants a b : T }\n"),
            null);
    d.start();
    var ts = (TypeSide<String, Sym>) d.env.defs.tys.get("Ty");
    return (KBTheory<Chc<String, Void>, Head<String, Void, Sym, Void, Void, Void, Void>, String>)
        (Object) ts.collage().toKB();
  }

  @SuppressWarnings("unchecked")
  private static KBExp<Head<String, Void, Sym, Void, Void, Void, Void>, String> c(String name) {
    return (KBExp<Head<String, Void, Sym, Void, Void, Void, Void>, String>)
        (Object) Term.Sym(Sym.Sym(name, new Pair<>(List.of(), "T")), List.of());
  }

  @Test
  void answersByTheLineThatTheProverPrints() throws Exception {
    var kb = kb();
    for (boolean auto : List.of(true, false)) {
      var yes = new EProver<>(stub("yes", "# Proof found!"), kb, 1, auto);
      assertTrue(yes.eq(Map.of(), c("a"), c("b")));
      var no = new EProver<>(stub("no", "# No proof found!"), kb, 1, auto);
      assertFalse(no.eq(Map.of(), c("a"), c("b")));
    }
    var p = new EProver<>(stub("yes", "# Proof found!"), kb, 1, false);
    assertEquals("E prover", p.toString());
    assertTrue(p.supportsTrivialityCheck());
    p.add(Head.SymHead(Sym.Sym("e", new Pair<>(List.of(), "T"))), Chc.inLeft("T"));
  }

  @Test
  void failsWhenTheProverDoesNotDecideOrIsMissing() throws Exception {
    var kb = kb();
    var p = new EProver<>(stub("undecided", "# Failure: out of time"), kb, 1, false);
    RuntimeException e = assertThrows(RuntimeException.class, () -> p.eq(Map.of(), c("a"), c("b")));
    assertTrue(e.getMessage().startsWith("Theorem prover error: did not decide "), e.getMessage());
    String missing = dir.resolve("none").toString();
    var q = new EProver<>(missing, kb, 1, false);
    e = assertThrows(RuntimeException.class, () -> q.eq(Map.of(), c("a"), c("b")));
    assertEquals("File does not exist: " + missing, e.getMessage());
  }

  @Test
  void checksATptpProblem() throws Exception {
    assertEquals(Optional.of(true), EProver.check(stub("t", "# Proof found!"), 1, "", true).first);
    assertEquals(
        Optional.of(false), EProver.check(stub("f", "# No proof found!"), 1, "", false).first);
    assertEquals(Optional.empty(), EProver.check(stub("e", "# Failure: x"), 1, "", false).first);
    RuntimeException e =
        assertThrows(
            RuntimeException.class, () -> EProver.check(stub("n", "nothing"), 1, "", false));
    assertEquals("0Internal theorem prover anomaly.", e.getMessage());
    String missing = dir.resolve("none").toString();
    e = assertThrows(RuntimeException.class, () -> EProver.check(missing, 1, "", false));
    assertEquals("File does not exist: " + missing, e.getMessage());
  }

  /** The problem is written to a file for E, and the file is gone once E has answered. */
  @Test
  void deletesTheProblemOnceTheProverHasAnswered() throws Exception {
    Path seen = dir.resolve("seen.txt");
    String e = recorder(dir, "# Proof found!", seen);
    assertTrue(new EProver<>(e, kb(), 1, false).eq(Map.of(), c("a"), c("b")));
    List<String> lines = Files.readAllLines(seen);
    assertEquals("there", lines.get(1));
    Path problem = Path.of(lines.get(0));
    assertTrue(problem.getFileName().toString().endsWith(".tptp"), problem.toString());
    assertFalse(Files.exists(problem));
    assertEquals(Optional.of(true), EProver.check(e, 1, "", false).first);
    lines = Files.readAllLines(seen);
    assertEquals("there", lines.get(1));
    assertFalse(Files.exists(Path.of(lines.get(0))));
  }

  /** The command line goes to E as a list, so a path with a space in it reaches E whole. */
  @Test
  void reachesAProverWhosePathHasASpace() throws Exception {
    Path folder = Files.createDirectory(dir.resolve("e prover"));
    Path seen = dir.resolve("seen.txt");
    String e = recorder(folder, "# No proof found!", seen);
    assertFalse(new EProver<>(e, kb(), 1, true).eq(Map.of(), c("a"), c("b")));
    assertEquals("there", Files.readAllLines(seen).get(1));
    assertEquals(Optional.of(false), EProver.check(e, 1, "", true).first);
  }

  @Test
  void writesTheCommandLineAsAList() {
    Path p = Path.of("a b", "c.tptp");
    assertEquals(
        List.of("e prover", "--auto", "--silent", "--cpu-limit=5", p.toString()),
        EProver.command("e prover", true, "--silent", 5, p));
    assertEquals(
        List.of("eprover", "--proof-object", "--cpu-limit=1", p.toString()),
        EProver.command("eprover", false, "--proof-object", 1, p));
  }
}
