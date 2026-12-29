package catdata.cql.exp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link CqlInACan}, the runner behind web-CQL: it evaluates a program without its
 * commands and returns one HTML page, with a table for each instance and the text of every other
 * definition.
 */
class CqlInACanTest {

  private static final String PROGRAM =
      """
      typeside Ty = literal { types String constants x : String }
      schema S = literal : Ty { entities A attributes n : A -> String }
      instance I = literal : S { generators a : A equations a.n = x }
      """;

  @Test
  void rendersEachDefinition() {
    var html = CqlInACan.openCan(PROGRAM);
    assertTrue(html.startsWith("<!DOCTYPE html><html><head>"), html);
    assertTrue(html.endsWith("</body></html>"), html);
    assertTrue(html.contains("<h2>Ty = </h2><pre>"), html);
    assertTrue(html.contains("<h2>S = </h2><pre>entities"), html);
    assertTrue(html.contains("<h2>I = </h2>"), html);
    assertTrue(html.contains("<table"), html);
  }

  /** A row has a number, a foreign key shows the number of its row, and nulls are ?0, ?1, ... */
  @Test
  void numbersRowsAndLabelledNullsInOrder() {
    var html =
        CqlInACan.openCan(
            """
            typeside Ty = literal { types String }
            schema S = literal : Ty {
              entities A foreign_keys f : A -> A attributes n : A -> String
            }
            instance I = literal : S { generators a b c : A equations a.f = b b.f = c c.f = c }
            """);
    assertTrue(
        html.contains(
            "<tr><td>0</td><td>?0</td><td>1</td></tr>"
                + "<tr><td>1</td><td>?1</td><td>2</td></tr>"
                + "<tr><td>2</td><td>?2</td><td>2</td></tr>"),
        html);
  }

  @Test
  void refusesToRunACommand() {
    var html = CqlInACan.openCan(PROGRAM + "command c = exec_js { \"1\" }\n");
    assertEquals("ERROR Commands disabled in web-CQL", html);
  }

  @Test
  void reportsAProgramThatDoesNotParse() {
    assertTrue(CqlInACan.openCan("schema S = = ").startsWith("ERROR "));
  }

  @Test
  void mainPrintsThePage() {
    var out = System.out;
    var buf = new ByteArrayOutputStream();
    System.setOut(new PrintStream(buf, true, StandardCharsets.UTF_8));
    try {
      CqlInACan.main(PROGRAM);
    } finally {
      System.setOut(out);
    }
    assertTrue(buf.toString(StandardCharsets.UTF_8).startsWith("<!DOCTYPE html>"));
  }

  /** Without an argument main fails on args[0] and prints the stack trace. */
  @Test
  void mainWithoutAProgramPrintsNothing() {
    var out = System.out;
    var err = System.err;
    var buf = new ByteArrayOutputStream();
    System.setOut(new PrintStream(buf, true, StandardCharsets.UTF_8));
    System.setErr(new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8));
    try {
      CqlInACan.main();
    } finally {
      System.setOut(out);
      System.setErr(err);
    }
    assertEquals("", buf.toString(StandardCharsets.UTF_8));
  }
}
