package catdata.provers;

import catdata.Pair;
import catdata.Util;
import gnu.trove.map.hash.THashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

public abstract class KBFO<S, C, V> {

  public interface KBFOVisitor<S, C, V, R, E> {
    R visit(E env, AndOr<S, C, V> e);

    R visit(E env, Not<S, C, V> e);

    R visit(E env, Implies<S, C, V> e);

    R visit(E env, Bind<S, C, V> e);

    R visit(E env, Eq<S, C, V> e);
  }

  @Override
  public abstract boolean equals(Object o);

  @Override
  public abstract int hashCode();

  public abstract <R, E> R accept(E env, KBFOVisitor<S, C, V, R, E> e);

  protected abstract void type(Map<C, Pair<List<S>, S>> Map, Map<V, S> cur);

  protected abstract void typeInf(Map<C, Pair<List<S>, S>> Map, Map<V, S> cur);

  //////////////////////////////////////////////////////////////////////////////////////////////////////////

  public static class AndOr<S, C, V> extends KBFO<S, C, V> {
    private final boolean isAnd;
    private final List<KBFO<S, C, V>> es;

    public AndOr(boolean isAnd, List<KBFO<S, C, V>> es) {
      this.isAnd = isAnd;
      this.es = es;
    }

    @Override
    public int hashCode() {
      return Objects.hash(es, isAnd);
    }

    @Override
    public boolean equals(Object obj) {
      if (this == obj) return true;
      if ((obj == null) || (getClass() != obj.getClass())) return false;
      AndOr<?, ?, ?> other = (AndOr<?, ?, ?>) obj;
      if (!Objects.equals(es, other.es)) {
        return false;
      }
      return (isAnd == other.isAnd);
    }

    @Override
    public <R, E> R accept(E env, KBFOVisitor<S, C, V, R, E> v) {
      return v.visit(env, this);
    }

    @Override
    public void type(Map<C, Pair<List<S>, S>> Map, Map<V, S> cur) {
      for (var e : es) {
        e.type(Map, cur);
      }
    }

    @Override
    public void typeInf(Map<C, Pair<List<S>, S>> Map, Map<V, S> cur) {
      for (var e : es) {
        e.typeInf(Map, cur);
      }
    }

    @Override
    public String toString() {
      var sep = isAnd ? " and " : " or ";
      if (es.isEmpty() && isAnd) {
        return "true";
      }
      return es.isEmpty() && !isAnd ? "false" : "(" + Util.sep(es, sep) + ")";
    }
  }

  public static class Implies<S, C, V> extends KBFO<S, C, V> {
    private final KBFO<S, C, V> a;
	private final KBFO<S, C, V> c;

    public Implies(KBFO<S, C, V> a, KBFO<S, C, V> c) {
      this.a = a;
      this.c = c;
    }

    @Override
    public int hashCode() {
      return Objects.hash(a, c);
    }

    @Override
    public boolean equals(Object obj) {
      if (this == obj) return true;
      if ((obj == null) || (getClass() != obj.getClass())) return false;
      Implies<?, ?, ?> other = (Implies<?, ?, ?>) obj;
      if (!Objects.equals(a, other.a)) {
        return false;
      }
      if (!Objects.equals(c, other.c)) {
        return false;
      }
      return true;
    }

    @Override
    public <R, E> R accept(E env, KBFOVisitor<S, C, V, R, E> v) {
      return v.visit(env, this);
    }

    @Override
    public void type(Map<C, Pair<List<S>, S>> Map, Map<V, S> cur) {
      a.type(Map, cur);
      c.type(Map, cur);
    }

    @Override
    public void typeInf(Map<C, Pair<List<S>, S>> Map, Map<V, S> cur) {
      a.typeInf(Map, cur);
      c.typeInf(Map, cur);
    }

    @Override
    public String toString() {
      return a + " -> " + c;
    }
  }

  public static class Not<S, C, V> extends KBFO<S, C, V> {
    private final KBFO<S, C, V> e;

    public Not(KBFO<S, C, V> e) {
      this.e = e;
    }

    @Override
    public int hashCode() {
      return Objects.hash(e);
    }

    @Override
    public boolean equals(Object obj) {
      if (this == obj) return true;
      if ((obj == null) || (getClass() != obj.getClass())) return false;
      Not<?, ?, ?> other = (Not<?, ?, ?>) obj;
      if (!Objects.equals(e, other.e)) {
        return false;
      }
      return true;
    }

    @Override
    public <R, E> R accept(E env, KBFOVisitor<S, C, V, R, E> v) {
      return v.visit(env, this);
    }

    @Override
    public void type(Map<C, Pair<List<S>, S>> Map, Map<V, S> cur) {
      e.type(Map, cur);
    }

    @Override
    public void typeInf(Map<C, Pair<List<S>, S>> Map, Map<V, S> cur) {
      e.typeInf(Map, cur);
    }

    @Override
    public String toString() {
      return "not " + e;
    }
  }

  public static class Bind<S, C, V> extends KBFO<S, C, V> {
    private final boolean isForall;
    private final List<Pair<V, S>> vars;
    private final KBFO<S, C, V> e;

    public Bind(boolean isForall, List<Pair<V, S>> vars, KBFO<S, C, V> e) {
      this.isForall = isForall;
      this.vars = vars;
      this.e = e;
      if (vars.isEmpty()) {
        throw new RuntimeException("Empty bind " + this);
      }
    }

    @Override
    public int hashCode() {
      return Objects.hash(e, isForall, vars);
    }

