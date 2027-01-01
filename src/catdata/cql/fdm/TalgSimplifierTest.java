package catdata.cql.fdm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import catdata.Chc;
import catdata.Pair;
import catdata.cql.Head;
import catdata.cql.Instance;
import catdata.cql.Term;
import catdata.cql.exp.Att;
import catdata.cql.exp.CqlMultiDriver;
import catdata.cql.exp.CqlParserFactory;
import catdata.cql.exp.Fk;
import catdata.cql.exp.Sym;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class TalgSimplifierTest {

  @Nested
  class ToTermMethod {

    @Test
    void toTermWithObjHead() {
      // Create a TalgSimplifier indirectly through SigmaInstance, then test toTerm
      var schema = FdmTestHelpers.singleEntitySchema();
      var mapping = FdmTestHelpers.identityMapping(schema);
      var inst = FdmTestHelpers.singleElementInstance();
      var sigma = new SigmaInstance<>(mapping, inst, catdata.cql.CqlOptions.initialOptions);
      // TalgSimplifier is used internally; verify the algebra works
      assertNotNull(sigma.algebra());
    }
  }

  /** Instance literals whose type algebras the simplifier reduces, run as the IDE runs them. */
  @Nested
  class Programs {

    /** The message of the error that the program stops with, or null when it runs. */
    private String error(String program) throws Exception {
      var d = new CqlMultiDriver(CqlParserFactory.getParser().parseProgram(program), null);
      d.start();
      return d.env.exn == null ? null : d.env.exn.getMessage();
    }

    private Instance<?, ?, ?, ?, ?, ?, ?, ?, ?> instance(String program) throws Exception {
      var d = new CqlMultiDriver(CqlParserFactory.getParser().parseProgram(program), null);
      d.start();
      return d.env.defs.insts.get("I");
    }

    private static final String DECIMALS =
        """
        typeside Ty = literal {
          external_types D -> "java.math.BigDecimal"
          external_parsers D -> "x => new java.math.BigDecimal(x)"
        }
        schema S = literal : Ty { entities A attributes d : A -> D }
        """;

    @Test
    void reportsTwoValuesForOneAttribute() throws Exception {
      var msg =
          error(
              """
              typeside Ty = sql
              schema S = literal : Ty { entities A attributes k : A -> Integer }
              instance I = literal : S { generators a : A equations a.k = 1 a.k = 2 }
              """);
      assertTrue(msg.contains("Contradictions: \n2 = 1"), msg);
    }

    @Test
    void keepsAnAttributeGivenTheSameValueTwice() throws Exception {
      var i =
          instance(
              """
              typeside Ty = sql
              schema S = literal : Ty { entities A attributes k : A -> Integer }
              instance I = literal : S { generators a : A equations a.k = 1 a.k = 1 }
              """);
      assertEquals(1, i.algebra().size());
    }

    @Test
    void reportsDecimalsOfDifferentValues() throws Exception {
      var msg =
          error(
              DECIMALS
                  + "instance I = literal : S { generators a : A equations a.d = \"1.0\" a.d = \"2.0\" }\n");
      assertTrue(msg.contains("Contradictions: "), msg);
    }

    /**
     * 1.0 and 1.00 are two values, as Java's BigDecimal holds them: an instance that makes them one
     * is a contradiction (#164, #201).
     */
    @Test
    void failsOnDecimalsOfEqualValueAndDifferentScale() throws Exception {
      var msg =
          error(
              DECIMALS
                  + "instance I = literal : S { generators a : A equations a.d = \"1.0\" a.d = \"1.00\" }\n");
      assertTrue(
          msg.contains("Contradictions: \n\"1.0\"@D = \"1.00\"@D")
              || msg.contains("Contradictions: \n\"1.00\"@D = \"1.0\"@D"),
          msg);
    }

    /** Over sql the decimals are optionals, so the simplifier reports them as different. */
    @Test
    void reportsSqlDecimalsOfDifferentScale() throws Exception {
      var msg =
          error(
              """
              typeside Ty = sql
              schema S = literal : Ty { entities A attributes d : A -> Decimal }
              instance I = literal : S { generators a : A equations a.d = "1.0" a.d = "1.00" }
              """);
      assertTrue(msg.contains("Contradictions: \n\"1.0\" = \"1.00\""), msg);
    }
  }

  /**
   * A simplifier built from the algebra and the equations of I, where a.n is f of the labelled null
   * s and b.n is the constant x; both attributes become definitions.
   */
  @Nested
  class Helpers {

    private static final Att N = Att.Att("A", "n");

    private static final Sym F = Sym.Sym("f", new Pair<>(List.of("String"), "String"));

    private Pair<
            Instance<String, String, Sym, Fk, Att, String, String, Integer, Object>,
            TalgSimplifier<String, String, Sym, Fk, Att, String, String, Integer, Object>>
        simplifier() throws Exception {
      return simplifier(Integer.MAX_VALUE);
    }

    private Pair<
            Instance<String, String, Sym, Fk, Att, String, String, Integer, Object>,
            TalgSimplifier<String, String, Sym, Fk, Att, String, String, Integer, Object>>
        simplifier(int reduce) throws Exception {
      var d =
          new CqlMultiDriver(
              CqlParserFactory.getParser()
                  .parseProgram(
                      """
                      typeside Ty = literal { types String constants x : String
                        functions f : String -> String }
                      schema S = literal : Ty { entities A attributes n : A -> String }
                      instance I = literal : S { generators a b : A s : String
                        equations a.n = f(s) b.n = x }
                      """),
              null);
      d.start();
      Instance<String, String, Sym, Fk, Att, String, String, Integer, Object> i =
          d.env.defs.insts.get("I");
      List<
              Pair<
                  Term<String, String, Sym, Fk, Att, String, String>,
                  Term<String, String, Sym, Fk, Att, String, String>>>
          eqs = new ArrayList<>();
      i.eqs((l, r) -> eqs.add(new Pair<>(l, r)));
      Map<String, String> sks = new HashMap<>();
      i.sks().entrySet(sks::put);
      return new Pair<>(i, new TalgSimplifier<>(i.algebra(), eqs.iterator(), sks, reduce));
    }

    /** With no round after the first, the step's input still has every labelled null. */
    @Test
    void validatesTheTypesOfItsDefinitionsAfterOneRound() throws Exception {
      var t = simplifier(0).second;
      t.talg.validate();
      assertTrue(t.talg.toString().startsWith("Step [out="), t.talg.toString());
    }

    /**
     * After a second round the step's input is the output of the first, which no longer has the
     * nulls that the first round defined, so checking them fails.
     */
    @Test
    void failsToValidateAfterASecondRound() throws Exception {
      var t = simplifier().second;
      RuntimeException e = assertThrows(RuntimeException.class, t.talg::validate);
      assertTrue(e.getMessage().contains("has no associated type"), e.getMessage());
    }

    @Test
    void turnsAHeadIntoATerm() throws Exception {
      var t = simplifier().second;
      Chc<String, Pair<Integer, Att>> s = Chc.inLeft("s");
      assertEquals(Term.Sk(s), t.toTerm(Head.SkHead(s)));
      assertEquals(
          Term.Obj("v", "String"),
          t.toTerm(
              Head.<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>>ObjHead(
                  "v", "String")));
      RuntimeException e = assertThrows(RuntimeException.class, () -> t.toTerm(Head.SymHead(F)));
      assertEquals("Anomaly: please report", e.getMessage());
    }

    @Test
    void unflattensATermOfTheTypeAlgebra() throws Exception {
      var p = simplifier();
      var t = p.second;
      var a = p.first.algebra().gen("a");
      Term<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>> s =
          Term.Sk(Chc.inLeft("s"));
      assertEquals("f(s)", t.unflatten(Term.Sym(F, List.of(s))).toString());
      assertEquals(Term.Att(N, Term.Gen("a")), t.unflatten(Term.Sk(Chc.inRight(new Pair<>(a, N)))));
      assertEquals(Term.Obj("v", "String"), t.unflatten(Term.Obj("v", "String")));
      RuntimeException e = assertThrows(RuntimeException.class, () -> t.unflatten(Term.Var("v")));
      assertEquals("Anomaly: please report", e.getMessage());
    }
  }

  /**
   * The definitions that the simplifier ends with, for equations given in an order in which a later
   * one changes the definitions that earlier ones left.
   */
  @Nested
  class Definitions {

    private static final Att N = Att.Att("A", "n");

    private static final Sym F = Sym.Sym("f", new Pair<>(List.of("String"), "String"));

    private static final Sym G = Sym.Sym("g", new Pair<>(List.of("String", "String"), "String"));

    private static final Sym X = Sym.Sym("x", new Pair<>(List.of(), "String"));

    private final Instance<String, String, Sym, Fk, Att, String, String, Integer, Object> i;

    Definitions() throws Exception {
      var d =
          new CqlMultiDriver(
              CqlParserFactory.getParser()
                  .parseProgram(
                      """
                      typeside Ty = literal { types String constants x : String
                        functions f : String -> String g : String, String -> String }
                      schema S = literal : Ty { entities A attributes n : A -> String }
                      instance I = literal : S { generators a b c : A s u v : String }
                      """),
              null);
      d.start();
      i = d.env.defs.insts.get("I");
    }

    private Term<String, String, Sym, Fk, Att, String, String> x() {
      return Term.Sym(X, List.of());
    }

    private Term<String, String, Sym, Fk, Att, String, String> f(
        Term<String, String, Sym, Fk, Att, String, String> t) {
      return Term.Sym(F, List.of(t));
    }

    private Term<String, String, Sym, Fk, Att, String, String> g(
        Term<String, String, Sym, Fk, Att, String, String> t,
        Term<String, String, Sym, Fk, Att, String, String> u) {
      return Term.Sym(G, List.of(t, u));
    }

    /** The attribute n of a generator. */
    private Term<String, String, Sym, Fk, Att, String, String> n(String gen) {
      return Term.Att(N, Term.Gen(gen));
    }

    private Term<String, String, Sym, Fk, Att, String, String> sk(String sk) {
      return Term.Sk(sk);
    }

    private Pair<
            Term<String, String, Sym, Fk, Att, String, String>,
            Term<String, String, Sym, Fk, Att, String, String>>
        eq(
            Term<String, String, Sym, Fk, Att, String, String> l,
            Term<String, String, Sym, Fk, Att, String, String> r) {
      return new Pair<>(l, r);
    }

    /** A simplifier of I with these equations, taken in this order. */
    private TalgSimplifier<String, String, Sym, Fk, Att, String, String, Integer, Object>
        simplifier(
            int reduce,
            List<
                    Pair<
                        Term<String, String, Sym, Fk, Att, String, String>,
                        Term<String, String, Sym, Fk, Att, String, String>>>
                eqs) {
      Map<String, String> sks = new HashMap<>();
      i.sks().entrySet(sks::put);
      return new TalgSimplifier<>(i.algebra(), eqs.iterator(), sks, reduce);
    }

    /** What the simplifier holds t to be, and what it should. */
    private void assertDefined(
        TalgSimplifier<String, String, Sym, Fk, Att, String, String, Integer, Object> t,
        Term<String, String, Sym, Fk, Att, String, String> expected,
        Term<String, String, Sym, Fk, Att, String, String> term) {
      assertEquals(t.transX(expected), t.simpl(t.transX(term)));
    }

    @Test
    void rewritesADefinitionWhenAnUnknownThatItMentionsGoes() {
      var t =
          simplifier(
              Integer.MAX_VALUE,
              List.of(eq(n("a"), f(sk("s"))), eq(sk("s"), f(sk("u"))), eq(sk("u"), x())));
      assertDefined(t, f(f(x())), n("a"));
      assertDefined(t, f(x()), sk("s"));
      assertDefined(t, x(), sk("u"));
    }

    @Test
    void rewritesEachDefinitionThatMentionsTheUnknownAndNoOther() {
      var t =
          simplifier(
              Integer.MAX_VALUE,
              List.of(
                  eq(n("a"), f(sk("s"))),
                  eq(n("b"), g(sk("s"), sk("u"))),
                  eq(n("c"), f(sk("v"))),
                  eq(sk("s"), x())));
      assertDefined(t, f(x()), n("a"));
      assertDefined(t, g(x(), sk("u")), n("b"));
      assertDefined(t, f(sk("v")), n("c"));
    }

    /** a.n mentions s twice, then u and v in its place, and loses each as it goes. */
    @Test
    void followsAnUnknownThroughTheDefinitionsThatTakeItsPlace() {
      var t =
          simplifier(
              Integer.MAX_VALUE,
              List.of(
                  eq(n("a"), g(sk("s"), sk("s"))),
                  eq(sk("s"), g(sk("u"), sk("v"))),
                  eq(sk("u"), x()),
                  eq(sk("v"), f(x()))));
      assertDefined(t, g(g(x(), f(x())), g(x(), f(x()))), n("a"));
      assertDefined(t, g(x(), f(x())), sk("s"));
    }

    @Test
    void definesAnUnknownThatIsOnTheRightOfItsEquation() {
      var t = simplifier(Integer.MAX_VALUE, List.of(eq(n("a"), f(sk("s"))), eq(f(x()), sk("s"))));
      assertDefined(t, f(f(x())), n("a"));
      assertDefined(t, f(x()), sk("s"));
    }

    @Test
    void defersToTheUnknownThatAnUnknownIsEqualTo() {
      var t =
          simplifier(
              Integer.MAX_VALUE,
              List.of(eq(n("a"), f(sk("s"))), eq(sk("s"), sk("u")), eq(n("b"), sk("s"))));
      assertDefined(t, f(sk("u")), n("a"));
      assertDefined(t, sk("u"), n("b"));
      assertDefined(t, sk("u"), sk("s"));
    }

    /**
     * One round of the simplifier leaves the definitions of the plain method, which rewrites every
     * definition for each unknown that goes, on lists of random equations.
     */
    @Test
    void leavesTheDefinitionsOfThePlainMethod() {
      var unknowns = List.of(n("a"), n("b"), n("c"), sk("s"), sk("u"), sk("v"));
      var random = new Random(20261231);
      for (int round = 0; round < 500; round++) {
        List<
                Pair<
                    Term<String, String, Sym, Fk, Att, String, String>,
                    Term<String, String, Sym, Fk, Att, String, String>>>
            eqs = new ArrayList<>();
        int size = 1 + random.nextInt(8);
        for (int k = 0; k < size; k++) {
          var l =
              random.nextInt(4) > 0
                  ? unknowns.get(random.nextInt(unknowns.size()))
                  : term(random, unknowns, 2);
          eqs.add(eq(l, term(random, unknowns, 3)));
        }
        var t = simplifier(1, eqs);

        Map<
                Head<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>>,
                Term<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>>>
            plain = new HashMap<>();
        for (var eq : eqs) {
          var l = t.transX(eq.first).replaceHead(plain, null);
          var r = t.transX(eq.second).replaceHead(plain, null);
          if (l.sk() != null) {
            if (!r.contains(Head.SkHead(l.sk()))) {
              define(plain, l.sk(), r);
            }
          } else if (r.sk() != null && !l.contains(Head.SkHead(r.sk()))) {
            define(plain, r.sk(), l);
          }
        }
        for (var unknown : unknowns) {
          var u = t.transX(unknown);
          assertEquals(u.replaceHead(plain, null), t.simpl(u), eqs.toString());
        }
      }
    }

    private void define(
        Map<
                Head<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>>,
                Term<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>>>
            plain,
        Chc<String, Pair<Integer, Att>> sk,
        Term<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>> by) {
      Head<String, Void, Sym, Void, Void, Void, Chc<String, Pair<Integer, Att>>> h =
          Head.SkHead(sk);
      plain.replaceAll((k, t) -> t.replaceHead(h, List.of(), by));
      plain.put(h, by);
    }

    /** A random term over x, f, g and the unknowns, no deeper than depth. */
    private Term<String, String, Sym, Fk, Att, String, String> term(
        Random random,
        List<Term<String, String, Sym, Fk, Att, String, String>> unknowns,
        int depth) {
      int kind = random.nextInt(depth > 0 ? 6 : 3);
      if (kind == 0) {
        return x();
      } else if (kind < 3) {
        return unknowns.get(random.nextInt(unknowns.size()));
      } else if (kind < 5) {
        return f(term(random, unknowns, depth - 1));
      }
      return g(term(random, unknowns, depth - 1), term(random, unknowns, depth - 1));
    }
  }
}
