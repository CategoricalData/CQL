package catdata.apg;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import catdata.Pair;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ApgPreTermTest {

  @Nested
  class StrFactory {

    @Test
    void strFactorySetsString() {
      var t = ApgPreTerm.ApgPreTermStr("hello");
      assertEquals("hello", t.str);
      assertNull(t.fields);
      assertNull(t.inj);
      assertNull(t.ty);
    }

    @Test
    void strToString() {
      var t = ApgPreTerm.ApgPreTermStr("hello");
      assertEquals("hello", t.toString());
    }
  }

  @Nested
  class TupleFactory {

    @Test
    void tupleFactorySetsFields() {
      List<Pair<String, ApgPreTerm>> fields =
          List.of(
              new Pair<>("a", ApgPreTerm.ApgPreTermStr("x")),
              new Pair<>("b", ApgPreTerm.ApgPreTermStr("y")));
      var t = ApgPreTerm.ApgPreTermTuple(fields);
      assertNotNull(t.fields);
      assertEquals(2, t.fields.size());
      assertNull(t.str);
    }

    @Test
    void tupleToStringContainsComma() {
      List<Pair<String, ApgPreTerm>> fields =
          List.of(
              new Pair<>("a", ApgPreTerm.ApgPreTermStr("x")),
              new Pair<>("b", ApgPreTerm.ApgPreTermStr("y")));
      var t = ApgPreTerm.ApgPreTermTuple(fields);
      assertTrue(t.toString().contains(","));
    }
  }

  @Nested
  class InjFactory {

    @Test
    void injFactorySetsFields() {
      var inner = ApgPreTerm.ApgPreTermStr("val");
      var t = ApgPreTerm.ApgPreTermInj("tag", inner);
      assertEquals("tag", t.inj);
      assertEquals(inner, t.arg);
    }

    @Test
    void injToStringContainsAngleBrackets() {
      var t = ApgPreTerm.ApgPreTermInj("tag", ApgPreTerm.ApgPreTermStr("v"));
      var s = t.toString();
      assertTrue(s.contains("<"));
      assertTrue(s.contains(">"));
    }
  }

  @Nested
  class BaseFactory {

    @Test
    void baseFactorySetsStringAndType() {
      ApgTy<Object> ty = ApgTy.ApgTyB("Int");
      var t = ApgPreTerm.ApgPreTermBase("42", ty);
      assertEquals("42", t.str);
      assertEquals(ty, t.ty);
    }

    @Test
    void baseToStringContainsAtSign() {
      ApgTy<Object> ty = ApgTy.ApgTyB("Int");
      var t = ApgPreTerm.ApgPreTermBase("42", ty);
      assertTrue(t.toString().contains("@"));
    }
  }

  @Nested
  class ProjFactory {

    @Test
    void projFactorySetsFields() {
      var inner = ApgPreTerm.ApgPreTermStr("x");
      var t = ApgPreTerm.ApgPreTermProj("name", inner);
      assertEquals("name", t.proj);
      assertEquals(inner, t.arg);
    }

    @Test
    void projToStringContainsDot() {
      var t = ApgPreTerm.ApgPreTermProj("name", ApgPreTerm.ApgPreTermStr("x"));
      assertTrue(t.toString().contains("."));
    }
  }

  @Nested
  class DerefFactory {

    @Test
    void derefFactorySetsFields() {
      var inner = ApgPreTerm.ApgPreTermStr("x");
      var t = ApgPreTerm.ApgPreTermDeref("ref", inner);
      assertEquals("ref", t.deref);
      assertEquals(inner, t.arg);
    }

    @Test
    void derefToStringContainsBang() {
      var t = ApgPreTerm.ApgPreTermDeref("ref", ApgPreTerm.ApgPreTermStr("x"));
      assertTrue(t.toString().contains("!"));
    }
  }

  @Nested
  class AppFactory {

    @Test
    void appFactorySetsFields() {
      List<ApgPreTerm> args = List.of(ApgPreTerm.ApgPreTermStr("a"), ApgPreTerm.ApgPreTermStr("b"));
      var t = ApgPreTerm.ApgPreTermApp("fn", args);
      assertEquals("fn", t.head);
      assertEquals(2, t.args.size());
    }

    @Test
    void appToStringContainsParens() {
      var t = ApgPreTerm.ApgPreTermApp("fn", List.of(ApgPreTerm.ApgPreTermStr("a")));
      var s = t.toString();
      assertTrue(s.contains("("));
      assertTrue(s.contains(")"));
    }
  }

  @Nested
  class Equality {

    @Test
    void equalsSameStr() {
      var t1 = ApgPreTerm.ApgPreTermStr("hello");
      var t2 = ApgPreTerm.ApgPreTermStr("hello");
      assertEquals(t1, t2);
    }

    @Test
    void notEqualsDifferentStr() {
      var t1 = ApgPreTerm.ApgPreTermStr("hello");
      var t2 = ApgPreTerm.ApgPreTermStr("world");
      assertNotEquals(t1, t2);
    }

    @Test
    void equalsReflexive() {
      var t = ApgPreTerm.ApgPreTermStr("x");
      assertEquals(t, t);
    }

    @Test
    void notEqualsNull() {
      var t = ApgPreTerm.ApgPreTermStr("x");
      assertNotEquals(null, t);
    }

    @Test
    void hashCodeConsistent() {
      var t1 = ApgPreTerm.ApgPreTermStr("hello");
      var t2 = ApgPreTerm.ApgPreTermStr("hello");
      assertEquals(t1.hashCode(), t2.hashCode());
    }
  }
}
