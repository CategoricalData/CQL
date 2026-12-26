package catdata.cql.exp;

import static catdata.PathTestHelpers.inCqlString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import catdata.LineException;
import catdata.ParseException;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.Kind;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Unit tests for {@link CqlMultiDriver}, which evaluates a program on worker threads, as the IDE's
 * Run does, reusing the values of a previous run for the definitions that did not change.
 */
class CqlMultiDriverTest {

  private static final String PROGRAM =
      """
      typeside Ty = literal { types String }
      schema S = literal : Ty { entities A }
      schema T = literal : Ty { entities B }
      """;

  private static CqlMultiDriver run(String program, CqlEnv last) throws Exception {
    CqlMultiDriver d = new CqlMultiDriver(ExpTestHelpers.parse(program), last);
    d.start();
    return d;
  }

  @Nested
  class Imports {

    @TempDir Path dir;

    private Path file(String text) throws Exception {
      Path p = Files.createTempFile(dir, "imported", ".cql");
      Files.writeString(p, text);
      return p;
    }

    @Test
    void addsTheDefinitionsOfAnImportedFile() throws Exception {
      Path p = file("typeside Ty = literal { types String }\n");
      CqlMultiDriver d =
          run(
              "imports \"" + inCqlString(p) + "\"\ntypeside Ty2 = literal { types Integer }\n",
              null);
      assertTrue(d.exn.isEmpty(), d.exn.toString());
      assertTrue(d.env.defs.tys.containsKey("Ty"));
      assertTrue(d.env.defs.tys.containsKey("Ty2"));
      assertEquals(List.of("Ty", "Ty2"), d.env.prog.order);
    }

    @Test
    void allowsAProgramToUseAnImportedDefinition() throws Exception {
      Path p = file("typeside Ty = literal { types String }\n");
      CqlMultiDriver d =
          run("imports \"" + inCqlString(p) + "\"\nschema S = literal : Ty { entities A }\n", null);
      assertTrue(d.exn.isEmpty(), d.exn.toString());
      assertTrue(d.env.defs.schs.containsKey("S"));
    }

    @Test
    void followsImportsOfImports() throws Exception {
      Path inner = file("typeside Ty = literal { types String }\n");
      Path outer =
          file(
              "imports \"" + inCqlString(inner) + "\"\ntypeside Ty2 = literal { types Integer }\n");
      CqlMultiDriver d = run("imports \"" + inCqlString(outer) + "\"\n", null);
      assertTrue(d.exn.isEmpty(), d.exn.toString());
      assertEquals(List.of("Ty", "Ty2"), d.env.prog.order);
    }

    @Test
    void loadsABareFileNameFromTheProcessWorkingDirectory() throws Exception {
      Files.writeString(dir.resolve("bare-import.cql"), "typeside Ty = literal { types String }\n");
      String executable = Path.of(System.getProperty("java.home"), "bin", "java").toString();
      StringBuilder classPath = new StringBuilder();
      for (String entry : System.getProperty("java.class.path").split(File.pathSeparator)) {
        if (classPath.length() > 0) {
          classPath.append(File.pathSeparator);
        }
        classPath.append(new File(entry).getAbsolutePath());
      }
      Process process =
          new ProcessBuilder(
                  executable, "-cp", classPath.toString(), BareImportCheck.class.getName())
              .directory(dir.toFile())
              .redirectErrorStream(true)
              .start();
      try (var pp = process.getInputStream()) {
      String output = new String(pp.readAllBytes(), StandardCharsets.UTF_8);
      assertTrue(process.waitFor(60, TimeUnit.SECONDS), "bare import check timed out");
      assertEquals(0, process.exitValue(), output); } catch (Exception ex) { ex.printStackTrace(); }
      
    }

    @Test
    void rejectsAFileImportedMoreThanOnce() throws Exception {
      Path p = file("typeside Ty = literal { types String }\n");
      RuntimeException e =
          assertThrows(
              RuntimeException.class,
              () ->
                  run(
                      "imports \"" + inCqlString(p) + "\"\nimports \"" + inCqlString(p) + "\"\n",
                      null));
      assertTrue(e.getMessage().contains("File imported more than once: " + p), e.getMessage());
    }

