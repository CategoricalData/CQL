package catdata.apg.exp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import catdata.LocStr;
import catdata.Pair;
import catdata.Unit;
import catdata.apg.exp.ApgTyExp.ApgTyExpRaw;
import catdata.apg.exp.ApgTyExp.ApgTyExpVar;
import catdata.cql.Kind;
import catdata.cql.exp.CqlTyping;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ApgTyExpTest {

  @Nested
  class ApgTyExpVarTest {

    @Test
    void constructorSetsVar() {
      var v = new ApgTyExpVar("myVar");
      assertEquals("myVar", v.var);
    }

    @Test
    void kindReturnsApgTypeside() {
      var v = new ApgTyExpVar("x");
      assertEquals(Kind.APG_typeside, v.kind());
    }

    @Test
    void isVarReturnsTrue() {
      var v = new ApgTyExpVar("x");
      assertTrue(v.isVar());
    }

    @Test
    void toStringReturnsVar() {
      var v = new ApgTyExpVar("myTypeside");
      assertEquals("myTypeside", v.toString());
    }

    @Test
    void depsReturnsSingletonWithCorrectKind() {
      var v = new ApgTyExpVar("ts1");
      var deps = v.deps();
      assertEquals(1, deps.size());
      var dep = deps.iterator().next();
      assertEquals("ts1", dep.first);
      assertEquals(Kind.APG_typeside, dep.second);
    }

    @Test
    void equalsSameVar() {
      var v1 = new ApgTyExpVar("x");
      var v2 = new ApgTyExpVar("x");
      assertEquals(v1, v2);
      assertEquals(v1.hashCode(), v2.hashCode());
    }

    @Test
    void notEqualsDifferentVar() {
      var v1 = new ApgTyExpVar("x");
      var v2 = new ApgTyExpVar("y");
      assertNotEquals(v1, v2);
    }

    @Test
    void equalsReflexive() {
      var v = new ApgTyExpVar("x");
      assertEquals(v, v);
    }

    @Test
    void notEqualsNull() {
      var v = new ApgTyExpVar("x");
      assertNotEquals(null, v);
    }

    @Test
    void notEqualsDifferentType() {
      var v = new ApgTyExpVar("x");
      assertNotEquals("x", v);
    }

    @Test
    void typeReturnsUnitWhenDefined() {
      var typing = new CqlTyping();
      typing.defs.apgts.put("x", Unit.unit);
      var v = new ApgTyExpVar("x");
      assertEquals(Unit.unit, v.type(typing));
    }

    @Test
    void typeThrowsWhenUndefined() {
      var typing = new CqlTyping();
      var v = new ApgTyExpVar("missing");
      assertThrows(RuntimeException.class, () -> v.type(typing));
    }

    @Test
    void acceptDelegatesToVisitor() throws Exception {
      var v = new ApgTyExpVar("x");
      @SuppressWarnings("unchecked")
      ApgTyExp.ApgTyExpVisitor<String, Void, RuntimeException> visitor =
          mock(ApgTyExp.ApgTyExpVisitor.class);
      v.accept(null, visitor);
      verify(visitor).visit(null, v);
    }

    @Test
    void coAcceptDelegatesToCoVisitor() throws Exception {
      var v = new ApgTyExpVar("x");
      @SuppressWarnings("unchecked")
      ApgTyExp.ApgTyExpCoVisitor<String, Void, RuntimeException> coVisitor =
          mock(ApgTyExp.ApgTyExpCoVisitor.class);
      v.coaccept(null, coVisitor, "result");
      verify(coVisitor).visitApgTyExpVar(null, "result");
    }

    @Test
    void varMethodCreatesNewVar() {
      var v = new ApgTyExpVar("x");
      var newVar = v.Var("y");
      assertNotNull(newVar);
      assertTrue(newVar instanceof ApgTyExpVar);
      assertEquals("y", ((ApgTyExpVar) newVar).var);
    }

    @Test
    void optionsReturnsEmptyMap() {
      var v = new ApgTyExpVar("x");
      assertTrue(v.options().isEmpty());
    }
  }

  @Nested
  class ApgTyExpRawTest {

    private ApgTyExpRaw createEmptyRaw() {
      return new ApgTyExpRaw(
          Collections.emptyList(), Collections.emptyList(), Collections.emptyList());
    }

    private ApgTyExpRaw createRawWithType(String name, String className, String parseFn) {
      List<Pair<LocStr, Pair<String, String>>> types =
          List.of(new Pair<>(new LocStr(0, name), new Pair<>(className, parseFn)));
      return new ApgTyExpRaw(Collections.emptyList(), types, Collections.emptyList());
    }

    @Test
    void constructorSetsFields() {
      var raw = createEmptyRaw();
      assertNotNull(raw.imports);
      assertNotNull(raw.types);
      assertNotNull(raw.udfs);
      assertTrue(raw.imports.isEmpty());
      assertTrue(raw.types.isEmpty());
      assertTrue(raw.udfs.isEmpty());
    }

    @Test
    void constructorWithTypes() {
      var raw = createRawWithType("Int", "java.lang.Integer", "parseInt");
      assertEquals(1, raw.types.size());
      assertTrue(raw.types.containsKey("Int"));
      assertEquals("java.lang.Integer", raw.types.get("Int").first);
    }

    @Test
    void kindReturnsApgTypeside() {
      var raw = createEmptyRaw();
      assertEquals(Kind.APG_typeside, raw.kind());
    }

    @Test
    void depsEmptyWhenNoImports() {
      var raw = createEmptyRaw();
      assertTrue(raw.deps().isEmpty());
    }

    @Test
    void depsIncludesImportDeps() {
      var importVar = new ApgTyExpVar("imported");
      var raw =
          new ApgTyExpRaw(List.of(importVar), Collections.emptyList(), Collections.emptyList());
      var deps = raw.deps();
      assertEquals(1, deps.size());
      assertEquals("imported", deps.iterator().next().first);
    }

    @Test
    void equalsSameContent() {
      var r1 = createEmptyRaw();
      var r2 = createEmptyRaw();
      assertEquals(r1, r2);
      assertEquals(r1.hashCode(), r2.hashCode());
    }

    @Test
    void notEqualsDifferentTypes() {
      var r1 = createEmptyRaw();
      var r2 = createRawWithType("Int", "java.lang.Integer", "parseInt");
      assertNotEquals(r1, r2);
    }

    @Test
    void equalsReflexive() {
      var r = createEmptyRaw();
      assertEquals(r, r);
    }

    @Test
    void notEqualsNull() {
      var r = createEmptyRaw();
      assertNotEquals(null, r);
    }

    @Test
    void toStringContainsLiteral() {
      var raw = createEmptyRaw();
      assertTrue(raw.toString().contains("literal"));
    }

    @Test
    void rawReturnsNonNullMap() {
      var raw = createEmptyRaw();
      assertNotNull(raw.raw());
    }

    @Test
    void acceptDelegatesToVisitor() throws Exception {
      var raw = createEmptyRaw();
      @SuppressWarnings("unchecked")
      ApgTyExp.ApgTyExpVisitor<String, Void, RuntimeException> visitor =
          mock(ApgTyExp.ApgTyExpVisitor.class);
      raw.accept(null, visitor);
      verify(visitor).visit(null, raw);
    }

    @Test
    void coAcceptDelegatesToCoVisitor() throws Exception {
      var raw = createEmptyRaw();
      @SuppressWarnings("unchecked")
      ApgTyExp.ApgTyExpCoVisitor<String, Void, RuntimeException> coVisitor =
          mock(ApgTyExp.ApgTyExpCoVisitor.class);
      raw.coaccept(null, coVisitor, "result");
      verify(coVisitor).visitApgTyExpRaw(null, "result");
    }

    @Test
    void isVarReturnsFalse() {
      var raw = createEmptyRaw();
      assertFalse(raw.isVar());
    }
  }

  @Test
  void baseTypeReturnsUnit() {
    var v = new ApgTyExpVar("x");
    var typing = new CqlTyping();
    typing.defs.apgts.put("x", Unit.unit);
    assertEquals(Unit.unit, v.type(typing));
  }

  @Test
  void refusesAClassThatDoesNotExist() throws Exception {
    var msg =
        ApgExpTestHelpers.runError(
            "apg_typeside X = literal { types Foo -> \"no.such.Clazz\" \"x => x\" }\n");
    assertTrue(msg.contains("Class not found: no.such.Clazz"), msg);
  }
}