    @Override
    public boolean equals(Object obj) {
      if (this == obj) return true;
      if ((obj == null) || (getClass() != obj.getClass())) return false;
      Bind<?, ?, ?> other = (Bind<?, ?, ?>) obj;
      if (!Objects.equals(e, other.e)) {
        return false;
      }
      if (isForall != other.isForall) return false;
      if (!Objects.equals(vars, other.vars)) {
        return false;
      }
      return true;
    }

    @Override
    public <R, E> R accept(E env, KBFOVisitor<S, C, V, R, E> v) {
      return v.visit(env, this);
    }

    @Override
    public void type(Map<C, Pair<List<S>, S>> Map, Map<V, S> cur) {
      Map<V, S> cur0 = new THashMap<>(cur);

      for (var vs : vars) {
        var v = vs.first;
        var s = vs.second;
        if (s == null) {
          throw new RuntimeException("No sort for variable " + v);
        }
        if (cur0.containsKey(v)) {
          throw new RuntimeException("Shadowed variable: " + v);
        }
        cur0.put(v, s);
      }

      e.type(Map, cur);
    }

    @Override
    public void typeInf(Map<C, Pair<List<S>, S>> Map, Map<V, S> cur) {
      Map<V, S> cur0 = new THashMap<>(cur);

      for (var vs : vars) {
        var v = vs.first;
        var s = vs.second; // for inference, can be null
        if (cur0.containsKey(v)) {
          throw new RuntimeException("Shadowed variable: " + v);
        }
        cur0.put(v, s);
      }

      e.type(Map, cur);

      for (var vs : vars) {
        var v = vs.first;
        var s = vs.second;

        if (s != null) {
          continue;
        }

        s = cur.get(v);

        if (s == null) {
          throw new RuntimeException("Variable with unconstrainted sort: " + v);
        }

        vs.setSecond(s);
      }
    }

    @Override
    public String toString() {
      List<String> vars0 =
          vars.stream().map(x -> x.first + ":" + x.second).collect(Collectors.toList());
      var pre = isForall ? "forall " : "exists ";
      return pre + Util.sep(vars0, ", ") + " . " + e;
    }
  }

  public static class Eq<S, C, V> extends KBFO<S, C, V> {
    private final KBExp<C, V> l;
	private final KBExp<C, V> r;

    public Eq(KBExp<C, V> l, KBExp<C, V> r) {
      this.l = l;
      this.r = r;
    }

    @Override
    public int hashCode() {
      return Objects.hash(l, r);
    }

    @Override
    public boolean equals(Object obj) {
      if (this == obj) return true;
      if ((obj == null) || (getClass() != obj.getClass())) return false;
      Eq<?, ?, ?> other = (Eq<?, ?, ?>) obj;
      if (!Objects.equals(l, other.l)) {
        return false;
      }
      if (!Objects.equals(r, other.r)) {
        return false;
      }
      return true;
    }

    @Override
    public <R, E> R accept(E env, KBFOVisitor<S, C, V, R, E> v) {
      return v.visit(env, this);
    }

    @Override
    public void type(Map<C, Pair<List<S>, S>> Map, Map<V, S> cur) {
      S s0 = l.type(Map, cur);
      S s1 = r.type(Map, cur);
      if (!s0.equals(s1)) {
        throw new RuntimeException(
            "Equality not at same sort, lhs is " + s0 + " and " + " rhs is " + s1);
      }
    }

    @Override
    public void typeInf(Map<C, Pair<List<S>, S>> Map, Map<V, S> cur) {
      S s0 = typeInf(l, Map, cur);
      S s1 = typeInf(r, Map, cur);
      if (s0 != null && s1 != null && !s0.equals(s1)) {
        throw new RuntimeException(
            "Equality not at same sort, lhs is " + s0 + " and " + " rhs is " + s1);
      }
      if (s0 != null && s1 == null) {
        var v = r.getVar(); // can't be in cur, otherwise wouldn't be null
        cur.put(v, s0);
      }
      if (!(s0 == null && s1 != null)) {
		return;
	}
	  var v = l.getVar(); // can't be in cur, otherwise wouldn't be null
	  cur.put(v, s1);
    }

    @Override
    public String toString() {
      return l + " = " + r;
    }
  }

  public static <C, V, S> S typeInf(KBExp<C, V> x, Map<C, Pair<List<S>, S>> Map, Map<V, S> cur) {
    if (x.isVar()) {
      return cur.get(x.getVar());
    }
    var p = Map.get(x.f());
    if (p == null) {
      throw new RuntimeException("On " + x + ", missing symbol " + x.f() + " in Map " + Map);
    }
    var sorts = p.first;
    int i = 0;
    for (var arg : x.getArgs()) {
      if (i >= sorts.size()) {
        throw new RuntimeException(
            "On " + x + ", too many arguments: " + i + " >= " + sorts.size());
      }
      var s = sorts.get(i);
      if (arg.isVar()) {
        var v = arg.getVar();
        var s0 = cur.get(v);
        if (s0 == null) {
          cur.put(v, s);
        } else if (!s.equals(s0)) {
          throw new RuntimeException(
              "Variable " + arg + " requires two different sorts, " + s + " and " + s0);
        }
      } else {
        S s0 = typeInf(arg, Map, cur);
        if (!s.equals(s0)) {
          throw new RuntimeException(
              "Argument " + arg + " expected at sort " + s + " but actually at sort " + s0);
        }
      }
      i++;
    }

    return p.second;
  }
}
