package catdata.cql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import catdata.Pair;
import catdata.Util;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.CqlProver.ProverName;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.EnumSource.Mode;

class CqlOptionsTest {

  private static Object dflt(CqlOption op) {
    return CqlOptions.initialOptions.getOrDefault(op);
  }

  /** What {@code options op = value} in a CQL expression stores for op. */
  private static Object parse(CqlOption op, String value) {
    return new CqlOptions(Map.of(op.toString(), value), CqlOptions.initialOptions).options.get(op);
  }

  private static String message(Executable e) {
    return assertThrows(RuntimeException.class, e).getMessage();
  }

  /**
   * A value of the same type as d, as a CQL program writes it, and the value it should parse to.
   * Booleans are negated so that a parse that returned the default would be caught.
   */
  private static Pair<String, Object> sample(Object d) {
    if (d instanceof Boolean b) {
      return new Pair<>(Boolean.toString(!b), !b);
    } else if (d instanceof Integer) {
      return new Pair<>("7", 7);
    } else if (d instanceof Long) {
      return new Pair<>("7", 7L);
    } else if (d instanceof Float) {
      return new Pair<>("0.25", 0.25f);
    } else if (d instanceof Character) {
      return new Pair<>("x", 'x');
    } else if (d instanceof ProverName) {
      return new Pair<>("free", ProverName.free);
    } else if (d instanceof String) {
      return new Pair<>("abc", "abc");
    }
    throw new IllegalArgumentException("no sample for " + d);
  }

  @Nested
  class Defaults {

    @Test
    void initialOptionsHoldsNoExplicitOption() {
      assertTrue(CqlOptions.initialOptions.options.isEmpty());
    }

    @Test
    void givesTheDocumentedDefaults() {
      assertEquals(ProverName.auto, dflt(CqlOption.prover));
      assertEquals(ProverName.auto, dflt(CqlOption.second_prover));
      assertEquals(16 * 1024, dflt(CqlOption.eval_use_sql_above));
      assertEquals(30L, dflt(CqlOption.timeout));
      assertEquals(10L, dflt(CqlOption.static_timeout));
      assertEquals(Integer.MAX_VALUE, dflt(CqlOption.talg_reduction));
      assertEquals(Runtime.getRuntime().availableProcessors(), dflt(CqlOption.num_threads));
      assertEquals('"', dflt(CqlOption.csv_quote_char));
      assertEquals(0.5f, dflt(CqlOption.eval_join_selectivity));
      assertEquals(ExternalCodeUtils.LANG_JS, dflt(CqlOption.graal_language));
      assertEquals("jdbc:h2:mem:db1;DB_CLOSE_DELAY=-1", dflt(CqlOption.jdbc_default_string));
      assertEquals(3, dflt(CqlOption.toCoQuery_max_term_size));
      assertEquals("cql_env", dflt(CqlOption.js_env_name));
    }

    @Test
    void completionPrecedenceIsTheOnlyNullDefault() {
      Set<CqlOption> nulls =
          Arrays.stream(CqlOption.values())
              .filter(op -> dflt(op) == null)
              .collect(Collectors.toSet());
      assertEquals(Set.of(CqlOption.completion_precedence), nulls);
    }

    /** The comment above getDefault says anything unsafe should default to false. */
    @Test
    void twoUnsafeOptionsDefaultToTrue() {
      Set<CqlOption> on =
          Arrays.stream(CqlOption.values())
              .filter(op -> op.toString().contains("unsafe") && Boolean.TRUE.equals(dflt(op)))
              .collect(Collectors.toSet());
      assertEquals(
          Set.of(CqlOption.allow_sql_import_all_unsafe, CqlOption.allow_java_eqs_unsafe), on);
    }
  }

  @Nested
  class Parsing {

    @ParameterizedTest
    @EnumSource(
        value = CqlOption.class,
        mode = Mode.EXCLUDE,
        names = {"toCoQuery_max_term_size", "completion_precedence"})
    void parsesAValueOfTheTypeOfTheDefault(CqlOption op) {
      Pair<String, Object> s = sample(dflt(op));
      assertEquals(s.second, parse(op, s.first));
    }

    @Test
    void keepsTheCompletionPrecedenceAsWritten() {
      assertEquals("a b c", parse(CqlOption.completion_precedence, "a b c"));
    }

    /** The default and the only reader (QueryExpDeltaCoEval) use an integer. */
    @Test
    void toCoQueryMaxTermSizeRejectsAnInteger() {
      assertEquals(
          "In {toCoQuery_max_term_size=5}, neither true nor false: 5",
          message(() -> parse(CqlOption.toCoQuery_max_term_size, "5")));
    }

