package catdata.cql;

import static catdata.cql.CqlTestHelpers.ops;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import catdata.Chc;
import catdata.Pair;
import catdata.cql.Collage.CCollage;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.CqlProver.ProverName;
import catdata.cql.exp.CqlMultiDriver;
import catdata.cql.exp.CqlParserFactory;
import catdata.cql.exp.Sym;
import catdata.provers.KBExp;
import catdata.provers.KBTheory;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * The monoidal prover with the questions that apply free symbols decided, on zero, s and plus over
 * N: what it answers, what {@link MonoidalFreeDP} answers to the same questions, and what CQL
 * returns with each of the two.
 */
class MonoidalFreeDPFixedTest {

  private static final String N = "N";
  private static final Sym ZERO = Sym.Sym("zero", new Pair<>(List.of(), N));
  private static final Sym S = Sym.Sym("s", new Pair<>(List.of(N), N));
  private static final Sym PLUS = Sym.Sym("plus", new Pair<>(List.of(N, N), N));
  private static final Sym ONE = Sym.Sym("one", new Pair<>(List.of(), N));
  private static final Sym TIMES = Sym.Sym("times", new Pair<>(List.of(N, N), N));

  private static Term<String, Void, Sym, Void, Void, Void, Void> v(String x) {
    return Term.Var(x);
  }

  private static Term<String, Void, Sym, Void, Void, Void, Void> zero() {
    return Term.Sym(ZERO, List.of());
  }

  private static Term<String, Void, Sym, Void, Void, Void, Void> s(
      Term<String, Void, Sym, Void, Void, Void, Void> t) {
    return Term.Sym(S, List.of(t));
  }

  private static Term<String, Void, Sym, Void, Void, Void, Void> plus(
      Term<String, Void, Sym, Void, Void, Void, Void> a,
      Term<String, Void, Sym, Void, Void, Void, Void> b) {
    return Term.Sym(PLUS, List.of(a, b));
  }

  private static Term<String, Void, Sym, Void, Void, Void, Void> times(
      Term<String, Void, Sym, Void, Void, Void, Void> a,
      Term<String, Void, Sym, Void, Void, Void, Void> b) {
    return Term.Sym(TIMES, List.of(a, b));
  }

  private static Term<String, Void, Sym, Void, Void, Void, Void> one() {
    return Term.Sym(ONE, List.of());
  }

  private static KBExp<Head<String, Void, Sym, Void, Void, Void, Void>, String> kb(
      Term<String, Void, Sym, Void, Void, Void, Void> t) {
    return t.toKB();
  }

  private static Eq<String, Void, Sym, Void, Void, Void, Void> eq(
      Term<String, Void, Sym, Void, Void, Void, Void> l,
      Term<String, Void, Sym, Void, Void, Void, Void> r,
      String... vars) {
    Map<String, Chc<String, Void>> ctx = new LinkedHashMap<>();
    for (String x : vars) {
      ctx.put(x, Chc.inLeft(N));
    }
    return new Eq<>(ctx, l, r);
  }

  @SafeVarargs
  private static Collage<String, Void, Sym, Void, Void, Void, Void> collage(
      Eq<String, Void, Sym, Void, Void, Void, Void>... eqs) {
    Collage<String, Void, Sym, Void, Void, Void, Void> col = new CCollage<>();
    col.tys().add(N);
    for (Sym f : List.of(ZERO, ONE, S, PLUS, TIMES)) {
      col.syms().put(f, f.ty);
    }
    col.eqs().addAll(List.of(eqs));
    return col;
  }

  /** s(s(x)) = x, the theory of issue 141. */
  private static KBTheory<
          Chc<String, Void>, Head<String, Void, Sym, Void, Void, Void, Void>, String>
      involutionTheory() {
    return collage(eq(s(s(v("x"))), v("x"), "x")).toKB();
  }

  private static MonoidalFreeDPFixed<String, Void, Sym, Void, Void, Void, Void> involution() {
    return new MonoidalFreeDPFixed<>(involutionTheory());
  }

