package catdata.graph;

import catdata.Util;
import gnu.trove.map.hash.THashMap;
import gnu.trove.map.hash.TObjectIntHashMap;
import gnu.trove.set.hash.THashSet;
import java.util.Collection;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.function.BiPredicate;

// WeightedQuickUnionPathCompressionUF a la Robert Sedgewick and Kevin Wayne
public class UnionFind<X> {

  @Override
  public String toString() {
    return "UnionFind [parent=" + parent + ", size=" + size + "]";
  }

  public Collection<X> values() {
    return iso2.keySet();
  }

  private int[] parent;
  private int[] size;

  public X[] iso1;
  public final TObjectIntHashMap<X> iso2;
  int top;

  @SuppressWarnings("unchecked")
  public UnionFind(int n, Iterable<X> xs) {
    if (n == 0) {
      n = 1;
    }
    parent = new int[n];
    size = new int[n];
    iso1 = (X[]) new Object[n];
    iso2 = new TObjectIntHashMap<>(n, .75f, -1);

    top = 0;
    for (var x : xs) {
      parent[top] = top;
      size[top] = 1;
      iso1[top] = x;
      iso2.put(x, top);
      top++;
    }
    if (top > n) {
      throw new IllegalArgumentException(
          "Expected at most " + n + " elements, but got " + top);
    }
  }

  public int size() {
    int ret = 0;
    for (int i = 0; i < top; i++) {
      if (size[i] > 0) {
        ret++;
      }
    }
    return ret;
  }

  public int Find(int p) {
    int root = p;
    while (root != parent[root]) {
      root = parent[root];
    }

    while (p != root) {
      int newp = parent[p];
      parent[p] = root;
      p = newp;
    }
    return root;
  }

  public X find(X p) {
    int x = iso2.get(p);
    return iso1[Find(x)];
  }

  public boolean connected(X p, X q) {
    int pp = iso2.get(p);
    int qq = iso2.get(q);
    int a = Find(pp);
    int b = Find(qq);
    return a == b;
  }

  public synchronized void union(X p, X q) {
    union(iso2.get(p), iso2.get(q));
  }

  public synchronized void union(int p, int q) {
    int rootP = Find(p);
    int rootQ = Find(q);
    if (rootP == rootQ) {
      return;
    }

    // make smaller root point to larger one
    if (size[rootP] < size[rootQ]) {
      parent[rootP] = rootQ;
      size[rootQ] = size[rootQ] + size[rootP];
      size[rootP] = 0;
    } else {
      parent[rootQ] = rootP;
      size[rootP] = size[rootP] + size[rootQ];
      size[rootQ] = 0;
    }
  }

  public synchronized Map<X, Set<X>> toMap() {
    Map<X, Set<X>> ret = new THashMap<>(iso2.size());
    for (var x : iso2.keySet()) {
      ret.put(x, eqc(x));
    }
    return ret;
  }

  public synchronized Map<X, X> toRep(BiPredicate<X, X> leq) {
    var m = toMap();
    Map<X, X> ret = new THashMap<>(m.size());
    for (var x : m.entrySet()) {
      X y = Util.findMinimal(x.getValue(), leq);
      if (x.getKey() == null) {
        throw new IllegalStateException("Null key in equivalence-class map");
      }
      if (y == null) {
        throw new IllegalStateException(
            "No minimal representative found for " + x.getKey());
      }
      ret.put(x.getKey(), y);
    }
    return ret;
  }

  private synchronized Set<X> eqc(X x) {
    Set<X> ret = new THashSet<>();
    for (var x0 : iso2.keySet()) {
      if (connected(x, x0)) {
        ret.add(x0);
      }
    }
    if (ret.isEmpty()) {
      throw new IllegalStateException("Empty equivalence class for " + x);
    }
    return ret;
  }

  public int findNoAdd(X x) {
    int i = iso2.get(x);
    return i == -1 ? -1 : Find(i);
  }
}
