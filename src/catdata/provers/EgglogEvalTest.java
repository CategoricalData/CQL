package catdata.provers;

import static catdata.PathTestHelpers.inCqlString;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import catdata.cql.Instance;
import catdata.cql.exp.Att;
import catdata.cql.exp.CqlMultiDriver;
import catdata.cql.exp.CqlParserFactory;
import catdata.cql.exp.Fk;
import catdata.cql.exp.Sym;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Unit tests for {@link EgglogEval}: the program that CQL writes for a query and an instance, what
 * it says before egglog starts, and, in {@link AgainstEgglog}, the result of the query, which has
 * to be the one that CQL finds without egglog, row for row.
 */
class EgglogEvalTest {

  @TempDir Path dir;

  private static CqlMultiDriver run(String program) throws Exception {
    var d = new CqlMultiDriver(CqlParserFactory.getParser().parseProgram(program), null);
    d.start();
    return d;
  }

  private static String refusal(String program) throws Exception {
    return run(program).env.exn.getMessage();
  }

  /** The people who are their own boss, and each other person called Al whom one of them leads. */
  private static final String STAFF =
      """
      typeside Ty = literal {
        types Name
        constants Al Bo : Name
        functions old : Name -> Name }
      schema C = literal : Ty {
        entities Person Dept
        foreign_keys boss : Person -> Person works : Person -> Dept
        attributes name : Person -> Name dname : Dept -> Name }
      instance I = literal : C {
        generators p q r : Person d e : Dept n : Name
        equations
          p.boss = q q.boss = q r.boss = p p.works = d q.works = e r.works = d
          p.name = Al q.name = Bo r.name = n d.dname = old(Al) e.dname = old(n) }
      schema D = literal : Ty {
        entities Boss Led
        foreign_keys by : Led -> Boss
        attributes called : Boss -> Name title : Led -> Name }
      query Q = literal : C -> D {
        entity Boss -> { from b : Person where b.boss = b attributes called -> b.name }
        entity Led -> {
          from x : Person y : Dept
          where x.boss.boss = x.boss x.name = Al old(x.name) = y.dname old(x.name) = old(Al)
          attributes title -> old(x.works.dname)
          foreign_keys by -> { b -> x.boss } } }
      """;

  /**
   * Each entity of the source is one relation, and each entity, foreign key and attribute of the
   * target one rule. In the columns of a person are the boss, whether old(name) is old(Al), then
   * old(name), the name, and old(works.dname); old(Al) and Al, which the query names, are 0 and 1.
   */
  @Test
  void writesTheProgramOfAQuery() throws Exception {
    var d = run(STAFF);
    assertNull(d.env.exn);
    assertEquals(
        """
        (relation E0_Person (i64 i64 i64 i64 i64 i64))
        (E0_Person 0 2 0 2 4 6)
        (E0_Person 1 1 0 3 5 7)
        (E0_Person 2 1 1 0 1 6)
        (relation E1_Dept (i64 i64))
        (E1_Dept 0 0)
        (E1_Dept 1 2)
        (function Q0_Boss (i64) Unit :no-merge)
        (rule ((E0_Person V0_b V1_b_boss _ _ _ _) (= V1_b_boss V0_b)) ((set (Q0_Boss V0_b) ())))
        (function Q1_Led (i64 i64) Unit :no-merge)
        (rule ((E0_Person V0_x V5_x_boss V2_old_x_name_old_Al V3_old_x_name V7_x_name _) \
        (E1_Dept V1_y V4_y_dname) (E0_Person V5_x_boss V6_x_boss_boss _ _ _ _) \
        (= V2_old_x_name_old_Al 1) (= V3_old_x_name V4_y_dname) (= V6_x_boss_boss V5_x_boss) \
        (= V7_x_name 1)) ((set (Q1_Led V0_x V1_y) ())))
        (function G2_by (i64 i64 i64) Unit :no-merge)
        (rule ((Q1_Led V0_x V1_y) (E0_Person V0_x V2_x_boss _ _ _ _)) \
        ((set (G2_by V0_x V1_y V2_x_boss) ())))
        (function B3_called (i64 i64) Unit :no-merge)
        (rule ((Q0_Boss V0_b) (E0_Person V0_b _ _ _ V1_b_name _)) \
        ((set (B3_called V0_b V1_b_name) ())))
        (function B4_title (i64 i64 i64) Unit :no-merge)
        (rule ((Q1_Led V0_x V1_y) (E0_Person V0_x _ _ _ _ V2_old_x_works_dname)) \
        ((set (B4_title V0_x V1_y V2_old_x_works_dname) ())))
        """,
        EgglogEval.toEgglog(d.env.defs.qs.get("Q"), d.env.defs.insts.get("I")));
  }

