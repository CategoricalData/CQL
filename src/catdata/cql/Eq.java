package catdata.cql;

import catdata.Chc;
import catdata.Triple;
import catdata.Util;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;

public class Eq<Ty, En, Sym, Fk, Att, Gen, Sk> {

  public final Term<Ty, En, Sym, Fk, Att, Gen, Sk> lhs;
  public final Term<Ty, En, Sym, Fk, Att, Gen, Sk> rhs;
  public final Map<String, Chc<Ty, En>> ctx;
  private int code;

  public Eq(
      Map<String, Chc<Ty, En>> ctx,
      Term<Ty, En, Sym, Fk, Att, Gen, Sk> lhs,
      Term<Ty, En, Sym, Fk, Att, Gen, Sk> rhs) {
    this.ctx = ctx == null || ctx.isEmpty() ? Collections.emptyMap() : ctx;
    this.lhs = lhs;
    this.rhs = rhs;
    code = hashCode2();
  }

  @Override
  public int hashCode() {
    return code;
  }

  public int hashCode2() {
    int prime = 31;
    int result = 1;
    result = prime * result + ((ctx == null) ? 0 : ctx.hashCode());
    result = prime * result + ((lhs == null) ? 0 : lhs.hashCode());
    return prime * result + ((rhs == null) ? 0 : rhs.hashCode());
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if ((obj == null) || (getClass() != obj.getClass())) return false;
    Eq<?, ?, ?, ?, ?, ?, ?> other = (Eq<?, ?, ?, ?, ?, ?, ?>) obj;
    if (code != other.code) {
      return false;
    }
    if (!Objects.equals(ctx, other.ctx)) {
      return false;
    }
    if (!Objects.equals(lhs, other.lhs)) {
      return false;
    }
    if (!Objects.equals(rhs, other.rhs)) {
      return false;
    }
    return true;
  }

  @Override
  public String toString() {
    if (ctx == null || ctx.isEmpty()) {
      return lhs + " = " + rhs;
    }
    return Util.sep(ctx, ":", ", ") + ". " + lhs + " = " + rhs;
  }

  public final Triple<
          Map<String, Chc<Ty, En>>,
          Term<Ty, En, Sym, Fk, Att, Gen, Sk>,
          Term<Ty, En, Sym, Fk, Att, Gen, Sk>>
      toTriple() {
    return new Triple<>(ctx, lhs, rhs);
  }
}
