package catdata.cql.exp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import catdata.Pair;
import catdata.TemporaryFiles;
import catdata.Unit;
import catdata.cql.CqlOptions;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.Pragma;
import catdata.cql.exp.PragmaExp.PragmaExpVisitor;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.apache.tinkerpop.gremlin.server.GremlinServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Unit tests for {@link PragmaExpBitsy}, {@code command c = spawn_bitsy}, which starts a Gremlin
 * server over a Bitsy graph stored in {@code bitsy_db_path}. The pragma keeps no handle to the
 * server, so the tests stop it through the pragma's field.
 */
class PragmaExpBitsyTest {

  @TempDir Path dir;

  private static GremlinServer server(Pragma p) throws ReflectiveOperationException {
    Field f = p.getClass().getDeclaredField("srv");
    f.setAccessible(true);
    return (GremlinServer) f.get(p);
  }

  private static Pragma spawn(int port, Path db) throws Exception {
    return spawn(port, db.toString());
  }

  private static Pragma spawn(int port, String db) throws Exception {
    PragmaExpBitsy e =
        new PragmaExpBitsy(
            List.of(
                new Pair<>("tinkerpop_port", Integer.toString(port)),
                new Pair<>("bitsy_db_path", db)));
    Pragma p = e.eval0(new CqlEnv(ExpTestHelpers.parse("")), false);
    p.execute();
    return p;
  }

  /** What is in Java's temporary directory with a name that begins and ends so. */
  private static Set<Path> inTemp(String prefix, String suffix) throws IOException {
    try (Stream<Path> s = Files.list(Path.of(System.getProperty("java.io.tmpdir")))) {
      return s.filter(
              p ->
                  p.getFileName().toString().startsWith(prefix)
                      && p.getFileName().toString().endsWith(suffix))
          .map(Path::toAbsolutePath)
          .collect(Collectors.toSet());
    }
  }

  private static Set<Path> added(Set<Path> before, Set<Path> after) {
    Set<Path> added = new HashSet<>(after);
    added.removeAll(before);
    return added;
  }

  @Test
  void startsAServerOverTheGivenFolder() throws Exception {
    int port = TinkerpopTestHelpers.freePort();
    Path db = Files.createDirectory(dir.resolve("db"));
    Pragma p = spawn(port, db);
    try {
      assertEquals(
          "Bitsy Tinkerpop-Gremlin-Groovy Server spawned: GremlinServer localhost:" + port + "\n\n",
          p.toString());
      String before = p.toString();
      p.execute();
      assertEquals(before, p.toString());
      assertTrue(new File(db.toFile(), "txA.txt").exists());
    } finally {
      server(p).stop().join();
    }
  }

  @Test
  void createsAMissingFolder() throws Exception {
    Path db = dir.resolve("new");
    Pragma p = spawn(TinkerpopTestHelpers.freePort(), db);
    try {
      assertTrue(db.toFile().isDirectory());
    } finally {
      server(p).stop().join();
    }
  }

  @Test
  void reportsAPathThatIsAFile() throws Exception {
    Path file = Files.createFile(dir.resolve("bitsy_test.txt"));
    Pragma p = spawn(TinkerpopTestHelpers.freePort(), file);
    assertEquals("Bitsy path exists but is not a folder: " + file, p.toString());
  }

