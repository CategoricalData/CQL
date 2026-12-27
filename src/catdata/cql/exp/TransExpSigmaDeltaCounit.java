package catdata.cql.exp;

import catdata.Chc;
import catdata.Pair;
import catdata.Util;
import catdata.cql.CqlOptions;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.Kind;
import catdata.cql.Transform;
import catdata.cql.fdm.SigmaDeltaCounitTransform;
import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

public class TransExpSigmaDeltaCounit<Gen, Sk, X, Y>
    extends TransExp<Pair<String, X>, Y, Gen, Sk, Integer, Chc<Y, Pair<Integer, Att>>, X, Y> {

  @Override
  public void mapSubExps(Consumer<Exp<?>> f) {
    F.map(f);
    I.map(f);
  }

  public <R, P, E extends Exception> R accept(P params, TransExpVisitor<R, P, E> v) throws E {
    return v.visit(params, this);
  }

  @Override
  protected void allowedOptions(Set<CqlOption> set) {
    set.add(CqlOption.require_consistency);
    set.add(CqlOption.allow_java_eqs_unsafe);
    set.addAll(CqlOptions.proverOptionNames());
  }

  public final MapExp F;
  public final InstExp<Gen, Sk, X, Y> I;
  public final Map<String, String> options;

  @Override
  public Map<String, String> options() {
    return options;
  }

  @Override
  public int hashCode() {
    return Objects.hash(F, I, options);
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if ((obj == null) || (getClass() != obj.getClass())) return false;
    TransExpSigmaDeltaCounit<?, ?, ?, ?> other = (TransExpSigmaDeltaCounit<?, ?, ?, ?>) obj;
    if (!Objects.equals(F, other.F)) {
      return false;
    }
    if (!Objects.equals(I, other.I)) {
      return false;
    }
    if (!Objects.equals(options, other.options)) {
      return false;
    }
    return true;
  }

  public TransExpSigmaDeltaCounit(MapExp f, InstExp<Gen, Sk, X, Y> i, Map<String, String> options) {
    F = f;
    I = i;
    this.options = options;
  }

  @Override
  public synchronized Transform<
          String,
          String,
          Sym,
          Fk,
          Att,
          Pair<String, X>,
          Y,
          Gen,
          Sk,
          Integer,
          Chc<Y, Pair<Integer, Att>>,
          X,
          Y>
      eval0(CqlEnv env, boolean isC) {
    if (isC) {
      F.eval(env, true);
      I.eval(env, true);
      throw new IgnoreException();
    }
    return new SigmaDeltaCounitTransform<>(
        F.eval(env, false), I.eval(env, false), new CqlOptions(options, env.defaults));
  }

  @Override
  public String toString() {
    return "counit " + F + " " + I;
  }

  @Override
  public Collection<Pair<String, Kind>> deps() {
    return Util.union(F.deps(), I.deps());
  }

  @Override
  public Pair<
          InstExp<Pair<String, X>, Y, Integer, Chc<Y, Pair<Integer, Att>>>, InstExp<Gen, Sk, X, Y>>
      type(CqlTyping G) {
    var x = I.type(G);
    if (!G.eq(x, F.type(G).second)) {
      throw new RuntimeException(
          "In "
              + this
              + ", mapping codomain is "
              + F.type(G).second
              + " but instance schema is "
              + x);
    }
    return new Pair<>(new InstExpSigma<>(F, new InstExpDelta<>(F, I), options), I);
  }
}
