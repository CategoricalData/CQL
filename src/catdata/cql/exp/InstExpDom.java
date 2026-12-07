package catdata.cql.exp;

import catdata.Pair;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.Instance;
import catdata.cql.Kind;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

public class InstExpDom<Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2> extends InstExp<Gen1, Sk1, X1, Y1> {

  public <R, P, E extends Exception> R accept(P param, InstExpVisitor<R, P, E> v) throws E {
    return v.visit(param, this);
  }

  @Override
  public void mapSubExps(Consumer<Exp<?>> f) {
    t.map(f);
  }

  public final TransExp<Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2> t;

  @Override
  public Map<String, String> options() {
    return Collections.emptyMap();
  }

  @Override
  protected void allowedOptions(Set<CqlOption> set) {}

  @Override
  public Collection<InstExp<?, ?, ?, ?>> direct(CqlTyping G) {
    return Collections.singleton((InstExp<?, ?, ?, ?>) t.type(G).first);
  }

  public InstExpDom(TransExp<Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2> t) {
    this.t = t;
  }

  @Override
  public String toString() {
    return "dom_t " + t;
  }

  @Override
  public int hashCode() {
    return t.hashCode();
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if (obj == null) return false;
    if (getClass() != obj.getClass()) return false;
    InstExpDom<?, ?, ?, ?, ?, ?, ?, ?> other = (InstExpDom<?, ?, ?, ?, ?, ?, ?, ?>) obj;
    return t.equals(other.t);
  }

  @Override
  public synchronized Instance<String, String, Sym, Fk, Att, Gen1, Sk1, X1, Y1> eval0(
      CqlEnv env, boolean isC) {
    return t.eval(env, isC).src();
  }

  @Override
  public Collection<Pair<String, Kind>> deps() {
    return t.deps();
  }

  @Override
  public SchExp type(CqlTyping G) {
    return t.type(G).first.type(G);
  }
}