    @Test
    void allowsImportsAfterADeclaration() throws Exception {
      Path p =
          file(
              "typeside Imported = literal { types Integer }\n"
                  + "schema ImportedSchema = literal : Local { entities B }\n");
      String source =
          "typeside Local = literal { types String }\n"
              + "imports \""
              + inCqlString(p)
              + "\"\n"
              + "schema S = literal : Imported { entities A }\n";
      CqlMultiDriver d = run(source, null);
      assertTrue(d.exn.isEmpty(), d.exn.toString());
      assertEquals(List.of("Local", "Imported", "ImportedSchema", "S"), d.env.prog.order);
      assertTrue(d.env.defs.schs.containsKey("ImportedSchema"));
      assertTrue(d.env.defs.schs.containsKey("S"));
      int importLineStart = source.indexOf("imports");
      int importLineEnd = source.indexOf('\n', importLineStart);
      assertTrue(
          d.env.prog.getLine("Imported") >= importLineStart
              && d.env.prog.getLine("Imported") < importLineEnd,
          "imported definitions should point at their import directive");
    }

    @Test
    void rejectsConflictingDefinitionsAcrossImports() throws Exception {
      Path first = file("typeside Ty = literal { types String }\n");
      Path second = file("typeside Ty = literal { types Integer }\n");
      RuntimeException e =
          assertThrows(
              RuntimeException.class,
              () ->
                  run(
                      "imports \""
                          + inCqlString(first)
                          + "\"\nimports \""
                          + inCqlString(second)
                          + "\"\n",
                      null));
      assertTrue(e.getMessage().contains("Imported definition already exists: Ty"), e.getMessage());
    }

    @Test
    void detectsAnImportCycle() throws Exception {
      Path first = file("");
      Path second = file("");
      Files.writeString(first, "imports \"" + inCqlString(second) + "\"\n");
      Files.writeString(second, "imports \"" + inCqlString(first) + "\"\n");
      RuntimeException e =
          assertThrows(
              RuntimeException.class, () -> run("imports \"" + inCqlString(first) + "\"\n", null));
      assertTrue(e.getMessage().contains("Import cycle detected"), e.getMessage());
    }

    @Test
    void mergesANonConflictingOptionFromAnImport() throws Exception {
      Path p = file("options timeout = 5\ntypeside Ty = literal { types String }\n");
      CqlMultiDriver d = run("imports \"" + inCqlString(p) + "\"\n", null);
      assertTrue(d.exn.isEmpty(), d.exn.toString());
      assertEquals(5L, d.env.defaults.get(CqlOption.timeout));
    }

    @Test
    void rejectsAConflictingDefinition() throws Exception {
      Path p = file("typeside Ty = literal { types String }\n");
      RuntimeException e =
          assertThrows(
              RuntimeException.class,
              () ->
                  run(
                      "imports \""
                          + inCqlString(p)
                          + "\"\ntypeside Ty = literal { types Integer }\n",
                      null));
      assertTrue(
          e.getMessage()
              .startsWith(
                  "Nested Import Error (line numbers refer to import file "
                      + p
                      + "):\n\n"
                      + "Imported definition already exists: Ty"),
          e.getMessage());
    }

    @Test
    void rejectsAConflictingOption() throws Exception {
      Path p = file("options timeout = 5\ntypeside Ty = literal { types String }\n");
      RuntimeException e =
          assertThrows(
              RuntimeException.class,
              () -> run("imports \"" + inCqlString(p) + "\"\noptions timeout = 7\n", null));
      assertTrue(
          e.getMessage().contains("Imported option already set: timeout in " + p), e.getMessage());
    }

    @Test
    void rejectsAMissingFileWhenParsing() {
      ParseException e =
          assertThrows(ParseException.class, () -> run("imports \"/nonexistent/x.cql\"\n", null));
      assertTrue(
          e.getMessage().contains("File does not exist: /nonexistent/x.cql"), e.getMessage());
    }

