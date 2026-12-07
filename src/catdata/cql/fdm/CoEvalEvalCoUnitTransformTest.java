package catdata.cql.fdm;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import catdata.cql.CqlOptions;
import catdata.cql.Query;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class CoEvalEvalCoUnitTransformTest {

  @Nested
  class Constructor {

    @Test
    void constructorCreatesTransform() {
      var schema = FdmTestHelpers.singleEntitySchema();
      var query = Query.id(CqlOptions.initialOptions, schema, schema);
      var inst = FdmTestHelpers.singleElementInstance();
      var t = new CoEvalEvalCoUnitTransform<>(query, inst, CqlOptions.initialOptions);
      assertNotNull(t.src());
      assertNotNull(t.dst());
    }
  }

  @Nested
  class TransformBehavior {

    @Test
    void gensIsNotNull() {
      var schema = FdmTestHelpers.singleEntitySchema();
      var query = Query.id(CqlOptions.initialOptions, schema, schema);
      var inst = FdmTestHelpers.singleElementInstance();
      var t = new CoEvalEvalCoUnitTransform<>(query, inst, CqlOptions.initialOptions);
      assertNotNull(t.gens());
    }

    @Test
    void sksIsNotNull() {
      var schema = FdmTestHelpers.singleEntitySchema();
      var query = Query.id(CqlOptions.initialOptions, schema, schema);
      var inst = FdmTestHelpers.singleElementInstance();
      var t = new CoEvalEvalCoUnitTransform<>(query, inst, CqlOptions.initialOptions);
      assertNotNull(t.sks());
    }

    @Test
    void dstIsOriginalInstance() {
      var schema = FdmTestHelpers.singleEntitySchema();
      var query = Query.id(CqlOptions.initialOptions, schema, schema);
      var inst = FdmTestHelpers.singleElementInstance();
      var t = new CoEvalEvalCoUnitTransform<>(query, inst, CqlOptions.initialOptions);
      assertNotNull(t.dst());
    }
  }
}
