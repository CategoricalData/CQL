package catdata;

import java.util.Objects;

/**
 * @author Ryan Wisnesky
 */
public class Quad<A, B, C, D> {

  public final A first;
  public final B second;
  public final C third;
  public final D fourth;

  @Override
  public int hashCode() {
    return Objects.hash(first, fourth, second, third);
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if ((obj == null) || (getClass() != obj.getClass())) return false;
    Quad<?, ?, ?, ?> other = (Quad<?, ?, ?, ?>) obj;
    if (!Objects.equals(first, other.first)) {
      return false;
    }
    if (!Objects.equals(fourth, other.fourth)) {
      return false;
    }
    if (!Objects.equals(second, other.second)) {
      return false;
    }
    if (!Objects.equals(third, other.third)) {
      return false;
    }
    return true;
  }

  @Override
  public String toString() {
    return "(" + first + ", " + second + ", " + third + ", " + fourth + ")";
  }

  public Triple<A, B, C> first3() {
    return new Triple<>(first, second, third);
  }

  public Quad(A first, B second, C third, D fourth) {
    this.first = first;
    this.second = second;
    this.third = third;
    this.fourth = fourth;
  }

  public Triple<B, C, D> last3() {
    return new Triple<>(second, third, fourth);
  }
}
