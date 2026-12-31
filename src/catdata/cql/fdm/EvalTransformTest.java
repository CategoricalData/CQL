package catdata.cql.fdm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import catdata.cql.CqlOptions;
import catdata.cql.Query;
import catdata.cql.exp.CqlMultiDriver;
import catdata.cql.exp.CqlParserFactory;
import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class EvalTransformTest {

  @Nested
  class Constructor {

    @Test
    void constructorSetsSrcAndDst() {
      var schema = FdmTestHelpers.singleEntitySchema();
      var query = Query.id(CqlOptions.initialOptions, schema, schema);
      var inst = FdmTestHelpers.singleElementInstance();
      var idTransform = new IdentityTransform<>(inst, Optional.empty());
      var eval = new EvalTransform<>(query, idTransform, CqlOptions.initialOptions);
      assertNotNull(eval.src());
      assertNotNull(eval.dst());
    }
  }

  @Nested
  class TransformBehavior {

    @Test
    void srcIsEvalInstance() {
      var schema = FdmTestHelpers.singleEntitySchema();
      var query = Query.id(CqlOptions.initialOptions, schema, schema);
      var inst = FdmTestHelpers.singleElementInstance();
      var idTransform = new IdentityTransform<>(inst, Optional.empty());
      var eval = new EvalTransform<>(query, idTransform, CqlOptions.initialOptions);
      assertTrue(eval.src() instanceof EvalInstance);
    }

    @Test
    void gensIsNotNull() {
      var schema = FdmTestHelpers.singleEntitySchema();
      var query = Query.id(CqlOptions.initialOptions, schema, schema);
      var inst = FdmTestHelpers.singleElementInstance();
      var idTransform = new IdentityTransform<>(inst, Optional.empty());
      var eval = new EvalTransform<>(query, idTransform, CqlOptions.initialOptions);
      assertNotNull(eval.gens());
    }

    @Test
    void sksIsNotNull() {
      var schema = FdmTestHelpers.singleEntitySchema();
      var query = Query.id(CqlOptions.initialOptions, schema, schema);
      var inst = FdmTestHelpers.singleElementInstance();
      var idTransform = new IdentityTransform<>(inst, Optional.empty());
      var eval = new EvalTransform<>(query, idTransform, CqlOptions.initialOptions);
      assertNotNull(eval.sks());
    }

    /** The sizes of the results of a query, the eval t of a transform, on its two instances. */
    private void assertSizes(int src, int dst, String program) throws Exception {
      var d = new CqlMultiDriver(CqlParserFactory.getParser().parseProgram(program), null);
      d.start();
      assertNull(d.env.exn);
      var t = d.env.defs.trans.get("t");
      assertEquals(src, t.src().algebra().size("P"));
      assertEquals(dst, t.dst().algebra().size("P"));
    }

    /** A has fewer rows than B in I and more in J, so CQL joins them in another order in each. */
    @Test
    void mapsTheRowsOfJoinsInDifferentOrders() throws Exception {
      assertSizes(
          1,
          2,
          """
          typeside Ty = literal { types T constants k l o : T }
          schema S = literal : Ty { entities A B attributes n : A -> T m : B -> T }
          schema R = literal : Ty { entities P attributes x : P -> T }
          query Q = literal : S -> R {
            entity P -> { from a : A b : B where a.n = b.m attributes x -> a.n } }
          instance I = literal : S {
            generators a1 : A b1 b2 : B equations a1.n = k b1.m = k b2.m = l }
          instance J = literal : S {
            generators a1 a2 a3 : A b1 b2 : B
            equations a1.n = k a2.n = l a3.n = o b1.m = k b2.m = l }
          transform h = literal : I -> J { generators a1 -> a1 b1 -> b1 b2 -> b2 }
          transform t = eval Q h
          """);
    }

    /** Only J is large enough for SQL, for which CQL gives the row a.f a variable of its own. */
    @Test
    void mapsTheRowsOfAJoinToThoseOfSql() throws Exception {
      assertSizes(
          1,
          3,
          """
          options eval_use_sql_above = 6
          typeside Ty = sql
          schema S = literal : Ty { entities A B foreign_keys f : A -> B
            attributes m : B -> Varchar }
          schema R = literal : Ty { entities P attributes x : P -> Varchar }
          query Q = literal : S -> R { entity P -> { from a : A attributes x -> a.f.m } }
          instance I = literal : S { generators a1 : A b1 : B equations a1.f = b1 b1.m = k }
          instance J = literal : S {
            generators a1 a2 a3 : A b1 b2 b3 : B
            equations a1.f = b1 a2.f = b2 a3.f = b2 b1.m = k b2.m = l b3.m = o }
          transform h = literal : I -> J { generators a1 -> a1 b1 -> b1 }
          transform t = eval Q h
          """);
    }
  }
}
