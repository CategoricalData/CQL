package catdata.cql.exp;

import catdata.Pair;
import catdata.Program;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.Kind;
import catdata.cql.Schema;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

public class SchExpCod extends SchExp {

  public <R, P, E extends Exception> R accept(P param, SchExpVisitor<R, P, E> v) throws E {
    return v.visit(param, this);
  }

  public final QueryExp exp;

  public SchExpCod(QueryExp exp) {
    this.exp = exp;
  }

  @Override
  public SchExp resolve(CqlTyping G, Program<Exp<?>> prog) {
    return this;
  }

  @Override
  public Map<String, String> options() {
    return Collections.emptyMap();
  }

  @Override
  public int hashCode() {
    return exp.hashCode();
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if (obj == null || getClass() != obj.getClass()) return false;
    var other = (SchExpCod) obj;
    return exp.equals(other.exp);
  }

  @Override
  public String toString() {
    return "cod_q " + exp;
  }

  @Override
  public Schema<String, String, Sym, Fk, Att> eval0(CqlEnv env, boolean isC) {
    return exp.eval(env, isC).dst;
  }

  @Override
  public Collection<Pair<String, Kind>> deps() {
    return exp.deps();
  }

  @Override
  public TyExp type(CqlTyping G) {
    var query = exp.type(G);
    // A simple query infers its target on the source typeside. Asking its
    // codomain for the typeside again would recurse back into this method.
    if (query.second instanceof SchExpCod cod && cod.exp == exp) {
      return query.first.type(G);
    }
    return query.second.type(G);
  }

  @Override
  public <R, P, E extends Exception> SchExp coaccept(P params, SchExpCoVisitor<R, P, E> v, R r)
      throws E {
    return v.visitSchExpCod(params, r);
  }

  @Override
  protected void allowedOptions(Set<CqlOption> set) {}

  @Override
  public void mapSubExps(Consumer<Exp<?>> f) {
    exp.map(f);
  }
}
