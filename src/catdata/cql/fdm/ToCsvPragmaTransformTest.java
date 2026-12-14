package catdata.cql.fdm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import catdata.cql.CqlOptions;
import catdata.cql.exp.Att;
import catdata.cql.exp.CqlMultiDriver;
import catdata.cql.exp.CqlParserFactory;
import catdata.cql.exp.Fk;
import catdata.cql.exp.Sym;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ToCsvPragmaTransformTest {

  @Nested
  class GetFormat {

    @Test
    void getFormatReturnsNonNull() {
      var format = ToCsvPragmaInstance.getFormat(CqlOptions.initialOptions);
      assertNotNull(format);
    }

    @Test
    void getFormatHasDelimiterString() {
      var format = ToCsvPragmaInstance.getFormat(CqlOptions.initialOptions);
      assertNotNull(format.getDelimiterString());
    }

    @Test
    void getFormatHasQuoteChar() {
      var format = ToCsvPragmaInstance.getFormat(CqlOptions.initialOptions);
      assertNotNull(format.getQuoteCharacter());
    }
  }

  /** Exports of the identity transform of an instance with the rows a1 and a2. */
  @Nested
  class Execute {

    @TempDir Path dir;

    @SuppressWarnings("unchecked")
    private ToCsvPragmaTransform<
            String,
            String,
            Sym,
            Fk,
            Att,
            String,
            String,
            String,
            String,
            Object,
            Object,
            Object,
            Object>
        export(Path target) throws Exception {
      CqlMultiDriver d =
          new CqlMultiDriver(
              CqlParserFactory.getParser()
                  .parseProgram(
                      """
                      typeside Ty = literal { types String }
                      schema S = literal : Ty { entities A }
                      instance I = literal : S { generators a1 a2 : A }
                      transform t = identity I
                      """),
              null);
      d.start();
      var t =
          d.env.defs.trans.get("t");
      return new ToCsvPragmaTransform<>(
          t, target.toString(), CqlOptions.initialOptions, CqlOptions.initialOptions);
    }

    @Test
    void replacesAnExistingFileWithARowPerPair() throws Exception {
      Path file = Files.writeString(dir.resolve("t.csv"), "old");
      var p = export(file);
      p.execute();
      assertEquals(List.of("0,0", "1,1"), Files.readAllLines(file));
      assertEquals("Exported to " + file + ".", p.toString());
    }

    @Test
    void refusesADirectory() throws Exception {
      var p = export(dir);
      RuntimeException e = assertThrows(RuntimeException.class, p::execute);
      assertEquals("Cannot delete directory: " + dir, e.getMessage());
    }

    /** Like export_csv_instance, it creates the directories it needs (#180). */
    @Test
    void createsAMissingDirectory() throws Exception {
      Path file = dir.resolve("missing").resolve("t.csv");
      export(file).execute();
      assertEquals(List.of("0,0", "1,1"), Files.readAllLines(file));
    }
  }
}
