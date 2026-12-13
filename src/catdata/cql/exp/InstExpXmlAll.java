package catdata.cql.exp;

import catdata.Null;
import catdata.Pair;
import catdata.TemporaryFiles;
import catdata.Util;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.Instance;
import catdata.cql.Kind;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import org.json.JSONObject;
import org.json.XML;

public class InstExpXmlAll extends InstExp<String, Null<?>, String, Null<?>> {

  private final Map<String, String> options;

  private final String jdbcString;

  private TyExp ty;

  @Override
  public void mapSubExps(Consumer<Exp<?>> f) {
    ty.mapSubExps(f);
  }

  public <R, P, E extends Exception> R accept(P param, InstExpVisitor<R, P, E> v) throws E {
    return v.visit(param, this);
  }

  @Override
  public Collection<InstExp<?, ?, ?, ?>> direct(CqlTyping G) {
    return Collections.emptySet();
  }

  @Override
  public Map<String, String> options() {
    return options;
  }

  public InstExpXmlAll(String jdbcString, List<Pair<String, String>> options, TyExp ty) {
    this.jdbcString = jdbcString;
    this.options = Util.toMapSafely(options);
    this.o2 = options;
    this.ty = ty;
  }

  private List<Pair<String, String>> o2;

  @Override
  protected void allowedOptions(Set<CqlOption> set) {
    set.add(CqlOption.jena_reasoner);
  }

  @Override
  public synchronized Instance<String, String, Sym, Fk, Att, String, Null<?>, String, Null<?>>
      eval0(CqlEnv env, boolean isC) {
    if (isC) {
      throw new IgnoreException();
    }

    Path f = null;
    try (var ff = new FileReader(new File(jdbcString))) {
      String in = Util.readFile(ff);
      JSONObject json = XML.toJSONObject(in); // converts xml to json
      String s = json.toString(4); // json pretty print

      // a temporary file, deleted once it has been read
      f = TemporaryFiles.file("xml_cql_import", ".json", s);
      return new InstExpJsonAll(f.toString(), o2, ty).eval(env, isC);

    } catch (IOException e) {
      e.printStackTrace();
      throw new RuntimeException(e);
    } finally {
      TemporaryFiles.delete(f);
    }
  }

  @Override
  public String toString() {
    final StringBuilder sb =
        new StringBuilder().append("import_xml_all ").append(Util.quote(jdbcString));
    if (!options.isEmpty()) {
      sb.append(" {\n\t")
          .append("\n\toptions\n\t\t")
          .append(Util.sep(options, " = ", "\n\t\t"))
          .append("}");
    }
    return sb.toString();
  }

  @Override
  public Collection<Pair<String, Kind>> deps() {
    return ty.deps();
  }

  @Override
  public SchExp type(CqlTyping G) {
    ty.type(G);
    return new SchExpRdf(ty); // new SchExpInst<>(this);
  }

  @Override
  public int hashCode() {
    return Objects.hash(jdbcString, options, ty);
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if (obj == null) return false;
    if (getClass() != obj.getClass()) return false;
    InstExpXmlAll other = (InstExpXmlAll) obj;
    return Objects.equals(jdbcString, other.jdbcString)
        && Objects.equals(options, other.options)
        && Objects.equals(ty, other.ty);
  }
}