  private static final String NUMBERS =
      """
      options query_remove_redundancy = false
      typeside Ty = literal {
        external_types N -> "java.lang.Integer" S -> "java.lang.String"
        external_parsers
          N -> "x => java.lang.Integer.parseInt(x)" S -> "x => x"
        external_functions
          plus : N, N -> N = "(x, y) => x + y"
          upper : S -> S = "x => x.toUpperCase()"
          cat : S, S -> S = "(x, y) => x + y" }
      schema C = literal : Ty {
        entities Dept Emp
        foreign_keys works : Emp -> Dept
        attributes pay : Emp -> N name : Emp -> S dname : Dept -> S budget : Dept -> N }
      instance I = literal : C {
        generators a b c d : Emp x y z : Dept
        equations
          a.works = x b.works = x c.works = y d.works = y
          a.name = al b.name = bo c.name = AL a.pay = 1 b.pay = 2 c.pay = 4
          x.dname = AL y.dname = BO x.budget = 3 y.budget = 4 z.budget = 0 }
      """;

  /** What egglog cannot be given, because CQL computes it from the rows that egglog finds. */
  @Test
  void saysWhatOfAQueryEgglogCannotCompute() throws Exception {
    var query =
        NUMBERS
            + """
            schema D = literal : Ty { entities R attributes v : R -> S }
            query Q = literal : C -> D {
              entity R -> { from x : Emp y : Emp where %s = 3 attributes v -> %s } }
            """;
    assertNoProgram(query.formatted("plus(x.pay, y.pay)", "x.name"), "the condition");
    assertNoProgram(query.formatted("x.pay", "cat(x.name, y.name)"), "the attribute");
    assertNoProgram(
        """
        options query_remove_redundancy = false
        typeside Ty = literal {
          external_types B -> "java.lang.Boolean"
          external_parsers B -> "x => java.lang.Boolean.parseBoolean(x)"
          external_functions both : B, B -> B = "(x, y) => x && y" }
        schema C = literal : Ty { entities X attributes t : X -> B }
        instance I = literal : C { generators a : X equations a.t = true@B }
        schema D = literal : Ty { entities R V foreign_keys f : R -> V }
        query Q = literal : C -> D {
          entity R -> { from x : X y : X foreign_keys f -> { v -> both(x.t, y.t) } }
          entity V -> { from v : B } }
        """,
        "the v of the foreign key");
  }

  private static void assertNoProgram(String program, String because) throws Exception {
    var d = run(program);
    assertNull(d.env.exn);
    var message = "";
    try {
      EgglogEval.toEgglog(d.env.defs.qs.get("Q"), d.env.defs.insts.get("I"));
    } catch (RuntimeException e) {
      message = e.getMessage();
    }
    assertTrue(
        message.contains("has no egglog program, since egglog cannot compute " + because), message);
  }

  /** The numbers of each row, here with the second column of the table first. */
  @Test
  void readsTheRowsThatEgglogWrites() throws Exception {
    var file = dir.resolve("rows.csv");
    Files.writeString(file, "Q0_A,1,20\nQ0_A,3,4\n");
    var rows = EgglogProver.Sexp.numbers(file, "Q0_A", 1, 0);
    assertEquals(2, rows.size());
    assertArrayEquals(new int[] {20, 1}, rows.get(0));
    assertArrayEquals(new int[] {4, 3}, rows.get(1));
    for (var line : List.of("Q0_A,1", "Q0_A,1,2,3", "Q0_A,1,x", "Q1_B,1,2", "Q0_A", "")) {
      Files.writeString(file, line + "\n");
      var e =
          assertThrows(
              RuntimeException.class, () -> EgglogProver.Sexp.numbers(file, "Q0_A", 1, 0), line);
      assertTrue(e.getMessage().contains("cannot read what egglog printed: " + line), line);
    }
  }

