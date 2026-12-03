package catdata.cql.exp;

import static catdata.PathTestHelpers.inCqlString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import catdata.cql.Instance;
import catdata.cql.Kind;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Unit tests for {@link InstExpJsonAll}, {@code import_json_ld_all "file" : rdf}, which writes a
 * JSON file as Turtle to a temporary file and reads that as {@link InstExpRdfAll} does. The
 * temporary file is deleted once it has been read, and when the conversion fails.
 */
class InstExpJsonAllTest {

  @TempDir Path dir;

  /** The Turtle files of this import in Java's temporary directory. */
  static Set<String> turtle() throws IOException {
    try (Stream<Path> s = Files.list(Path.of(System.getProperty("java.io.tmpdir")))) {
      return s.map(p -> p.getFileName().toString())
          .filter(n -> n.startsWith("jsonload") && n.endsWith(".ttl"))
          .collect(Collectors.toSet());
    }
  }

  private static String program(Path file) {
    return "instance I = import_json_ld_all \"" + inCqlString(file) + "\" : rdf\n";
  }

  @Test
  void readsAFileAndLeavesNoTemporaryFile() throws Exception {
    Path file = Files.writeString(dir.resolve("data.json"), "{\"name\": \"x\", \"items\": [1, 2]}");
    Set<String> before = turtle();
    Instance<String, String, Sym, Fk, Att, ?, ?, ?, ?> i =
        ExpTestHelpers.eval(program(file), "I", Kind.INSTANCE);
    assertTrue(i.algebra().size("R") > 0, i.toString());
    assertEquals(before, turtle());
  }

  @Test
  void leavesNoTemporaryFileWhenTheFileIsNotJson() throws Exception {
    Path file = Files.writeString(dir.resolve("data.json"), "{ \"name\": ");
    Set<String> before = turtle();
    ExpTestHelpers.error(program(file));
    assertEquals(before, turtle());
  }
}
