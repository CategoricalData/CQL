package catdata;

import java.util.Objects;

public class Null<X> {

  public final X x;

  public Null(X x) {
    Util.assertNotNull(x);
    this.x = x;
  }

  @Override
  public String toString() {
    return x.toString();
  }

  @Override
  public int hashCode() {
    return Objects.hash(x);
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if ((obj == null) || (getClass() != obj.getClass())) return false;
    Null<?> other = (Null<?>) obj;
    if (!Objects.equals(x, other.x)) {
      return false;
    }
    return true;
  }
}
