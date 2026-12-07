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
    set.add(CqlOption.csv_prepend_entity);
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
    int prime = 31;
    int result = 1;
    result = prime * result + ((file == null) ? 0 : file.hashCode());
    result = prime * result + ((options1 == null) ? 0 : options1.hashCode());
    result = prime * result + ((options2 == null) ? 0 : options2.hashCode());
    result = prime * result + ((trans == null) ? 0 : trans.hashCode());
    return result;
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if (obj == null) return false;
    if (getClass() != obj.getClass()) return false;
    PragmaExpToCsvTrans<?, ?, ?, ?, ?, ?, ?, ?> other =
        (PragmaExpToCsvTrans<?, ?, ?, ?, ?, ?, ?, ?>) obj;
    if (file == null) {
      if (other.file != null) return false;
    } else if (!file.equals(other.file)) return false;
    if (options1 == null) {
      if (other.options1 != null) return false;
    } else if (!options1.equals(other.options1)) return false;
    if (options2 == null) {
      if (other.options2 != null) return false;
    } else if (!options2.equals(other.options2)) return false;
    if (trans == null) {
      if (other.trans != null) return false;
    } else if (!trans.equals(other.trans)) return false;
    return true;
  }

  @Override
  public Collection<Pair<String, Kind>> deps() {
    return trans.deps();
  }

  @Override
  public String toString() {
    final StringBuilder sb =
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
    CqlOptions op1 = new CqlOptions(options1, env.defaults);
    CqlOptions op2 = new CqlOptions(options2, env.defaults);
    return new ToCsvPragmaTransform<>(trans.eval(env, false), file, op1, op2);
  }
}