  /** s(x) = zero: s forgets its argument. */
  private static MonoidalFreeDPFixed<String, Void, Sym, Void, Void, Void, Void> constant() {
    return new MonoidalFreeDPFixed<>(collage(eq(s(v("x")), zero(), "x")).toKB());
  }

  /** s(x) = zero and s(x) = x, so x = zero: N is one value. */
  private static MonoidalFreeDPFixed<String, Void, Sym, Void, Void, Void, Void> oneValue() {
    return new MonoidalFreeDPFixed<>(
        collage(eq(s(v("x")), zero(), "x"), eq(s(v("x")), v("x"), "x")).toKB());
  }

  private static final Map<String, Chc<String, Void>> X_AND_Y =
      Map.of("x", Chc.inLeft(N), "y", Chc.inLeft(N));

  private static final String M = "M";
  private static final String P = "P";
  private static final Sym A = Sym.Sym("a", new Pair<>(List.of(M), N));
  private static final Sym PAIR = Sym.Sym("pair", new Pair<>(List.of(N, N), M));
  private static final Sym B = Sym.Sym("b", new Pair<>(List.of(P), N));
  private static final Sym BOTH = Sym.Sym("both", new Pair<>(List.of(M, M), P));

  private static Term<String, Void, Sym, Void, Void, Void, Void> a(
      Term<String, Void, Sym, Void, Void, Void, Void> t) {
    return Term.Sym(A, List.of(t));
  }

  private static Term<String, Void, Sym, Void, Void, Void, Void> pair(
      Term<String, Void, Sym, Void, Void, Void, Void> l,
      Term<String, Void, Sym, Void, Void, Void, Void> r) {
    return Term.Sym(PAIR, List.of(l, r));
  }

  private static final Map<String, Chc<String, Void>> X_IN_M = Map.of("x", Chc.inLeft(M));
  private static final Map<String, Chc<String, Void>> X_AND_Y_IN_M =
      Map.of("x", Chc.inLeft(M), "y", Chc.inLeft(M));

  /**
   * A second type M and a : M -> N with a(x) = zero and a(x) = one, so zero = one wherever M has a
   * value. M has no term, unless pair : N, N -> M is there.
   */
  private static MonoidalFreeDPFixed<String, Void, Sym, Void, Void, Void, Void> twoTypes(
      boolean withPair) {
    Collage<String, Void, Sym, Void, Void, Void, Void> col = collage();
    col.tys().add(M);
    col.syms().put(A, A.ty);
    if (withPair) {
      col.syms().put(PAIR, PAIR.ty);
    }
    Map<String, Chc<String, Void>> x = new LinkedHashMap<>();
    x.put("x", Chc.inLeft(M));
    col.eqs().add(new Eq<>(x, a(v("x")), zero()));
    col.eqs().add(new Eq<>(x, a(v("x")), one()));
    return new MonoidalFreeDPFixed<>(col.toKB());
  }

  @Nested
  class Admission {

    /** The theories are those of {@link MonoidalFreeDP}: its checks decide. */
    @Test
    void takesTheTheoriesThatTheCurrentClassTakes() {
      assertFalse(involution().toString().isEmpty());
      var binary = collage(eq(plus(v("x"), zero()), v("x"), "x")).toKB();
      String m =
          assertThrows(RuntimeException.class, () -> new MonoidalFreeDPFixed<>(binary))
              .getMessage();
      assertTrue(m.startsWith("Not monoidal: "), m);
      var twoVariables = collage(eq(s(v("x")), s(v("y")), "x", "y")).toKB();
      m =
          assertThrows(RuntimeException.class, () -> new MonoidalFreeDPFixed<>(twoVariables))
              .getMessage();
      assertTrue(m.startsWith("Not monoidal: "), m);
    }
  }

  @Nested
  class Deciding {

    @Test
    void decidesTheUnaryEquations() {
      var dp = involution();
      assertTrue(dp.eq(Map.of(), kb(s(s(s(zero())))), kb(s(zero()))));
      assertFalse(dp.eq(Map.of(), kb(s(zero())), kb(zero())));
    }