    @Test
    void toCoQueryMaxTermSizeParsesABoolean() {
      assertEquals(true, parse(CqlOption.toCoQuery_max_term_size, "true"));
    }

    @Test
    void readsBooleansInAnyCase() {
      assertEquals(true, parse(CqlOption.emit_ids, "TRUE"));
      assertEquals(false, parse(CqlOption.emit_ids, "False"));
    }

    @Test
    void rejectsAWordThatIsNotABoolean() {
      assertEquals(
          "In {emit_ids=yes}, neither true nor false: yes",
          message(() -> parse(CqlOption.emit_ids, "yes")));
    }

    @Test
    void rejectsACharacterOptionOfAnotherLength() {
      assertEquals(
          "Expected a character, instead received ab",
          message(() -> parse(CqlOption.csv_quote_char, "ab")));
      assertEquals(
          "Expected a character, instead received ",
          message(() -> parse(CqlOption.csv_quote_char, "")));
    }

    @Test
    void reportsABadNumberWithoutTheOptionName() {
      assertEquals(
          "For input string: \"abc\"", message(() -> parse(CqlOption.eval_use_sql_above, "abc")));
      assertEquals("For input string: \"1.5\"", message(() -> parse(CqlOption.timeout, "1.5")));
    }

    @Test
    void rejectsAnUnknownProver() {
      assertEquals(
          "No enum constant catdata.cql.CqlProver.ProverName.magic",
          message(() -> parse(CqlOption.prover, "magic")));
    }

    /** The parser accepts only option names, so a CQL program cannot reach this. */
    @Test
    void rejectsAnUnknownOptionName() {
      assertEquals(
          "No enum constant catdata.cql.CqlOptions.CqlOption.no_such_option",
          message(() -> new CqlOptions(Map.of("no_such_option", "1"), CqlOptions.initialOptions)));
    }

    @Test
    void rejectsAMissingValue() {
      Map<String, String> m = new HashMap<>();
      m.put("emit_ids", null);
      assertEquals(
          "No option named emit_ids in options",
          message(() -> new CqlOptions(m, CqlOptions.initialOptions)));
    }

    @Test
    void overridesTheDefaultsAndLeavesThemUnchanged() {
      CqlOptions defaults = new CqlOptions(ProverName.free);
      CqlOptions ops = new CqlOptions(Map.of("timeout", "5"), defaults);
      assertEquals(Map.of(CqlOption.prover, ProverName.free, CqlOption.timeout, 5L), ops.options);
      assertEquals(Map.of(CqlOption.prover, ProverName.free), defaults.options);
    }
  }

  @Nested
  class Getters {

    @Test
    void readEachTypeFromAMapOfStrings() {
      assertEquals(true, CqlOption.emit_ids.getBoolean(Map.of("emit_ids", "true")));
      assertEquals('x', CqlOption.csv_quote_char.getChar(Map.of("csv_quote_char", "x")));
      assertEquals(
          0.25f, CqlOption.eval_join_selectivity.getFloat(Map.of("eval_join_selectivity", "0.25")));
      assertEquals(7, CqlOption.start_ids_at.getInteger(Map.of("start_ids_at", "7")));
      assertEquals(7L, CqlOption.timeout.getLong(Map.of("timeout", "7")));
      assertEquals(ProverName.e, CqlOption.prover.getDPName(Map.of("prover", "e")));
    }

    @Test
    void requireTheirOwnName() {
      assertEquals(
          "No option named timeout in options",
          message(() -> CqlOption.timeout.getLong(Map.of("static_timeout", "7"))));
    }

    /** getNat has no callers; IdeOptions has its own. */
    @Test
    void getNatAcceptsZeroAndRejectsNegativesAsNotNonZero() {
      assertEquals(0, CqlOption.start_ids_at.getNat(Map.of("start_ids_at", "0")));
      assertEquals(
          "Expected non-zero integer for start_ids_at",
          message(() -> CqlOption.start_ids_at.getNat(Map.of("start_ids_at", "-1"))));
    }
  }

  @Nested
  class Lookup {

    private final CqlOptions ops = new CqlOptions(CqlOptions.initialOptions, CqlOption.timeout, 5L);

    @Test
    void prefersTheExpressionMapThenTheOptionsThenTheDefault() {
      assertEquals(9L, ops.getOrDefault(Map.of("timeout", "9"), CqlOption.timeout));
      assertEquals(5L, ops.getOrDefault(Map.of("static_timeout", "9"), CqlOption.timeout));
      assertEquals(10L, ops.getOrDefault(Map.of(), CqlOption.static_timeout));
    }

