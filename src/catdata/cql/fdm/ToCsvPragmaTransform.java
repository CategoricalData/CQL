package catdata.cql.fdm;

import catdata.Pair;
import catdata.Util;
import catdata.cql.CqlOptions;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.Pragma;
import catdata.cql.Transform;
import gnu.trove.map.TIntObjectMap;
import gnu.trove.map.TObjectIntMap;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.LinkedList;
import java.util.List;
import org.apache.commons.csv.CSVPrinter;

public class ToCsvPragmaTransform<Ty, En, Sym, Att, Fk, Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2>
    extends Pragma {

  private final File file;

  private CqlOptions options1;

  private CqlOptions options2;

  private Transform<Ty, En, Sym, Att, Fk, Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2> h;

  public ToCsvPragmaTransform(
      Transform<Ty, En, Sym, Att, Fk, Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2> h,
      String s,
      CqlOptions options1,
      CqlOptions options2) {
    this.options1 = options1;
    this.options2 = options2;
    this.file = new File(s);
    this.h = h;
  }

  private void delete() {
    if (!file.exists()) {
      return;
    }
    if (file.isDirectory()) {
      throw new RuntimeException("Cannot delete directory: " + file);
    }
    if (!file.delete()) {
      throw new RuntimeException("Cannot delete file: " + file);
    }
  }

  @Override
  public void execute() {
    var sb = new StringBuffer();
    try (var printer = new CSVPrinter(sb, ToCsvPragmaInstance.getFormat(options1))) {

      int srcId = (int) options1.getOrDefault(CqlOption.start_ids_at);
      int dstId = (int) options2.getOrDefault(CqlOption.start_ids_at);

      var a = h.src().algebra().intifyX(srcId);
      var b = h.dst().algebra().intifyX(dstId);

      for (var en : h.src().schema().ens) {
        for (var x1 : h.src().algebra().en(en)) {
          List<String> row = new LinkedList<>();
          row.add(Integer.toString(a.first.get(x1)));
          var x2 = h.repr(en, x1);
          row.add(Integer.toString(b.first.get(x2)));
          printer.printRecord(row);
        }
      }

      delete();
      Util.createParentDirectories(file);
      if (!file.createNewFile()) {
        throw new RuntimeException("Could not create new file: " + file);
      }
      var out = new FileWriter(file);
      out.write(sb.toString());
      out.close();
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
  }

  @Override
  public String toString() {
    return "Exported to " + file + ".";
  }
}
