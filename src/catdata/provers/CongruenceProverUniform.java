package catdata.provers;

import catdata.Pair;
import catdata.graph.UnionFind;
import gnu.trove.map.hash.THashMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class CongruenceProverUniform<T, C, V> extends DPKB<T, C, V> {

  @Override
  public String toString() {
    return "CongruenceProverUniform [uf=" + ufs + ", pred=" + pred + "]";
  }

  private Map<T, UnionFind<KBExp<C, V>>> ufs;

  /**
   * Makes the equations hold, and all that follows from them, after Downey, Sethi and Tarjan. When
   * two classes become one, each term with an argument in the one that loses its number is looked
   * up by its symbol and the classes of its arguments. If another term has the same ones, the two
   * are equal.
   */
  private void close() {
    Map<T, Map<Integer, List<KBExp<C, V>>>> uses = new HashMap<>();
    Map<List<Object>, KBExp<C, V>> terms = new HashMap<>();
    for (var t : pred.keySet()) {
      Map<Integer, List<KBExp<C, V>>> ofType = new HashMap<>();
      for (var e : pred.get(t).entrySet()) {
        ofType.put(ufs.get(t).findNoAdd(e.getKey()), new ArrayList<>(e.getValue()));
        terms.put(signature(e.getKey()), e.getKey());
      }
      uses.put(t, ofType);
    }
    Deque<Pair<KBExp<C, V>, KBExp<C, V>>> open = new ArrayDeque<>();
    for (var eq : kb.eqs) {
      open.add(new Pair<>(eq.second, eq.third));
    }
    while (!open.isEmpty()) {
      var equal = open.remove();
      var t = kb.syms.get(equal.first.f()).second;
      var uf = ufs.get(t);
      int a = uf.findNoAdd(equal.first);
      int b = uf.findNoAdd(equal.second);
      if (a == b) {
        continue;
      }
      uf.union(a, b);
      int root = uf.Find(a);
      var moved = uses.get(t).remove(root == a ? b : a);
      uses.get(t).get(root).addAll(moved);
      for (var x : moved) {
        var y = terms.putIfAbsent(signature(x), x);
        if (y != null) {
          open.add(new Pair<>(x, y));
        }
      }
    }
  }

  /** The symbol of a term, and the classes of its arguments. */
  private List<Object> signature(KBExp<C, V> x) {
    List<Object> ret = new ArrayList<>(x.getArgs().size() + 1);
    ret.add(x.f());
    var types = kb.syms.get(x.f()).first.iterator();
    for (var arg : x.getArgs()) {
      ret.add(ufs.get(types.next()).findNoAdd(arg));
    }
    return ret;
  }

  private final Map<T, Map<KBExp<C, V>, Set<KBExp<C, V>>>> pred = new THashMap<>();

  public CongruenceProverUniform(KBTheory<T, C, V> th) {
    super(th);
    for (var t : th.tys) {
      pred.put(t, new THashMap<>());
      g.put(t, new THashMap<>());
      // cache.put(t, new HashMap<>());
    }
    for (var eq : kb.eqs) {
      if (!eq.first.isEmpty()) {
        throw new RuntimeException(
            "Congruence closure does not work with universal quantification.");
      }
      T t = eq.second.type(th.syms, eq.first);
      eq.second.allSubExps0(th.syms, t, pred);
      eq.third.allSubExps0(th.syms, t, pred);
    }
    for (var c : th.syms.keySet()) {
      var t = th.syms.get(c);
      if (!t.first.isEmpty()) {
        continue;
      }
      th.factory.KBApp(c, Collections.emptyList()).allSubExps0(th.syms, t.second, pred);
    }
    for (var c : th.syms.keySet()) {
      var t = th.syms.get(c);
      g.get(t.second).put(c, new THashMap<>());
    }
    for (var c : th.syms.keySet()) {
      var t = th.syms.get(c);
      if (t.first.size() != 1) {
        continue;
      }
      for (var d : th.syms.keySet()) {
        var t0 = th.syms.get(d);
        if (t0.first.size() != 0 || !t0.second.equals(t.first.get(0))) {
          continue;
        }
        var dd = th.factory.KBApp(d, Collections.emptyList());
        var zz = th.factory.KBApp(c, Collections.singletonList(dd));
        zz.allSubExps0(th.syms, t.second, pred);
      }
    }
    doCong();
  }

  private void doCong() {
    ufs = new THashMap<>(kb.tys.size());
    for (var t : kb.tys) {
      ufs.put(t, new UnionFind<>(pred.get(t).size(), pred.get(t).keySet()));
    }
    close();
    for (var t : pred.keySet()) {
      for (var x : pred.get(t).keySet()) {
        var c = x.f();
        List<KBExp<C, V>> l = new ArrayList<>(x.getArgs().size());
        var it = kb.syms.get(c).first.iterator();
        for (var y : x.getArgs()) {
          var ty = it.next();
          int z = ufs.get(ty).findNoAdd(y);
          l.add(kb.factory.freshConst(ty, z));
        }
        int z = ufs.get(t).findNoAdd(x);
        g.get(t).get(c).put(l, kb.factory.freshConst(t, z));
      }
    }
  }

  Map<T, Map<C, Map<List<KBExp<C, V>>, KBExp<C, V>>>> g = new THashMap<>();

  // Map<T, Map<KBExp<C, V>, KBExp<C, V>>> cache = new HashMap<>();

  public KBExp<C, V> nf(T t, KBExp<C, V> lhs) {
    KBExp<C, V> ret = null; // cache.get(t).get(lhs);
    var c = lhs.f();
    List<KBExp<C, V>> l = new ArrayList<>(lhs.getArgs().size());
    var tys = this.kb.syms.get(c).first.iterator();
    for (var x : lhs.getArgs()) {
      l.add(nf(tys.next(), x));
    }
    ret = g.get(t).get(c).get(l);
    if (ret != null) {
      // cache.get(t).put(lhs, ret);
      return ret;
    }

    // cache.get(t).put(lhs, ret);
    return kb.factory.KBApp(c, l);
  }

  @Override
  public synchronized boolean eq(Map<V, T> ctx, KBExp<C, V> lhs, KBExp<C, V> rhs) {
    if (!ctx.isEmpty()) {
      throw new RuntimeException("Congruence prover can only be used with ground equations.");
    }

    var t = kb.syms.get(lhs.f()).second; // lhs.type(this.kb.syms, ctx);

    int i = ufs.get(t).findNoAdd(lhs);
    if (i != -1) {
      int j = ufs.get(t).findNoAdd(rhs);
      if (j != -1) {
        return i == j;
      }
    }
    var l = nf(t, lhs);
    var r = nf(t, rhs);
    return l.equals(r);
  }

  @Override
  public synchronized Object normalForm(KBExp<C, V> term) {
    return nf(kb.syms.get(term.f()).second, term);
  }

  @Override
  public synchronized void add(C c, T t) {
    this.kb.syms.put(c, new Pair<>(Collections.emptyList(), t));
    this.g.get(t).put(c, Collections.emptyMap());
  }

  @Override
  public boolean supportsTrivialityCheck() {
    return false;
  }
}
