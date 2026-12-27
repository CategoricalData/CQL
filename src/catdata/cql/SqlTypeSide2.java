package catdata.cql;

import catdata.Pair;
import catdata.Triple;
import catdata.Util;
import catdata.cql.exp.Sym;
import gnu.trove.map.hash.THashMap;
import gnu.trove.set.hash.THashSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

public class SqlTypeSide2<Ty> {

  public final Function<Ty, String> toCql;
  public final Ty boolTy;

  public SqlTypeSide2(Function<Ty, String> toCql, Ty boolTy) {
    this.toCql = toCql;
    this.boolTy = boolTy;
  }

  public static final SqlTypeSide2<String> FOR_TY = new SqlTypeSide2<>(ty -> ty, ("Boolean"));

  public synchronized TypeSide<Ty, Sym> make(TypeSide<Ty, Sym> parent, CqlOptions ops) {
    if (!parent.js.java_tys.isEmpty()) {
      throw new RuntimeException("Cannot nullify java typesides");
    }
    System.out.println(tys(parent));
    return new TypeSide<>(
        tys(parent),
        syms(parent),
        eqs(parent),
        Collections.emptyMap(),
        Collections.emptyMap(),
        Collections.emptyMap(),
        ops);
  }

  public static final Sym /* TRUE_SYM = null , FALSE_SYM = null/*SqlTypeSide.f, */
      NOT_SYM = Sym.Sym("not", SqlTypeSide.boolSort1);
  public static final Sym IS_TRUE_SYM = Sym.Sym("isTrue", SqlTypeSide.boolSort1);
  public static final Sym IS_FALSE_SYM = Sym.Sym("isFalse", SqlTypeSide.boolSort1);
  public static final Sym AND_SYM = Sym.Sym("and", SqlTypeSide.boolSort2);
  public static final Sym OR_SYM = Sym.Sym("or", SqlTypeSide.boolSort2);

  public Set<Ty> tys(TypeSide<Ty, Sym> parent) {
    return Util.union(parent.tys, Collections.singleton(boolTy));
  }

  public Sym typedNull(Ty ty) {
    var xx = toCql.apply(ty);
    return Sym.Sym("null_" + xx, new Pair<>(Collections.emptyList(), xx));
  }

  public Sym typedEq(Ty ty) {
    var xx = toCql.apply(ty);
    return Sym.Sym("eq_" + xx, new Pair<>(Util.list(xx, xx), "Boolean"));
  }

  public Sym typedIsNull(Ty ty) {
    var xx = toCql.apply(ty);
    return Sym.Sym(
        "isNull_" + toCql.apply(ty), new Pair<>(Collections.singletonList(xx), "Boolean"));
  }

  private List<Pair<Sym, Pair<List<Ty>, Ty>>> genSymsForTy(Ty ty) {
    List<Ty> l = Collections.synchronizedList(new ArrayList<>(2));
    l.add(ty);
    l.add(ty);
    List<Ty> p = Collections.synchronizedList(new ArrayList<>(1));
    p.add(ty);
    return Util.list(
        new Pair<>(typedNull(ty), new Pair<>(Collections.emptyList(), ty)),
        new Pair<>(typedEq(ty), new Pair<>(l, boolTy)),
        new Pair<>(typedIsNull(ty), new Pair<>(p, boolTy)));
  }

  public boolean addTy(TypeSide<Ty, Sym> ts, Ty ty) {
    synchronized (ts) {
      if (!ts.tys.contains(ty)) {
        ts.addTy(ty);
        for (var genSym : genSymsForTy(ty)) {
          ts.addSym(genSym.first, genSym.second);
        }
        return true;
      }
      return false;
    }
  }

  public boolean addSym(TypeSide<Ty, Sym> ts, Sym sym, List<Ty> dom, Ty cod) {
    synchronized (ts) {
      if (!ts.syms.containsKey(sym)) {
        for (var ty : dom) addTy(ts, ty);
        addTy(ts, cod);
        ts.addSym(sym, new Pair<>(dom, cod));
        return true;
      }
      return false;
    }
  }

