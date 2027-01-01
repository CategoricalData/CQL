package catdata.cql;

import catdata.Chc;
import java.util.Map;

public interface DP<Ty, En, Sym, Fk, Att, Gen, Sk> {

  public abstract String toStringProver();

  boolean eq(
      Map<String, Chc<Ty, En>> ctx,
      Term<Ty, En, Sym, Fk, Att, Gen, Sk> lhs,
      Term<Ty, En, Sym, Fk, Att, Gen, Sk> rhs);

 

  static <Ty, En, Sym, Fk, Att, Gen, Sk> DP<Ty, En, Sym, Fk, Att, Gen, Sk> initial() {
    return new DP<>() {

      @Override
      public boolean eq(
          Map<String, Chc<Ty, En>> ctx,
          Term<Ty, En, Sym, Fk, Att, Gen, Sk> lhs,
          Term<Ty, En, Sym, Fk, Att, Gen, Sk> rhs) {
        throw new RuntimeException();
      }

      @Override
      public String toStringProver() {
        return "Theorem prover for empty theory";
      }
    };
  }
}
