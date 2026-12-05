package catdata.provers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import catdata.Chc;
import catdata.cql.DP;
import catdata.cql.Term;
import catdata.cql.TypeSide;
import catdata.cql.exp.AqlMultiDriver;
import catdata.cql.exp.AqlParserFactory;
import catdata.cql.exp.Sym;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for {@link LPOUKB}, the completion behind {@code prover = completion}, on a typeside
 * where plus is commutative and associative over the constants a and b. Commutativity cannot be
 * oriented, so the system is only ground complete.
 */
class LPOUKBTest {

  private TypeSide<String, Sym> typeside;

  @SuppressWarnings("unchecked")
  private DP<String, Void, Sym, Void, Void, Void, Void> dp(String options) throws Exception {
    AqlMultiDriver d =
        new AqlMultiDriver(
            AqlParserFactory.getParser()
                .parseProgram(
                    """
                    typeside Ty = literal { types T constants a b : T
                      functions plus : T, T -> T
                      equations forall x y. plus(x, y) = plus(y, x)
                        forall x y z. plus(plus(x, y), z) = plus(x, plus(y, z))
                      options prover = completion completion_precedence = "a b plus" %s }
                    """
                        .formatted(options)),
            null);
    d.start();
    assertNull(d.env.exn);
    typeside = (TypeSide<String, Sym>) d.env.defs.tys.get("Ty");
    return typeside.semantics();
  }

  private Term<String, Void, Sym, Void, Void, Void, Void> c(String name) {
    return Term.Sym(sym(name), List.of());
  }

  private Term<String, Void, Sym, Void, Void, Void, Void> plus(
      Term<String, Void, Sym, Void, Void, Void, Void> x,
      Term<String, Void, Sym, Void, Void, Void, Void> y) {
    return Term.Sym(sym("plus"), List.of(x, y));
  }