  private synchronized Map<Sym, Pair<List<Ty>, Ty>> syms(TypeSide<Ty, Sym> parent) {
    Map<Sym, Pair<List<Ty>, Ty>> m = Util.mk();
    m.putAll(parent.syms);
    // m.put(TRUE_SYM, new Pair<>(Collections.emptyList(), boolTy));
    // m.put(FALSE_SYM, new Pair<>(Collections.emptyList(), boolTy));

    List<Ty> x = Collections.synchronizedList(new ArrayList<>(1));
    x.add(boolTy);
    m.put(NOT_SYM, new Pair<>(x, boolTy));
    m.put(IS_TRUE_SYM, new Pair<>(x, boolTy));
    m.put(IS_FALSE_SYM, new Pair<>(x, boolTy));
    // m.put(Sym.Sym("isNotTrue"), new Pair<>(x, boolTy));
    // m.put(Sym.Sym("isNotFalse"), new Pair<>(x, boolTy));

    List<Ty> y = Collections.synchronizedList(new ArrayList<>(2));
    y.add(boolTy);
    y.add(boolTy);
    m.put(AND_SYM, new Pair<>(y, boolTy));
    m.put(OR_SYM, new Pair<>(y, boolTy));

    for (var ty : tys(parent)) {
      for (var genSym : genSymsForTy(ty)) {
        m.put(genSym.first, genSym.second);
      }
      // m.put(Sym.Sym("isNotNull_" + ty.str), new Pair<>(p, boolTy));
    }

    return m;
  }

  public Term<Ty, Void, Sym, Void, Void, Void, Void> t =
      Term.Obj(Optional.of(true), "Boolean").convert();
  public Term<Ty, Void, Sym, Void, Void, Void, Void> f =
      Term.Obj(Optional.of(false), "Boolean").convert();

