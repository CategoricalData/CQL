package catdata.provers;

import static catdata.PathTestHelpers.inCqlString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import catdata.Pair;
import catdata.cql.Instance;
import catdata.cql.Term;
import catdata.cql.exp.Att;
import catdata.cql.exp.CqlMultiDriver;
import catdata.cql.exp.CqlParserFactory;
import catdata.cql.exp.Fk;
import catdata.cql.exp.Sym;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Unit tests for {@link EgglogSigma}: the program that CQL writes for a mapping and an instance,
 * what it says before egglog starts, and, in {@link AgainstEgglog}, the sigma itself, which has to
 * be the one that CQL computes without egglog.
 */
class EgglogSigmaTest {

  @TempDir Path dir;

  private static CqlMultiDriver run(String program) throws Exception {
    var d = new CqlMultiDriver(CqlParserFactory.getParser().parseProgram(program), null);
    d.start();
    return d;
  }

  private static String refusal(String program) throws Exception {
    return run(program).env.exn.getMessage();
  }

  /**
   * Departments become units and people become members. A person's boss becomes the member who
   * leads the person's unit, who is in that unit too.
   */
  private static final String STAFF =
      """
      typeside Ty = literal {
        types Name
        constants Al Bo : Name
        functions old : Name -> Name
        equations forall x : Name. old(old(x)) = old(x) }
      schema C = literal : Ty {
        entities Dept Person
        foreign_keys boss : Person -> Person works : Person -> Dept
        attributes dname : Dept -> Name was : Person -> Name }
      schema D = literal : Ty {
        entities Member Unit
        foreign_keys lead : Unit -> Member in : Member -> Unit
        path_equations Unit.lead.in = Unit
        attributes name : Member -> Name title : Unit -> Name }
      mapping F = literal : C -> D {
        entity Dept -> Unit attributes dname -> title
        entity Person -> Member
          foreign_keys boss -> in.lead works -> in
          attributes was -> lambda p. old(p.name) }
      instance I = literal : C {
        generators p : Person d : Dept n : Name
        equations p.boss = p p.works = d p.was = Al d.dname = n }
      """;

  /**
   * Of the source, egglog is given the number of each row and what F makes of its foreign keys and
   * attributes; of the target, everything but the equations of the type side.
   */
  @Test
  void writesTheProgramOfTheCograph() throws Exception {
    var d = run(STAFF);
    assertNull(d.env.exn);
    assertEquals(
        """
        (sort S0_Name)
        (constructor C0_Name (i64) S0_Name)
        (relation U0_Name (S0_Name))
        (sort S1_Member)
        (constructor C1_Member (i64) S1_Member)
        (relation U1_Member (S1_Member))
        (sort S2_Unit)
        (constructor C2_Unit (i64) S2_Unit)
        (relation U2_Unit (S2_Unit))
        (constructor F0_in (S1_Member) S2_Unit)
        (constructor F1_lead (S2_Unit) S1_Member)
        (constructor F2_name (S1_Member) S0_Name :cost 1000000)
        (constructor F3_old (S0_Name) S0_Name)
        (constructor F4_title (S2_Unit) S0_Name :cost 1000000)
        (rule ((= V0 (F0_in V1))) ((U2_Unit V0)))
        (rule ((U1_Member V1)) ((F0_in V1)))
        (rule ((= V0 (F1_lead V1))) ((U1_Member V0)))
        (rule ((U2_Unit V1)) ((F1_lead V1)))
        (rule ((= V0 (F2_name V1))) ((U0_Name V0)))
        (rule ((U1_Member V1)) ((F2_name V1)))
        (rule ((= V0 (F3_old V1))) ((U0_Name V0)))
        (rule ((= V0 (F4_title V1))) ((U0_Name V0)))
        (rule ((U2_Unit V1)) ((F4_title V1)))
        (rule ((U2_Unit V0_v)) ((union (F0_in (F1_lead V0_v)) V0_v)))
        (constructor A0_Dept (i64) S2_Unit)
        (constructor A1_Person (i64) S1_Member)
        (constructor N0_Name (i64) S0_Name :cost 1000)
        (U0_Name (C0_Name 0))
        (U0_Name (C0_Name 1))
        (U2_Unit (A0_Dept 0))
        (U1_Member (A1_Person 0))
        (U0_Name (N0_Name 0))
        (union (F1_lead (F0_in (A1_Person 0))) (A1_Person 0))
        (union (F0_in (A1_Person 0)) (A0_Dept 0))
        (union (F4_title (A0_Dept 0)) (N0_Name 0))
        (union (F3_old (F2_name (A1_Person 0))) (C0_Name 0))
        """,
        EgglogSigma.toEgglog(d.env.defs.maps.get("F"), d.env.defs.insts.get("I")));
  }