    @Test
    void comparesBinarySymbolsArgumentByArgument() {
      var dp = involution();
      assertTrue(dp.eq(Map.of(), kb(plus(s(s(zero())), zero())), kb(plus(zero(), zero()))));
      assertFalse(dp.eq(Map.of(), kb(plus(s(zero()), zero())), kb(plus(zero(), zero()))));
      assertFalse(dp.eq(Map.of(), kb(times(zero(), zero())), kb(plus(zero(), zero()))));
      assertFalse(dp.eq(Map.of(), kb(plus(zero(), one())), kb(plus(one(), zero()))));
      assertTrue(
          dp.eq(
              Map.of(),
              kb(plus(plus(s(s(zero())), one()), zero())),
              kb(plus(plus(zero(), s(s(one()))), s(s(zero()))))));
    }

    /** Issues 66 and 141: s(s(x)) = x proves s(s(plus(zero, zero))) = plus(zero, zero). */
    @Test
    void appliesTheUnaryEquationsOverAFreeSymbol() {
      var dp = involution();
      var p = plus(zero(), zero());
      assertTrue(dp.eq(Map.of(), kb(s(s(p))), kb(p)));
      assertTrue(dp.eq(Map.of(), kb(p), kb(s(s(p)))));
      assertFalse(dp.eq(Map.of(), kb(s(p)), kb(p)));
      assertFalse(dp.eq(Map.of(), kb(s(s(p))), kb(zero())));
    }

    /** Issue 66: the unary prover underneath knows no plus, and is not asked about it. */
    @Test
    void decidesAUnarySymbolOverAFreeOne() {
      var dp = involution();
      var p = plus(zero(), zero());
      assertFalse(dp.eq(Map.of(), kb(s(s(p))), kb(s(p))));
      assertTrue(dp.eq(Map.of(), kb(s(s(s(p)))), kb(s(p))));
      assertTrue(dp.eq(Map.of(), kb(s(plus(s(s(zero())), zero()))), kb(s(p))));
      assertFalse(dp.eq(Map.of(), kb(s(plus(zero(), one()))), kb(s(p))));
      assertFalse(dp.eq(Map.of(), kb(s(times(zero(), zero()))), kb(s(p))));
    }

    @Test
    void takesAnyNumberOfVariables() {
      var dp = involution();
      assertFalse(dp.eq(X_AND_Y, kb(v("x")), kb(v("y"))));
      assertTrue(dp.eq(X_AND_Y, kb(s(s(v("x")))), kb(v("x"))));
      assertTrue(dp.eq(X_AND_Y, kb(plus(v("x"), v("y"))), kb(plus(s(s(v("x"))), v("y")))));
      assertFalse(dp.eq(X_AND_Y, kb(plus(v("x"), v("y"))), kb(plus(v("y"), v("x")))));
      assertTrue(dp.eq(X_AND_Y, kb(s(s(plus(v("x"), v("x"))))), kb(plus(v("x"), v("x")))));
      assertFalse(dp.eq(X_AND_Y, kb(plus(v("x"), v("x"))), kb(plus(v("x"), v("y")))));
    }

    /** A symbol that forgets its argument forgets an application of a free symbol too. */
    @Test
    void seesThatAConstantFunctionForgetsItsArgument() {
      var dp = constant();
      assertTrue(dp.eq(Map.of(), kb(s(plus(zero(), one()))), kb(s(times(one(), zero())))));
      assertTrue(dp.eq(Map.of(), kb(s(plus(zero(), one()))), kb(zero())));
      assertTrue(dp.eq(Map.of(), kb(plus(s(one()), zero())), kb(plus(zero(), zero()))));
      assertFalse(dp.eq(Map.of(), kb(plus(one(), zero())), kb(plus(zero(), zero()))));
      assertFalse(dp.eq(Map.of(), kb(plus(zero(), one())), kb(times(zero(), one()))));
      assertTrue(dp.eq(X_AND_Y, kb(s(v("x"))), kb(s(v("y")))));
      assertFalse(dp.eq(X_AND_Y, kb(v("x")), kb(v("y"))));
    }