  /**
   * The server's settings are read from memory, so no file of them is left. What it reads as it
   * starts, the graph's properties and its script, is its owner's only, and in use until Java ends.
   */
  @SuppressWarnings("resource")
@Test
  void keepsOnlyWhatTheServerReads() throws Exception {
    Set<Path> yaml = inTemp("tempfile", ".yaml");
    Set<Path> properties = inTemp("bitsySrc", ".properties");
    Set<Path> groovy = inTemp("tempfile3", ".groovy");
    Pragma p = spawn(TinkerpopTestHelpers.freePort(), Files.createDirectory(dir.resolve("db")));
    try {
      assertEquals(yaml, inTemp("tempfile", ".yaml"));
      for (Set<Path> made :
          List.of(
              added(properties, inTemp("bitsySrc", ".properties")),
              added(groovy, inTemp("tempfile3", ".groovy")))) {
        assertEquals(1, made.size(), made.toString());
        Path f = made.iterator().next();
        assertTrue(TemporaryFiles.inUse(f), f.toString());
        if (FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {
          assertEquals(
              PosixFilePermissions.fromString("rw-------"), Files.getPosixFilePermissions(f));
        }
      }
    } finally {
      server(p).stop().join();
    }
  }

  /** An empty path is a temporary folder of the server's own, in use until Java ends. */
  @Test
  void makesATemporaryFolderForAnEmptyPath() throws Exception {
    Set<Path> before = inTemp("bitsyDB", "");
    Pragma p = spawn(TinkerpopTestHelpers.freePort(), "");
    try {
      Set<Path> made = added(before, inTemp("bitsyDB", ""));
      assertEquals(1, made.size(), made.toString());
      Path db = made.iterator().next();
      assertTrue(TemporaryFiles.inUse(db), db.toString());
      assertTrue(new File(db.toFile(), "txA.txt").exists());
    } finally {
      server(p).stop().join();
    }
  }

  /** The default path is the working directory, so a temporary folder is never used. */
  @Test
  void defaultsToTheWorkingDirectory() {
    assertEquals(
        ".",
        new CqlOptions(Map.of(), CqlOptions.initialOptions).getOrDefault(CqlOption.bitsy_db_path));
  }

  @Test
  void isSkippedAtCompileTime() throws Exception {
    PragmaExpBitsy e = new PragmaExpBitsy(List.of());
    CqlEnv env = new CqlEnv(ExpTestHelpers.parse(""));
    assertThrows(IgnoreException.class, () -> e.eval0(env, true));
  }

  /** The separators are swapped, so the printed options do not parse. */
  @Test
  void printsItsOptions() {
    assertEquals("spawn_bitsy {}", new PragmaExpBitsy(List.of()).toString());
    assertEquals(
        "spawn_bitsy {\n\toptionstinkerpop_port\n\t\t1}",
        new PragmaExpBitsy(List.of(new Pair<>("tinkerpop_port", "1"))).toString());
  }

  @Test
  void escapesForEcmaScript() {
    assertEquals("a\\'b", PragmaExpBitsy.maybeQuote("a'b"));
  }

  @Test
  void hasNoDependenciesAndAllowsTheBitsyOptions() {
    PragmaExpBitsy e = new PragmaExpBitsy(List.of(new Pair<>("tinkerpop_port", "1")));
    assertTrue(e.deps().isEmpty());
    assertEquals(Map.of("tinkerpop_port", "1"), e.options());
    assertTrue(
        e.allowedOptions()
            .containsAll(
                Set.of(
                    CqlOption.tinkerpop_host,
                    CqlOption.tinkerpop_port,
                    CqlOption.tinkerpop_graph_name,
                    CqlOption.bitsy_db_path)));
    List<Exp<?>> seen = new ArrayList<>();
    e.map(seen::add);
    assertEquals(List.of(e), seen);
  }

  @Test
  void equalityComparesTheOptions() {
    PragmaExpBitsy a = new PragmaExpBitsy(List.of());
    assertEquals(a, a);
    assertEquals(a, new PragmaExpBitsy(List.of()));
    assertEquals(a.hashCode(), new PragmaExpBitsy(List.of()).hashCode());
    assertNotEquals(a, new PragmaExpBitsy(List.of(new Pair<>("tinkerpop_port", "1"))));
    assertNotEquals(a, null);
    assertNotEquals(a, "spawn_bitsy");
  }

  @Test
  @SuppressWarnings("unchecked")
  void acceptsAVisitor() {
    PragmaExpBitsy e = new PragmaExpBitsy(List.of());
    PragmaExpVisitor<String, Unit, RuntimeException> v = mock(PragmaExpVisitor.class);
    when(v.visit(Unit.unit, e)).thenReturn("visited");
    assertEquals("visited", e.accept(Unit.unit, v));
  }
}
