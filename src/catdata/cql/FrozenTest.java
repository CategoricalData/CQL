package catdata.cql;

import static catdata.cql.CqlTestHelpers.VARCHAR;
import static catdata.cql.CqlTestHelpers.ops;
import static catdata.cql.CqlTestHelpers.sqlSchema;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import catdata.Chc;
import catdata.Pair;
import catdata.cql.exp.Att;
import catdata.cql.exp.Fk;
import catdata.cql.exp.Sym;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** A query block's from and where clauses as an instance. */
class FrozenTest {

  private static final Att N = Att.Att("A", "n");
  private static final Fk F = Fk.Fk("A", "f");

  /** A, B and C, with f : A -> B and n : A -> Varchar. */
  private static final Schema<String, String, Sym, Fk, Att> SCHEMA =
      sqlSchema(List.of("A", "B", "C"), Map.of(N, "A"), Map.of(F, new Pair<>("A", "B")));

  private static Term<String, String, Sym, Fk, Att, String, String> gen(String g) {
    return Term.Gen(g);
  }

  /** The block with the given variables, of entities and of types, its equations and its order. */
  private static Frozen<String, String, Sym, Fk, Att> frozen(
      Map<String, String> gens,
      Map<String, String> sks,
      List<String> order,
      Set<
              Pair<
                  Term<String, String, Sym, Fk, Att, String, String>,
                  Term<String, String, Sym, Fk, Att, String, String>>>
          eqs) {
    Map<String, Chc<String, String>> vars = new LinkedHashMap<>();
    gens.forEach((v, en) -> vars.put(v, Chc.inLeft(en)));
    sks.forEach((v, ty) -> vars.put(v, Chc.inRight(ty)));
    List<Eq<String, String, Sym, Fk, Att, String, String>> where = new ArrayList<>();
    eqs.forEach(eq -> where.add(new Eq<>(null, eq.first, eq.second)));
    return new Frozen<>(vars, where, SCHEMA, ops(), order);
  }

  /** from a:A b:B c:C, in that order, with no where clause. */
  private static Frozen<String, String, Sym, Fk, Att> abc() {
    Map<String, String> gens = new LinkedHashMap<>();
    gens.put("a", "A");
    gens.put("b", "B");
    gens.put("c", "C");
    return frozen(gens, Map.of(), List.of("a", "b", "c"), Set.of());
  }

  @Nested
  class Construction {

    @Test
    void keepsItsVariablesEquationsAndOrder() {
      Set<
              Pair<
                  Term<String, String, Sym, Fk, Att, String, String>,
                  Term<String, String, Sym, Fk, Att, String, String>>>
          eqs = new HashSet<>();
      eqs.add(new Pair<>(Term.Fk(F, gen("a")), gen("b")));
      var f = frozen(Map.of("a", "A", "b", "B"), Map.of("y", VARCHAR), List.of("b", "a"), eqs);
      assertEquals("A", f.gens().get("a"));
      assertEquals(VARCHAR, f.sks().get("y"));
      assertEquals(List.of("b", "a"), f.order);
      assertEquals(List.of("a", "b"), f.orderInRows());
      assertEquals(eqs, f.eqsAsIterable());
      List<
              Pair<
                  Term<String, String, Sym, Fk, Att, String, String>,
                  Term<String, String, Sym, Fk, Att, String, String>>>
          seen = new ArrayList<>();
      f.eqs((l, r) -> seen.add(new Pair<>(l, r)));
      assertEquals(List.of(new Pair<>(Term.Fk(F, gen("a")), gen("b"))), seen);
      assertSame(SCHEMA, f.schema());
      assertFalse(f.requireConsistency());
      assertTrue(f.allowUnsafeJava());
    }

    /** Entity-sorted variables become generators, the rest and the parameters labelled nulls. */
    @Test
    void splitsAMixedContext() {
      Map<String, Chc<String, String>> vars = new LinkedHashMap<>();
      vars.put("a", Chc.inLeft("A"));
      vars.put("v", Chc.inRight(VARCHAR));
      var eq = new Eq<>(null, Term.Att(N, gen("a")), Term.Sk("v"));
      var f = new Frozen<>(vars, List.of(eq), SCHEMA, ops(), List.of("a", "v"));
      assertEquals(Map.of("a", "A"), f.gens);
      assertEquals(Set.of(new Pair<>(eq.lhs, eq.rhs)), f.eqs);
    }

    @Test
    void buildsItsProverAndAlgebraOnce() {
      var f = abc();
      assertSame(f.dp(), f.dp());
      var alg = f.algebra();
      assertSame(alg, f.algebra());
      assertEquals(4, f.size(), "a, b, c and a.f");
      var a = alg.gen("a");
      assertEquals("a", alg.printX("A", a).toString());
      var y = Chc.<String, Pair<It.ID, Att>>inRight(new Pair<>(a, N));
      assertEquals("a.n", alg.printY(VARCHAR, y).toString());
      var withNull = frozen(Map.of("a", "A"), Map.of("p", VARCHAR), List.of("a"), Set.of());
      var nul = Chc.<String, Pair<It.ID, Att>>inLeft("p");
      assertEquals("p", withNull.algebra().printY(VARCHAR, nul).toString());
    }
  }
}
