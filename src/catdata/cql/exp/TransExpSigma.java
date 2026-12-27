package catdata.cql.exp;

import catdata.Chc;
import catdata.Pair;
import catdata.Util;
import catdata.cql.CqlOptions;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.Kind;
import catdata.cql.Transform;
import catdata.cql.fdm.SigmaTransform;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

public final class TransExpSigma<Gen1, Gen2, Sk1, Sk2, X1, Y1, X2, Y2>
    extends TransExp<
        Gen1,
        Sk1,
        Gen2,
        Sk2,
        Integer,
        Chc<Sk1, Pair<Integer, Att>>,
        Integer,
        Chc<Sk2, Pair<Integer, Att>>> {

  public final MapExp F;
  public final TransExp<Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2> t;

  @Override
  public void mapSubExps(Consumer<Exp<?>> f) {
    F.map(f);
    t.map(f);
  }

  public final Map<String, String> options1;
  public final Map<String, String> options2;

  @Override
  public Map<String, String> options() {
    return Collections.emptyMap();
  }

  public TransExpSigma(
      MapExp F,
      TransExp<Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2> t,
      Map<String, String> options1,
      Map<String, String> options2) {
    this.F = F;
    this.t = t;
    this.options1 = options1;
    this.options2 = options2;
  }

  @Override
  public int hashCode() {
    return Objects.hash(F, options1, options2, t);
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if ((obj == null) || (getClass() != obj.getClass())) return false;
    TransExpSigma<?, ?, ?, ?, ?, ?, ?, ?> other = (TransExpSigma<?, ?, ?, ?, ?, ?, ?, ?>) obj;
    if (!Objects.equals(F, other.F)) {
      return false;
    }
    if (!Objects.equals(options1, other.options1)) {
      return false;
    }
    if (!Objects.equals(options2, other.options2)) {
      return false;
    }
    if (!Objects.equals(t, other.t)) {
      return false;
    }
    return true;
  }

  @Override
  public Pair<
          InstExp<Gen1, Sk1, Integer, Chc<Sk1, Pair<Integer, Att>>>,
          InstExp<Gen2, Sk2, Integer, Chc<Sk2, Pair<Integer, Att>>>>
      type(CqlTyping G) {
    var x = t.type(G);
    if (!G.eq(x.first.type(G), F.type(G).first)) {
      throw new RuntimeException(
          "In "
              + this
              + ", mapping domain is "
              + F.type(G).first
              + " but transform domain schema is "
              + x.first.type(G));
    }
    InstExp<Gen1, Sk1, Integer, Chc<Sk1, Pair<Integer, Att>>> a =
        new InstExpSigma<>(F, x.first, options1);
    InstExp<Gen2, Sk2, Integer, Chc<Sk2, Pair<Integer, Att>>> b =
        new InstExpSigma<>(F, x.second, options2);
    return new Pair<>(a, b);
  }

  @Override
  public synchronized Transform<
          String,
          String,
          Sym,
          Fk,
          Att,
          Gen1,
          Sk1,
          Gen2,
          Sk2,
          Integer,
          Chc<Sk1, Pair<Integer, Att>>,
          Integer,
          Chc<Sk2, Pair<Integer, Att>>>
      eval0(CqlEnv env, boolean isC) {
    if (isC) {
      F.eval(env, true);
      t.eval(env, true);
      throw new IgnoreException();
    }
    return new SigmaTransform<>(
        F.eval(env, false),
        t.eval(env, false),
        new CqlOptions(options1, env.defaults),
        new CqlOptions(options2, env.defaults));
  }

  @Override
  public String toString() {
    return "sigma " + F + " " + t;
  }

  @Override
  public Collection<Pair<String, Kind>> deps() {
    return Util.union(F.deps(), t.deps());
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
}