  private Sym sym(String name) {
    return typeside.syms.keySet().stream()
        .filter(s -> s.toString().equals(name))
        .findFirst()
        .orElseThrow();
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "completion_syntactic_ac = true", "completion_sort = false"})
  void decidesGroundEquationsWithAnUnorientableAxiom(String options) throws Exception {
    var dp = dp(options);
    assertTrue(dp.eq(Map.of(), plus(c("a"), c("b")), plus(c("b"), c("a"))));
    assertTrue(
        dp.eq(Map.of(), plus(plus(c("a"), c("b")), c("a")), plus(c("a"), plus(c("a"), c("b")))));
    assertFalse(dp.eq(Map.of(), c("a"), c("b")));
  }

  @Test
  void cannotDecideAnEquationWithVariables() throws Exception {
    var dp = dp("");
    Term<String, Void, Sym, Void, Void, Void, Void> x = Term.Var("x");
    Term<String, Void, Sym, Void, Void, Void, Void> y = Term.Var("y");
    RuntimeException e =
        assertThrows(
            RuntimeException.class,
            () ->
                dp.eq(Map.of("x", Chc.inLeft("T"), "y", Chc.inLeft("T")), plus(x, y), plus(y, x)));
    assertEquals("System not complete, cannot decide non-ground equality", e.getMessage());
  }

  /**
   * Without unfailing completion, the system stops with commutativity unoriented, as when it is
   * unfailing, but reduction then ignores the unoriented equations, so their ground instances fail.
   */
  @Test
  void answersFalseForAnInstanceOfAnUnorientedAxiomWhenNotUnfailing() throws Exception {
    var dp = dp("completion_unfailing = false");
    assertFalse(dp.eq(Map.of(), plus(c("a"), c("b")), plus(c("b"), c("a"))));
  }

  /**
   * Typesides where plus is only commutative, so the completion prover adds nothing for
   * associativity unless it takes plus for an AC symbol.
   */
  @Nested
  class Subsumption {

    @SuppressWarnings("unchecked")
    private DP<String, Void, Sym, Void, Void, Void, Void> dp(String equations, String options)
        throws Exception {
      AqlMultiDriver d =
          new AqlMultiDriver(
              AqlParserFactory.getParser()
                  .parseProgram(
                      """
                      typeside Ty = literal { types T constants a b c : T
                        functions plus : T, T -> T
                        equations forall x y. plus(x, y) = plus(y, x) %s
                        options prover = completion completion_precedence = "a b c plus" %s }
                      """
                          .formatted(equations, options)),
              null);
      d.start();
      assertNull(d.env.exn);
      typeside = (TypeSide<String, Sym>) d.env.defs.tys.get("Ty");
      return typeside.semantics();
    }

    /**
     * Commutativity alone does not give associativity, since {@code x * y = -x - y} on the integers
     * is commutative and not associative, so the prover does not take plus for an AC symbol.
     */
    @Test
    void doesNotProveAssociativityFromCommutativityAlone() throws Exception {
      var dp = dp("", "");
      assertFalse(
          dp.eq(Map.of(), plus(plus(c("a"), c("b")), c("c")), plus(c("a"), plus(c("b"), c("c")))));
      assertTrue(dp.eq(Map.of(), plus(c("a"), c("b")), plus(c("b"), c("a"))));
    }

    /** With {@code plus(x, a) = x}, plus(a, b) = plus(b, a) is an instance of an axiom. */
    @ParameterizedTest
    @ValueSource(strings = {"", "completion_syntactic_ac = true"})
    void provesAnInstanceOfCommutativityWithARightUnit(String options) throws Exception {
      var dp = dp("forall x. plus(x, a) = x", options);
      assertTrue(dp.eq(Map.of(), plus(c("a"), c("b")), plus(c("b"), c("a"))));
      assertTrue(dp.eq(Map.of(), plus(c("b"), c("a")), c("b")));
    }
  }

  /**
   * Typesides of one-argument symbols over the constant c1, with completion as the prover of the
   * typeside and, in the first test, of the schemas.
   */
  @Nested
  class UnarySymbols {

    private AqlMultiDriver run(String program) throws Exception {
      AqlMultiDriver d =
          new AqlMultiDriver(AqlParserFactory.getParser().parseProgram(program), null);
      d.start();
      return d;
    }

    /**
     * The critical pair of u1(u1(u1(z))) inside u2(u2(u1(x))) is u1(u1(u1(z))) = u2(u2(z)). It is
     * not an instance of u1(u1(u1(x))) = x, since x would have to be both z and u2(u2(z)), so it is
     * kept, and with it u2(u2(x)) -> x, which proves the equation the mapping translates.
     */
    @Test
    void keepsACriticalPairThatIsNotAnInstanceOfAnEquation() throws Exception {
      AqlMultiDriver d =
          run(
              """
              options prover = completion
              typeside Ty = literal { types N constants c1 : N functions u1 u2 : N -> N
                equations forall x. u2(u2(u1(x))) = u1(x) forall x. u1(u1(u1(x))) = x }
              schema T = literal : Ty { entities E }
              schema S = literal : Ty { entities E attributes b d : E -> N
                observation_equations forall e. e.b = e.d }
              mapping M = literal : S -> T { entity E -> E
                attributes b -> lambda e. c1 d -> lambda e. u2(u2(u1(u2(u2(u1(u1(c1))))))) }
              """);
      assertNull(d.env.exn);
    }

    /**
     * Completion derives u1(x) = u1(y), which nothing orients, and ordered rewriting cannot use it
     * to rewrite u1(u2(c1)) to u1(c1). Equal normal forms still prove an equation; different ones
     * prove nothing, and the prover says so instead of answering that the terms are not equal.
     */
    @Test
    @SuppressWarnings("unchecked")
    void cannotSayTwoTermsDifferWhileAnEquationHasAVariableOnOneSide() throws Exception {
      AqlMultiDriver d =
          run(
              """
              typeside Ty = literal { types N constants c1 : N functions u1 u2 : N -> N
                equations forall x. u2(u1(x)) = u1(x) forall x. u2(u1(x)) = u1(u2(c1))
                options prover = completion }
              """);
      assertNull(d.env.exn);
      typeside = (TypeSide<String, Sym>) d.env.defs.tys.get("Ty");
      var dp = typeside.semantics();
      Term<String, Void, Sym, Void, Void, Void, Void> c1 = c("c1");
      assertTrue(dp.eq(Map.of(), u("u2", u("u2", u("u1", c1))), u("u2", u("u1", c1))));
      RuntimeException e =
          assertThrows(
              RuntimeException.class, () -> dp.eq(Map.of(), u("u1", c1), u("u1", u("u2", c1))));
      assertTrue(e.getMessage().startsWith("Cannot decide whether "), e.getMessage());
      assertTrue(e.getMessage().contains("has a variable on one side only"), e.getMessage());
    }

    private Term<String, Void, Sym, Void, Void, Void, Void> u(
        String f, Term<String, Void, Sym, Void, Void, Void, Void> x) {
      return Term.Sym(sym(f), List.of(x));
    }
  }
}
