package catdata.cql.fdm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import catdata.Chc;
import catdata.cql.CqlOptions;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.Frozen;
import catdata.cql.Instance;
import catdata.cql.Query;
import catdata.cql.Term;
import catdata.cql.exp.Att;
import catdata.cql.exp.CqlMultiDriver;
import catdata.cql.exp.CqlParserFactory;
import catdata.cql.exp.Fk;
import catdata.cql.exp.Sym;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.TreeMap;
import java.util.function.IntFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link EvalJoin}: the rows of a query have to be those of its definition, which
 * {@link Case#byDefinition} makes one by one, and its variables are taken in a good order.
 */
class EvalJoinTest {

  private static final CqlOptions OPTIONS = CqlOptions.initialOptions;

  private static CqlOptions without(CqlOption... out) {
    var ret = OPTIONS;
    for (var o : out) {
      ret = new CqlOptions(ret, o, false);
    }
    return ret;
  }

  private static CqlMultiDriver run(String program) throws Exception {
    var d = new CqlMultiDriver(CqlParserFactory.getParser().parseProgram(program), null);
    d.start();
    assertNull(d.env.exn, program);
    return d;
  }

  /** A query and an instance to evaluate it on, and the program that they are from. */
  private record Case(
      Query<String, String, Sym, Fk, Att, String, Fk, Att> q,
      Instance<String, String, Sym, Fk, Att, Object, Object, Object, Object> i,
      String program) {

    /** The query Q and the instance I of a program. */
    static Case of(String program) throws Exception {
      var d = run(program);
      return new Case(d.env.defs.qs.get("Q"), d.env.defs.insts.get("I"), program);
    }

    EvalInstance<String, String, Sym, Fk, Att, Object, Object, String, Fk, Att, Object, Object>
        eval(CqlOptions options) {
      return new EvalInstance<>(q, i, options);
    }

    /** The variables of R in the order in which they are joined. */
    List<String> joined(CqlOptions options) {
      return new EvalJoin<>("R", q.ens.get("R"), i, options).order;
    }

    /** The rows of an entity, each as what its variables are in the instance. */
    List<String> rows(String en, CqlOptions options) {
      List<String> ret = new ArrayList<>();
      eval(options).algebra().en(en).forEach(row -> ret.add(text(en, row)));
      ret.sort(null);
      return ret;
    }

    List<String> rows(String en) {
      return rows(en, OPTIONS);
    }

    private String text(
        String en,
        Row<
                String,
                Chc<Object, Term<String, String, Sym, Fk, Att, Object, Object>>,
                Chc<String, String>>
            row) {
      return new TreeMap<>(row.asMap())
          .entrySet().stream()
              .map(
                  e -> {
                    var x = e.getValue();
                    var en1 = q.ens.get(en).gens.get(e.getKey());
                    return e.getKey() + "=" + (x.left ? i.algebra().printX(en1, x.l) : x.r);
                  })
              .collect(Collectors.joining(" "));
    }

    /** Of all choices of values, those that the prover finds to meet the conditions. */
    List<String> byDefinition(String en) {
      Frozen<String, String, Sym, Fk, Att> block = q.ens.get(en);
      List<
              Row<
                  String,
                  Chc<Object, Term<String, String, Sym, Fk, Att, Object, Object>>,
                  Chc<String, String>>>
          all = List.of(new Row<>(en));
      for (var v : block.order) {
        Chc<String, String> sort =
            block.gens.containsKey(v)
                ? Chc.inLeft(block.gens.get(v))
                : Chc.inRight(block.sks.get(v));
        List<
                Row<
                    String,
                    Chc<Object, Term<String, String, Sym, Fk, Att, Object, Object>>,
                    Chc<String, String>>>
            next = new ArrayList<>();
        for (var row : all) {
          i.enOrTy(sort, false).forEachRemaining(x -> next.add(new Row<>(row, v, x, en, sort)));
        }
        all = next;
      }
      List<String> ret = new ArrayList<>();
      for (var row : all) {
        if (block.eqs.stream()
            .allMatch(
                eq ->
                    i.dp()
                        .eq(
                            null,
                            EvalAlgebra.trans1x(row, eq.first, i, block),
                            EvalAlgebra.trans1x(row, eq.second, i, block)))) {
          ret.add(text(en, row));
        }
      }
      ret.sort(null);
      return ret;
    }

    /** Checks the rows, with and without tables and with and without a choice of the order. */
    Case check() {
      for (var en : q.ens.keySet()) {
        var expected = byDefinition(en);
        for (var options :
            List.of(
                OPTIONS,
                without(CqlOption.eval_use_indices),
                without(CqlOption.eval_reorder_joins),
                without(CqlOption.eval_use_indices, CqlOption.eval_reorder_joins))) {
          assertEquals(expected, rows(en, options), en + " of " + program);
        }
      }
      return this;
    }
  }

  private static final String SQL =
      """
      typeside Ty = sql
      schema S = literal : Ty { entities A B
        foreign_keys f : A -> B g : B -> A
        attributes n : A -> String k : A -> Integer m : B -> String l : B -> Integer }
      schema T = literal : Ty { entities R }
      """;

  /** The same without foreign keys, where each row is a generator. */
  private static final String FLAT = SQL.replace("foreign_keys f : A -> B g : B -> A", "");

  /** The same as the first over a type side with two equations, which its prover knows. */
  private static final String EQUATIONS =
      """
      options prover = program program_allow_nontermination_unsafe = true
      typeside Ty = literal {
        external_types String -> "java.lang.String" Integer -> "java.lang.Integer"
        external_parsers String -> "x => x" Integer -> "x => java.lang.Integer.parseInt(x)"
        external_functions
          "+" : Integer, Integer -> Integer = "(x, y) => x + y"
          "*" : Integer, Integer -> Integer = "(x, y) => x * y"
        equations forall x : Integer. "+"(x, 0) = x forall x : Integer. "*"(x, 0) = 0 }
      """
          + SQL.substring(SQL.indexOf("schema S"));

  @Nested
  class Values {

    /** A known value, null and a labelled null are each equal to themselves and to no other. */
    @Test
    void findsKnownAndUnknownValues() throws Exception {
      var c =
          Case.of(
              FLAT
                  + """
                  instance I = literal : S {
                    generators a1 a2 a3 a4 : A b1 b2 b3 b4 : B u : String
                    equations a1.n = x a2.n = null a3.n = u b1.m = x b2.m = null b3.m = u }
                  query Q = literal : S -> T { entity R -> { from a : A b : B where a.n = b.m } }
                  """);
      assertEquals(List.of("a=a1 b=b1", "a=a2 b=b2", "a=a3 b=b3"), c.check().rows("R"));
    }

    /** A function of an unknown value is equal to the same function of it. */
    @Test
    void findsFunctionsOfUnknownValues() throws Exception {
      var c =
          Case.of(
              FLAT
                  + """
                  instance I = literal : S {
                    generators a1 a2 a3 : A b1 b2 b3 : B u : Integer
                    equations a1.k = u a2.k = 1 b1.l = "+"(u, 1) b2.l = 2 }
                  query Q = literal : S -> T {
                    entity R -> { from a : A b : B where "+"(a.k, 1) = b.l } }
                  """);
      assertEquals(List.of("a=a1 b=b1", "a=a2 b=b2"), c.check().rows("R"));
    }

    /** One condition between two rows, and one on each of them alone. */
    @Test
    void findsRows() throws Exception {
      var c =
          Case.of(
              SQL
                  + """
                  instance I = literal : S {
                    generators a1 a2 a3 : A b1 b2 : B
                    equations a1.f = b1 a2.f = b1 a3.f = b2 b1.g = a1 b2.g = a1
                      a1.n = x a2.n = y a3.n = x b1.m = x b2.m = y }
                  query Q = literal : S -> T {
                    entity R -> { from a : A c : A where a.f = c.f a.n = x c.n = c.f.m } }
                  """);
      assertEquals(List.of("a=a1 c=a1"), c.check().rows("R"));
    }

    /**
     * By the equations u + 0 is u, and u * 0 is 0. Neither u + 0 nor u * 0 can be looked up, but
     * what a and b lead to can.
     */
    @Test
    void asksTheProverWhereTheTypeSideHasEquations() throws Exception {
      var c =
          Case.of(
              EQUATIONS.replace("entities R", "entities R R2 R3 R4")
                  + """
                  instance I = literal : S {
                    generators a1 a2 : A b1 b2 b3 : B u : Integer
                    equations a1.f = b1 a2.f = b2 b1.g = a1 b2.g = a2 b3.g = a2
                      a1.k = u a2.k = 5 b1.l = u b2.l = 5 b3.l = 0 }
                  query Q = literal : S -> T {
                    entity R -> { from a : A b : B where "+"(a.k, 0) = b.l }
                    entity R2 -> { from a : A b : B where "*"(a.k, 0) = b.l }
                    entity R3 -> { from b : B a : A where "*"(a.k, 0) = b.l }
                    entity R4 -> { from a : A b : B where "*"(a.k, 0) = b.l a = b.g } }
                  """);
      assertEquals(2, c.check().rows("R").size());
      assertEquals(2, c.rows("R2").size());
      assertEquals(2, c.rows("R3").size());
      assertEquals(1, c.rows("R4").size());
    }

    /** All values of Unit are equal, so each row meets the condition, whatever it holds. */
    @Test
    void asksTheProverAboutATypeWithOneValue() throws Exception {
      var c =
          Case.of(
              """
              typeside Ty = literal {
                types Unit constants star : Unit equations forall x : Unit. x = star }
              schema S = literal : Ty { entities A B attributes n : A -> Unit m : B -> Unit }
              schema T = literal : Ty { entities R }
              instance I = literal : S { generators a1 a2 : A b1 b2 : B equations a1.n = star }
              query Q = literal : S -> T { entity R -> { from a : A b : B where a.n = b.m } }
              """);
      assertEquals(4, c.check().rows("R").size());
    }

    /** The equation of the instance makes a1.k and a2.k equal. */
    @Test
    void asksTheProverWhereTheTypeAlgebraHasEquations() throws Exception {
      var c =
          Case.of(
              "options require_consistency = false\n"
                  + FLAT
                  + """
                  instance I = literal : S {
                    generators a1 a2 a3 : A b1 b2 b3 : B u v w : Integer
                    equations "+"(u, v) = "+"(w, w) a1.k = "+"(u, v) a2.k = "+"(w, w) a3.k = 5
                      b1.l = "+"(w, w) b2.l = 5 b3.l = w }
                  query Q = literal : S -> T { entity R -> { from a : A b : B where a.k = b.l } }
                  """);
      assertEquals(List.of("a=a1 b=b1", "a=a2 b=b1", "a=a3 b=b2"), c.check().rows("R"));
    }

    /**
     * a1.n and b1.m are each f of themselves, and each f is c, so they are equal. With this option
     * the algebra says that it has no equations of its own, without a look.
     */
    @Test
    void readsTheEquationsOfTheTypeAlgebraItself() throws Exception {
      var c =
          Case.of(
              """
              options require_consistency = false fast_consistency_check = false
              typeside Ty = literal {
                types T constants c : T functions f : T -> T equations forall x : T. f(x) = c }
              schema S = literal : Ty { entities A B attributes n : A -> T m : B -> T }
              schema T = literal : Ty { entities R }
              instance I = literal : S {
                generators a1 a2 : A b1 b2 : B equations a1.n = f(a1.n) b1.m = f(b1.m) }
              query Q = literal : S -> T { entity R -> { from a : A b : B where a.n = b.m } }
              """);
      assertTrue(c.i().algebra().hasFreeTypeAlgebra());
      assertEquals(List.of("a=a1 b=b1"), c.check().rows("R"));
    }

    /** A variable of a type takes each value of the instance, or the one that a row says. */
    @Test
    void findsTheValuesOfAType() throws Exception {
      var c =
          Case.of(
              """
              typeside Ty = literal { types Color constants red green : Color }
              schema S = literal : Ty { entities A attributes n : A -> Color }
              schema T = literal : Ty { entities R R2 }
              instance I = literal : S { generators a1 a2 : A equations a1.n = red }
              query Q = literal : S -> T {
                entity R -> { from v : Color a : A }
                entity R2 -> { from v w : Color a : A where v = a.n w = v } }
              """);
      assertEquals(6, c.check().rows("R").size());
      assertEquals(2, c.rows("R2").size());
      assertEquals(List.of("a", "v"), c.joined(OPTIONS));
    }

    /** There are too many strings to try, and no row to try them on. */
    @Test
    void asksForTheValuesOfATypeOnlyForRows() throws Exception {
      var c =
          Case.of(
              SQL
                  + """
                  instance I = literal : S { generators }
                  query Q = literal : S -> T { entity R -> { from v : String a : A } }
                  """);
      assertEquals(List.of(), c.rows("R"));
      assertEquals(List.of("a", "v"), c.joined(OPTIONS));
    }

    @Test
    void checksTheConditionsWithoutVariables() throws Exception {
      var c =
          Case.of(
              FLAT.replace("entities R", "entities R R2")
                  + """
                  instance I = literal : S { generators a1 : A }
                  query Q = literal : S -> T {
                    entity R -> { from a : A where x@String = x@String }
                    entity R2 -> { from a : A where x@String = y@String } }
                  """);
      assertEquals(List.of("a=a1"), c.check().rows("R"));
      assertEquals(List.of(), c.rows("R2"));
    }

    /** Nine million pairs, of which each row tries one. */
    @Test
    void doesNotTryEachPair() throws Exception {
      int n = 3000;
      var c =
          Case.of(
              FLAT
                  + "query Q = literal : S -> T { entity R -> { from a : A b : B where a.n = b.m } }\n"
                  + "instance I = literal : S { generators "
                  + many(n, i -> "a" + i)
                  + " : A "
                  + many(n, i -> "b" + i)
                  + " : B equations "
                  + many(n, i -> "a%d.n = x%d b%d.m = x%d".formatted(i, i, i, n - i))
                  + " }");
      int rows = assertTimeoutPreemptively(Duration.ofSeconds(60), () -> c.rows("R").size());
      assertEquals(n - 1, rows);
    }
  }

  private static String many(int n, IntFunction<String> f) {
    return IntStream.range(0, n).mapToObj(f).collect(Collectors.joining(" "));
  }

  /** The order in which the variables are taken. */
  @Nested
  class Order {

    /** Five visits, each to one of three plants and to one of four sites, by their names. */
    private static final String VISITS =
        """
        typeside Ty = sql
        schema S = literal : Ty { entities Visit Plant Site None
          attributes plant site : Visit -> String p : Plant -> String s : Site -> String }
        schema T = literal : Ty { entities R }
        instance I = literal : S {
          generators v1 v2 v3 v4 v5 : Visit p1 p2 p3 : Plant s1 s2 s3 s4 : Site
          equations v1.plant = a v2.plant = b v3.plant = b v4.plant = b v5.plant = b
            v1.site = x v2.site = y v3.site = x v4.site = y v5.site = y
            p1.p = a p2.p = b p3.p = c s1.s = x s2.s = y s3.s = z s4.s = z }
        query Q = literal : S -> T { entity R -> { from %s } }
        """;

    private void assertOrder(List<String> order, String from) throws Exception {
      assertEquals(order, Case.of(VISITS.formatted(from)).check().joined(OPTIONS));
    }

    @Test
    void takesTheFewestRowsFirst() throws Exception {
      assertOrder(List.of("p", "s", "v"), "v : Visit s : Site p : Plant");
    }

    /** What a variable alone has to meet is known before any other has a value. */
    @Test
    void countsTheRowsThatMeetTheConditionsOnOneVariable() throws Exception {
      assertOrder(List.of("s", "p", "v"), "v : Visit s : Site p : Plant where s.s = x");
    }

    /** No condition is on a plant and a site, so the visits come between them. */
    @Test
    void avoidsTheProductOfTwoEntities() throws Exception {
      assertOrder(
          List.of("p", "v", "s"), "p : Plant s : Site v : Visit where v.plant = p.p v.site = s.s");
    }

    /** The first plant has one visit and one plant of its name, and all plants five and three. */
    @Test
    void countsForEachRowSoFar() throws Exception {
      assertOrder(
          List.of("p", "q", "v"), "p : Plant v : Visit q : Plant where v.plant = p.p q.p = p.p");
    }

    @Test
    void takesEqualNumbersAsWritten() throws Exception {
      assertOrder(List.of("q", "p"), "q : Plant p : Plant where q.p = p.p");
      assertOrder(List.of("p", "q"), "p : Plant q : Plant where q.p = p.p");
    }

    /** The foreign keys of the result are read by this order, so it has every variable. */
    @Test
    void namesEachVariableWithoutRows() throws Exception {
      assertOrder(List.of("n", "v", "p"), "v : Visit n : None p : Plant where v.plant = p.p");
    }

    @Test
    void keepsTheOrderOfTheQueryWhenAsked() throws Exception {
      var c = Case.of(VISITS.formatted("v : Visit s : Site p : Plant"));
      assertEquals(List.of("v", "s", "p"), c.joined(without(CqlOption.eval_reorder_joins)));
    }

    /** What a row prints does not tell how it was found. */
    @Test
    void printsTheVariablesInTheOrderOfTheQuery() throws Exception {
      var c =
          Case.of(
              VISITS.formatted(
                  "v : Visit s : Site p : Plant where v.site = s.s v.plant = p.p p.p = a"));
      assertEquals(List.of("p", "v", "s"), c.joined(OPTIONS));
      for (var options : List.of(OPTIONS, without(CqlOption.eval_reorder_joins))) {
        var j = c.eval(options).algebra();
        var row = j.en("R").iterator().next();
        assertEquals("(v=v1)(s=s1)(p=p1)", j.printX("R", row).toString());
      }
    }

    /** Ten plants in a chain, written so that the first five have no condition in common. */
    @Test
    void joinsTenVariables() throws Exception {
      var from =
          many(5, i -> "p" + 2 * i + " : Plant")
              + " "
              + many(5, i -> "p" + (2 * i + 1) + " : Plant")
              + " where "
              + many(9, i -> "p%d.p = p%d.p".formatted(i, i + 1));
      var c = Case.of(VISITS.formatted(from));
      assertEquals(3, c.rows("R").size());
      var order = c.joined(OPTIONS);
      for (int k = 1; k < order.size(); k++) {
        int n = Integer.parseInt(order.get(k).substring(1));
        var before = order.subList(0, k);
        assertTrue(before.contains("p" + (n - 1)) || before.contains("p" + (n + 1)), "" + order);
      }
    }
  }

  /** Random queries on random instances: paths, functions, and values known, unknown and null. */
  @Nested
  class RandomQueries {

    private final Random random = new Random(20270101);

    @Test
    void findsTheRowsOfTheDefinition() throws Exception {
      check(SQL, "null", "+");
    }

    @Test
    void findsTheRowsOfTheDefinitionWithEquations() throws Exception {
      check(EQUATIONS, "y", "+", "*");
    }

    /** The name is one more value of an attribute, next to x, y and the labelled null u. */
    private void check(String header, String name, String... functions) throws Exception {
      int n = 150;
      List<String> cases = new ArrayList<>();
      for (int k = 0; k < n; k++) {
        cases.add(
            "instance I%d = %s\nquery Q%d = %s\n"
                .formatted(k, instance(name), k, query(functions)));
      }
      var d = run(header + String.join("", cases));
      int rows = 0;
      for (int k = 0; k < n; k++) {
        var c = new Case(d.env.defs.qs.get("Q" + k), d.env.defs.insts.get("I" + k), cases.get(k));
        rows += c.check().rows("R").size();
      }
      assertTrue(rows > n, "only " + rows + " rows");
    }

    private String any(String... options) {
      return options[random.nextInt(options.length)];
    }

    private String instance(String name) {
      int as = 1 + random.nextInt(4);
      int bs = 1 + random.nextInt(4);
      var eqs = new StringBuilder();
      for (int i = 0; i < as; i++) {
        eqs.append("a%d.f = b%d ".formatted(i, random.nextInt(bs)));
        eqs.append(any("", "a%d.n = %s ".formatted(i, any("x", "y", "u", name))));
        eqs.append(any("", "a%d.k = %s ".formatted(i, number())));
      }
      for (int i = 0; i < bs; i++) {
        eqs.append("b%d.g = a%d ".formatted(i, random.nextInt(as)));
        eqs.append(any("", "b%d.m = %s ".formatted(i, any("x", "y", "u", name))));
        eqs.append(any("", "b%d.l = %s ".formatted(i, number())));
      }
      return "literal : S { generators %s : A %s : B u : String v : Integer equations %s }"
          .formatted(many(as, i -> "a" + i), many(bs, i -> "b" + i), eqs);
    }

    private String number() {
      return any("0", "1", "v", "\"+\"(v, 1)", "\"+\"(v, 0)");
    }

    private String query(String... functions) {
      int n = 1 + random.nextInt(3);
      List<String> vars = new ArrayList<>();
      for (int i = 0; i < n; i++) {
        vars.add(any("a", "b") + i);
      }
      var where = new StringBuilder();
      for (int i = random.nextInt(n + 2); i > 0; i--) {
        where.append(
            switch (random.nextInt(5)) {
              case 0 -> path(vars, "a") + " = " + path(vars, "a");
              case 1 -> text(vars) + " = " + text(vars);
              case 2 -> text(vars) + " = x";
              case 3 -> number(vars) + " = " + number(vars);
              default ->
                  "\"%s\"(%s, %s) = %s"
                      .formatted(
                          any(functions),
                          number(vars),
                          any("0", "0", "1", number(vars)),
                          any(number(vars), "\"+\"(" + number(vars) + ", 1)"));
            });
        where.append(' ');
      }
      return "literal : S -> T { entity R -> { from %s %s } }"
          .formatted(
              vars.stream()
                  .map(v -> v + (v.startsWith("a") ? " : A" : " : B"))
                  .collect(Collectors.joining(" ")),
              where.isEmpty() ? "" : "where " + where);
    }

    /** A path from one of the variables to a row of A, if en is a, or of B. */
    private String path(List<String> vars, String en) {
      var path = vars.get(random.nextInt(vars.size()));
      boolean a = path.startsWith("a");
      while (a != en.equals("a") || random.nextInt(4) == 0) {
        path += a ? ".f" : ".g";
        a = !a;
      }
      return path;
    }

    private String text(List<String> vars) {
      return random.nextBoolean() ? path(vars, "a") + ".n" : path(vars, "b") + ".m";
    }

    private String number(List<String> vars) {
      return random.nextBoolean() ? path(vars, "a") + ".k" : path(vars, "b") + ".l";
    }
  }
}