  @Test
  void refusesAMissingExecutable() throws Exception {
    var missing = dir.resolve("none");
    var message =
        refusal(
            STAFF
                + "instance J = eval Q I { options use_egglog_for_eval = true egglog_path = \"%s\" }"
                    .formatted(inCqlString(missing)));
    assertTrue(message.contains("File does not exist: " + missing), message);
  }

  /**
   * Eval against a real egglog: the executable that the environment variable {@code CQL_EGGLOG}
   * names, which CI builds. Without the variable these tests are skipped.
   */
  @Nested
  class AgainstEgglog {

    private final String egglog = System.getenv("CQL_EGGLOG");

    @BeforeEach
    void needsEgglog() {
      assumeTrue(
          egglog != null && Files.isExecutable(Path.of(egglog)),
          "CQL_EGGLOG names no egglog executable");
    }

    private String byEgglog() {
      return " use_egglog_for_eval = true egglog_path = \"%s\" ".formatted(inCqlString(egglog));
    }

    private Instance<String, String, Sym, Fk, Att, Object, Object, Object, Object> instance(
        CqlMultiDriver d, String name) {
      return d.env.defs.insts.get(name);
    }

    private List<Object> rows(CqlMultiDriver d, String name, String en) {
      List<Object> ret = new ArrayList<>();
      instance(d, name).algebra().en(en).forEach(ret::add);
      return ret;
    }

    /** How many rows egglog finds for each of some entities. */
    private List<Integer> sizes(CqlMultiDriver d, String... ens) {
      List<Integer> ret = new ArrayList<>();
      for (var en : ens) {
        ret.add(instance(d, "Egg").algebra().size(en));
      }
      return ret;
    }

    /**
     * Asserts that egglog finds the rows of Q on I that CQL's own joins find, in the same order,
     * and that each goes to the same rows and values.
     */
    private CqlMultiDriver assertSameEval(String program) throws Exception {
      var d =
          run(
              program
                  + "instance Own = eval Q I { options eval_reorder_joins = false }\n"
                  + "instance Egg = eval Q I { options %s }\n".formatted(byEgglog()));
      assertNull(d.env.exn);
      var own = instance(d, "Own").algebra();
      var egg = instance(d, "Egg").algebra();
      for (var en : own.schema().ens) {
        assertEquals(rows(d, "Own", en), rows(d, "Egg", en), en);
        for (var x : own.en(en)) {
          for (var fk : own.schema().fksFrom(en)) {
            assertEquals(own.fk(fk, x), egg.fk(fk, x));
          }
          for (var att : own.schema().attsFrom(en)) {
            assertEquals(own.att(att, x), egg.att(att, x), att + " of " + x);
          }
        }
      }
      return d;
    }

    /** Runs the program of Q on I as text, which has to give each table a number of rows. */
    private void assertText(CqlMultiDriver d, Map<String, Integer> sizes, String... facts)
        throws Exception {
      var text = EgglogEval.toEgglog(d.env.defs.qs.get("Q"), d.env.defs.insts.get("I"));
      List<String> commands = new ArrayList<>(text.lines().toList());
      commands.add("(run-schedule (saturate (run)))");
      try (var session = EgglogProver.Session.start(egglog)) {
        session.run(commands);
        for (var table : sizes.entrySet()) {
          assertEquals(
              List.of(List.of(String.valueOf(table.getValue()))),
              session.ask(List.of("(print-size " + table.getKey() + ")")),
              table.getKey());
        }
        for (var fact : facts) {
          assertTrue(session.holds("(check " + fact + ")"), fact);
        }
      }
    }

    @Test
    void findsTheRowsOfAQuery() throws Exception {
      var d = assertSameEval(STAFF);
      assertEquals(List.of(1, 1), sizes(d, "Boss", "Led"));
    }

