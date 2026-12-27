package catdata.cql.exp;

import catdata.Pair;
import catdata.Unit;
import catdata.Util;
import catdata.cql.CqlOptions;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.Kind;
import catdata.cql.Pragma;
import catdata.cql.fdm.JdbcPragma;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

public final class PragmaExpSql extends PragmaExp {
  public final List<String> sqls;

  private final String jdbcString;

  @Override
  public Unit type(CqlTyping G) {
    return Unit.unit;
  }

  private final Map<String, String> options;

  @Override
  public void mapSubExps(Consumer<Exp<?>> f) {}

  public <R, P, E extends Exception> R accept(P params, PragmaExpVisitor<R, P, E> v) throws E {
    return v.visit(params, this);
  }

  @Override
  public Map<String, String> options() {
    return options;
  }

  public PragmaExpSql(String jdbcString, List<String> sqls, List<Pair<String, String>> options) {
    this.jdbcString = jdbcString;
    this.options = Util.toMapSafely(options);
    this.sqls = sqls;
  }

  @Override
  public int hashCode() {
    return Objects.hash(jdbcString, options, sqls);
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if ((obj == null) || (getClass() != obj.getClass())) return false;
    var other = (PragmaExpSql) obj;
    if (!Objects.equals(jdbcString, other.jdbcString)) {
      return false;
    }
    if (!Objects.equals(options, other.options)) {
      return false;
    }
    if (!Objects.equals(sqls, other.sqls)) {
      return false;
    }
    return true;
  }

  @Override
  public Pragma eval0(CqlEnv env, boolean isC) {
    if (isC) {
      throw new IgnoreException();
    }
    var toGet = jdbcString;
    var op = new CqlOptions(options, env.defaults);
    if (jdbcString.trim().isEmpty()) {
      toGet = (String) op.getOrDefault(CqlOption.jdbc_default_string);
    }
    return new JdbcPragma(toGet, sqls);
  }

  @Override
  public String toString() {
    final var sb =
        new StringBuilder()
            .append("exec_jdbc ")
            .append(" ")
            .append(Util.quote(jdbcString))
            .append(" {")
            .append(Util.sep(sqls.stream().map(Util::quote).collect(Collectors.toList()), "\n"));

    if (!options.isEmpty()) {
      sb.append("\n\toptions").append(Util.sep(options, "\n\t\t", " = "));
    }
    return sb.append("}").toString();
  }

  @Override
  public Collection<Pair<String, Kind>> deps() {
    return Collections.emptyList();
  }

  @Override
  protected void allowedOptions(Set<CqlOption> set) {
    set.add(CqlOption.jdbc_default_class);
    set.add(CqlOption.jdbc_default_string);
  }
}