  @Test
  void refusesAMissingExecutable() throws Exception {
    var missing = dir.resolve("none");
    var message =
        refusal(
            STAFF
                + "instance J = sigma F I { options use_egglog_for_sigma = true egglog_path = \"%s\" }"
                    .formatted(inCqlString(missing)));
    assertTrue(message.contains("File does not exist: " + missing), message);
  }

  /** A sigma without end: each row has a successor, which is a new row. */
  private static final String ENDLESS =
      """
      typeside Ty = literal { types T }
      schema C = literal : Ty { entities A }
      schema D = literal : Ty { entities B foreign_keys next : B -> B }
      mapping F = literal : C -> D { entity A -> B }
      instance I = literal : C { generators a : A }
      """;

  /** The warning comes before egglog, whose path here names no file. */
  @Test
  void warnsOfASigmaThatMayHaveNoEndAsCqlDoes() throws Exception {
    var own = refusal(ENDLESS + "instance J = sigma F I");
    assertTrue(own.contains("may diverge"), own);
    assertEquals(
        own,
        refusal(
            ENDLESS
                + "instance J = sigma F I { options use_egglog_for_sigma = true egglog_path = \"%s\" }"
                    .formatted(inCqlString(dir.resolve("none")))));
  }

  /**
   * Sigma against a real egglog: the executable that the environment variable {@code CQL_EGGLOG}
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
      return " use_egglog_for_sigma = true egglog_path = \"%s\" ".formatted(inCqlString(egglog));
    }

    /**
     * Asserts that both sigmas of I along F are one instance. They have the same generators and
     * labelled nulls, so each term over these is a row, or a value, of both.
     */
    private CqlMultiDriver assertSameSigma(String program, String options) throws Exception {
      var d =
          run(
              program
                  + "instance Own = sigma F I { options %s }\n".formatted(options)
                  + "instance Egg = sigma F I { options %s %s }\n".formatted(options, byEgglog()));
      assertNull(d.env.exn);
      assertSame(instance(d, "Own"), instance(d, "Egg"));
      return d;
    }

    private <Gen, Sk, X, Y> Instance<String, String, Sym, Fk, Att, Gen, Sk, X, Y> instance(
        CqlMultiDriver d, String name) {
      return d.env.defs.insts.get(name);
    }

    private <Gen, Sk, X, Y, W, Z> void assertSame(
        Instance<String, String, Sym, Fk, Att, Gen, Sk, X, Y> own,
        Instance<String, String, Sym, Fk, Att, Gen, Sk, W, Z> egg) {
      List<Term<String, String, Sym, Fk, Att, Gen, Sk>> values = new ArrayList<>();
      for (var en : own.schema().ens) {
        assertEquals(own.algebra().size(en), egg.algebra().size(en), en);
        Set<W> rows = new HashSet<>();
        for (var x : own.algebra().en(en)) {
          Term<String, String, Sym, Fk, Att, Gen, Sk> row = own.algebra().repr(en, x).convert();
          var w = egg.algebra().intoX(row);
          assertTrue(rows.add(w), () -> row + " is another row of " + en);
          assertEquals(x, own.algebra().intoX(egg.algebra().repr(en, w).convert()));
          for (var fk : own.schema().fksFrom(en)) {
            var target = own.schema().fks.get(fk).second;
            assertEquals(
                egg.algebra().intoX(own.algebra().repr(target, own.algebra().fk(fk, x)).convert()),
                egg.algebra().fk(fk, w));
          }
          for (var att : own.schema().attsFrom(en)) {
            Term<String, String, Sym, Fk, Att, Gen, Sk> value = Term.Att(att, row);
            values.add(value);
            assertEqual(own, value, egg.algebra().reprT(egg.algebra().att(att, w)));
            assertEqual(egg, value, own.algebra().reprT(own.algebra().att(att, x)));
          }
        }
      }
      own.gens()
          .entrySet(
              (gen, en) ->
                  assertEquals(
                      egg.algebra().gen(gen),
                      egg.algebra()
                          .intoX(own.algebra().repr(en, own.algebra().gen(gen)).convert())));
      own.sks()
          .keySet(
              sk -> {
                Term<String, String, Sym, Fk, Att, Gen, Sk> value = Term.Sk(sk);
                values.add(value);
                assertEqual(own, value, egg.algebra().reprT(egg.algebra().sk(sk)));
                assertEqual(egg, value, own.algebra().reprT(own.algebra().sk(sk)));
              });
      assertEquals(own.algebra().talg().sks.size(), egg.algebra().talg().sks.size());
      for (var a : values) {
        for (var b : values) {
          if (own.type(a).equals(own.type(b))) {
            assertEquals(own.dp().eq(null, a, b), egg.dp().eq(null, a, b), a + " = " + b);
          }
        }
      }
    }