    /** egglog makes of the program as text the numbers of the rows, and of what each goes to. */
    @Test
    void runsTheProgramOfAQuery() throws Exception {
      // q is person 1 and p is 2, d is department 0, Bo is 5 and old(old(Al)) is 6
      assertText(
          run(STAFF),
          Map.of("Q0_Boss", 1, "Q1_Led", 1, "G2_by", 1, "B3_called", 1, "B4_title", 1),
          "(Q0_Boss 1)",
          "(Q1_Led 2 0)",
          "(G2_by 2 0 1)",
          "(B3_called 1 5)",
          "(B4_title 2 0 6)");
    }

    /**
     * Joins by a foreign key, by values and by neither; a path; conditions between constants, one
     * true and one false; an entity without variables, and one over an entity without rows.
     */
    @Test
    void findsTheRowsOfEachKindOfCondition() throws Exception {
      var d =
          assertSameEval(
              """
              options query_remove_redundancy = false
              typeside Ty = literal { types T constants k l : T }
              schema C = literal : Ty {
                entities X Y Empty
                foreign_keys f : X -> Y g : Y -> X
                attributes t : X -> T u : Y -> T v : Empty -> T }
              instance I = literal : C {
                generators a b c : X d e : Y
                equations a.f = d b.f = d c.f = e d.g = a e.g = b
                  a.t = k b.t = l c.t = k d.u = k e.u = l }
              schema D = literal : Ty {
                entities Key Value Product Path Named False True One Zero None }
              query Q = literal : C -> D {
                entity Key -> { from x : X y : Y where x.f = y }
                entity Value -> { from x : X y : Y where x.t = y.u }
                entity Product -> { from x : X y : Y z : X }
                entity Path -> { from x : X z : X where x.f.g.f = z.f x.t = x.t }
                entity Named -> { from x : X where k = x.t }
                entity False -> { from x : X where k = l }
                entity True -> { from x : X where k = k }
                entity One -> { from }
                entity Zero -> { from where k = l }
                entity None -> { from x : X e : Empty } }
              """);
      assertEquals(
          List.of(3, 3, 18, 6, 2, 0, 3, 1, 0, 0),
          sizes(
              d, "Key", "Value", "Product", "Path", "Named", "False", "True", "One", "Zero",
              "None"));
    }

    /** A labelled null is equal to itself and to nothing else. */
    @Test
    void tellsLabelledNullsApart() throws Exception {
      var d =
          assertSameEval(
              """
              typeside Ty = literal { types T constants k : T functions s : T -> T }
              schema C = literal : Ty { entities X Y attributes t : X -> T u : Y -> T }
              instance I = literal : C {
                generators a b c : X d e f : Y m n : T
                equations a.t = m b.t = s(n) c.t = k d.u = m e.u = s(n) }
              schema D = literal : Ty { entities P attributes v : P -> T }
              query Q = literal : C -> D {
                entity P -> { from x : X y : Y where x.t = y.u attributes v -> s(y.u) } }
              """);
      assertEquals(List.of(2), sizes(d, "P"));
    }

    /**
     * Equations that the instance has between values: s(m) = k makes r(s(m)) and r(k) equal, s(n) =
     * r(n) says of two terms, neither of which is a labelled null, that they are one, and o = s(o)
     * that infinitely many are.
     */
    @Test
    void obeysTheEquationsBetweenValues() throws Exception {
      var d =
          assertSameEval(
              """
              options require_consistency = false
              typeside Ty = literal { types T constants k l : T functions r s : T -> T
                equations r(l) = l }
              schema C = literal : Ty { entities X Y attributes t : X -> T u : Y -> T }
              instance I = literal : C {
                generators a b c e i : X f g h j : Y m n o : T
                equations s(m) = k s(n) = r(n) o = s(o)
                  a.t = r(s(m)) b.t = s(n) c.t = l e.t = m i.t = s(s(o))
                  f.u = r(k) g.u = r(n) h.u = r(l) j.u = s(o) }
              schema D = literal : Ty { entities P N }
              query Q = literal : C -> D {
                entity P -> { from x : X y : Y where x.t = y.u }
                entity N -> { from x : X where s(x.t) = k } }
              """);
      assertEquals(List.of(4, 1), sizes(d, "P", "N"));
    }

