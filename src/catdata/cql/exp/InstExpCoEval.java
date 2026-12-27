package catdata.cql.exp;

import catdata.Chc;
import catdata.Pair;
import catdata.Triple;
import catdata.Util;
import catdata.cql.CqlOptions;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.Instance;
import catdata.cql.Kind;
import catdata.cql.fdm.CoEvalInstance;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

public final class InstExpCoEval<Gen, Sk, X, Y>
    extends InstExp<
        Triple<String, X, String>,
        Chc<Triple<String, X, String>, Y>,
        Integer,
        Chc<Chc<Triple<String, X, String>, Y>, Pair<Integer, Att>>> {

  public final QueryExp Q;
  public final InstExp<Gen, Sk, X, Y> J;
  public final Map<String, String> options;

  public <R, P, E extends Exception> R accept(P param, InstExpVisitor<R, P, E> v) throws E {
    return v.visit(param, this);
  }

  @Override
  public Collection<InstExp<?, ?, ?, ?>> direct(CqlTyping G) {
    return Collections.singleton(J);
  }

  @Override
  public void mapSubExps(Consumer<Exp<?>> f) {
    J.map(f);
    Q.map(f);
  }

  @Override
  public Map<String, String> options() {
    return options;
  }

  public InstExpCoEval(QueryExp q, InstExp<Gen, Sk, X, Y> j, List<Pair<String, String>> options) {
    Q = q;
    J = j;
    this.options = Util.toMapSafely(options);
  }

  @Override
  public String toString() {
    return "coeval " + Q + " " + J;
  }

  @Override
  public SchExp type(CqlTyping G) {
    if (!J.type(G).equals(Q.type(G).second)) { // TODO cql schema equality
      throw new RuntimeException(
          "Schema of instance is " + J.type(G) + " but target of query is " + Q.type(G).second);
    }
    return Q.type(G).first;
  }

  @Override
  public synchronized Instance<
          String,
          String,
          Sym,
          Fk,
          Att,
          Triple<String, X, String>,
          Chc<Triple<String, X, String>, Y>,
          Integer,
          Chc<Chc<Triple<String, X, String>, Y>, Pair<Integer, Att>>>
      eval0(CqlEnv env, boolean isC) {
    if (isC) {
      Q.eval(env, true);
      J.eval(env, true);
      throw new IgnoreException();
    }
    return new CoEvalInstance<>(
        Q.eval(env, false), J.eval(env, false), new CqlOptions(options, env.defaults));
  }

  @Override
  public Collection<Pair<String, Kind>> deps() {
    return Util.union(J.deps(), Q.deps());
  }

  @Override
  public int hashCode() {
    return Objects.hash(J, Q, options);
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if ((obj == null) || (getClass() != obj.getClass())) return false;
    InstExpCoEval<?, ?, ?, ?> other = (InstExpCoEval<?, ?, ?, ?>) obj;
    if (!Objects.equals(J, other.J)) {
      return false;
    }
    if (!Objects.equals(Q, other.Q)) {
      return false;
    }
    if (!Objects.equals(options, other.options)) {
      return false;
    }
    return true;
  }

  @Override
  protected void allowedOptions(Set<CqlOption> set) {
    set.add(CqlOption.require_consistency);
    set.add(CqlOption.allow_java_eqs_unsafe);
    set.addAll(CqlOptions.proverOptionNames());
  }
}
