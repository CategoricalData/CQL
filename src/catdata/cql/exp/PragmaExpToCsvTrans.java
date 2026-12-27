package catdata.cql.exp;

import catdata.Pair;
import catdata.Unit;
import catdata.Util;
import catdata.cql.CqlOptions;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.Kind;
import catdata.cql.Pragma;
import catdata.cql.fdm.ToCsvPragmaTransform;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

@SuppressWarnings("hiding")
public final class PragmaExpToCsvTrans<Gen1, Sk1, X1, Y1, Gen2, Sk2, X2, Y2> extends PragmaExp {

  public final String file;

  @Override
  protected void allowedOptions(Set<CqlOption> set) {
    set.add(CqlOption.csv_field_delim_char);
    set.add(CqlOption.csv_escape_char);
    set.add(CqlOption.csv_quote_char);
    set.add(CqlOption.csv_file_extension);
    set.add(CqlOption.csv_generate_ids);
    set.add(CqlOption.emit_ids);
    set.add(CqlOption.prepend_entity_on_ids);
  }

  @Override
  public void mapSubExps(Consumer<Exp<?>> f) {
    trans.map(f);
  }

  public final Map<String, String> options1;
  public final Map<String, String> options2;

  public final TransExp<Gen1, Sk1, X1, Y1, Gen2, Sk2, X2, Y2> trans;

  @Override
  public Unit type(CqlTyping G) {
    trans.type(G);
    return Unit.unit;
  }

  public <R, P, E extends Exception> R accept(P params, PragmaExpVisitor<R, P, E> v) throws E {
    return v.visit(params, this);
  }

  @Override
  public Map<String, String> options() {
    return options1;
  }

  public PragmaExpToCsvTrans(
      TransExp<Gen1, Sk1, X1, Y1, Gen2, Sk2, X2, Y2> trans,
      String file,
      List<Pair<String, String>> options1,
      List<Pair<String, String>> options2) {
    this.file = file;
    this.options1 = Util.toMapSafely(options1);
    this.options2 = Util.toMapSafely(options2);
    this.trans = trans;
  }

  @Override
  public int hashCode() {
    return Objects.hash(file, options1, options2, trans);
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if ((obj == null) || (getClass() != obj.getClass())) return false;
    PragmaExpToCsvTrans<?, ?, ?, ?, ?, ?, ?, ?> other =
        (PragmaExpToCsvTrans<?, ?, ?, ?, ?, ?, ?, ?>) obj;
    if (!Objects.equals(file, other.file)) {
      return false;
    }
    if (!Objects.equals(options1, other.options1)) {
      return false;
    }
    if (!Objects.equals(options2, other.options2)) {
      return false;
    }
    if (!Objects.equals(trans, other.trans)) {
      return false;
    }
    return true;
  }

  @Override
  public Collection<Pair<String, Kind>> deps() {
    return trans.deps();
  }

  @Override
  public String toString() {
    final var sb =
        new StringBuilder()
            .append("export_csv_transform ")
            .append(trans)
            .append(" ")
            .append(Util.quote(file));

    if (!options1.isEmpty()) {
      sb.append("{\n\toptions").append(Util.sep(options1, "\n\t\t", " = ")).append("\n}");
    }
    if (!options2.isEmpty()) {
      sb.append("\n {\n\toptions").append(Util.sep(options2, "\n\t\t", " = ")).append("\n}");
    }
    return sb.toString();
  }

  @Override
  public Pragma eval0(CqlEnv env, boolean isC) {
    if (isC) {
      throw new IgnoreException();
    }
    var op1 = new CqlOptions(options1, env.defaults);
    var op2 = new CqlOptions(options2, env.defaults);
    return new ToCsvPragmaTransform<>(trans.eval(env, false), file, op1, op2);
  }
}
