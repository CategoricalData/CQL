package catdata.cql.exp;

import catdata.LocStr;
import catdata.Pair;
import catdata.Util;
import catdata.cql.Collage;
import catdata.cql.CqlJs;
import catdata.cql.CqlOptions;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.SqlTypeSide;
// import catdata.cql.SqlTypeSide;
import catdata.cql.Term;
import com.opencsv.CSVParser;
import com.opencsv.CSVParserBuilder;
import com.opencsv.CSVReader;
import com.opencsv.CSVReaderBuilder;
import com.opencsv.enums.CSVReaderNullFieldIndicator;
import gnu.trove.map.hash.THashMap;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.apache.commons.io.input.BOMInputStream;
import org.apache.commons.lang3.builder.EqualsBuilder;
import org.apache.commons.lang3.builder.HashCodeBuilder;

// TODO cql reflection uses == instead of equals
public class InstExpCsv
    extends InstExpImport<
        Map<String, List<String[]>>, Pair<List<Pair<String, String>>, List<Pair<String, String>>>> {

  @Override
  public int hashCode() {
    return new HashCodeBuilder().append(f).append(map).append(options).append(schema).toHashCode();
  }

  public <R, P, E extends Exception> R accept(P param, InstExpVisitor<R, P, E> v) throws E {
    return v.visit(param, this);
  }

  @Override
  public boolean equals(Object obj) {
    if (obj == null) {
      return false;
    }
    if (obj == this) {
      return true;
    }
    if (obj.getClass() != getClass()) {
      return false;
    }
    var rhs = (InstExpCsv) obj;
    return new EqualsBuilder()
        .append(f, rhs.f)
        .append(map, rhs.map)
        .append(options, rhs.options)
        .append(schema, rhs.schema)
        .isEquals();
  }

  public String f;

  private static List<Pair<LocStr, Pair<List<Pair<String, String>>, List<Pair<String, String>>>>>
      conv(List<Pair<LocStr, Pair<List<Pair<LocStr, String>>, List<Pair<String, String>>>>> l) {
    List<Pair<LocStr, Pair<List<Pair<String, String>>, List<Pair<String, String>>>>> ret =
        new LinkedList<>();
    for (var x : l) {
      ret.add(new Pair<>(x.first, new Pair<>(conv2(x.second.first), x.second.second)));
    }

    return ret;
  }

  private static List<Pair<String, String>> conv2(List<Pair<LocStr, String>> l) {
    return l.stream().map(x -> new Pair<>(x.first.str, x.second)).collect(Collectors.toList());
  }

  public InstExpCsv(
      TyExp schema,
      List<Pair<LocStr, Pair<List<Pair<LocStr, String>>, List<Pair<String, String>>>>> map,
      List<Pair<String, String>> options,
      String f) {
    super(schema, conv(map), options);
    this.f = f;
  }

  @Override
  protected String getHelpStr() {
    return "";
  }

  @Override
  public String toString() {
    if (map.isEmpty()) {
      return new StringBuilder().append("import_csv \"" + f + "\" : " + schema).toString();
    }
    Function<Pair<List<Pair<String, String>>, List<Pair<String, String>>>, String> fun =
        p -> {
          var z =
              p.second.isEmpty()
                  ? ""
                  : " options " + Util.sep(Util.toMapSafely(p.second), " = ", "\n\t");
          return "{" + Util.sep(Util.toMapSafely(p.first), " -> ", "\n\t") + z + " }";
        };
    return new StringBuilder()
        .append("import_csv \"" + f + "\" : " + schema + " {\n\t")
        .append(Util.sep(map, " -> ", "\n\t", fun) + "\n}")
        .toString();
  }

  public static Map<String, List<String[]>> start2(
      Map<String, Reader> map,
      CqlOptions op,
      Collage<String, String, Sym, Fk, Att, Void, Void> sch,
      boolean omitCheck,
      Map<String, Pair<List<Pair<String, String>>, List<Pair<String, String>>>> map2)
      throws Exception {
    var sepChar = (Character) op.getOrDefault(CqlOption.csv_field_delim_char);
    var quoteChar = (Character) op.getOrDefault(CqlOption.csv_quote_char);
    var escapeChar = (Character) op.getOrDefault(CqlOption.csv_escape_char);
    boolean skol = (boolean) op.getOrDefault(CqlOption.csv_import_skolem_nulls);

    final var parser =
        new CSVParserBuilder()
            .withSeparator(sepChar)
            .withQuoteChar(quoteChar)
            .withEscapeChar(escapeChar)
            .withFieldAsNull(CSVReaderNullFieldIndicator.EMPTY_SEPARATORS)
            .build();

    Map<String, List<String[]>> ret = new THashMap<>();
    for (var k : map.keySet()) {

      var r = map.get(k);

      final var reader =
          new CSVReaderBuilder(r)
              .withCSVParser(parser)
              .withFieldAsNull(CSVReaderNullFieldIndicator.EMPTY_SEPARATORS)
              .build();
      sch.getEns().add(k);

      var rows = reader.readAll();

      if (!rows.isEmpty()) {
        var hdrs = rows.get(0);
        Set<String> ss = new HashSet<>();
        Collections.addAll(ss, hdrs);
        if (hdrs.length != ss.size()) {
          r.close();
          reader.close();
          throw new RuntimeException(
              "Duplicated field in csv import: " + Util.sep(Arrays.asList(hdrs), ","));
        }
        for (var hdr : hdrs) {
          var att = Att.Att(k, hdr);
          sch.atts().put(att, new Pair<>(k, skol ? "Dom" : "String"));
        }
      }
      map2.put(k, new Pair<>(new LinkedList<>(), new LinkedList<>()));
      ret.put(k, rows);
      reader.close();
      r.close();
    }

    // System.out.println(sch);

    return ret;
  }

  @SuppressWarnings("resource")
  @Override
  protected Map<String, List<String[]>> start(
      CqlJs<String, Sym> js, Collage<String, String, Sym, Fk, Att, Void, Void> sch)
      throws Exception {

    boolean skol = (boolean) op.getOrDefault(options, CqlOption.csv_import_skolem_nulls);
    if (skol) {
      if (!js.java_tys.containsKey("Dom")) {
        throw new RuntimeException("CSV import with skolem must be onto rdf typeside.");
      }
    } else if (!js.syms.keySet().containsAll(SqlTypeSide.syms().keySet())) {
        throw new RuntimeException("CSV import must be onto sql typeside.");
      }

    Map<String, Reader> m = new THashMap<>();
    // Boolean b = (Boolean) op.getOrDefault(CqlOption.csv_prepend_entity);
    var dir = new File(f);
    if (!dir.isDirectory()) {
      throw new RuntimeException("Expects folder of CSV files.");
    }

    var ext = (String) op.getOrDefault(CqlOption.csv_file_extension);
    for (var en : csvFiles(dir, ext)) {
      try {
        var r = csvReader(makeURL(en.getAbsolutePath()));
        m.put(en.getName().substring(0, en.getName().length() - ext.length() - 1), r);
      } catch (Exception ex) {
        System.out.println(en.getAbsolutePath());
        ex.printStackTrace();
        throw new RuntimeException(ex);
      }
    }
    var ret = start2(m, op, sch, false, this.map);
    tys0 = new THashMap<>(sch.tys().size(), 2);
    data = new THashMap<>(sch.getEns().size(), 2);

    for (var en : ret.entrySet()) {
      data.put(en.getKey(), new THashMap<>(en.getValue().size(), 2));
    }

    for (var ty : sch.tys()) {
      tys0.put(ty, new LinkedList<>());
    }

    return ret;
  }

  /** Schema and instance imports must discover the same tables, even below ./ or ../. */
  static File[] csvFiles(File dir, String extension) {
    var suffix = "." + extension;
    var files =
        dir.listFiles(
            file -> {
              var name = file.getName();
              int end = name.length() - suffix.length();
              return end > 0
                  && !name.startsWith(".")
                  && name.regionMatches(true, end, suffix, 0, suffix.length())
                  && file.isFile();
            });
    if (files == null) {
      throw new RuntimeException("Cannot list CSV directory: " + dir);
    }
    return files;
  }

  /** Ignore a UTF-8 BOM only at the start of the stream, before parsing any CSV fields. */
  static Reader csvReader(InputStream input) throws IOException {
    return new InputStreamReader(
        BOMInputStream.builder().setInputStream(input).get(), StandardCharsets.UTF_8);
  }

  private synchronized InputStream makeURL(String x) throws IOException {
    if (f.startsWith("file://") || f.startsWith("http://") || f.startsWith("https://")) {
      return new URL(x).openStream();
    }
    return new FileInputStream(x);
  }

  @Override
  protected void end(Map<String, List<String[]>> h) throws Exception {
    // clear h?
  }

  @Override
  protected void joinedEn(
      CqlJs<String, Sym> js,
      Map<String, List<String[]>> rows,
      String en0,
      Pair<List<Pair<String, String>>, List<Pair<String, String>>> s,
      Collage<String, String, Sym, Fk, Att, Void, Void> sch) {

    var en = en0; // .replaceAll("[\uFEFF-\uFFFF]", "").trim();
    Map<String, String> inner;
    if (s == null) {
      inner = new THashMap<>();
    } else {
      inner = Util.toMapSafely(s.second);
    }
    // boolean autoGenIds = (Boolean) op.getOrDefault(inner, CqlOption.csv_generate_ids);
    if (rows.get(en0).size() == 0) {
      throw new RuntimeException("No header in CSV file for " + en0);
    }

    // index of each column name
    Map<String, Integer> m = new THashMap<>(sch.getEns().size(), 2);

    for (int i = 0; i < rows.get(en0).get(0).length; i++) {
      // System.out.println(rows.get(en0).get(0)[i]);
      m.put(rows.get(en0).get(0)[i], i);
    }
    var sep = (String) op.getOrDefault(inner, CqlOption.import_col_seperator);
    boolean skol = (boolean) op.getOrDefault(inner, CqlOption.csv_import_skolem_nulls);

    Map<String, String> map;
    if (s != null) {
      map = Util.toMapSafely(s.first);
    } else {
      map = new THashMap<>();
    }
    int startId = 0;

    var cols = rows.get(en0).get(0);
    for (var row : rows.get(en0).subList(1, rows.get(en0).size())) {
      String l0;

      l0 = toGen(en0, Integer.toString(startId));
	  startId++;

      data.get(en0).put(l0, new Pair<>(new THashMap<>(0, 2), new THashMap<>(row.length, 2)));

      for (var att : cols) {
        var zz = mediate(en, false, sep, "", map, att);
        if (!m.containsKey(zz) && !m.isEmpty()) {
          throw new RuntimeException(
              "No column "
                  + att
                  + " in file for "
                  + en
                  + " nor explicit mapping for "
                  + att
                  + " given. Tried "
                  + zz
                  + " and options are "
                  + Util.alphabetical(m.keySet()));
        }
        int z = m.get(zz);
        if (z >= row.length) {
          throw new RuntimeException("Cannot get index " + z + " from " + Arrays.toString(row));
        }
        var o = row[z];
        // var js = SqlTypeSide.SqlTypeSide(op).js;
        var attt = Att.Att(en, att);
        var r =
            skol
                ? objectToSk2(sch, o, attt, tys0, nullOnErr, js)
                : objectToSk(sch, o, attt, nullOnErr, js);
        data.get(en0).get(l0).second.put(Att.Att(en, att), r);
      }
    }
  }

  static int sk = 0;

  private static Term<String, Void, Sym, Void, Void, Void, String> objectToSk2(
      Collage<String, String, Sym, Fk, Att, Void, Void> sch,
      String rhs,
      Att att,
      Map<String, Collection<String>> tys0,
      boolean errMeansNull,
      CqlJs<String, Sym> js) {
    var ty = sch.atts().get(att).second;
    if (rhs == null) {
      Term<String, Void, Sym, Void, Void, Void, String> r = Term.Sk("?" + sk);
      tys0.get(ty).add("?" + sk);
      sk++;
      return r;
    } else if (sch.java_tys().containsKey(ty)) {
      try {
        return Term.Obj(js.parse(ty, rhs), ty);
      } catch (Exception ex) {
        if (errMeansNull) {
          return Term.Obj(Optional.empty(), ty);
        }
        ex.printStackTrace();
        throw new RuntimeException(
            "On att "
                + att.en
                + "."
                + att.str
                + ", error while importing "
                + rhs
                + " of class "
                + rhs.getClass()
                + ".  Consider option import_null_on_err_unsafe.  Error was "
                + ex.getMessage());
      }
    } else {
      return Util.anomaly();
    }
  }

  private static Term<String, Void, Sym, Void, Void, Void, String> objectToSk(
      Collage<String, String, Sym, Fk, Att, Void, Void> sch,
      String rhs,
      Att att,
      boolean errMeansNull,
      CqlJs js) {
    var ty = sch.atts().get(att).second;
    if (rhs == null) {
      return Term.Obj(Optional.empty(), ty);
    } else if (sch.java_tys().containsKey(ty)) {
      try {
        return Term.Obj(js.parse(ty, rhs), ty);
      } catch (Exception ex) {
        if (errMeansNull) {
          return Term.Obj(Optional.empty(), ty);
        }
        ex.printStackTrace();
        throw new RuntimeException(
            "On att "
                + att.en
                + "."
                + att.str
                + ", error while importing "
                + rhs
                + " of class "
                + rhs.getClass()
                + ".  Consider option import_null_on_err_unsafe.  Error was "
                + ex.getMessage());
      }
    } else {
      return Util.anomaly();
    }
  }

  private static String mediate(
      String en, boolean prepend, String sep, String pre, Map<String, String> map, String x) {
    if (map.containsKey(x)) {
      return map.get(x);
    }
    var z = x;
    if (prepend) {
      int i = x.indexOf(en + sep);
      if (i != 0) {
        map.put(x, pre + z);
        return pre + z;
      }
      var temp = x.substring((en + sep).length());
      map.put(x, pre + temp);
      return pre + temp;
    }
    map.put(x, pre + z);
    return pre + z;
  }

  @Override
  protected void allowedOptions(Set<CqlOption> set) {
    set.add(CqlOption.csv_field_delim_char);
    set.add(CqlOption.csv_escape_char);
    set.add(CqlOption.csv_quote_char);
    set.add(CqlOption.csv_file_extension);
    set.add(CqlOption.csv_generate_ids);
    set.add(CqlOption.emit_ids);
    set.add(CqlOption.import_col_seperator);
    set.add(CqlOption.import_missing_is_empty);
    set.add(CqlOption.id_column_name);
    set.add(CqlOption.import_null_on_err_unsafe);
    set.add(CqlOption.prepend_entity_on_ids);
    set.add(CqlOption.import_dont_check_closure_unsafe);
  }

  @Override
  public void mapSubExps(Consumer<Exp<?>> f) {
    this.schema.map(f);
  }

  @Override
  public SchExp type(CqlTyping G) {
    schema.type(G);
    return new SchExpInst<>(this);
  }
}