    /** With an equation with variables, the prover of the instance says which values are equal. */
    @Test
    void obeysTheEquationsOfTheTypeSide() throws Exception {
      var d =
          assertSameEval(
              """
              typeside Ty = literal {
                types T U constants k l : T functions s : T -> T r : T -> U
                equations forall x : T. s(s(x)) = x }
              schema C = literal : Ty {
                entities X Y attributes t : X -> T v : X -> U u : Y -> T w : Y -> U }
              instance I = literal : C {
                generators a b c : X d e : Y n : T
                equations a.t = s(s(k)) b.t = s(n) c.t = l d.u = k e.u = s(s(s(n)))
                  a.v = r(s(s(l))) b.v = r(k) d.w = r(l) e.w = r(s(k)) }
              schema D = literal : Ty { entities P R }
              query Q = literal : C -> D {
                entity P -> { from x : X y : Y where x.t = y.u }
                entity R -> { from x : X y : Y where x.v = y.w } }
              """);
      assertEquals(List.of(2, 1), sizes(d, "P", "R"));
    }

    /** A variable over a type, which has a value for each constant and for the labelled null. */
    @Test
    void rangesOverTheValuesOfAType() throws Exception {
      var d =
          assertSameEval(
              """
          options query_remove_redundancy = false
          typeside Ty = literal { types T constants k l : T }
          schema C = literal : Ty { entities X attributes t : X -> T }
          instance I = literal : C { generators a b c : X equations a.t = k b.t = k }
          schema D = literal : Ty {
            entities All Used Same
            foreign_keys as : Same -> Used of : Used -> All
            attributes v : Used -> T }
          query Q = literal : C -> D {
            entity All -> { from w : T }
            entity Used -> { from x : X w : T where x.t = w attributes v -> w
              foreign_keys of -> { w -> w } }
            entity Same -> { from y : X where y.t = k foreign_keys as -> { x -> y w -> y.t } } }
              """);
      assertEquals(List.of(3, 3, 2), sizes(d, "All", "Used", "Same"));
      assertText(d, Map.of("G3_as", 2, "G4_of", 3, "B5_v", 3));
    }

    /**
     * What Java computes: from no variable, from one in a condition on one and on two, and from the
     * values of two rows. d has no name, so that upper(d.name) is not computed, and is equal to
     * itself alone.
     */
    @Test
    void computesFunctionsInJava() throws Exception {
      var d =
          assertSameEval(
              NUMBERS
                  + """
                  schema D = literal : Ty {
                    entities None One Two Three Null Self
                    attributes v : Three -> S }
                  query Q = literal : C -> D {
                    entity None -> { from x : Emp where x.pay = plus(1, 1) }
                    entity One -> { from x : Emp where upper(x.name) = AL }
                    entity Two -> { from x : Dept y : Dept where upper(x.dname) = upper(y.dname) }
                    entity Three -> {
                      from x : Emp y : Emp where plus(x.pay, y.pay) = x.works.budget
                      attributes v -> cat(x.name, y.name) }
                    entity Null -> { from x : Emp y : Dept where upper(x.name) = y.dname }
                    entity Self -> { from x : Emp y : Emp where upper(x.name) = upper(y.name) } }
                  """);
      assertEquals(
          List.of(1, 2, 3, 2, 3, 6), sizes(d, "None", "One", "Two", "Three", "Null", "Self"));
    }

    private static final String EQUATIONS =
        """
        typeside Ty = literal { types T constants k l : T functions r s : T -> T
          equations r(l) = l %s }
        schema C = literal : Ty { entities X Y attributes t : X -> T u : Y -> T }
        schema D = literal : Ty { entities One Two }
        query Q = literal : C -> D {
          entity One -> { from x : X y : Y where r(x.t) = y.u }
          entity Two -> { from x : X y : Y where s(s(x.t)) = y.u } }
        """;

