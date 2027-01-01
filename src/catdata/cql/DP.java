package catdata.cql;

import catdata.Chc;
import java.util.Map;

public interface DP<Ty, En, Sym, Fk, Att, Gen, Sk> {

  public abstract String toStringProver();

  boolean eq(
      Map<String, Chc<Ty, En>> ctx,
      Term<Ty, En, Sym, Fk, Att, Gen, Sk> lhs,
      Term<Ty, En, Sym, Fk, Att, Gen, Sk> rhs);

  /**
   * What stands for a term of an entity without variables: the same for two of them exactly when
   * they are equal in the theory. Null if the prover has no such thing.
   */
  default Object normalForm(Term<Ty, En, Sym, Fk, Att, Gen, Sk> term) {
    return null;
  }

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