    @Test
    void reportsAFileItCannotParse() throws Exception {
      Path p = file("typeside Ty = literal {\n");
      RuntimeException e =
          assertThrows(
              RuntimeException.class, () -> run("imports \"" + inCqlString(p) + "\"\n", null));
      assertTrue(
          e.getMessage()
              .startsWith("Nested Import Error (line numbers refer to import file " + p + "):"),
          e.getMessage());
    }
  }

  /** Runs this import check in a fresh JVM whose working directory contains the imported file. */
  public static final class BareImportCheck {
    public static void main(String[] args) {
      try {
        CqlMultiDriver d = run("imports \"bare-import.cql\"\n", null);
        if (!d.exn.isEmpty()) {
          throw new AssertionError(d.exn.toString());
        }
        if (!d.env.defs.tys.containsKey("Ty")) {
          throw new AssertionError("The imported typeside was not loaded");
        }
        System.exit(0);
      } catch (Throwable e) {
        e.printStackTrace();
        System.exit(1);
      }
    }
  }

  @Nested
  class Rerun {

    @Test
    void reusesTheValuesThatDidNotChange() throws Exception {
      CqlMultiDriver first = run(PROGRAM, null);
      CqlMultiDriver second = run(PROGRAM.replace("entities B", "entities B C"), first.env);
      assertSame(first.env.defs.schs.get("S"), second.env.defs.schs.get("S"));
      assertNotSame(first.env.defs.schs.get("T"), second.env.defs.schs.get("T"));
      assertEquals(first.env.performance.get("S"), second.env.performance.get("S"));
    }

    @Test
    void recomputesADefinitionWhoseDependencyChanged() throws Exception {
      CqlMultiDriver first = run(PROGRAM, null);
      CqlMultiDriver second =
          run(PROGRAM.replace("types String", "types String Integer"), first.env);
      assertNotSame(first.env.defs.schs.get("S"), second.env.defs.schs.get("S"));
    }

    @Test
    void recomputesADefinitionThatAlwaysReloads() throws Exception {
      String program =
          PROGRAM.replace("{ entities A }", "{ entities A options always_reload = true }");
      CqlMultiDriver first = run(program, null);
      CqlMultiDriver second = run(program, first.env);
      assertNotSame(first.env.defs.schs.get("S"), second.env.defs.schs.get("S"));
      assertSame(first.env.defs.schs.get("T"), second.env.defs.schs.get("T"));
    }

    @Test
    void recomputesEverythingWhenTheOptionsChange() throws Exception {
      CqlMultiDriver first = run(PROGRAM, null);
      CqlMultiDriver second = run("options timeout = 7\n" + PROGRAM, first.env);
      assertNotSame(first.env.defs.schs.get("S"), second.env.defs.schs.get("S"));
    }

    @Test
    void recomputesANewDefinition() throws Exception {
      CqlMultiDriver first = run(PROGRAM, null);
      CqlMultiDriver second = run(PROGRAM + "schema U = literal : Ty { entities C }\n", first.env);
      assertTrue(second.env.defs.schs.containsKey("U"));
      assertSame(first.env.defs.schs.get("S"), second.env.defs.schs.get("S"));
    }
  }

  @Nested
  class Errors {

    @Test
    void namesTheDefinitionThatFailed() throws Exception {
      CqlMultiDriver d = run(PROGRAM + "instance I = literal : S { generators a : Nope }\n", null);
      assertTrue(d.env.exn instanceof LineException, String.valueOf(d.env.exn));
      assertTrue(d.env.exn.getMessage().contains("Nope"), d.env.exn.getMessage());
    }

    @Test
    void recordsAnAbort() throws Exception {
      CqlMultiDriver d = new CqlMultiDriver(ExpTestHelpers.parse(PROGRAM), null);
      d.abort();
      assertEquals(
          "Execution interrupted while waiting.  If execution was not aborted manually, please"
              + " report.",
          d.exn.get(0).getMessage());
    }

    @Test
    void reportsItsMemoryAndQueues() throws Exception {
      CqlMultiDriver d = run(PROGRAM, null);
      String s = d.toString();
      assertTrue(s.startsWith("JVM Memory: "), s);
      assertTrue(s.endsWith("\nProcessing: \nTodo: "), s);
      assertEquals(Kind.SCHEMA, d.env.prog.exps.get("S").kind());
    }
  }
}
