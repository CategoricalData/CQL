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
import catdata.apg.ApgTy;
import catdata.apg.exp.ApgSchExp.ApgSchExpInitial;
import catdata.apg.exp.ApgSchExp.ApgSchExpPlus;
import catdata.apg.exp.ApgSchExp.ApgSchExpRaw;
import catdata.apg.exp.ApgSchExp.ApgSchExpTerminal;
import catdata.apg.exp.ApgSchExp.ApgSchExpTimes;
import catdata.apg.exp.ApgSchExp.ApgSchExpVar;
import catdata.apg.exp.ApgTyExp.ApgTyExpVar;
import catdata.cql.Kind;
import catdata.cql.exp.CqlTyping;
import catdata.cql.exp.Exp;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ApgSchExpTest {

  @Nested
  class ApgSchExpVarTest {

    @Test
    void constructorSetsVar() {
      var v = new ApgSchExpVar("s1");
      assertEquals("s1", v.var);
    }

    @Test
    void kindReturnsApgSchema() {
      var v = new ApgSchExpVar("s");
      assertEquals(Kind.APG_schema, v.kind());
    }

    @Test
    void isVarReturnsTrue() {
      assertTrue(new ApgSchExpVar("s").isVar());
    }

    @Test
    void toStringReturnsVar() {
      assertEquals("mySchema", new ApgSchExpVar("mySchema").toString());
    }

    @Test
    void depsReturnsSingleton() {
      var deps = new ApgSchExpVar("s1").deps();
      assertEquals(1, deps.size());
      var dep = deps.iterator().next();
      assertEquals("s1", dep.first);
      assertEquals(Kind.APG_instance, dep.second);
    }

    @Test
    void equalsSameVar() {
      var v1 = new ApgSchExpVar("s");
      var v2 = new ApgSchExpVar("s");
      assertEquals(v1, v2);
      assertEquals(v1.hashCode(), v2.hashCode());
    }

    @Test
    void notEqualsDifferentVar() {
      assertNotEquals(new ApgSchExpVar("a"), new ApgSchExpVar("b"));
    }

    @Test
    void equalsReflexive() {
      var v = new ApgSchExpVar("s");
      assertEquals(v, v);
    }

    @Test
    void notEqualsNull() {
      assertNotEquals(null, new ApgSchExpVar("s"));
    }

    @Test
    void notEqualsDifferentType() {
      assertNotEquals("s", new ApgSchExpVar("s"));
    }

    @Test
    void typeThrowsWhenUndefined() {
      var typing = new CqlTyping();
      assertThrows(RuntimeException.class, () -> new ApgSchExpVar("missing").type(typing));
    }

    @Test
    void typeReturnsExpWhenDefined() {
      var typing = new CqlTyping();
      var tyExp = new ApgTyExpVar("ts1");
      typing.defs.apgschemas.put("s1", tyExp);
      var result = new ApgSchExpVar("s1").type(typing);
      assertEquals(tyExp, result);
    }

    @Test
    void acceptDelegatesToVisitor() {
      var v = new ApgSchExpVar("s");
      @SuppressWarnings("unchecked")
      ApgSchExp.ApgSchExpVisitor<String, Void> visitor = mock(ApgSchExp.ApgSchExpVisitor.class);
      v.accept(null, visitor);
      verify(visitor).visit(null, v);
    }

    @Test
    void coAcceptDelegatesToCoVisitor() {
      var v = new ApgSchExpVar("s");
      @SuppressWarnings("unchecked")
      ApgSchExp.ApgSchExpCoVisitor<String, Void> coVisitor =
          mock(ApgSchExp.ApgSchExpCoVisitor.class);
      v.coaccept(null, coVisitor, "r");
      verify(coVisitor).visitApgSchExpVar(null, "r");
    }

    @Test
    void varMethodCreatesNewSchExpVar() {
      var v = new ApgSchExpVar("s1");
      var newVar = v.Var("s2");
      assertTrue(newVar instanceof ApgSchExpVar);
      assertEquals("s2", ((ApgSchExpVar) newVar).var);
    }
  }

  @Nested
  class ApgSchExpRawTest {

    private ApgSchExpRaw createEmptyRaw() {
      return new ApgSchExpRaw(
          new ApgTyExpVar("ts"), Collections.emptyList(), Collections.emptyList());
    }

    @Test
    void constructorSetsFields() {
      var raw = createEmptyRaw();
      assertNotNull(raw.typeside);
      assertNotNull(raw.imports);
      assertNotNull(raw.Ls);
      assertTrue(raw.imports.isEmpty());
      assertTrue(raw.Ls.isEmpty());
    }

    @Test
    void constructorWithLabels() {
      ApgTy<String> ty = ApgTy.ApgTyB("Int");
      List<Pair<LocStr, ApgTy<String>>> labels = List.of(new Pair<>(new LocStr(0, "age"), ty));
      var raw = new ApgSchExpRaw(new ApgTyExpVar("ts"), Collections.emptyList(), labels);
      assertEquals(1, raw.Ls.size());
      assertTrue(raw.Ls.containsKey("age"));
    }

    @Test
    void depsIncludesTypesideDeps() {
      var raw = createEmptyRaw();
      var deps = raw.deps();
      assertEquals(1, deps.size());
      assertEquals("ts", deps.iterator().next().first);
    }

    @Test
    void equalsSameContent() {
      var r1 = createEmptyRaw();
      var r2 = createEmptyRaw();
      assertEquals(r1, r2);
      assertEquals(r1.hashCode(), r2.hashCode());
    }

    @Test
    void notEqualsDifferentTypeside() {
      var r1 = createEmptyRaw();
      var r2 =
          new ApgSchExpRaw(
              new ApgTyExpVar("other"), Collections.emptyList(), Collections.emptyList());
      assertNotEquals(r1, r2);
    }

    @Test
    void toStringContainsLiteral() {
      assertTrue(createEmptyRaw().toString().contains("literal"));
    }

    @Test
    void rawReturnsNonNull() {
      assertNotNull(createEmptyRaw().raw());
    }

    @Test
    void acceptDelegatesToVisitor() {
      var raw = createEmptyRaw();
      @SuppressWarnings("unchecked")
      ApgSchExp.ApgSchExpVisitor<String, Void> visitor = mock(ApgSchExp.ApgSchExpVisitor.class);
      raw.accept(null, visitor);
      verify(visitor).visit(null, raw);
    }

    @Test
    void typeReturnsTypeside() {
      var typing = new CqlTyping();
      typing.defs.apgts.put("ts", Unit.unit);
      var raw = createEmptyRaw();
      var result = raw.type(typing);
      assertEquals(new ApgTyExpVar("ts"), result);
    }

    @Test
    void isVarReturnsFalse() {
      assertFalse(createEmptyRaw().isVar());
    }
  }

  @Nested
  class ApgSchExpInitialTest {

    @Test
    void constructorSetsTypeside() {
      var ts = new ApgTyExpVar("ts");
      var init = new ApgSchExpInitial(ts);
      assertEquals(ts, init.typeside);
    }

    @Test
    void equalsSame() {
      var i1 = new ApgSchExpInitial(new ApgTyExpVar("ts"));
      var i2 = new ApgSchExpInitial(new ApgTyExpVar("ts"));
      assertEquals(i1, i2);
      assertEquals(i1.hashCode(), i2.hashCode());
    }

    @Test
    void notEqualsDifferent() {
      assertNotEquals(
          new ApgSchExpInitial(new ApgTyExpVar("a")), new ApgSchExpInitial(new ApgTyExpVar("b")));
    }

    @Test
    void toStringContainsEmpty() {
      assertTrue(new ApgSchExpInitial(new ApgTyExpVar("ts")).toString().contains("empty"));
    }

    @Test
    void depsMatchesTypesideDeps() {
      var init = new ApgSchExpInitial(new ApgTyExpVar("ts"));
      assertEquals(new ApgTyExpVar("ts").deps(), init.deps());
    }

    @Test
    void typeReturnsTypeside() {
      var typing = new CqlTyping();
      typing.defs.apgts.put("ts", Unit.unit);
      var ts = new ApgTyExpVar("ts");
      var init = new ApgSchExpInitial(ts);
      assertEquals(ts, init.type(typing));
    }

    @Test
    void acceptDelegatesToVisitor() {
      var init = new ApgSchExpInitial(new ApgTyExpVar("ts"));
      @SuppressWarnings("unchecked")
      ApgSchExp.ApgSchExpVisitor<String, Void> visitor = mock(ApgSchExp.ApgSchExpVisitor.class);
      init.accept(null, visitor);
      verify(visitor).visit(null, init);
    }
  }

  @Nested
  class ApgSchExpTerminalTest {

    @Test
    void constructorSetsTypeside() {
      var ts = new ApgTyExpVar("ts");
      var term = new ApgSchExpTerminal(ts);
      assertEquals(ts, term.typeside);
    }

    @Test
    void equalsSame() {
      var t1 = new ApgSchExpTerminal(new ApgTyExpVar("ts"));
      var t2 = new ApgSchExpTerminal(new ApgTyExpVar("ts"));
      assertEquals(t1, t2);
    }

    @Test
    void toStringContainsUnit() {
      assertTrue(new ApgSchExpTerminal(new ApgTyExpVar("ts")).toString().contains("unit"));
    }

    @Test
    void typeReturnsTypeside() {
      var typing = new CqlTyping();
      typing.defs.apgts.put("ts", Unit.unit);
      var ts = new ApgTyExpVar("ts");
      assertEquals(ts, new ApgSchExpTerminal(ts).type(typing));
    }

    @Test
    void acceptDelegatesToVisitor() {
      var term = new ApgSchExpTerminal(new ApgTyExpVar("ts"));
      @SuppressWarnings("unchecked")
      ApgSchExp.ApgSchExpVisitor<String, Void> visitor = mock(ApgSchExp.ApgSchExpVisitor.class);
      term.accept(null, visitor);
      verify(visitor).visit(null, term);
    }
  }

  @Nested
  class ApgSchExpTimesTest {

    @Test
    void constructorSetsFields() {
      var l = new ApgSchExpVar("s1");
      var r = new ApgSchExpVar("s2");
      var times = new ApgSchExpTimes(l, r);
      assertEquals(l, times.l);
      assertEquals(r, times.r);
    }

    @Test
    void equalsSame() {
      var t1 = new ApgSchExpTimes(new ApgSchExpVar("a"), new ApgSchExpVar("b"));
      var t2 = new ApgSchExpTimes(new ApgSchExpVar("a"), new ApgSchExpVar("b"));
      assertEquals(t1, t2);
      assertEquals(t1.hashCode(), t2.hashCode());
    }

    @Test
    void notEqualsSwapped() {
      var t1 = new ApgSchExpTimes(new ApgSchExpVar("a"), new ApgSchExpVar("b"));
      var t2 = new ApgSchExpTimes(new ApgSchExpVar("b"), new ApgSchExpVar("a"));
      assertNotEquals(t1, t2);
    }

    @Test
    void toStringContainsStar() {
      var s = new ApgSchExpTimes(new ApgSchExpVar("a"), new ApgSchExpVar("b")).toString();
      assertTrue(s.contains("*"));
    }

    @Test
    void depsUnionsBothSides() {
      var times = new ApgSchExpTimes(new ApgSchExpVar("a"), new ApgSchExpVar("b"));
      var deps = times.deps();
      assertEquals(2, deps.size());
    }

    @Test
    void typeThrowsOnDifferentTypesides() {
      var typing = new CqlTyping();
      typing.defs.apgts.put("ts1", Unit.unit);
      typing.defs.apgts.put("ts2", Unit.unit);
      typing.defs.apgschemas.put("a", new ApgTyExpVar("ts1"));
      typing.defs.apgschemas.put("b", new ApgTyExpVar("ts2"));
      var times = new ApgSchExpTimes(new ApgSchExpVar("a"), new ApgSchExpVar("b"));
      assertThrows(RuntimeException.class, () -> times.type(typing));
    }

    @Test
    void typeSucceedsWithSameTypeside() {
      var typing = new CqlTyping();
      typing.defs.apgts.put("ts", Unit.unit);
      typing.defs.apgschemas.put("a", new ApgTyExpVar("ts"));
      typing.defs.apgschemas.put("b", new ApgTyExpVar("ts"));
      var times = new ApgSchExpTimes(new ApgSchExpVar("a"), new ApgSchExpVar("b"));
      var result = times.type(typing);
      assertEquals(new ApgTyExpVar("ts"), result);
    }
  }

  @Nested
  class ApgSchExpPlusTest {

    @Test
    void constructorSetsFields() {
      var l = new ApgSchExpVar("s1");
      var r = new ApgSchExpVar("s2");
      var plus = new ApgSchExpPlus(l, r);
      assertEquals(l, plus.l);
      assertEquals(r, plus.r);
    }

    @Test
    void equalsSame() {
      var p1 = new ApgSchExpPlus(new ApgSchExpVar("a"), new ApgSchExpVar("b"));
      var p2 = new ApgSchExpPlus(new ApgSchExpVar("a"), new ApgSchExpVar("b"));
      assertEquals(p1, p2);
      assertEquals(p1.hashCode(), p2.hashCode());
    }

    @Test
    void toStringContainsPlus() {
      var s = new ApgSchExpPlus(new ApgSchExpVar("a"), new ApgSchExpVar("b")).toString();
      assertTrue(s.contains("+"));
    }

    @Test
    void typeThrowsOnDifferentTypesides() {
      var typing = new CqlTyping();
      typing.defs.apgts.put("ts1", Unit.unit);
      typing.defs.apgts.put("ts2", Unit.unit);
      typing.defs.apgschemas.put("a", new ApgTyExpVar("ts1"));
      typing.defs.apgschemas.put("b", new ApgTyExpVar("ts2"));
      var plus = new ApgSchExpPlus(new ApgSchExpVar("a"), new ApgSchExpVar("b"));
      assertThrows(RuntimeException.class, () -> plus.type(typing));
    }

    @Test
    void acceptDelegatesToVisitor() {
      var plus = new ApgSchExpPlus(new ApgSchExpVar("a"), new ApgSchExpVar("b"));
      @SuppressWarnings("unchecked")
      ApgSchExp.ApgSchExpVisitor<String, Void> visitor = mock(ApgSchExp.ApgSchExpVisitor.class);
      plus.accept(null, visitor);
      verify(visitor).visit(null, plus);
    }
  }

  @Test
  void optionsReturnsEmptyMap() {
    assertTrue(new ApgSchExpVar("x").options().isEmpty());
  }

  @Nested
  class IllFormedLiterals {

    @Test
    void refusesAnUnknownBaseTypeOrLabel() throws Exception {
      var base = ApgExpTestHelpers.BASE + "apg_schema X = literal : Ty { labels N -> ";
      var msg = ApgExpTestHelpers.runError(base + "base Foo }\n");
      assertTrue(msg.contains("Type not in typeside: Foo"), msg);
      msg = ApgExpTestHelpers.runError(base + "label Nope }\n");
      assertTrue(msg.contains("Label not in schema: Nope"), msg);
    }

    /**
     * The check of the imports reads {@code imports()}, which the literal does not override, so a
     * schema on Ty takes in the labels of S2, which is on Ty2.
     */
    @Test
    void takesTheLabelsOfAnImportOverAnotherTypeside() throws Exception {
      var program =
          ApgExpTestHelpers.BASE
              + "apg_schema X = literal : Ty { imports S2 labels N -> base Str }\n";
      ApgExpTestHelpers.typing(program);
      var d = ApgExpTestHelpers.run(program);
      var x = d.env.defs.apgschemas.get("X").toString();
      assertTrue(x.contains("L -> Str"), x);
      assertTrue(x.contains("N -> Str"), x);
    }
  }

  @Test
  @SuppressWarnings("unchecked")
  void coVisitsEachKindInItsOwnCase() throws Exception {
    var exps =
        ApgExpTestHelpers.exps(
            ApgExpTestHelpers.BASE
                + """
                apg_schema V = S
                apg_schema E0 = empty Ty
                apg_schema U0 = unit Ty
                apg_schema Tm = (S * T)
                apg_schema Pl = <S + T>
                """);
    Set<Class<?>> kinds = new HashSet<>();
    for (Exp<?> e : exps.values()) {
      if (e instanceof ApgSchExp t) {
        ApgSchExp.ApgSchExpCoVisitor<String, Void> v = mock(ApgSchExp.ApgSchExpCoVisitor.class);
        t.coaccept(null, v, "r");
        ApgExpTestHelpers.assertCoVisitedItsCase(v, t);
        kinds.add(t.getClass());
      }
    }
    assertEquals(6, kinds.size());
  }
}