    private <Gen, Sk, X, Y> void assertEqual(
        Instance<String, String, Sym, Fk, Att, Gen, Sk, X, Y> i,
        Term<String, String, Sym, Fk, Att, Gen, Sk> a,
        Term<String, String, Sym, Fk, Att, Gen, Sk> b) {
      assertTrue(i.dp().eq(null, a, b), () -> a + " = " + b + " is not true in\n" + i);
    }

    /**
     * Two departments that a path equation makes one, a department whose leader is a row that no
     * row of the source goes to, an attribute under a function, and labelled nulls.
     */
    @Test
    void isTheSigmaThatCqlComputes() throws Exception {
      assertSameSigma(STAFF, "require_consistency = false");
      var d =
          assertSameSigma(
              STAFF.substring(0, STAFF.indexOf("instance I"))
                  + """
                  instance I = literal : C {
                    generators p q r : Person d e f : Dept m n : Name
                    equations p.boss = q q.boss = q r.boss = r q.works = d p.works = e
                      r.was = old(m) q.was = r.was d.dname = n f.dname = Bo
                    options require_consistency = false }
                  """,
              "require_consistency = false");
      // d and e, which are one; f; and the unit of r
      assertEquals(3, instance(d, "Egg").algebra().size("Unit"));
      // p, q, r, and the leader of f
      assertEquals(4, instance(d, "Egg").algebra().size("Member"));
    }

    /**
     * An entity without rows, two entities that go to one, one that nothing goes to, and rows that
     * share a value that nothing else is known of.
     */
    @Test
    void takesTheRowsOfSeveralEntitiesToOne() throws Exception {
      var d =
          assertSameSigma(
              """
              typeside Ty = literal { types T constants k : T }
              schema C = literal : Ty {
                entities A B Empty
                foreign_keys ab : A -> B toA : Empty -> A
                attributes a : A -> T b : B -> T e : Empty -> T }
              schema D = literal : Ty {
                entities X Y Unused
                foreign_keys f : X -> X toY : X -> Y out : Unused -> X
                path_equations X.f.f = X
                attributes x : X -> T y : Y -> T }
              mapping F = literal : C -> D {
                entity A -> X foreign_keys ab -> f attributes a -> x
                entity B -> X attributes b -> lambda b. b.toY.y
                entity Empty -> X foreign_keys toA -> identity attributes e -> lambda e. k }
              instance I = literal : C {
                generators a c d : A b : B equations a.ab = b c.a = k a.a = b.b d.a = a.a }
              """,
              "");
      assertEquals(6, instance(d, "Egg").algebra().size("X"));
      assertEquals(0, instance(d, "Egg").algebra().size("Unused"));
    }

