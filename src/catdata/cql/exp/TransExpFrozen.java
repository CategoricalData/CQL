package catdata.cql.exp;

import catdata.Chc;
import catdata.Pair;
import catdata.Quad;
import catdata.cql.Collage;
import catdata.cql.Collage.CCollage;
import catdata.cql.CqlJs;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.It.ID;
import catdata.cql.Kind;
import catdata.cql.Query;
import catdata.cql.Term;
import catdata.cql.Transform;
import gnu.trove.map.hash.THashMap;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

public class TransExpFrozen
    extends TransExp<
        String,
        String,
        String,
        String,
        ID,
        Chc<String, Pair<ID, Att>>,
        ID,
        Chc<String, Pair<ID, Att>>> {

  @Override
  public int hashCode() {
    return Objects.hash(Q, dst, src, term, var);
  }

  @Override
  public void mapSubExps(Consumer<Exp<?>> f) {
    Q.map(f);
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if ((obj == null) || (getClass() != obj.getClass())) return false;
    var other = (TransExpFrozen) obj;
    if (!Objects.equals(Q, other.Q)) {
      return false;
    }
    if (!Objects.equals(dst, other.dst)) {
      return false;
    }
    if (!Objects.equals(src, other.src)) {
      return false;
    }
    if (!Objects.equals(term, other.term)) {
      return false;
    }
    if (!Objects.equals(var, other.var)) {
      return false;
    }
    return true;
  }

  public final QueryExp Q;
  public final String src;
  public final String dst;
  public final String var;
  public final RawTerm term;

  @Override
  public Pair<
          InstExp<String, String, ID, Chc<String, Pair<ID, Att>>>,
          InstExp<String, String, ID, Chc<String, Pair<ID, Att>>>>
      type(CqlTyping G) {
    return new Pair<>(new InstExpFrozen(Q, dst), new InstExpFrozen(Q, src));
  }

  @Override
  public <R, P, E extends Exception> R accept(P params, TransExpVisitor<R, P, E> v) {
    return v.visit(params, this);
  }

  @Override
  protected void allowedOptions(Set<CqlOption> set) {}

  @Override
  protected Map<String, String> options() {
    return Collections.emptyMap();
  }

  @Override
  public Transform<
          String,
          String,
          Sym,
          Fk,
          Att,
          String,
          String,
          String,
          String,
          ID,
          Chc<String, Pair<ID, Att>>,
          ID,
          Chc<String, Pair<ID, Att>>>
      eval0(CqlEnv env, boolean isC) {
    var q = Q.eval(env, isC);
    if (isC) {
      throw new IgnoreException();
    }

    Map<String, Chc<String, String>> Map = new THashMap<>();
    Map.put(var, Chc.inRight((src)));
    Chc<String, String> expected;
    if (!q.tys.keySet().contains((dst))) {
      expected = Chc.inRight((dst));
    } else {
      expected = Chc.inLeft((dst));
    }

    Collage<String, String, Sym, Fk, Att, String, String> col = new CCollage<>(q.dst.collage());
    var js = q.src.typeSide.js;

    var
        result = RawTerm.infer1x(Map, term, term, expected, col, "", js);

    if (expected.left) {
      return q.composeT(result.second.convert(), (src));
    }
    return q.compose(q.transP(result.second.convert()), (src));
  }

  public TransExpFrozen(QueryExp q, String var, String src, RawTerm term, String dst) {
    Q = q;
    this.src = src;
    this.dst = dst;
    this.var = var;
    this.term = term;
  }

  @Override
  public Collection<Pair<String, Kind>> deps() {
    return Q.deps();
  }

  // frozen qTS lambda x:s0. x.ss.att : Integer
  @Override
  public String toString() {
    return "frozen " + Q + "lambda " + var + ":" + src + ". " + term + " : " + dst;
  }
}