    /** Where the equations make a type one value, any two terms of it are equal. */
    @Test
    void equatesAllTermsOfATypeThatIsOneValue() {
      var dp = oneValue();
      assertTrue(dp.eq(Map.of(), kb(one()), kb(zero())));
      assertTrue(dp.eq(Map.of(), kb(plus(zero(), one())), kb(times(one(), one()))));
      assertTrue(dp.eq(Map.of(), kb(plus(zero(), one())), kb(zero())));
      assertTrue(dp.eq(X_AND_Y, kb(v("x")), kb(v("y"))));
    }

    @Test
    void refusesASymbolThatTheTheoryDoesNotHave() {
      var dp = involution();
      Sym minus = Sym.Sym("minus", new Pair<>(List.of(N, N), N));
      String m =
          assertThrows(
                  RuntimeException.class,
                  () ->
                      dp.eq(
                          Map.of(),
                          kb(Term.Sym(minus, List.of(zero(), zero()))),
                          kb(plus(zero(), zero()))))
              .getMessage();
      assertTrue(m.contains("minus"), m);
    }
  }

  /** A type may have no term. An equation in a variable of it then holds only where it has one. */
  @Nested
  class TypesWithoutATerm {

    @Test
    void keepsWhatAVariableGivesToItsOwnQuestion() {
      var dp = twoTypes(false);
      assertFalse(dp.eq(Map.of(), kb(zero()), kb(one())));
      assertTrue(dp.eq(X_IN_M, kb(zero()), kb(one())));
      assertTrue(dp.eq(X_IN_M, kb(plus(a(v("x")), zero())), kb(plus(one(), zero()))));
      assertTrue(dp.eq(X_IN_M, kb(plus(zero(), zero())), kb(plus(one(), zero()))));
      assertFalse(dp.eq(X_IN_M, kb(plus(zero(), zero())), kb(times(one(), zero()))));
      assertFalse(dp.eq(Map.of(), kb(zero()), kb(one())));
      assertFalse(dp.eq(Map.of(), kb(plus(zero(), zero())), kb(plus(one(), zero()))));
      assertFalse(dp.eq(X_AND_Y, kb(plus(zero(), v("x"))), kb(plus(one(), v("x")))));
    }

    @Test
    void takesTwoVariablesOfSuchAType() {
      var dp = twoTypes(false);
      assertTrue(dp.eq(X_AND_Y_IN_M, kb(a(v("x"))), kb(a(v("y")))));
      assertFalse(dp.eq(X_AND_Y_IN_M, kb(v("x")), kb(v("y"))));
      assertTrue(dp.eq(X_AND_Y_IN_M, kb(zero()), kb(one())));
      assertFalse(dp.eq(Map.of(), kb(zero()), kb(one())));
    }

    /** M has the term pair(zero, zero), which the unary prover could not know. */
    @Test
    void knowsATypeThatHasATermOnlyThroughAFreeSymbol() {
      var dp = twoTypes(true);
      assertTrue(dp.eq(Map.of(), kb(zero()), kb(one())));
      assertTrue(dp.eq(Map.of(), kb(a(pair(zero(), one()))), kb(zero())));
      assertFalse(dp.eq(Map.of(), kb(pair(zero(), s(zero()))), kb(pair(zero(), zero()))));
      assertTrue(dp.eq(X_IN_M, kb(a(v("x"))), kb(zero())));
      assertFalse(dp.eq(X_IN_M, kb(v("x")), kb(pair(zero(), zero()))));
    }

    /** From x of type M, both(x, x) is a term of type P, and b(p) = zero, b(p) = one for p of P. */
    @Test
    void seesWhatAVariableReachesThroughAFreeSymbol() {
      Collage<String, Void, Sym, Void, Void, Void, Void> col = collage();
      col.tys().add(M);
      col.tys().add(P);
      col.syms().put(B, B.ty);
      col.syms().put(BOTH, BOTH.ty);
      Map<String, Chc<String, Void>> p = new LinkedHashMap<>();
      p.put("p", Chc.inLeft(P));
      col.eqs().add(new Eq<>(p, Term.Sym(B, List.of(v("p"))), zero()));
      col.eqs().add(new Eq<>(p, Term.Sym(B, List.of(v("p"))), one()));
      var dp = new MonoidalFreeDPFixed<>(col.toKB());
      assertFalse(dp.eq(Map.of(), kb(zero()), kb(one())));
      assertTrue(dp.eq(X_IN_M, kb(zero()), kb(one())));
      assertFalse(dp.eq(X_AND_Y, kb(zero()), kb(one())));
      assertFalse(dp.eq(Map.of(), kb(zero()), kb(one())));
    }