    /** An instance that egglog computed, whose type algebra leaves out what the type side says. */
    @Test
    void obeysTheTypeSideOfAnInstanceOfEgglogs() throws Exception {
      var d =
          assertSameEval(
              EQUATIONS.formatted("")
                  + """
                  instance I0 = literal : C { generators a : X b : Y equations a.t = l b.u = l }
                  mapping F = identity C
                  instance I = sigma F I0 {
                    options use_egglog_for_sigma = true egglog_path = "%s" }
                  """
                      .formatted(inCqlString(egglog)));
      assertEquals(List.of(1, 0), sizes(d, "One", "Two"));
    }

    /**
     * An instance can prove more than its equations say, or less: one with skolem nulls knows which
     * values are null, and one that CQL takes as an algebra uses no equation of the type side. H2,
     * to which CQL gives large instances over sql, has no function isNull.
     */
    @Test
    void asksTheInstanceWhatItProves() throws Exception {
      var program =
          """
          typeside Ty = sql
          schema C = literal : Ty { entities X attributes t : X -> Varchar }
          instance J = literal : C {
            generators a b c : X equations a.t = hello b.t = null c.t = null }
          schema D = literal : Ty { entities N P }
          query Q = literal : C -> D {
            entity N -> { from x : X where isNull(x.t) = true }
            entity P -> { from x : X y : X where isNull(x.t) = isNull(y.t) } }
          """;
      var d = assertSameEval(program + "instance I = skolem J\n");
      assertEquals(List.of(2, 5), sizes(d, "N", "P"));
      var sql =
          run(
              program
                  + "instance K = eval Q J { options eval_use_sql_above = 0 %s }"
                      .formatted(byEgglog()));
      assertNull(sql.env.exn);
      assertEquals(2, instance(sql, "K").algebra().size("N"));
      assertSameEval(
          EQUATIONS.formatted("forall x : T. s(s(x)) = x")
              + """
              instance I = literal : C {
                generators a : X b : Y equations a.t = l b.u = l
                options interpret_as_algebra = true }
              """);
    }

    /** Names that are words of egglog's own, or that it cannot read. */
    @Test
    void namesWhatEgglogCannotRead() throws Exception {
      var d =
          assertSameEval(
              """
              typeside Ty = literal { types "i64" constants "rule" "a;b" : "i64" }
              schema C = literal : Ty {
                entities "datatype" "(x"
                foreign_keys "set" : "datatype" -> "(x"
                attributes "run" : "(x" -> "i64" }
              instance I = literal : C {
                generators "0" "check" : "datatype" "(done)" "$y" : "(x"
                equations "0"."set" = "(done)" "check"."set" = "$y"
                  "(done)"."run" = "a;b" "$y"."run" = "rule" }
              schema D = literal : Ty {
                entities "two words" attributes "naïve" : "two words" -> "i64" }
              query Q = literal : C -> D {
                entity "two words" -> {
                  from "_" : "datatype" "Unit" : "(x"
                  where "_"."set" = "Unit" "Unit"."run" = "a;b"
                  attributes "naïve" -> "_"."set"."run" } }
              """);
      assertEquals(List.of(1), sizes(d, "two words"));
    }

    /** The transforms, checks and chases that evaluate a query do it by egglog too, if told. */
    @Test
    void servesWhatElseEvaluatesAQuery() throws Exception {
      var d =
          run(
              "options require_consistency = false "
                  + byEgglog()
                  + "\n"
                  + STAFF
                  + """
                  instance I2 = literal : C { generators p : Person equations p.boss = p }
                  transform h = literal : I2 -> I2 { generators p -> p }
                  transform evalH = eval Q h
                  instance J = eval Q I
                  transform eta = unit_query Q J
                  transform epsilon = counit_query Q I
                  constraints E = literal : C {
                    forall x : Person where x.boss = x.boss.boss -> where x.boss = x }
                  instance K = chase E I
                  command c = check E K
                  schema A = literal : Ty { entities X attributes t : X -> Name }
                  mapping F = identity A
                  instance I3 = literal : A { generators a b : X equations a.t = Al }
                  instance P = pi F I3
                  """);
      assertNull(d.env.exn);
      assertEquals(2, instance(d, "P").algebra().size("X"));
      assertEquals(1, instance(d, "K").algebra().size("Person"));
    }
  }
}
