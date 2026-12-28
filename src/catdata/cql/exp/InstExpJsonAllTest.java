package catdata.cql.exp;

import static catdata.PathTestHelpers.inCqlString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import catdata.cql.Instance;
import catdata.cql.Kind;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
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
    try (var s = Files.list(Path.of(System.getProperty("java.io.tmpdir")))) {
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
    var file = Files.writeString(dir.resolve("data.json"), "{\"name\": \"x\", \"items\": [1, 2]}");
    var before = turtle();
    Instance<String, String, Sym, Fk, Att, ?, ?, ?, ?> i =
        ExpTestHelpers.eval(program(file), "I", Kind.INSTANCE);
    assertTrue(i.algebra().size("R") > 0, i.toString());
    assertEquals(before, turtle());
  }

  @Test
  void leavesNoTemporaryFileWhenTheFileIsNotJson() throws Exception {
    var file = Files.writeString(dir.resolve("data.json"), "{ \"name\": ");
    var before = turtle();
    ExpTestHelpers.error(program(file));
    assertEquals(before, turtle());
  }

  /** Predicates keep the keys as written, since CQL programs name them. */
  @Test
  void keepsKeysAsWrittenInPredicates() throws Exception {
    var file =
        Files.writeString(
            dir.resolve("data.json"), "{\"@id\": \"q\", \"a/b\": 1, \"dc:title\": \"t\"}");
    Instance<String, String, Sym, Fk, Att, Object, Object, Object, Object> i =
        ExpTestHelpers.eval(program(file), "I", Kind.INSTANCE);
    var predicates = new HashSet<Object>();
    for (var x : i.algebra().en("R")) {
      predicates.add(i.algebra().att(Att.Att("R", "predicate"), x).obj());
    }
    assertEquals(Set.of("cql://json#@id", "cql://json#a/b", "cql://json#dc:title"), predicates);
  }

  @Test
  void rejectsAnEmptyFileAndLeavesNoTemporaryFile() throws Exception {
    var file = Files.writeString(dir.resolve("data.json"), "");
    var before = turtle();
    var message = ExpTestHelpers.error(program(file));
    assertTrue(message.contains("JSON input not provided"), message);
    assertEquals(before, turtle());
  }

  /** An array gives one row per element, and a nested object is the subject of its own rows. */
  @Test
  void importsValuesWithTheirTypes() throws Exception {
    var file =
        Files.writeString(
            dir.resolve("data.json"),
            "{\"s\": \"x\", \"i\": 1, \"f\": 2.5, \"b\": true, "
                + "\"a\": [3, [4]], \"o\": {\"k\": \"y\"}}");
    Instance<String, String, Sym, Fk, Att, Object, Object, Object, Object> i =
        ExpTestHelpers.eval(program(file), "I", Kind.INSTANCE);
    var values = new HashMap<Object, Set<Object>>();
    var subjects = new HashMap<Object, Object>();
    for (var x : i.algebra().en("R")) {
      var predicate = i.algebra().att(Att.Att("R", "predicate"), x).obj();
      var object = i.algebra().att(Att.Att("R", "object"), x);
      values
          .computeIfAbsent(predicate, p -> new HashSet<>())
          .add(object.obj() == null ? object : object.obj());
      subjects.put(predicate, i.algebra().att(Att.Att("R", "subject"), x));
    }
    assertEquals(
        Map.of(
            "cql://json#s", Set.of("x"),
            "cql://json#i", Set.of(1),
            "cql://json#f", Set.of(2.5f),
            "cql://json#b", Set.of(true),
            "cql://json#a", Set.of(3, 4),
            "cql://json#o", Set.of(subjects.get("cql://json#k")),
            "cql://json#k", Set.of("y")),
        values);
  }

  /** JSON has no such escape, and dropping the backslash would import a different string. */
  @Test
  void rejectsAnInvalidEscape() throws Exception {
    var file = Files.writeString(dir.resolve("data.json"), "{\"re\": \"\\[a-z\\]\"}");
    var before = turtle();
    ExpTestHelpers.error(program(file));
    assertEquals(before, turtle());
  }

  @Test
  void rejectsContentAfterANul() throws Exception {
    var file = Files.writeString(dir.resolve("data.json"), "{\"a\": 1}\0{\"b\": 2}");
    var before = turtle();
    ExpTestHelpers.error(program(file));
    assertEquals(before, turtle());
  }
}