  private Set<
          Triple<
              Map<String, Ty>,
              Term<Ty, Void, Sym, Void, Void, Void, Void>,
              Term<Ty, Void, Sym, Void, Void, Void, Void>>>
      eqs(TypeSide<Ty, Sym> parent) {
    Set<
            Triple<
                Map<String, Ty>,
                Term<Ty, Void, Sym, Void, Void, Void, Void>,
                Term<Ty, Void, Sym, Void, Void, Void, Void>>>
        ret = new THashSet<>();
    ret.addAll(parent.eqs);

    // null propagation
    // congruence for each symbol (EDs)

    Term<Ty, Void, Sym, Void, Void, Void, Void> u =
        Term.Sym(typedNull(boolTy), Collections.emptyList());

    ret.add(
        new Triple<>(Collections.emptyMap(), Term.Sym(NOT_SYM, Collections.singletonList(t)), f));
    ret.add(
        new Triple<>(Collections.emptyMap(), Term.Sym(NOT_SYM, Collections.singletonList(f)), t));
    ret.add(
        new Triple<>(Collections.emptyMap(), Term.Sym(NOT_SYM, Collections.singletonList(u)), u));

    ret.add(
        new Triple<>(
            Collections.emptyMap(), Term.Sym(IS_TRUE_SYM, Collections.singletonList(t)), t));
    ret.add(
        new Triple<>(
            Collections.emptyMap(), Term.Sym(IS_TRUE_SYM, Collections.singletonList(f)), f));
    ret.add(
        new Triple<>(
            Collections.emptyMap(), Term.Sym(IS_TRUE_SYM, Collections.singletonList(u)), f));

    ret.add(
        new Triple<>(
            Collections.emptyMap(), Term.Sym(IS_FALSE_SYM, Collections.singletonList(t)), f));
    ret.add(
        new Triple<>(
            Collections.emptyMap(), Term.Sym(IS_FALSE_SYM, Collections.singletonList(f)), t));
    ret.add(
        new Triple<>(
            Collections.emptyMap(), Term.Sym(IS_FALSE_SYM, Collections.singletonList(u)), f));

    ret.add(new Triple<>(Collections.emptyMap(), Term.Sym(AND_SYM, Util.list(t, t)), t));
    ret.add(new Triple<>(Collections.emptyMap(), Term.Sym(AND_SYM, Util.list(t, f)), f));
    ret.add(new Triple<>(Collections.emptyMap(), Term.Sym(AND_SYM, Util.list(f, t)), f));
    ret.add(new Triple<>(Collections.emptyMap(), Term.Sym(AND_SYM, Util.list(f, f)), f));
    ret.add(new Triple<>(Collections.emptyMap(), Term.Sym(AND_SYM, Util.list(u, f)), f));
    ret.add(new Triple<>(Collections.emptyMap(), Term.Sym(AND_SYM, Util.list(f, u)), f));
    ret.add(new Triple<>(Collections.emptyMap(), Term.Sym(AND_SYM, Util.list(u, t)), u));
    ret.add(new Triple<>(Collections.emptyMap(), Term.Sym(AND_SYM, Util.list(t, u)), u));
    ret.add(new Triple<>(Collections.emptyMap(), Term.Sym(AND_SYM, Util.list(u, u)), u));

    ret.add(new Triple<>(Collections.emptyMap(), Term.Sym(OR_SYM, Util.list(t, t)), t));
    ret.add(new Triple<>(Collections.emptyMap(), Term.Sym(OR_SYM, Util.list(t, f)), t));
    ret.add(new Triple<>(Collections.emptyMap(), Term.Sym(OR_SYM, Util.list(f, t)), t));
    ret.add(new Triple<>(Collections.emptyMap(), Term.Sym(OR_SYM, Util.list(f, f)), f));
    ret.add(new Triple<>(Collections.emptyMap(), Term.Sym(OR_SYM, Util.list(u, f)), u));
    ret.add(new Triple<>(Collections.emptyMap(), Term.Sym(OR_SYM, Util.list(f, u)), u));
    ret.add(new Triple<>(Collections.emptyMap(), Term.Sym(OR_SYM, Util.list(u, t)), t));
    ret.add(new Triple<>(Collections.emptyMap(), Term.Sym(OR_SYM, Util.list(t, u)), t));
    ret.add(new Triple<>(Collections.emptyMap(), Term.Sym(OR_SYM, Util.list(u, u)), u));

    ret.add(new Triple<>(Collections.emptyMap(), Term.Sym(typedEq(boolTy), Util.list(t, t)), t));
    ret.add(new Triple<>(Collections.emptyMap(), Term.Sym(typedEq(boolTy), Util.list(t, f)), f));
    ret.add(new Triple<>(Collections.emptyMap(), Term.Sym(typedEq(boolTy), Util.list(f, t)), f));
    ret.add(new Triple<>(Collections.emptyMap(), Term.Sym(typedEq(boolTy), Util.list(f, f)), t));
    ret.add(new Triple<>(Collections.emptyMap(), Term.Sym(typedEq(boolTy), Util.list(u, f)), u));
    ret.add(new Triple<>(Collections.emptyMap(), Term.Sym(typedEq(boolTy), Util.list(f, u)), u));
    ret.add(new Triple<>(Collections.emptyMap(), Term.Sym(typedEq(boolTy), Util.list(u, t)), u));
    ret.add(new Triple<>(Collections.emptyMap(), Term.Sym(typedEq(boolTy), Util.list(t, u)), u));
    ret.add(new Triple<>(Collections.emptyMap(), Term.Sym(typedEq(boolTy), Util.list(u, u)), u));

    for (var sym : parent.syms.entrySet()) {
      if (sym.getValue().first.isEmpty()) {
        continue;
      }
      for (int j = 0; j < sym.getValue().first.size(); j++) {
        int i = 0;
        Map<String, Ty> m = new THashMap<>();
        List<Term<Ty, Void, Sym, Void, Void, Void, Void>> l = new LinkedList<>();
        for (var arg : sym.getValue().first) {
          if (i == j) {
            l.add(Term.Sym(typedNull(arg), Collections.emptyList()));
            continue;
          }
          var v = ("x" + i);
		  i++;
          l.add(Term.Var(v));
          m.put(v, arg);
        }
        ret.add(
            new Triple<>(
                m,
                Term.Sym(sym.getKey(), l),
                Term.Sym(typedNull(sym.getValue().second), Collections.emptyList())));
      }
    }

    for (var ty : tys(parent)) {
      ret.add(
          new Triple<>(
              Collections.emptyMap(),
              Term.Sym(
                  typedIsNull(ty),
                  Collections.singletonList(Term.Sym(typedNull(ty), Collections.emptyList()))),
              t));
    }

    ret.add(
        new Triple<>(
            Collections.emptyMap(),
            Term.Sym(typedIsNull(boolTy), Collections.singletonList(t)),
            f));
    ret.add(
        new Triple<>(
            Collections.emptyMap(),
            Term.Sym(typedIsNull(boolTy), Collections.singletonList(f)),
            f));
    return ret;
  }
}
