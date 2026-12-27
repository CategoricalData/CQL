package catdata.cql.exp;

import catdata.Pair;
import catdata.Unit;
import catdata.Util;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.Kind;
import catdata.cql.Pragma;
import catdata.cql.fdm.ProcPragma;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

public final class PragmaExpProc extends PragmaExp {
  private final List<String> cmds;

  @Override
  public Map<String, String> options() {
    return options;
  }

  @Override
  public void mapSubExps(Consumer<Exp<?>> f) {}

  @Override
  public Unit type(CqlTyping G) {
    return Unit.unit;
  }

  private final Map<String, String> options;

  public PragmaExpProc(List<String> cmds, List<Pair<String, String>> options) {
    this.options = Util.toMapSafely(options);
    this.cmds = cmds;
  }

  public <R, P, E extends Exception> R accept(P params, PragmaExpVisitor<R, P, E> v) throws E {
    return v.visit(params, this);
  }

  @Override
  public int hashCode() {
    return Objects.hash(options, cmds);
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if ((obj == null) || (getClass() != obj.getClass())) return false;
    var other = (PragmaExpProc) obj;

    if (!Objects.equals(options, other.options)) {
      return false;
    }
    if (!Objects.equals(cmds, other.cmds)) {
      return false;
    }
    return true;
  }

  @Override
  public Pragma eval0(CqlEnv env, boolean isC) {
    if (isC) {
      throw new IgnoreException();
    }
    return new ProcPragma(cmds);
  }

  @Override
  public String toString() {
    final var sb =
        new StringBuilder()
            .append("exec_cmdline {")
            .append(Util.sep(cmds.stream().map(Util::quote).collect(Collectors.toList()), "\n"));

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
  protected void allowedOptions(Set<CqlOption> set) {}
}
