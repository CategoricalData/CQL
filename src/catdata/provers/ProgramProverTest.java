package catdata.provers;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import catdata.cql.exp.CqlMultiDriver;
import catdata.cql.exp.CqlParserFactory;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link ProgramProver}, behind {@code prover = program}, which accepts only
 * left-linear theories whose rules do not overlap. The definitional simplification that runs first
 * hides some overlaps, so the last test turns it off.
 */
class ProgramProverTest {

  private static String error(String typeside) throws Exception {
    CqlMultiDriver d =
        new CqlMultiDriver(
            CqlParserFactory.getParser()
                .parseProgram("typeside Ty = literal { types T " + typeside + " }\n"),
            null);
    d.start();
    return d.env.exn == null ? null : d.env.exn.getMessage();
  }

  @Test
  void acceptsAProgram() throws Exception {
    assertNull(
        error(
            "constants a b : T functions g : T -> T equations g(a) = b forall x. g(g(x)) = x"
                + " options prover = program"));
  }

  @Test
  void rejectsADuplicatedVariableOnTheLeft() throws Exception {
    String msg =
        error(
            "constants a : T functions f : T, T -> T equations forall x. f(x, x) = x"
                + " options prover = program");
    assertTrue(
        msg.contains("Not left linear (cotains duplicated variable on lhs): (x f x) = x"), msg);
  }

  /**
   * With simplification, g(x) = c defines g and the overlap goes away. Which equation the message
   * names first depends on the order of a hash set.
   */
  @Test
  void rejectsOverlappingRules() throws Exception {
    String typeside =
        "constants a b c : T functions g : T -> T equations g(a) = b forall x. g(x) = c"
            + " options prover = program";
    assertNull(error(typeside));
    String msg = error(typeside + " prover_simplify_max = 0");
    assertTrue(msg.contains("Is not a program: equation "), msg);
    assertTrue(msg.contains("g(a) = b") && msg.contains("g(x) = c"), msg);
    assertTrue(msg.contains("the critical pair is "), msg);
  }

  private static String programError(String program) throws Exception {
    CqlMultiDriver d = new CqlMultiDriver(CqlParserFactory.getParser().parseProgram(program), null);
    d.start();
    return d.env.exn == null ? null : d.env.exn.getMessage();
  }

  /**
   * The source equation x.b = x.d translates to x.a = x.f.a, which the target's x.f.a = x.a proves,
   * though the equation's variable has the name of the question's.
   */
  @Test
  void usesAnEquationWhoseVariableHasTheNameOfTheQuestions() throws Exception {
    assertNull(
        programError(
            """
            options prover = program
            typeside Ty = literal { types N }
            schema T = literal : Ty { entities E foreign_keys f : E -> E attributes a : E -> N
              observation_equations forall x. x.f.a = x.a }
            schema S = literal : Ty { entities E attributes b d : E -> N
              observation_equations forall x. x.b = x.d }
            mapping M = literal : S -> T { entity E -> E
              attributes b -> lambda e. e.a d -> lambda e. e.f.a }
            """));
  }

  /**
   * The typeside's x, of sort N, and the schema's x, of sort E, are two variables. The typeside's
   * equation proves the translation, x.a = plus(zero, x.a), with no x of two sorts.
   */
  @Test
  void keepsTwoVariablesOfOneNameApart() throws Exception {
    assertNull(
        programError(
            """
            options prover = program
            typeside Ty = literal { types N constants zero : N functions plus : N, N -> N
              equations forall x. plus(zero, x) = x }
            schema T = literal : Ty { entities E attributes a : E -> N }
            schema S = literal : Ty { entities E attributes b d : E -> N
              observation_equations forall x. x.b = x.d }
            mapping M = literal : S -> T { entity E -> E
              attributes b -> lambda e. e.a d -> lambda e. plus(zero, e.a) }
            """));
  }
}
