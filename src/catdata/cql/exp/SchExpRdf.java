package catdata.cql.exp;

import catdata.Pair;
import catdata.Program;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.Kind;
import catdata.cql.Schema;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

public final class SchExpRdf extends SchExp {

  private final TyExp ty;

  @Override
  public Collection<Pair<String, Kind>> deps() {
    return ty.deps();
  }

  public <R, P, E extends Exception> R accept(P param, SchExpVisitor<R, P, E> v) throws E {
    return v.visit(param, this);
  }

  @Override
  public <R, P, E extends Exception> SchExp coaccept(P params, SchExpCoVisitor<R, P, E> v, R r)
      throws E {
    return v.visitSchExpRdf(params, r);
  }

  @Override
  public Map<String, String> options() {
    return Collections.emptyMap();
  }

  public SchExpRdf(TyExp ty) {
    this.ty = ty;
  }

  @Override
  public Schema<String, String, Sym, Fk, Att> eval0(CqlEnv env, boolean isC) {
    return InstExpRdfAll.makeSch(ty).eval(env, isC);
  }

  @Override
  public String toString() {
    return "rdf : " + ty;
  }

  @Override
  public SchExp resolve(CqlTyping G, Program<Exp<?>> prog) {
    return this;
  }

  @Override
  public TyExp type(CqlTyping G) {
    ty.type(G);
    return ty;
  }

  @Override
  protected void allowedOptions(Set<CqlOption> set) {}

  @Override
  public void mapSubExps(Consumer<Exp<?>> f) {
    ty.mapSubExps(f);
  }

  @Override
  public int hashCode() {
    return Objects.hash(ty);
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if (obj == null) return false;
    if (getClass() != obj.getClass()) return false;
    SchExpRdf other = (SchExpRdf) obj;
    return Objects.equals(ty, other.ty);
  }
}
