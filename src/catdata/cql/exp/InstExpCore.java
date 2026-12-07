package catdata.cql.exp;

import catdata.Pair;
import catdata.cql.CqlOptions;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.Instance;
import catdata.cql.Kind;
import catdata.cql.fdm.SubInstance;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

public final class InstExpCore<Gen, Sk, X, Y>
    extends InstExp<Pair<String, X>, Sk, Pair<String, X>, Y> {

  public final InstExp<Gen, Sk, X, Y> I;

  @Override
  public void mapSubExps(Consumer<Exp<?>> f) {
    I.map(f);
  }

  @Override
  public Collection<InstExp<?, ?, ?, ?>> direct(CqlTyping G) {
    return Collections.singleton(I);
  }

  public <R, P, E extends Exception> R accept(P param, InstExpVisitor<R, P, E> v) throws E {
    return v.visit(param, this);
  }

  @Override
  public Map<String, String> options() {
    return Collections.emptyMap();
  }

  public InstExpCore(InstExp<Gen, Sk, X, Y> i) {
    I = i;
  }

  @Override
  public SchExp type(CqlTyping G) {
    return I.type(G);
  }

  @Override
  public synchronized SubInstance<String, String, Sym, Fk, Att, Gen, Sk, X, Y> eval0(
      CqlEnv env, boolean isC) {
    Instance<String, String, Sym, Fk, Att, Gen, Sk, X, Y> ii = I.eval(env, isC);
    if (isC) {
      throw new IgnoreException();
    }
    CqlOptions ops = env.defaults;

    return SubInstance.subs(ii, ops).second;
  }

  @Override
  public String toString() {
    return "core " + I;
  }

  @Override
  public int hashCode() {
    return I.hashCode();
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if (obj == null) return false;
    if (getClass() != obj.getClass()) return false;
    InstExpCore<?, ?, ?, ?> other = (InstExpCore<?, ?, ?, ?>) obj;
    return I.equals(other.I);
  }

  @Override
  public Collection<Pair<String, Kind>> deps() {
    return I.deps();
  }

  @Override
  protected void allowedOptions(Set<CqlOption> set) {}
}
