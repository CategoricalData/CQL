package catdata.cql.fdm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import catdata.Chc;
import catdata.Pair;
import catdata.cql.Collage;
import catdata.cql.Collage.CCollage;
import catdata.cql.CqlOptions;
import catdata.cql.CqlProver;
import catdata.cql.CqlProver.ProverName;
import catdata.cql.DP;
import catdata.cql.Instance;
import catdata.cql.Kind;
import catdata.cql.Term;
import catdata.cql.exp.Att;
import catdata.cql.exp.CqlMultiDriver;
import catdata.cql.exp.CqlParserFactory;
import catdata.cql.exp.Fk;
import catdata.cql.exp.Sym;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class InitialAlgebraTest {

  @Nested
  class ViaSigmaInstance {

    @Test
    void initialAlgebraCreatedBySigma() {
      var schema = FdmTestHelpers.singleEntitySchema();
      var mapping = FdmTestHelpers.identityMapping(schema);
      var inst = FdmTestHelpers.singleElementInstance();
      var sigma = new SigmaInstance<>(mapping, inst, CqlOptions.initialOptions);
      // SigmaInstance internally creates an InitialAlgebra
      assertNotNull(sigma.algebra());
      assertTrue(sigma.algebra().size("E") > 0);
    }
  }

  private static CqlMultiDriver run(String program) throws Exception {
    var d = new CqlMultiDriver(CqlParserFactory.getParser().parseProgram(program), null);
    d.start();
    return d;
  }

  private static String error(CqlMultiDriver d) {
    return d.env.exn == null ? "" : d.env.exn.getMessage();
  }

  private static Instance<String, String, Sym, Fk, Att, String, String, Integer, Object> instance(
      CqlMultiDriver d) {
    return d.env.defs.insts.get("I");
  }

  /**
   * I proves tt = ff, which the typeside does not. The typeside has an equation of its own, which
   * is what sends {@code fast_consistency_check = false} to a branch that checks nothing.
   */
  @Nested
  class Consistency {

    private static final String TYPESIDE =
        """
        typeside Ty = literal { types Bool constants tt ff : Bool functions not : Bool -> Bool
          equations not(not(tt)) = tt options prover = completion }
        """;

    private static final String REST =
        """
        schema S = literal : Ty { entities A attributes n : A -> Bool }
        instance I = literal : S { generators a : A equations a.n = tt a.n = ff }
        """;

    private static final String SLOW = "options fast_consistency_check = false\n";

    @Test
    void rejectsATypeAlgebraThatEquatesTwoConstants() throws Exception {
      var msg = error(run(TYPESIDE + REST));
      assertTrue(msg.contains("Not necessarily conservative over the typeside"), msg);
    }

    @Test
    void acceptsItWithTheSlowCheck() throws Exception {
      var d = run(SLOW + TYPESIDE + REST);
      assertEquals("", error(d));
      var alg = instance(d).algebra();
      assertEquals(2, alg.talg().eqsNoDefns().size());
      assertTrue(alg.hasFreeTypeAlgebra());
    }

    @Test
    void reportsItConsistentWithTheSlowCheck() throws Exception {
      var program =
          TYPESIDE
              + REST.replace("a.n = ff }", "a.n = ff options require_consistency = false }")
              + "command c = assert_consistent I\n";
      assertTrue(error(run(program)).startsWith("Not necessarily consistent: type algebra is"));
      var d = run(SLOW + program);
      assertEquals("", error(d));
      assertEquals("Consistent", d.env.defs.get("c", Kind.PRAGMA).toString());
    }

    @Test
    void checksATypesideWithoutEquationsEitherWay() throws Exception {
      var typeside = "typeside Ty = literal { types Bool constants tt ff : Bool }\n";
      var msg = error(run(SLOW + typeside + REST));
      assertTrue(msg.contains("Not necessarily conservative over the typeside"), msg);
    }
  }

  /** a has the value x for n, and s is a labelled null for b's. */
  @Nested
  class Accessors {

    private static final String PROGRAM =
        """
        typeside Ty = literal { types String constants x : String }
        schema S = literal : Ty { entities A attributes n : A -> String }
        instance I = literal : S { generators a b : A s : String equations a.n = x b.n = s }
        """;

    private static final Att N = Att.Att("A", "n");

    @Test
    void printsANullByItsNameAndAnAttributeByItsRow() throws Exception {
      var alg = instance(run(PROGRAM)).algebra();
      assertEquals("s", alg.printY("String", Chc.inLeft("s")));
      var a = alg.gen("a");
      assertEquals("a.n", alg.printY("String", Chc.inRight(new Pair<>(a, N))));
      assertFalse(alg.talgToString().isEmpty());
    }

    @Test
    void decidesOnlyGroundEquations() throws Exception {
      var dp = instance(run(PROGRAM)).dp();
      Term<String, String, Sym, Fk, Att, String, String> a = Term.Gen("a");
      assertTrue(dp.eq(null, a, a));
      RuntimeException e =
          assertThrows(
              RuntimeException.class, () -> dp.eq(Map.of("v", Chc.inRight("A")), a, Term.Var("v")));
      assertEquals("Cannot answer a non-ground equation", e.getMessage());
    }

    @Test
    void refusesACyclicSchemaWithoutEquations() throws Exception {
      var msg =
          error(
              run(
                  """
                  typeside Ty = literal { types String }
                  schema S = literal : Ty { entities A foreign_keys f : A -> A }
                  instance I = literal : S { generators a : A }
                  """));
      assertTrue(
          msg.contains(
              "An instance with a cyclic schema, generators, and no equations may diverge."),
          msg);
    }

    /** The constructor that EgglogProver uses, given the instance's own decision procedure. */
    @Test
    void buildsTheSameRowsFromAGivenDecisionProcedure() throws Exception {
      var i = instance(run(PROGRAM));
      Collage<String, String, Sym, Fk, Att, String, String> col = new CCollage<>(i.collage());
      var alg =
          new InitialAlgebra<>(
              CqlOptions.initialOptions,
              i.schema(),
              col,
              z -> z,
              (t, s) -> s,
              i.dp(),
              ProverName.auto);
      assertEquals(i.algebra().size("A"), alg.size("A"));
      assertEquals("a.n", alg.printY("String", Chc.inRight(new Pair<>(alg.gen("a"), N))));
      assertEquals("x", alg.att(N, alg.gen("a")).toString());
    }
  }

  /** a1.f and a2.f are one row, a3.f is b1, and g leads from a1.f to b1 and on to b2. */
  @Nested
  class Rows {

    private static final String PROGRAM =
        """
        typeside Ty = literal { types String }
        schema S = literal : Ty { entities A B foreign_keys f : A -> B g : B -> B }
        instance I = literal : S { generators a1 a2 a3 a4 : A b1 b2 b3 : B
          equations a1.f = a2.f a1.f.g = b1 a3.f = b1 b1.g = b2 b2.g = b2 a4.f.g = a4.f
            b3.g.g = b3 b3.g = a4.f }
        """;

    /** Passes on what it is asked, with or without the normal forms, and counts the questions. */
    private static final class Counting
        implements DP<String, String, Sym, Fk, Att, String, String> {
      final DP<String, String, Sym, Fk, Att, String, String> dp;
      final boolean forms;
      int asked = 0;

      Counting(DP<String, String, Sym, Fk, Att, String, String> dp, boolean forms) {
        this.dp = dp;
        this.forms = forms;
      }

      @Override
      public boolean eq(
          Map<String, Chc<String, String>> ctx,
          Term<String, String, Sym, Fk, Att, String, String> lhs,
          Term<String, String, Sym, Fk, Att, String, String> rhs) {
        asked++;
        return dp.eq(ctx, lhs, rhs);
      }

      @Override
      public Object normalForm(Term<String, String, Sym, Fk, Att, String, String> term) {
        return forms ? dp.normalForm(term) : null;
      }

      @Override
      public String toStringProver() {
        return dp.toStringProver();
      }
    }

    @Test
    void areTheSameLookedUpOrAskedAbout() throws Exception {
      var i = instance(run(PROGRAM));
      Collage<String, String, Sym, Fk, Att, String, String> col = new CCollage<>(i.collage());
      col.addAll(i.schema().collage());
      var dp = CqlProver.createInstance(CqlOptions.initialOptions, col, i.schema());
      var lookedUp = new Counting(dp, true);
      var askedAbout = new Counting(dp, false);
      List<InitialAlgebra<String, String, Sym, Fk, Att, String, String>> algs = new ArrayList<>();
      for (var d : List.of(lookedUp, askedAbout)) {
        algs.add(
            new InitialAlgebra<>(
                CqlOptions.initialOptions,
                i.schema(),
                new CCollage<>(i.collage()),
                z -> z,
                (t, s) -> s,
                d,
                ProverName.auto));
      }
      assertEquals(0, lookedUp.asked);
      assertTrue(askedAbout.asked > 20, askedAbout.asked + " questions");
      var l = algs.get(0);
      var r = algs.get(1);
      assertEquals(4, l.size("A"));
      assertEquals(4, l.size("B"));
      for (var en : i.schema().ens) {
        assertEquals(Set.copyOf(r.en(en)), Set.copyOf(l.en(en)));
        for (int x : l.en(en)) {
          assertEquals(r.repr(en, x), l.repr(en, x));
          for (var fk : i.schema().fksFrom(en)) {
            assertEquals(r.fk(fk, x), l.fk(fk, x));
          }
        }
      }
      for (var gen : i.collage().gens().keySet()) {
        assertEquals(r.gen(gen), l.gen(gen));
      }
    }
  }
}
