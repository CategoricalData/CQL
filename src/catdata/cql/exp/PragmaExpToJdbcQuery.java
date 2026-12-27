package catdata.cql.exp;

import catdata.Pair;
import catdata.Unit;
import catdata.Util;
import catdata.cql.CqlOptions;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.Kind;
import catdata.cql.Pragma;
import catdata.cql.fdm.ToJdbcPragmaQuery;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

@SuppressWarnings("hiding")
public class PragmaExpToJdbcQuery extends PragmaExp {

  public final String jdbcString;

  public final String prefixSrc;

  public final String prefixDst;

  @Override
  protected void allowedOptions(Set<CqlOption> set) {
    set.add(CqlOption.jdbc_default_class);
    set.add(CqlOption.jdbc_default_string);
    set.add(CqlOption.jdbc_query_export_convert_type);
    set.add(CqlOption.id_column_name);
    set.add(CqlOption.varchar_length);
    set.add(CqlOption.jdbc_quote_char);
  }

  public final Map<String, String> options;

  public final QueryExp Q;

  @Override
  public void mapSubExps(Consumer<Exp<?>> f) {
    Q.map(f);
  }

  @Override
  public Unit type(CqlTyping G) {
    Q.type(G);
    return Unit.unit;
  }

  @Override
  public Map<String, String> options() {
    return options;
  }

  public PragmaExpToJdbcQuery(
      QueryExp Q,
      String jdbcString,
      String prefixSrc,
      String prefixDst,
      List<Pair<String, String>> options) {
    this.jdbcString = jdbcString;
    this.prefixSrc = prefixSrc;
    this.prefixDst = prefixDst;
    // this.clazz = clazz;
    this.options = Util.toMapSafely(options);
    this.Q = Q;
  }

  public <R, P, E extends Exception> R accept(P params, PragmaExpVisitor<R, P, E> v) throws E {
    return v.visit(params, this);
  }

  @Override
  public Collection<Pair<String, Kind>> deps() {
    return Q.deps();
  }

  @Override
  public Pragma eval0(CqlEnv env, boolean isC) {
    if (isC) {
      throw new IgnoreException();
    }
    var toGet = jdbcString;
    // String driver = clazz;
    var op = new CqlOptions(options, env.defaults);
    //// if (clazz.trim().isEmpty()) {
    // driver = (String) op.getOrDefault(CqlOption.jdbc_default_class);
    // }
    if (jdbcString.trim().isEmpty()) {
      toGet = (String) op.getOrDefault(CqlOption.jdbc_default_string);
    }
    return new ToJdbcPragmaQuery<>(prefixSrc, prefixDst, Q.eval(env, false), toGet, op);
  }

  @Override
  public String toString() {
    final var sb =
        new StringBuilder()
            .append("export_jdbc_query ")
            .append(Q)
            .append(" ")
            .append(" ")
            .append(Util.quote(jdbcString))
            .append(" ")
            .append(Util.quote(prefixSrc))
            .append(" ")
            .append(Util.quote(prefixDst));
    if (!options.isEmpty()) {
      sb.append(" {").append("\n\toptions").append(Util.sep(options, "\n\t\t", " = ")).append("}");
    }
    return sb.toString().trim();
  }

  @Override
  public int hashCode() {
    return Objects.hash(Q, jdbcString, options, prefixDst, prefixSrc);
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if ((obj == null) || (getClass() != obj.getClass())) return false;
    var other = (PragmaExpToJdbcQuery) obj;
    if (!Objects.equals(Q, other.Q)) {
      return false;
    }
    if (!Objects.equals(jdbcString, other.jdbcString)) {
      return false;
    }
    if (!Objects.equals(options, other.options)) {
      return false;
    }
    if (!Objects.equals(prefixDst, other.prefixDst)) {
      return false;
    }
    if (!Objects.equals(prefixSrc, other.prefixSrc)) {
      return false;
    }
    return true;
  }
}