    @Test
    void learnsThatATypeHasATermWhenAConstantOfItIsAdded() {
      var dp = twoTypes(false);
      assertFalse(dp.eq(X_AND_Y, kb(plus(zero(), v("x"))), kb(plus(one(), v("x")))));
      assertTrue(dp.eq(X_AND_Y_IN_M, kb(plus(zero(), zero())), kb(plus(one(), zero()))));
      Sym m = Sym.Sym("m", new Pair<>(List.of(), M));
      dp.add(Head.SymHead(m), Chc.inLeft(M));
      Term<String, Void, Sym, Void, Void, Void, Void> t = Term.Sym(m, List.of());
      assertTrue(dp.eq(Map.of(), kb(zero()), kb(one())));
      assertTrue(dp.eq(Map.of(), kb(a(t)), kb(zero())));
      assertTrue(dp.eq(X_AND_Y, kb(plus(zero(), v("x"))), kb(plus(one(), v("x")))));
      assertFalse(dp.eq(X_AND_Y_IN_M, kb(plus(v("x"), zero())), kb(plus(t, zero()))));
    }
  }

  @Nested
  class Signature {

    @Test
    void takesNewConstants() {
      var dp = involution();
      Sym two = Sym.Sym("two", new Pair<>(List.of(), N));
      Head<String, Void, Sym, Void, Void, Void, Void> head = Head.SymHead(two);
      dp.add(head, Chc.inLeft(N));
      assertEquals(new Pair<>(List.of(), Chc.inLeft(N)), dp.kb.syms.get(head));
      Term<String, Void, Sym, Void, Void, Void, Void> t = Term.Sym(two, List.of());
      assertTrue(dp.eq(Map.of(), kb(s(s(t))), kb(t)));
      assertTrue(dp.eq(Map.of(), kb(s(s(plus(t, zero())))), kb(plus(t, zero()))));
      assertFalse(dp.eq(Map.of(), kb(plus(t, zero())), kb(plus(zero(), zero()))));
    }

    @Test
    void describesItselfByTheUnaryProver() {
      var dp = involution();
      assertFalse(dp.supportsTrivialityCheck());
      assertFalse(dp.toString().isEmpty());
      assertTrue(involutionTheory().syms.containsKey(Head.SymHead(PLUS)));
    }
  }

  /** The same theory, s(s(x)) = x, given to the two classes, and the same questions put to both. */
  @Nested
  class BesideTheCurrentClass {

    private final MonoidalFreeDP<String, Void, Sym, Void, Void, Void, Void> current =
        new MonoidalFreeDP<>(involutionTheory());
    private final MonoidalFreeDPFixed<String, Void, Sym, Void, Void, Void, Void> fixed =
        involution();

    /** Issue 141: the current class answers false where one side alone is a free symbol's. */
    @Test
    void provesTheEqualityOfIssue141() {
      var p = plus(zero(), zero());
      assertFalse(current.eq(Map.of(), kb(s(s(p))), kb(p)));
      assertTrue(fixed.eq(Map.of(), kb(s(s(p))), kb(p)));
      assertFalse(fixed.eq(Map.of(), kb(s(p)), kb(p)));
    }

    /** Issue 66: the current class hands plus to the unary prover, which does not know it. */
    @Test
    void decidesAUnarySymbolOverAFreeOneWhereTheCurrentClassStops() {
      var p = plus(zero(), zero());
      assertThrows(RuntimeException.class, () -> current.eq(Map.of(), kb(s(s(s(p)))), kb(s(p))));
      assertTrue(fixed.eq(Map.of(), kb(s(s(s(p)))), kb(s(p))));
    }

