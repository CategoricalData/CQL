package catdata;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public class Triple<S1, S2, S3> implements Comparable<Triple<S1, S2, S3>> {

  public Triple(S1 a, S2 b, S3 c) {
    first = a;
    second = b;
    third = c;
  }

  @Override
  public int hashCode() {
    return Objects.hash(first, second, third);
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if ((obj == null) || (getClass() != obj.getClass())) return false;
    Triple<?, ?, ?> other = (Triple<?, ?, ?>) obj;
    if (!Objects.equals(first, other.first)) {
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
    return "(" + first + ", " + second + ", " + third + ")";
  }

  public S1 first;
  public final S2 second;
  public S3 third;

  @SuppressWarnings({"rawtypes", "unchecked"})
  @Override
  public int compareTo(Triple<S1, S2, S3> o) {
    var x = (Comparable) first;
    var y = (Comparable) o.first;
    int c = x.compareTo(y);
    if (c != 0) {
		return c;
	}
	var a = (Comparable) second;
	var b = (Comparable) o.second;
	c = a.compareTo(b);
	if (c != 0) {
		return c;
	}
	var i = (Comparable) third;
	var j = (Comparable) o.third;
	return i.compareTo(j);
  }

  public static <K, A, B, C>
      Triple<LinkedHashMap<K, A>, LinkedHashMap<K, B>, LinkedHashMap<K, C>> proj(
          Map<K, Triple<A, B, C>> map) {
    LinkedHashMap<K, A> ret1 = new LinkedHashMap<>(map.size());
    LinkedHashMap<K, B> ret2 = new LinkedHashMap<>(map.size());
    LinkedHashMap<K, C> ret3 = new LinkedHashMap<>(map.size());
    for (var x : map.entrySet()) {
      ret1.put(x.getKey(), x.getValue().first);
      ret2.put(x.getKey(), x.getValue().second);
      ret3.put(x.getKey(), x.getValue().third);
    }
    return new Triple<>(ret1, ret2, ret3);
  }

  public Pair<S1, S2> first2() {
    return new Pair<>(first, second);
  }

  public Triple<S2, S1, S3> reverse12() {
    return new Triple<>(second, first, third);
  }
}
