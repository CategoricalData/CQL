package catdata;

import java.util.LinkedList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

public class InteriorLabel<X> {

  public final String section;

  public final X s;

  public Integer loc;

  private Function<X, String> toString;

  @SuppressWarnings("unchecked")
  public InteriorLabel<Object> conv() {
    return (InteriorLabel<Object>) this;
  }

  @Override
  public String toString() {
    return toString.apply(s);
  }

  public InteriorLabel(String section, X s, Integer loc, Function<X, String> toString) {
    this.s = s;
    this.loc = loc;
    this.toString = toString;
    this.section = section;
  }

  @Override
  public int hashCode() {
    return Objects.hash(s, section);
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if ((obj == null) || (getClass() != obj.getClass())) return false;
    InteriorLabel<?> other = (InteriorLabel<?>) obj;
    if (!Objects.equals(s, other.s)) {
      return false;
    }
    if (!Objects.equals(section, other.section)) {
      return false;
    }
    return true;
  }

  public static List<InteriorLabel<Object>> imports(String section, List<LocStr> imports) {
    List<InteriorLabel<Object>> ret = new LinkedList<>();
    for (var str : imports) {
      ret.add(new InteriorLabel<>(section, str.str, str.loc, Object::toString));
    }
    return ret;
  }
}
