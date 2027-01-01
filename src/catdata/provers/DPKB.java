package catdata.provers;

import java.util.Map;

public abstract class DPKB<T, C, V> {

  public KBTheory<T, C, V> kb;

  public DPKB(KBTheory<T, C, V> kb) {
    this.kb = kb;
  }

  public abstract boolean eq(Map<V, T> ctx, KBExp<C, V> lhs, KBExp<C, V> rhs);

  /**
   * What stands for a term without variables: the same for two terms of one type exactly when
   * {@link #eq} says that they are equal. Null if the prover has no such thing.
   */
  public Object normalForm(KBExp<C, V> term) {
    return null;
  }

  public abstract void add(C c, T t);

  public abstract boolean supportsTrivialityCheck();
}