    @Test
    void getOrDefaultFallsBackOnlyForAMissingOption() {
      assertEquals(5L, ops.getOrDefault(CqlOption.timeout));
      assertEquals(10L, ops.getOrDefault(CqlOption.static_timeout));
    }

    @Test
    void theTwoLookupsDisagreeOnAStoredNull() {
      CqlOptions nul = new CqlOptions(CqlOptions.initialOptions, CqlOption.timeout, null);
      assertEquals(30L, nul.getOrDefault(CqlOption.timeout));
      assertNull(nul.getOrDefault(Map.of(), CqlOption.timeout));
    }

    @Test
    void getRequiresAnExplicitOption() {
      assertEquals(5L, ops.get(CqlOption.timeout));
      assertEquals(
          "Missing required option static_timeout",
          message(() -> ops.get(CqlOption.static_timeout)));
    }

    @Test
    void addingAnOptionCopiesTheRest() {
      CqlOptions more = new CqlOptions(ops, CqlOption.emit_ids, false);
      assertEquals(Map.of(CqlOption.timeout, 5L, CqlOption.emit_ids, false), more.options);
      assertEquals(Map.of(CqlOption.timeout, 5L), ops.options);
    }

    @Test
    void aProverNameIsTheOnlyOption() {
      assertEquals(Map.of(CqlOption.prover, ProverName.e), new CqlOptions(ProverName.e).options);
    }
  }

  @Nested
  class Names {

    @Test
    void optionNamesListsEveryOptionInAlphanumericOrder() {
      List<String> names = new ArrayList<>(CqlOptions.optionNames());
      assertEquals(
          Arrays.stream(CqlOption.values()).map(CqlOption::toString).collect(Collectors.toSet()),
          new HashSet<>(names));
      assertEquals(CqlOption.values().length, names.size());
      for (int i = 1; i < names.size(); i++) {
        assertTrue(Util.AlphabeticalComparator.compare(names.get(i - 1), names.get(i)) < 0);
      }
      assertEquals("active_domain", names.get(0));
      assertEquals("varchar_length", names.get(names.size() - 1));
    }

    /** The local list shadows the static field, which stays null. */
    @Test
    void optionNamesIsRebuiltOnEveryCall() {
      assertNotSame(CqlOptions.optionNames(), CqlOptions.optionNames());
    }

    @Test
    void proverOptionNamesIsBuiltOnce() {
      assertSame(CqlOptions.proverOptionNames(), CqlOptions.proverOptionNames());
    }

    @Test
    void proverOptionNamesListsTheEgglogOptionsTwice() {
      List<CqlOption> names = new ArrayList<>(CqlOptions.proverOptionNames());
      assertEquals(24, names.size());
      assertEquals(22, new HashSet<>(names).size());
      assertEquals(2, names.stream().filter(op -> op == CqlOption.egglog_bound).count());
      assertEquals(2, names.stream().filter(op -> op == CqlOption.egglog_path).count());
      assertTrue(names.contains(CqlOption.prover));
      assertFalse(names.contains(CqlOption.timeout));
    }
  }

  @Nested
  class Equality {

    @Test
    void comparesTheOptions() {
      CqlOptions a = new CqlOptions(ProverName.free);
      CqlOptions b = new CqlOptions(ProverName.free);
      assertEquals(a, b);
      assertEquals(a.hashCode(), b.hashCode());
      assertEquals(a, a);
      assertNotEquals(a, new CqlOptions(ProverName.e));
      assertFalse(a.equals(null));
      assertFalse(a.equals("prover = free"));
    }

    @Test
    void printsOneOptionPerLine() {
      assertEquals("prover = free", new CqlOptions(ProverName.free).toString());
    }
  }

  @Nested
  class Help {

    private final String msg = CqlOptions.getMsg();

    @Test
    void listsEveryDefault() {
      assertTrue(
          msg.startsWith(
              "Options are specified in each CQL expression.\n"
                  + "Here are the available options and their defaults:\n\n\t"),
          msg);
      for (CqlOption op : CqlOption.values()) {
        Object d = dflt(op);
        String line = d == null ? op + " has a null default " : op + " = " + d;
        assertTrue(msg.contains("\n\t" + line + "\n"), line);
      }
    }

    @Test
    void endsWithTheProversTheLanguagesAndAPointerToTheManual() {
      assertTrue(msg.contains("completion_precedence = \"a b c\" means a < b < c"));
      assertTrue(msg.contains("Available provers: " + Arrays.toString(ProverName.values())));
      assertTrue(msg.contains("Available Graal languages: ["));
      assertTrue(
          msg.endsWith(
              "Option descriptions are available in the CQL manual, see http://categoricaldata.net"));
    }
  }
}
