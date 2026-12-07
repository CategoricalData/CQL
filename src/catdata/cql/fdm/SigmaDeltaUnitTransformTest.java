package catdata.cql.fdm;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import catdata.cql.CqlOptions;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class SigmaDeltaUnitTransformTest {

  @Nested
  class Constructor {

    @Test
    void constructorCreatesTransform() {
      var schema = FdmTestHelpers.singleEntitySchema();
      var mapping = FdmTestHelpers.identityMapping(schema);
      var inst = FdmTestHelpers.singleElementInstance();
      var t = new SigmaDeltaUnitTransform<>(mapping, inst, CqlOptions.initialOptions);
      assertNotNull(t.src());
      assertNotNull(t.dst());
    }
  }

  @Nested
  class TransformBehavior {

    @Test
    void srcIsOriginalInstance() {
      var schema = FdmTestHelpers.singleEntitySchema();
      var mapping = FdmTestHelpers.identityMapping(schema);
      var inst = FdmTestHelpers.singleElementInstance();
      var t = new SigmaDeltaUnitTransform<>(mapping, inst, CqlOptions.initialOptions);
      assertSame(inst, t.src());
    }

    @Test
    void gensIsNotNull() {
      var schema = FdmTestHelpers.singleEntitySchema();
      var mapping = FdmTestHelpers.identityMapping(schema);
      var inst = FdmTestHelpers.singleElementInstance();
      var t = new SigmaDeltaUnitTransform<>(mapping, inst, CqlOptions.initialOptions);
      assertNotNull(t.gens());
    }

    @Test
    void sksIsNotNull() {
      var schema = FdmTestHelpers.singleEntitySchema();
      var mapping = FdmTestHelpers.identityMapping(schema);
      var inst = FdmTestHelpers.singleElementInstance();
      var t = new SigmaDeltaUnitTransform<>(mapping, inst, CqlOptions.initialOptions);
      assertNotNull(t.sks());
    }
  }
}
