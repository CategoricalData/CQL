package catdata.cql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import catdata.Program;
import catdata.cql.exp.CqlMultiDriver;
import catdata.cql.exp.CqlParserFactory;
import catdata.cql.exp.Exp;
import catdata.ide.Example;
import catdata.ide.Examples;
import catdata.ide.Language;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * JUnit 5 wrapper around the existing CQL self-test. Runs all built-in CQL examples and verifies
 * they execute without exceptions.
 */
class CqlExamplesTest {

  /** Names to skip (require external resources or are too slow). */
  private static final Set<String> SKIP = CqlTester.NON_RUNNABLE;

  @Test
  @Tag("integration")
  void allBuiltInExamplesShouldPass() {
    Map<String, Throwable> failures =
        CqlTester.deleteFilesCreatedDuring(
            () -> {
              return CqlTester.doSelfTestSilent();
            });

    if (!failures.isEmpty()) {
      StringBuilder sb = new StringBuilder("CQL example failures:\n");
      for (Map.Entry<String, Throwable> entry : failures.entrySet()) {
        sb.append("  - ")
            .append(entry.getKey())
            .append(": ")
            .append(entry.getValue().getMessage())
            .append("\n");
      }
      fail(sb.toString());
    }
  }

  @Test
  void parserShouldLoadAllExamples() {
    for (Example e : Examples.getExamples(Language.CQL)) {
      if (SKIP.contains(e.getName())) continue;

      try {
        Program<Exp<?>> prog = CqlParserFactory.getParser().parseProgram(e.getText());
        assertTrue(
            prog.exps.size() > 0,
            "Example '" + e.getName() + "' should have at least one expression");
      } catch (Exception ex) {
        fail("Failed to parse example '" + e.getName() + "': " + ex.getMessage());
      }
    }
  }

  /**
   * The examples that read or write files keep them in a subdirectory of their own, so that other
   * files in the working directory, or the files of an earlier run, cannot change what they import
   * (#180).
   */
  @Test
  @Tag("integration")
  void examplesWithFilesWriteNoneIntoTheWorkingDirectory() {
    Set<Path> before = filesOfTheWorkingDirectory();
    Map<String, String> failures = new TreeMap<>();
    Set<Path> created =
        CqlTester.deleteFilesCreatedDuring(
            () -> {
              for (String name : List.of("CSV", "JSON", "XML", "RDF Jena")) {
                Throwable t = run(name);
                if (t != null) {
                  failures.put(name, String.valueOf(t.getMessage()));
                }
              }
              Set<Path> after = filesOfTheWorkingDirectory();
              after.removeAll(before);
              return after;
            });
    assertEquals(Map.of(), failures);
    assertEquals(Set.of(), created);
  }

  private static Set<Path> filesOfTheWorkingDirectory() {
    try (Stream<Path> s = Files.list(Path.of(""))) {
      return s.filter(Files::isRegularFile).collect(Collectors.toCollection(HashSet::new));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /** Runs the built-in example of this name, and returns its error, or null. */
  private static Throwable run(String name) {
    Example example =
        Examples.getExamples(Language.CQL).stream()
            .filter(e -> e.getName().equals(name))
            .findFirst()
            .orElseThrow(() -> new AssertionError(name + " example not found"));
    try {
      Program<Exp<?>> prog = CqlParserFactory.getParser().parseProgram(example.getText());
      CqlMultiDriver driver = new CqlMultiDriver(prog, null);
      driver.start(); // blocks
      return driver.env.exn;
    } catch (Throwable t) {
      return t;
    }
  }
}