    /** A row is shown by a term over the generators, and a value nothing is known of by its row. */
    @Test
    void showsRowsAndValuesAsCqlDoes() throws Exception {
      var d =
          assertSameSigma(
              STAFF.substring(0, STAFF.indexOf("instance I"))
                  + """
                  instance I = literal : C {
                    generators d : Dept p : Person n : Name equations d.dname = n p.boss = p }
                  """,
              "");
      assertEquals(
          Set.of(
              "Unit d",
              "d.title = n",
              "Member d.lead",
              "d.lead.name = d.lead.name",
              "Member p",
              "p.name = p.name",
              "Unit p.in",
              "p.in.title = p.in.title"),
          shown(instance(d, "Egg")));
      assertEquals(shown(instance(d, "Own")), shown(instance(d, "Egg")));
    }

    private <X, Y> Set<String> shown(
        Instance<String, String, Sym, Fk, Att, String, String, X, Y> i) {
      Set<String> ret = new HashSet<>();
      for (var en : i.schema().ens) {
        for (var x : i.algebra().en(en)) {
          var row = i.algebra().printX(en, x);
          ret.add(en + " " + row);
          for (var att : i.schema().attsFrom(en)) {
            var type = i.schema().atts.get(att).second;
            var value = i.algebra().att(att, x);
            ret.add(
                row
                    + "."
                    + att
                    + " = "
                    + value.toString(
                        y -> i.algebra().printY(type, y).toString(), String::valueOf, false));
          }
        }
      }
      return ret;
    }

    /** Names that are words of egglog's own, or that it cannot read. */
    @Test
    void namesWhatEgglogCannotRead() throws Exception {
      assertSameSigma(
          """
          typeside Ty = literal { types "String" constants "rule" "a;b" : "String" }
          schema C = literal : Ty {
            entities "datatype" "(x"
            foreign_keys "set" : "datatype" -> "(x" "set" : "(x" -> "(x"
            attributes "run" : "(x" -> "String" }
          schema D = literal : Ty {
            entities "two words" foreign_keys "A0" : "two words" -> "two words"
            path_equations "two words"."A0"."A0" = "two words"."A0"
            attributes "naïve" : "two words" -> "String" }
          mapping F = literal : C -> D {
            entity "datatype" -> "two words" foreign_keys "set" -> "A0"
            entity "(x" -> "two words" foreign_keys "set" -> "A0" attributes "run" -> "naïve" }
          instance I = literal : C {
            generators "0" "check" : "datatype" "(done)" : "(x" "$y" : "String"
            equations "(done)"."set" = "(done)" "0"."set" = "(done)" "(done)"."run" = "a;b"
              "check"."set"."set" = "check"."set" "check"."set"."run" = "$y" }
          """,
          "");
    }

    /**
     * With s(t(x)) = x egglog would give every value another without end. It is not given the
     * equations of the type side: which values are equal the second prover decides.
     */
    @Test
    void endsWhereTheTypeSideHasEquations() throws Exception {
      var d =
          assertSameSigma(
              """
              typeside Ty = literal {
                types T constants k : T functions s t : T -> T
                equations forall x : T. s(t(x)) = x }
              schema C = literal : Ty { entities A attributes a b : A -> T }
              schema D = literal : Ty {
                entities B attributes c d : B -> T
                observation_equations forall x : B. x.c = t(x.d) }
              mapping F = literal : C -> D {
                entity A -> B attributes a -> lambda x. s(x.c) b -> d }
              instance I = literal : C {
                generators x y : A n : T equations x.a = s(t(k)) y.b = n }
              """,
              "require_consistency = false");
      // s(t(x.d)) = s(x.c) = s(t(k)), so x.d is k
      Term<String, String, Sym, Fk, Att, String, String> xd =
          Term.Att(Att.Att("B", "d"), Term.Gen("x"));
      Term<String, String, Sym, Fk, Att, String, String> k =
          Term.Sym(Sym.Sym("k", new Pair<>(List.of(), "T")), List.of());
      Instance<String, String, Sym, Fk, Att, String, String, Object, Object> egg =
          instance(d, "Egg");
      assertTrue(egg.dp().eq(null, xd, k));
    }