    @Test
    void takesTwoVariablesWhereTheCurrentClassStops() {
      assertThrows(RuntimeException.class, () -> current.eq(X_AND_Y, kb(s(s(v("x")))), kb(v("x"))));
      assertTrue(fixed.eq(X_AND_Y, kb(s(s(v("x")))), kb(v("x"))));
    }

    /** Unary questions, and two applications of one free symbol to unary terms: both decide. */
    @Test
    void agreesWithTheCurrentClassWhereItIsRight() {
      List<Term<String, Void, Sym, Void, Void, Void, Void>> unary =
          List.of(zero(), one(), s(zero()), s(s(zero())), s(one()), s(s(s(one()))));
      for (var l : unary) {
        for (var r : unary) {
          assertEquals(
              current.eq(Map.of(), kb(l), kb(r)), fixed.eq(Map.of(), kb(l), kb(r)), l + " = " + r);
          for (var l2 : unary) {
            var left = plus(l, l2);
            var right = plus(r, zero());
            assertEquals(
                current.eq(Map.of(), kb(left), kb(right)),
                fixed.eq(Map.of(), kb(left), kb(right)),
                left + " = " + right);
          }
        }
      }
    }
  }

  /** Each of the two provers as CQL uses it, by the options prover and second_prover. */
  @Nested
  class ThroughCql {

    private static final String ISSUE_141 =
        """
        typeside T = literal {
          types N
          constants zero : N
          functions s : N -> N  plus : N, N -> N
          equations forall x. s(s(x)) = x
        }
        schema S = literal : T { entities E attributes a : E -> N }
        schema S2 = literal : T { entities R attributes v : R -> N }
        instance I = literal : S {
          generators e1 e2 : E
          equations e1.a = s(s(plus(zero, zero)))  e2.a = s(plus(zero, zero))
        }
        query Q = literal : S -> S2 {
          entity R -> { from e : E where e.a = plus(zero, zero) attributes v -> e.a }
        }
        instance J = eval Q I
        """;

    /** A type side that computes plus and neg in Java, and a schema with two unary equations. */
    private static final String JAVA =
        """
        typeside Ty = literal {
          external_types nat -> "java.lang.Integer"
          external_parsers nat -> "parseInt"
          external_functions
            plus : nat, nat -> nat = "(x, y) => x + y"
            neg : nat -> nat = "x => 0 - x"
        }
        schema S = literal : Ty {
          entities E
          foreign_keys twin : E -> E
          path_equations E.twin.twin = E
          attributes a b : E -> nat
          observation_equations forall e. b(twin(e)) = b(e)
        }
        """;

    private static final String JAVA_ROWS =
        """
        schema P = literal : Ty { entities Pair attributes l r : Pair -> nat }
        instance I = literal : S {
          generators e1 e2 e3 e4 e5 : E
          equations
            twin(e1) = e2  twin(e3) = e3  twin(e4) = e4  twin(e5) = e5
            a(e1) = a(e2)
            a(e3) = 5  b(e3) = 7
            a(e4) = 7  b(e4) = 5
            a(e5) = 0  b(e5) = 0
        }
        query Q = literal : S -> P {
          entity Pair -> { from x : E y : E where %s attributes l -> a(x) r -> a(y) }
        }
        instance J = eval Q I
        """;

    private static final String JAVA_QUERY =
        """
        schema T = literal : Ty {
          entities F
          attributes c d : F -> nat
          observation_equations forall f. c(f) = d(f)
        }
        query Q = literal : S -> T {
          entity F -> { from x : E attributes c -> %s d -> %s }
        }
        """;

    private CqlMultiDriver run(String program) throws Exception {
      CqlMultiDriver d =
          new CqlMultiDriver(CqlParserFactory.getParser().parseProgram(program), null);
      d.start();
      return d;
    }

