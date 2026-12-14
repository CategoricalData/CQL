package catdata.cql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import catdata.Program;
import catdata.cql.exp.CqlMultiDriver;
import catdata.cql.exp.CqlParserFactory;
import catdata.cql.exp.Exp;
import catdata.ide.Example;
import catdata.ide.Examples;
import catdata.ide.Language;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Regression test for the self-contained TutorialTSP example. */
class TutorialTspTest {

  @Test
  @Tag("integration")
  void tutorialTspRunsOnInFileNameData() throws Exception {
    Example example =
        Examples.getAllExamples2().get(Language.CQL).stream()
            .filter(e -> e.getName().equals("TutorialTSP"))
            .findFirst()
            .orElseThrow(() -> new AssertionError("TutorialTSP example not found"));

    Program<Exp<?>> program;
    try {
      program = CqlParserFactory.getParser().parseProgram(example.getText());
    } catch (Exception e) {
      throw new AssertionError("TutorialTSP failed to parse", e);
    }
    assertNotNull(program.exps);

    CqlTester.deleteFilesCreatedDuring(
        () -> {
          CqlMultiDriver driver = new CqlMultiDriver(program, null);
          driver.start();
          assertNull(driver.env.exn, () -> "TutorialTSP failed: " + driver.env.exn);

          Instance<?, String, ?, ?, ?, ?, ?, ?, ?> imported =
              (Instance<?, String, ?, ?, ?, ?, ?, ?, ?>) driver.env.get(Kind.INSTANCE, "iSTSpnImp");
          assertEquals(10, imported.algebra().size("Skill"));
          assertEquals(10, imported.algebra().size("Task"));

          Instance<?, String, ?, ?, ?, ?, ?, ?, ?> empty =
              (Instance<?, String, ?, ?, ?, ?, ?, ?, ?>) driver.env.get(Kind.INSTANCE, "iSPSpnImp");
          assertEquals(0, empty.algebra().size("SpecificSkill"));
          return null;
        });
  }
}
