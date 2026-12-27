package catdata.cql.exp;

import catdata.Chc;
import catdata.Pair;
import catdata.Util;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.Kind;
import catdata.cql.Transform;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

public class TransExpChaseReturn<N, Gen, Sk, X, Y>
    extends TransExp<
        Gen, Sk, Pair<N, Gen>, Pair<N, Sk>, X, Y, Integer, Chc<Pair<N, Sk>, Pair<Integer, Att>>> {

  @Override
  public int hashCode() {
    return Objects.hash(C, I);
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if ((obj == null) || (getClass() != obj.getClass())) return false;
    var other = (TransExpChaseReturn) obj;
    if (!Objects.equals(C, other.C)) {
      return false;
    }
    if (!Objects.equals(I, other.I)) {
      return false;
    }
    return true;
  }

  EdsExp C;

  InstExp<Gen, Sk, X, Y> I;

  public TransExpChaseReturn(EdsExp c, InstExp<Gen, Sk, X, Y> i) {
    C = c;
    I = i;
  }

  @Override
  public Pair<
          InstExp<Gen, Sk, X, Y>,
          InstExp<Pair<N, Gen>, Pair<N, Sk>, Integer, Chc<Pair<N, Sk>, Pair<Integer, Att>>>>
      type(CqlTyping G) {
    I.type(G);
    C.type(G);
    return new Pair(I, new InstExpChase<>(C, I, Collections.emptyList()));
  }

  @Override
  public <R, P, E extends Exception> R accept(P params, TransExpVisitor<R, P, E> v) throws E {
    return v.visit(params, this);
  }

  @Override
  public void mapSubExps(Consumer<Exp<?>> f) {
    I.mapSubExps(f);
    C.mapSubExps(f);
  }

  @Override
  protected void allowedOptions(Set<CqlOption> set) {}

  @Override
  protected Map<String, String> options() {
    return Collections.emptyMap();
  }

  @Override
  protected Transform<
          String,
          String,
          Sym,
          Fk,
          Att,
          Gen,
          Sk,
          Pair<N, Gen>,
          Pair<N, Sk>,
          X,
          Y,
          Integer,
          Chc<Pair<N, Sk>, Pair<Integer, Att>>>
      eval0(CqlEnv env, boolean isCompileTime) {
    var i = I.eval(env, isCompileTime);
    var c = C.eval(env, isCompileTime);
    return c.chase(i, env.defaults).second;
  }

  @Override
  public String toString() {
    return "chase_return " + C + " " + I;
  }

  @Override
  public Collection<Pair<String, Kind>> deps() {
    return Util.union(C.deps(), I.deps());
  }
}
