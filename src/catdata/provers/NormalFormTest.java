package catdata.provers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import catdata.Chc;
import catdata.Pair;
import catdata.cql.Collage;
import catdata.cql.Collage.CCollage;
import catdata.cql.Eq;
import catdata.cql.Head;
import catdata.cql.Term;
import catdata.cql.VarIt;
import catdata.cql.exp.Sym;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * {@link DPKB#normalForm} beside {@link DPKB#eq}: two terms have one normal form exactly where the
 * prover says that they are equal. The terms are made of six constants, of f and k, which have one
 * argument, and of g, which has two.
 */
class NormalFormTest {

  private static final String T = "T";
  private static final Sym F = Sym.Sym("f", new Pair<>(List.of(T), T));
  private static final Sym K = Sym.Sym("k", new Pair<>(List.of(T), T));
  private static final Sym G = Sym.Sym("g", new Pair<>(List.of(T, T), T));
  private static final List<Sym> CONSTANTS =
      List.of("a", "b", "c", "d", "e", "h").stream()
          .map(c -> Sym.Sym(c, new Pair<>(List.of(), T)))
          .toList();

  private static Term<String, Void, Sym, Void, Void, Void, Void> f(
      Term<String, Void, Sym, Void, Void, Void, Void> x) {
    return Term.Sym(F, List.of(x));
  }

  private static Term<String, Void, Sym, Void, Void, Void, Void> g(
      Term<String, Void, Sym, Void, Void, Void, Void> x,
      Term<String, Void, Sym, Void, Void, Void, Void> y) {
    return Term.Sym(G, List.of(x, y));
  }

  private static Term<String, Void, Sym, Void, Void, Void, Void> term(
      Random random, int constants, int depth) {
    int n = random.nextInt(depth == 0 ? 1 : 4);
    if (n == 0) {
      return Term.Sym(CONSTANTS.get(random.nextInt(constants)), List.of());
    }
    var x = term(random, constants, depth - 1);
    return n == 1
        ? f(x)
        : n == 2 ? Term.Sym(K, List.of(x)) : g(x, term(random, constants, depth - 1));
  }

  private static Eq<String, Void, Sym, Void, Void, Void, Void> eq(
      Term<String, Void, Sym, Void, Void, Void, Void> l,
      Term<String, Void, Sym, Void, Void, Void, Void> r,
      String... vars) {
    Map<String, Chc<String, Void>> ctx = new LinkedHashMap<>();
    for (var x : vars) {
      ctx.put(x, Chc.inLeft(T));
    }
    return new Eq<>(ctx, l, r);
  }

  private static KBTheory<
          Chc<String, Void>, Head<String, Void, Sym, Void, Void, Void, Void>, String>
      theory(List<Eq<String, Void, Sym, Void, Void, Void, Void>> eqs) {
    Collage<String, Void, Sym, Void, Void, Void, Void> col = new CCollage<>();
    col.tys().add(T);
    List.of(F, K, G).forEach(s -> col.syms().put(s, s.ty));
    CONSTANTS.forEach(c -> col.syms().put(c, c.ty));
    col.eqs().addAll(eqs);
    return col.toKB();
  }

  /**
   * How many pairs of random terms are equal, a term and itself apart, by the normal forms, by the
   * prover that has them, and by another one.
   */
  private static int equal(
      DPKB<Chc<String, Void>, Head<String, Void, Sym, Void, Void, Void, Void>, String> dp,
      DPKB<Chc<String, Void>, Head<String, Void, Sym, Void, Void, Void, Void>, String> other,
      Random random,
      int constants) {
    List<Term<String, Void, Sym, Void, Void, Void, Void>> terms = new ArrayList<>();
    for (int i = 0; i < 60; i++) {
      terms.add(term(random, constants, 3));
    }
    int ret = 0;
    for (var l : terms) {
      for (var r : terms) {
        KBExp<Head<String, Void, Sym, Void, Void, Void, Void>, String> x = l.toKB();
        KBExp<Head<String, Void, Sym, Void, Void, Void, Void>, String> y = r.toKB();
        boolean equal = other.eq(Map.of(), x, y);
        assertEquals(equal, dp.eq(Map.of(), x, y), l + " = " + r);
        assertEquals(equal, dp.normalForm(x).equals(dp.normalForm(y)), l + " = " + r);
        ret += equal && !l.equals(r) ? 1 : 0;
      }
    }
    return ret;
  }

  @Test
  void isTheTermWithoutEquations() {
    var dp = new FreeProver<>(theory(List.of()));
    assertEquals(0, equal(dp, dp, new Random(1), 2));
  }

  @Test
  void isTheClassOfATermUnderGroundEquations() {
    int equal = 0;
    for (int seed = 1; seed <= 60; seed++) {
      var random = new Random(seed);
      List<Eq<String, Void, Sym, Void, Void, Void, Void>> eqs = new ArrayList<>();
      for (int i = 3 + random.nextInt(10); i > 0; i--) {
        eqs.add(eq(term(random, 6, 2), term(random, 6, 2)));
      }
      var dp = new CongruenceProverUniform<>(theory(eqs));
      equal += equal(dp, new CongruenceProver<>(theory(eqs)), random, 6);
    }
    assertTrue(equal > 500, equal + " equal");
  }

  /** f(f(x)) = x, or g(x, f(y)) = x. */
  @Test
  void isWhatAProgramEndsWith() {
    Term<String, Void, Sym, Void, Void, Void, Void> x = Term.Var("x");
    Term<String, Void, Sym, Void, Void, Void, Void> y = Term.Var("y");
    for (var eq : List.of(eq(f(f(x)), x, "x"), eq(g(x, f(y)), x, "x", "y"))) {
      var dp = new ProgramProver<>(true, VarIt.it(), theory(List.of(eq)));
      int equal = 0;
      for (int seed = 1; seed <= 6; seed++) {
        equal += equal(dp, dp, new Random(seed), 1);
      }
      assertTrue(equal > 100, equal + " equal");
    }
  }

  /** g(f(x), y) = g(x, f(y)) takes a step for each f that it moves. */
  @Test
  void isWhatAProgramEndsWithAfterSeveralSteps() {
    Term<String, Void, Sym, Void, Void, Void, Void> x = Term.Var("x");
    Term<String, Void, Sym, Void, Void, Void, Void> y = Term.Var("y");
    var eq = eq(g(f(x), y), g(x, f(y)), "x", "y");
    var dp = new ProgramProver<>(true, VarIt.it(), theory(List.of(eq)));
    var a = term(new Random(1), 1, 0);
    var forms =
        List.of(g(f(f(f(a))), a), g(f(a), f(f(a))), g(a, f(f(f(a)))), g(a, f(f(a)))).stream()
            .map(t -> dp.normalForm(t.toKB()))
            .toList();
    assertEquals(forms.get(2), forms.get(0));
    assertEquals(forms.get(2), forms.get(1));
    assertNotEquals(forms.get(2), forms.get(3));
  }

  @Test
  void isNullWhereTheProverHasNone() {
    assertNull(new FailProver<>(theory(List.of())).normalForm(term(new Random(3), 1, 1).toKB()));
  }
}
