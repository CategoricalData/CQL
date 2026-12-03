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
 * Unit tests for {@link InstExpXmlAll}, {@code import_xml_all "file" : rdf}, which writes an XML
 * file as JSON to a temporary file and reads that as {@link InstExpJsonAll} does. Both temporary
 * files are deleted once they have been read.
 */
class InstExpXmlAllTest {

  @TempDir Path dir;

  /** The JSON files of this import in Java's temporary directory. */
  private static Set<String> json() throws IOException {
    try (Stream<Path> s = Files.list(Path.of(System.getProperty("java.io.tmpdir")))) {
      return s.map(p -> p.getFileName().toString())
          .filter(n -> n.startsWith("xml_cql_import") && n.endsWith(".json"))
          .collect(Collectors.toSet());
    }
  }

  @Test
  void readsAFileAndLeavesNoTemporaryFile() throws Exception {
    Path file =
        Files.writeString(
            dir.resolve("data.xml"), "<plants><plant name=\"x\">one</plant></plants>");
    Set<String> before = json();
    Set<String> turtle = InstExpJsonAllTest.turtle();
    Instance<String, String, Sym, Fk, Att, ?, ?, ?, ?> i =
        ExpTestHelpers.eval(
            "instance I = import_xml_all \"" + inCqlString(file) + "\" : rdf\n",
            "I",
            Kind.INSTANCE);
    assertTrue(i.algebra().size("R") > 0, i.toString());
    assertEquals(before, json());
    assertEquals(turtle, InstExpJsonAllTest.turtle());
  }
}
