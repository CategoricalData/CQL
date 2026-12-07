package catdata.cql.exp;

import catdata.Chc;
import catdata.InteriorLabel;
import catdata.LocStr;
import catdata.Pair;
import catdata.Raw;
import catdata.Triple;
import catdata.Util;
import catdata.cql.Collage;
import catdata.cql.Collage.CCollage;
import catdata.cql.CqlOptions;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.Eq;
import catdata.cql.Instance;
import catdata.cql.Kind;
import catdata.cql.Mapping;
import catdata.cql.Query;
import catdata.cql.Schema;
import catdata.cql.Term;
import catdata.cql.exp.QueryExpRaw.Block;
import catdata.cql.exp.QueryExpRaw.PreBlock;
import catdata.cql.fdm.EvalInstance;
import catdata.cql.fdm.InitialAlgebra;
import catdata.cql.fdm.LiteralInstance;
import catdata.cql.fdm.SaturatedInstance;
import catdata.cql.fdm.SigmaChaseAlgebra;
import gnu.trove.map.hash.THashMap;
import gnu.trove.set.hash.THashSet;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import org.apache.commons.collections4.list.TreeList;

public class InstExpQueryQuotient<Gen, Sk, X, Y>
    extends InstExp<Gen, Sk, Integer, Chc<Sk, Pair<Integer, Att>>> implements Raw {

  public <R, P, E extends Exception> R accept(P param, InstExpVisitor<R, P, E> v) throws E {
    return v.visit(param, this);
  }

  @Override
  public Collection<InstExp<?, ?, ?, ?>> direct(CqlTyping G) {
    return Collections.singleton(I);
  }

  @Override
  public void mapSubExps(Consumer<Exp<?>> f) {
    I.map(f);
  }

  public final InstExp<Gen, Sk, X, Y> I;

  public final Map<String, String> options;

  public final Set<Block> queries;

  public InstExpQueryQuotient(
      InstExp<Gen, Sk, X, Y> i,
      List<Pair<LocStr, PreBlock>> list,
      List<Pair<String, String>> options) {
    I = i;
    this.options = Util.toMapSafely(options);

    this.queries =
        Util.toSetSafely(list).stream()
            .map(x -> new Block(x.second, x.first, x.second.star))
            .collect(Collectors.toSet());

    for (Pair<LocStr, PreBlock> p : list) {
      List<InteriorLabel<Object>> f = new TreeList<>();
      if (p.second.star) {
        throw new RuntimeException("Cannot use *");
      }
      f.add(new InteriorLabel<>("entities", p.second, p.first.loc, x -> p.first.str).conv());

      raw.put(p.first.str, f);
    }
  }

  private Map<String, List<InteriorLabel<Object>>> raw = new THashMap<>();

  @Override
  public Map<String, List<InteriorLabel<Object>>> raw() {
    return raw;
  }

  @Override
  public Map<String, String> options() {
    return options;
  }

  @Override
  public SchExp type(CqlTyping G) {
    for (Block b : queries) {
      if (!b.atts.isEmpty()) {
        throw new RuntimeException("From should not have attributes");
      }
      if (!b.fks.isEmpty()) {
        throw new RuntimeException("From should not have foreign keys");
      }
      if (b.gens.size() != 2) {
        throw new RuntimeException("From should have two variables");
      }
      for (Pair<String, String> s : b.gens) {
        if (!s.second.equals(b.en)) {
          throw new RuntimeException(
              "From clause should match (the written down) entity of " + b.en);
        }
      }
    }
    return I.type(G);
  }

  @SuppressWarnings({"rawtypes", "unchecked"})
  @Override
  public synchronized Instance<
          String, String, Sym, Fk, Att, Gen, Sk, Integer, Chc<Sk, Pair<Integer, Att>>>
      eval0(CqlEnv env, boolean isC) {
    Schema<String, String, Sym, Fk, Att> sss = I.type(env.typing).eval(env, isC);
    Set<String> ensX = new THashSet<>();
    for (Block b : queries) {
      ensX.add(b.en);
    }
    Schema<String, String, Sym, Void, Void> dst = sss.discretize(ensX);
    Map<
            String,
            Triple<
                LinkedHashMap<String, Chc<String, String>>,
                Collection<Eq<String, String, Sym, Fk, Att, String, String>>,
                CqlOptions>>
        ens = new THashMap<>();
    Map<String, Collage<String, String, Sym, Fk, Att, String, String>> cols = new THashMap<>();

    for (Block b : queries) {
      QueryExpRaw.processBlock(b.options, env, sss, ens, cols, b, Collections.emptyMap());
    }

    CqlOptions op = new CqlOptions(options, env.defaults);
    if (isC) {
      throw new IgnoreException();
    }

    Query<String, String, Sym, Fk, Att, String, Void, Void> q =
        Query.makeQuery(
            ens,
            Collections.emptyMap(),
            Collections.emptyMap(),
            Collections.emptyMap(),
            sss,
            dst,
            op);

    Instance<String, String, Sym, Fk, Att, Gen, Sk, X, Y> I0 = I.eval(env, isC);
    if (queries.isEmpty()) {
      return (Instance<String, String, Sym, Fk, Att, Gen, Sk, Integer, Chc<Sk, Pair<Integer, Att>>>)
          I0;
    }

    // System.out.println("q " + q);
    // System.out.println("I0 " + I0);
    EvalInstance<String, String, Sym, Fk, Att, Gen, Sk, String, Void, Void, X, Y> J =
        new EvalInstance<>(q, I0, op);
    //  System.out.println("J " + J);

    boolean useChase = (boolean) op.getOrDefault(CqlOption.quotient_use_chase);

    if (useChase) {
      Map<String, Set<Pair<X, X>>> mm = new THashMap<>(ens.size());
      J.gens()
          .keySet(
              (p) -> {
                Map<String, Chc<X, Term<String, String, Sym, Fk, Att, Gen, Sk>>> m = p.asMap();

                List<String> vs = new TreeList<>(m.keySet());
                String v1 = vs.get(0);
                String v2 = vs.get(1);
                Chc<X, Term<String, String, Sym, Fk, Att, Gen, Sk>> x1 = p.get(v1);
                Chc<X, Term<String, String, Sym, Fk, Att, Gen, Sk>> x2 = p.get(v2);
                String en = J.gens().get(p);
                if (!mm.containsKey(en)) {
                  mm.put(en, new THashSet<>());
                }
                mm.get(en).add(new Pair<>(x1.l, x2.l));
              });

      //  return  Util.anomaly();
      SigmaChaseAlgebra<String, String, Sym, Fk, Att, String, Fk, Att, Gen, Sk, X, Y> alg =
          new SigmaChaseAlgebra<>(Mapping.id(I0.schema()), I0, mm, op);

      return new SaturatedInstance(
          alg,
          alg,
          (Boolean) op.getOrDefault(CqlOption.require_consistency),
          (Boolean) op.getOrDefault(CqlOption.allow_java_eqs_unsafe),
          false,
          null);
    }
    return evalProver(env, I0, J);
  }

  private Instance<String, String, Sym, Fk, Att, Gen, Sk, Integer, Chc<Sk, Pair<Integer, Att>>>
      evalProver(
          CqlEnv env,
          Instance<String, String, Sym, Fk, Att, Gen, Sk, X, Y> I0,
          EvalInstance<String, String, Sym, Fk, Att, Gen, Sk, String, Void, Void, X, Y> J) {
    Collage<String, String, Sym, Fk, Att, Gen, Sk> col = new CCollage<>(I0.collage());

    List<
            Pair<
                Term<String, String, Sym, Fk, Att, Gen, Sk>,
                Term<String, String, Sym, Fk, Att, Gen, Sk>>>
        eqs0 = new LinkedList<>();

    CqlOptions strat = new CqlOptions(options, env.defaults);

    I0.eqs(
        (a, b) -> {
          eqs0.add(new Pair<>(a, b));
          col.eqs().add(new Eq<>(null, a.convert(), b.convert()));
        });
    J.gens()
        .keySet(
            (p) -> {
              Map<String, Chc<X, Term<String, String, Sym, Fk, Att, Gen, Sk>>> m = p.asMap();

              List<String> vs = new TreeList<>(m.keySet());
              String v1 = vs.get(0);
              String v2 = vs.get(1);
              Chc<X, Term<String, String, Sym, Fk, Att, Gen, Sk>> x1 = p.get(v1);
              Chc<X, Term<String, String, Sym, Fk, Att, Gen, Sk>> x2 = p.get(v2);
              Term<Void, String, Void, Fk, Void, Gen, Void> t1 = I0.algebra().repr(p.en2(), x1.l);
              Term<Void, String, Void, Fk, Void, Gen, Void> t2 = I0.algebra().repr(p.en2(), x2.l);
              if (!t1.equals(t2)) {
                eqs0.add(new Pair<>(t1.convert(), t2.convert()));
                col.eqs().add(new Eq<>(null, t1.convert(), t2.convert()));
              }
            });

    InitialAlgebra<String, String, Sym, Fk, Att, Gen, Sk> initial0 =
        new InitialAlgebra<>(strat, I0.schema(), col, (y) -> y, (x, y) -> y);

    LiteralInstance<String, String, Sym, Fk, Att, Gen, Sk, Integer, Chc<Sk, Pair<Integer, Att>>>
        ret =
            new LiteralInstance<>(
                I0.schema(),
                col.gens(),
                col.sks(),
                eqs0,
                initial0.dp(),
                initial0,
                (Boolean) strat.getOrDefault(CqlOption.require_consistency),
                (Boolean) strat.getOrDefault(CqlOption.allow_java_eqs_unsafe));

    return ret;
  }

  private String toString;

  @Override
  public synchronized String toString() {
    if (toString != null) {
      return toString;
    }
    toString = "";

    List<String> temp = new LinkedList<>();

    if (!queries.isEmpty()) {
      for (Block x : queries) {
        temp.add(x.toString());
      }
      toString += "\n\t\t" + Util.sep(temp, "\n\n\t\t") + "\n";
    }

    if (!options.isEmpty()) {
      toString += "\toptions";
      temp = new LinkedList<>();
      for (Entry<String, String> sym : options.entrySet()) {
        temp.add(sym.getKey() + " = " + sym.getValue());
      }

      toString += "\n\t\t" + Util.sep(temp, "\n\t\t") + "\n";
    }

    toString = "quotient_query " + I + " {" + toString + "}";
    return toString;
  }

  @Override
  public int hashCode() {
    final int prime = 31;
    int result = 1;
    result = prime * result + ((I == null) ? 0 : I.hashCode());
    result = prime * result + ((options == null) ? 0 : options.hashCode());
    result = prime * result + ((queries == null) ? 0 : queries.hashCode());
    return result;
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if (obj == null) return false;
    if (getClass() != obj.getClass()) return false;
    InstExpQueryQuotient<?, ?, ?, ?> other = (InstExpQueryQuotient<?, ?, ?, ?>) obj;
    if (I == null) {
      if (other.I != null) return false;
    } else if (!I.equals(other.I)) return false;
    if (options == null) {
      if (other.options != null) return false;
    } else if (!options.equals(other.options)) return false;
    if (queries == null) {
      if (other.queries != null) return false;
    } else if (!queries.equals(other.queries)) return false;
    return true;
  }

  @Override
  public Collection<Pair<String, Kind>> deps() {
    return I.deps();
  }

  @Override
  protected void allowedOptions(Set<CqlOption> set) {
    set.add(CqlOption.require_consistency);
    set.add(CqlOption.allow_java_eqs_unsafe);
    set.add(CqlOption.quotient_use_chase);
  }

  /*
   * public void validate(CqlEnv env) { SchExp sch0 = I.type(env.typing);
   * Schema<Ty, En, Sym, Fk, Att> sch = sch0.eval0(env, true); Set<En> ensX =
   * Collections.synchronizedSet(new THashSet<>()); for (Block b : queries) {
   * ensX.add(b.en); }
   *
   * Ctx<En, Triple<Ctx<Var, Chc<En, Ty>>, Collection<Eq<Ty, En, Sym, Fk, Att,
   * Var, Var>>, CqlOptions>> ens = new Ctx<>(); Ctx<En, Collage<Ty, En, Sym, Fk,
   * Att, Var, Var>> cols = new Ctx<>();
   *
   * for (Block b : queries) { QueryExpRaw.processBlock(b.options, env, sch, ens,
   * cols, b, new Ctx<>()); }
   *
   * CqlOptions op = new CqlOptions(options, null, env.defaults); Schema<Ty, En,
   * Sym, Void, Void> dst = sch.discretize(ensX);
   *
   * Query<Ty, En, Sym, Fk, Att, En, Void, Void> q = Query.makeQuery(ens, new
   * Ctx<>(), new Ctx<>(), new Ctx<>(), sch, dst, op);
   * q.validate((boolean)op.getOrDefault(CqlOption.dont_validate_unsafe));
   *
   * }
   */

}