    /** Values of the sql type side, one of which is shared, and nulls. */
    @Test
    void takesValuesOfTheSqlTypeSide() throws Exception {
      assertSameSigma(
          """
          schema C = literal : sql {
            entities Emp Dept
            foreign_keys works : Emp -> Dept
            attributes name : Emp -> Varchar age : Emp -> Integer dname : Dept -> Varchar }
          schema D = literal : sql {
            entities Person
            foreign_keys head : Person -> Person
            path_equations Person.head.head = Person.head
            attributes called : Person -> Varchar years : Person -> Integer team : Person -> Varchar
            observation_equations forall p : Person. p.team = p.head.team }
          mapping F = literal : C -> D {
            entity Emp -> Person
              foreign_keys works -> head attributes name -> called age -> years
            entity Dept -> Person attributes dname -> team }
          instance I = literal : C {
            generators a b c : Emp d e : Dept
            equations a.name = "Al (senior); x" b.name = "Bo" a.age = 41 b.age = 41 a.works = d
              b.works = d c.works = e d.dname = "Bo" }
          """,
          "prover = completion");
    }

    /**
     * A labelled null that the instance makes a constant, a term over another, or another; and one,
     * p, that only the merge of two rows makes a constant.
     */
    @Test
    void knowsWhatEachLabelledNullIs() throws Exception {
      var d =
          assertSameSigma(
              """
              typeside Ty = literal { types T constants k : T functions g : T -> T }
              schema C = literal : Ty {
                entities A B foreign_keys f : A -> B attributes a : A -> T b : B -> T }
              schema D = literal : Ty { entities X attributes x : X -> T }
              mapping F = literal : C -> D {
                entity A -> X foreign_keys f -> identity attributes a -> x
                entity B -> X attributes b -> x }
              instance I = literal : C {
                generators a : A l m n o p q : T
                equations l = k m = g(q) n = o a.a = p a.f.b = k }
              """,
              "");
      Instance<String, String, Sym, Fk, Att, String, String, Object, Object> egg =
          instance(d, "Egg");
      assertEquals("k", egg.algebra().sk("l").toString());
      assertEquals("k", egg.algebra().sk("p").toString());
      assertEquals(egg.algebra().sk("n"), egg.algebra().sk("o"));
      // q, and n or o
      assertEquals(2, egg.algebra().talg().sks.size());
    }

    /** Equations that no value shows are kept, and are those of CQL's own sigma. */
    @Test
    void keepsTheEquationsBetweenValues() throws Exception {
      var d =
          assertSameSigma(
              """
              typeside Ty = literal { types T constants k : T functions f g : T -> T }
              schema C = literal : Ty { entities A attributes a : A -> T }
              schema D = literal : Ty {
                entities B attributes b c : B -> T
                observation_equations forall x : B. f(x.b) = g(x.c) }
              mapping F = literal : C -> D { entity A -> B attributes a -> lambda x. f(x.b) }
              instance I = literal : C {
                generators x y : A m n : T equations x.a = k y.a = f(m) f(m) = g(n)
                options require_consistency = false }
              """,
              "require_consistency = false");
      assertFalse(instance(d, "Egg").algebra().hasFreeTypeAlgebra());
    }

    /** Two constants that a merge of rows makes one value, and two numbers, are both refused. */
    @Test
    void refusesWhatCqlRefuses() throws Exception {
      var merge =
          """
          schema C = literal : Ty {
            entities A B foreign_keys f : A -> B attributes a : A -> T b : B -> T }
          schema D = literal : Ty { entities X attributes x : X -> T }
          mapping F = literal : C -> D {
            entity A -> X foreign_keys f -> identity attributes a -> x
            entity B -> X attributes b -> x }
          instance I = literal : C { generators a : A equations a.a = 1 a.f.b = 2 }
          """;
      var constants = "typeside Ty = literal { types T constants 1 2 : T }\n" + merge;
      var numbers =
          """
          typeside Ty = literal {
            external_types T -> "java.lang.Integer"
            external_parsers T -> "x => java.lang.Integer.parseInt(x)" }
          """
              + merge;
      for (var program : List.of(constants, numbers)) {
        var own = refusal(program + "instance J = sigma F I");
        var egg = refusal(program + "instance J = sigma F I { options" + byEgglog() + "}");
        var says =
            program.equals(constants)
                ? "Not necessarily conservative over the typeside"
                : "Contradictions: ";
        assertTrue(own.contains(says), own);
        assertTrue(egg.contains(says), egg);
      }
    }