    /** The rows of J, or -1 with the error printed if the program stopped. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private int rows(String program) throws Exception {
      CqlMultiDriver d = run(program);
      assertNull(d.env.exn, () -> String.valueOf(d.env.exn));
      Instance j = (Instance) d.env.defs.insts.get("J");
      int n = 0;
      for (Object en : j.schema().ens) {
        n += j.algebra().size(en);
      }
      return n;
    }

    @Test
    void isTheProverNamedMonoidalFixed() {
      var col = collage(eq(s(s(v("x"))), v("x"), "x"));
      CqlOptions fixed = new CqlOptions(ops(), CqlOption.prover, ProverName.monoidal_fixed);
      CqlJs<String, Sym> js = new CqlJs<>(fixed, col.syms(), Map.of(), Map.of(), Map.of());
      var dp = CqlProver.createTypeSide(fixed, col, js);
      assertTrue(dp.toStringProver().contains(MonoidalFreeDPFixed.class.getName()));
      var p = plus(zero(), zero());
      assertTrue(dp.eq(Map.of(), s(s(p)), p));
      for (ProverName name : List.of(ProverName.monoidal, ProverName.auto)) {
        CqlOptions o = new CqlOptions(ops(), CqlOption.prover, name);
        var current = CqlProver.createTypeSide(o, col, js);
        assertTrue(current.toStringProver().contains(MonoidalFreeDP.class.getName() + "\n"));
        assertFalse(current.eq(Map.of(), s(s(p)), p));
      }
    }

    /** The script of issue 141: e1's value is plus(zero, zero), and the query asks for that. */
    @Test
    void returnsTheRowOfIssue141() throws Exception {
      assertEquals(0, rows(ISSUE_141));
      assertEquals(0, rows("options second_prover = monoidal\n" + ISSUE_141));
      assertEquals(1, rows("options second_prover = monoidal_fixed\n" + ISSUE_141));
      assertEquals(
          1, rows("options prover = monoidal_fixed second_prover = monoidal_fixed\n" + ISSUE_141));
    }

    /**
     * To a prover a function that the type side computes in Java is a symbol without equations. The
     * rows with equal values, by the schema's equations or by what Java computes: e1 and e2, e3 and
     * e4 (5 + 7 and 7 + 5), and e5 (0 + 0).
     */
    @Test
    void decidesTheValuesOfAJavaTypeSide() throws Exception {
      String fixed = "options second_prover = monoidal_fixed\n" + JAVA;
      String both = "plus(a(x), b(x)) = plus(a(y), b(y))";
      String over = "neg(plus(a(x), b(x))) = neg(plus(a(y), b(y)))";
      String against = "neg(plus(a(x), b(x))) = plus(a(y), b(y))";
      String attribute = "a(x) = plus(a(y), b(y))";
      assertEquals(9, rows(fixed + JAVA_ROWS.formatted(both)));
      assertEquals(9, rows(fixed + JAVA_ROWS.formatted(over)));
      assertEquals(1, rows(fixed + JAVA_ROWS.formatted(against)));
      assertEquals(1, rows(fixed + JAVA_ROWS.formatted(attribute)));
      // CQL's own choice for these values is not a monoidal prover, and gives the same rows.
      assertEquals(9, rows(JAVA + JAVA_ROWS.formatted(over)));
      assertEquals(1, rows(JAVA + JAVA_ROWS.formatted(against)));
    }

    /**
     * A query into a schema with the equation c = d is accepted only if the source schema proves
     * the two terms it gives for c and d equal on every row.
     */
    @Test
    void decidesASchemaOverAJavaTypeSide() throws Exception {
      String fixed = "options prover = monoidal_fixed\n" + JAVA;
      String c = "neg(plus(a(x), b(x)))";
      assertNull(
          run(fixed + JAVA_QUERY.formatted(c, "neg(plus(a(twin(twin(x))), b(twin(x))))")).env.exn);
      Throwable swapped = run(fixed + JAVA_QUERY.formatted(c, "neg(plus(b(x), a(x)))")).env.exn;
      assertTrue(String.valueOf(swapped).contains("not provable"), String.valueOf(swapped));
      Throwable bare = run(fixed + JAVA_QUERY.formatted("a(x)", "plus(a(x), b(x))")).env.exn;
      assertTrue(String.valueOf(bare).contains("not provable"), String.valueOf(bare));
    }
  }
}