    /** What the type side computes in Java is computed once egglog has ended. */
    @Test
    void computesValuesInJava() throws Exception {
      assertSameSigma(
          """
          typeside Ty = literal {
            external_types N -> "java.lang.Integer"
            external_parsers N -> "x => java.lang.Integer.parseInt(x)"
            external_functions plus : N, N -> N = "(x, y) => x + y" }
          schema C = literal : Ty { entities A attributes a b : A -> N }
          schema D = literal : Ty {
            entities B attributes b c : B -> N
            observation_equations forall x : B. x.c = plus(x.b, 1) }
          mapping F = literal : C -> D {
            entity A -> B attributes a -> b b -> lambda x. plus(x.c, x.b) }
          instance I = literal : C {
            generators x y z : A n : N equations x.a = 2 x.b = 5 y.a = n z.a = plus(1, 1) }
          """,
          "");
    }

    /** The transforms that a sigma is part of go by its generators, whichever way it was made. */
    @Test
    void servesTheTransformsOfASigma() throws Exception {
      var d =
          run(
              "options require_consistency = false "
                  + byEgglog()
                  + "\n"
                  + STAFF
                  + """
                  instance I2 = literal : C {
                    generators p q : Person d : Dept n : Name
                    equations p.boss = p p.works = d p.was = Al d.dname = n q.boss = p }
                  transform h = literal : I -> I2 { generators p -> p d -> d n -> n }
                  instance J = sigma F I
                  instance J2 = sigma F I2
                  transform sigmaH = sigma F h
                  transform eta = unit F I
                  transform epsilon = counit F J
                  """);
      assertNull(d.env.exn);
      assertEquals(
          instance(d, "J").algebra().size("Member"),
          d.env.defs.trans.get("sigmaH").src().algebra().size("Member"));
      assertTrue(instance(d, "J").algebra().toStringProver().startsWith("Egglog-sigma"));
    }

    /** An aggregate asks the instance for the term of a row, and does not say of which entity. */
    @Test
    void servesAnAggregate() throws Exception {
      var d =
          run(
              "options allow_aggregation_unsafe = true "
                  + byEgglog()
                  + """

                  typeside Ty = literal {
                    external_types N -> "java.lang.Integer"
                    external_parsers N -> "x => java.lang.Integer.parseInt(x)"
                    external_functions plus : N, N -> N = "(x, y) => x + y" }
                  schema C = literal : Ty {
                    entities Dept Emp
                    foreign_keys works : Emp -> Dept
                    attributes pay : Emp -> N }
                  mapping F = identity C
                  instance I = literal : C {
                    generators a b c : Emp d e : Dept
                    equations a.works = d b.works = d c.works = e a.pay = 1 b.pay = 2 c.pay = 4 }
                  instance J = sigma F I
                  schema T = literal : Ty { entities Cost attributes total : Cost -> N }
                  query Q = literal : C -> T {
                    entity Cost -> {
                      from d : Dept
                      attributes
                        total -> from x : Emp where x.works = d return x.pay
                          aggregate 0 lambda s t. plus(s, t) } }
                  instance K = eval Q J
                  """);
      assertNull(d.env.exn);
      var costs = this.<Object, Object, Object, Object>instance(d, "K").algebra();
      Set<Object> totals = new HashSet<>();
      costs.en("Cost").forEach(x -> totals.add(costs.att(Att.Att("Cost", "total"), x).obj()));
      assertEquals(Set.of(3, 4), totals);
    }

    @Test
    void knowsItsOwnGeneratorsAndNullsOnly() throws Exception {
      var d = assertSameSigma(STAFF, "require_consistency = false");
      var egg = this.<Object, Object, Object, Object>instance(d, "Egg").algebra();
      assertThrows(RuntimeException.class, () -> egg.gen("nobody"));
      assertThrows(RuntimeException.class, () -> egg.sk("nothing"));
    }

    @Test
    void endsAtTheTimeoutWhereTheSigmaHasNoEnd() throws Exception {
      var message =
          refusal(
              "options diverge_warn = false\n"
                  + ENDLESS
                  + "instance J = sigma F I { options timeout = 2 %s }".formatted(byEgglog()));
      assertTrue(message.contains("Timeout after 2 seconds"), message);
    }
  }
}
