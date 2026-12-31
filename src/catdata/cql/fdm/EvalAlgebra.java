package catdata.cql.fdm;

import catdata.Chc;
import catdata.Pair;
import catdata.Util;
import catdata.cql.Algebra;
import catdata.cql.CqlOptions;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.Frozen;
import catdata.cql.Instance;
import catdata.cql.Query;
import catdata.cql.Schema;
import catdata.cql.SqlTypeSide;
import catdata.cql.Term;
import catdata.provers.EgglogEval;
import gnu.trove.map.TIntObjectMap;
import gnu.trove.map.TObjectIntMap;
import gnu.trove.map.hash.THashMap;
import gnu.trove.set.hash.THashSet;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class EvalAlgebra<Ty, En1, Sym, Fk1, Att1, Gen, Sk, En2, Fk2, Att2, X, Y>
    extends Algebra<
        Ty,
        En2,
        Sym,
        Fk2,
        Att2,
        Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>>,
        Y,
        Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>>,
        Y> {

  private final Query<Ty, En1, Sym, Fk1, Att1, En2, Fk2, Att2> Q;

  private final Instance<Ty, En1, Sym, Fk1, Att1, Gen, Sk, X, Y> I;

  private final Map<
          En2,
          Pair<
              List<String>,
              Collection<Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>>>>>
      ens = new THashMap<>();

  @Override
  public Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>> fk(
      Fk2 fk, Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>> row) {
    var t = Q.fks.get(fk);

    var l = ens.get(Q.dst.fks.get(fk).second).first;
    var en2 = Q.dst.fks.get(fk).second;
    Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>> r = new Row<>(en2);
    for (var v : l) {
      if (t.src().gens().containsKey(v)) {
        r =
            new Row<>(
                r,
                v,
                trans2(row, t.gens().apply(v, t.src().gens().get(v)).convert()),
                en2,
                Chc.inLeft(t.src().gens().get(v)));
      } else {
        r =
            new Row<>(
                r,
                v,
                trans2(row, t.sks().apply(v, t.src().sks().get(v)).convert()),
                en2,
                Chc.inRight(t.src().sks().get(v)));
      }
    }

    return r;
  }

  private Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>> trans2(
      Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>> row,
      Term<Ty, En1, Sym, Fk1, Att1, String, String> term) {
    if (term.gen() != null) {
      return row.get(term.gen());
    } else if (term.fk() != null) {
      return Chc.inLeft(I.algebra().fk(term.fk(), trans2(row, term.arg).l));
    } else if (term.sk() != null) {
      return row.get(term.sk());
    } else if (term.att() != null) {
      return Chc.inRight(I.reprT(I.algebra().att(term.att(), trans2(row, term.arg).l)));
    } else if (term.sym() != null) {
      List<Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>> l = new ArrayList<>(term.args.size());
      for (var x : term.args) {
        l.add(trans2(row, x).r);
      }
      Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk> done =
          I.schema().typeSide.js.reduce(Term.Sym(term.sym(), l));
      if (I.model != null) {
        return Chc.inRight(I.talgNF(done));
      }
      return Chc.inRight(done);
    } else if (term.obj() != null) {
      return Chc.inRight(term.convert());
    }
    throw new RuntimeException("Anomaly: please report");
  }

  @Override
  public Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>> gen(
      Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>> gen) {
    return gen;
  }

  private final Map<
          Att2,
          Map<
              Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>>,
              Term<Ty, Void, Sym, Void, Void, Void, Y>>>
      aggs;

  @Override
  public synchronized Term<Ty, Void, Sym, Void, Void, Void, Y> att(
      Att2 att, Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>> x) {
    if (!Q.atts.get(att).left) {
      return aggs.get(att).get(x);
    }
    Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk> l =
        trans1x(x, Q.atts.get(att).l, I, Q.ens.get(Q.dst.atts.get(att).first));
    return I.schema().typeSide.js.reduce(I.algebra().intoY(l));
  }

  @Override
  public Collection<Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>>> en(
      En2 en) {
    return ens.get(en).second;
  }

  @Override
  public Term<Ty, Void, Sym, Void, Void, Void, Y> sk(Y sk) {
    return Term.Sk(sk);
  }

  @Override
  public Term<
          Void,
          En2,
          Void,
          Fk2,
          Void,
          Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>>,
          Void>
      repr(En2 en, Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>> x) {
    return Term.Gen(x);
  }

  @Override
  public TAlg<Ty, Sym, Y> talg0() {
    return I.algebra().talg();
  }

  public void printTest() {
    for (var row : this.allXs0()) {
      printX(row.first, row.second);
    }
  }

  @Override
  public Object printX(
      En2 en2, Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>> x) {
    if (!schema().ens.contains(en2)) {
      throw new RuntimeException(
          "Asked to print entity at "
              + en2
              + " but that is not an entity in "
              + Util.sep(schema().ens, ","));
    }
    return x.toString(
        (Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>> z, Chc<En1, Ty> t) -> {
          if (!z.left) {
            return z.r.toString();
          }
          var en1 = t.l;
          if (!I.schema().ens.contains(en1)) {
            throw new RuntimeException(
                "Anomaly: "
                    + en1
                    + " not found in "
                    + Util.sep(I.schema().ens, ",")
                    + " : "
                    + x.t
                    + ", "
                    + x
                    + " and z is "
                    + z);
          }
          return I.algebra().printX(en1, z.l).toString();
        });
  }

  @Override
  public Object printY(Ty ty, Y y) {
    return I.algebra().printY(ty, y);
  }

  @Override
  public String toStringProver() {
    return I.algebra().toStringProver();
  }

  @Override
  public Schema<Ty, En2, Sym, Fk2, Att2> schema() {
    return Q.dst;
  }

  public final CqlOptions options;

  @SuppressWarnings("resource")
  public EvalAlgebra(
      Query<Ty, En1, Sym, Fk1, Att1, En2, Fk2, Att2> q,
      Instance<Ty, En1, Sym, Fk1, Att1, Gen, Sk, X, Y> I,
      CqlOptions options) {
    this.I = I;
    this.options = options;
    if (!I.schema().equals(q.src)) {
      throw new RuntimeException("Anomaly: please report");
    }
    Connection conn = null;
    boolean safe =
        I.algebra().talg().sks.isEmpty() && I.algebra().talg().eqsNoDefns().isEmpty()
            || allowUnsafeSql();
    boolean useEgglog = (boolean) options.getOrDefault(CqlOption.use_egglog_for_eval);
    boolean useSql =
        !useEgglog
            && I.size() >= minSizeForSql()
            && safe
            && SqlTypeSide.tys().containsAll(I.schema().typeSide.tys)
            && SqlTypeSide.syms()
                .keySet()
                .containsAll(I.schema().typeSide.syms.keySet()) /* && !q.hasAgg() should be fine */;
    int vlen = (int) options.getOrDefault(CqlOption.varchar_length);
    boolean chaseActiveDomain = (boolean) options.getOrDefault(CqlOption.active_domain);
    this.Q = q;
    Map<En2, String> sql = null;
    if (useSql) {
      var unnested = q.unnest();
      sql = unnested.toSQL("", true);
      Map<En1, List<String>> xx = Collections.emptyMap();
      if (useIndices()) {
        var l = unnested.fksAndAttsOfWhere();
        xx = I.schema().toSQL_srcIdxs(l);
      }
      int startId = (Integer) options.getOrDefault(CqlOption.start_ids_at);
      var J = I.algebra().intifyX(startId);
      if (persistentIndices()) {
        conn = I.algebra().addIndices(J, xx, vlen);
      } else {
        conn = I.algebra().createAndLoad(xx, J, vlen);
      }
    }
    var egglog =
        useEgglog
            ? EgglogEval.eval(
                (String) options.getOrDefault(CqlOption.egglog_path), this.Q, I, options)
            : null;
    for (var en2 : Q.ens.keySet()) {
      var x =
          egglog != null
              ? egglog.rows(en2)
              : eval(en2, this.Q.ens.get(en2), conn, sql, chaseActiveDomain);
      order.put(en2, x.first);
      ens.put(en2, x);
    }
    aggs = new THashMap<>();
    for (var entry : Q.atts.entrySet()) {
      if (entry.getValue().left) {
        continue;
      }
      var en2 = Q.dst.atts.get(entry.getKey()).first;
      var agg = entry.getValue().r;
      List<String> plan = new LinkedList<>(agg.lgens.keySet());
      boolean useIndices = false; // hash up to provably equality problem

      Map<
              Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>>,
              Term<Ty, Void, Sym, Void, Void, Void, Y>>
          map = new THashMap<>();

      for (var row : ens.get(en2).second) {
        Collection<Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>>> ret =
            new LinkedList<>();
        Collection<Object> done = new THashSet<>(plan.size());
        var ddd = agg.toFrozen(Q.src, options, this.Q.ens.get(en2));
        ret.add(row);
        done.addAll(this.Q.ens.get(en2).gens.keySet());
        for (var v : plan) {
          // System.out.println("On v have " + ret.size() + " to start");

          Chc<En1, Ty> x = Chc.inLeft(agg.lgens.get(v));
          ret = EvalAlgebra.extend(ret, v, ddd, I, useIndices, x, done, chaseActiveDomain);
          done.add(v);
        }

        // List<Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>> list = new LinkedList<>();
        List<Term<Ty, Void, Sym, Void, Void, Void, Y>> list = new LinkedList<>();
        Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk> aaa =
            trans1x(null, agg.zero, I, Q.ens.get(Q.dst.atts.get(entry.getKey()).first));
        var result2t = I.algebra().intoY(aaa);
        Term<Ty, Void, Sym, Void, Void, Void, Y> qq = I.schema().typeSide.js.reduce(result2t);
        list.add(qq);

        for (var x : ret) {
          Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk> aaaa =
              trans1x(x, agg.ret, I, Q.ens.get(Q.dst.atts.get(entry.getKey()).first));
          var result2 = I.algebra().intoY(aaaa);
          Term<Ty, Void, Sym, Void, Void, Void, Y> a = I.schema().typeSide.js.reduce(result2);
          list.add(a);
        }

        list.sort(
            (a, b) -> {
              int aa = a.obj() != null ? 1 : 0;
              int bb = b.obj() != null ? 1 : 0;
              return Integer.compare(bb, aa);
            });

        Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk> opo =
            trans1x(null, agg.op, I, Q.ens.get(Q.dst.atts.get(entry.getKey()).first));
        var result2o = I.algebra().intoY(opo);
        Term<Ty, Void, Sym, Void, Void, Void, Y> op = I.schema().typeSide.js.reduce(result2o);

        var it = list.iterator();
        var result = it.next();

        while (it.hasNext()) {
          // System.out.println("---- " + result);
          var o = it.next();
          Map<String, Term<Ty, Void, Sym, Void, Void, Void, Y>> subst = new THashMap<>(2);
          subst.put(agg.ctx.first, result);
          subst.put(agg.ctx.second, o);
          result = I.schema().typeSide.js.reduce(op.subst(subst));
        }
        map.put(row, result);
      }
      aggs.put(entry.getKey(), map);
    }
    boolean condition = conn != null && !persistentIndices();
    // System.out.println(aggs);
    if (condition) {
      try {
        conn.close();
      } catch (Exception ex) {
        ex.printStackTrace();
      }
    }

    // printTest();
  }

  private boolean allowUnsafeSql() {
    return (boolean) options.getOrDefault(CqlOption.eval_approx_sql_unsafe);
  }

  private boolean useIndices() {
    return (boolean) options.getOrDefault(CqlOption.eval_use_indices);
  }

  private boolean persistentIndices() {
    return (boolean) options.getOrDefault(CqlOption.eval_sql_persistent_indices);
  }

  private int minSizeForSql() {
    return (int) options.getOrDefault(CqlOption.eval_use_sql_above);
  }

  public final Map<En2, List<String>> order = new THashMap<>();

  private Pair<
          List<String>,
          Collection<Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>>>>
      eval(
          En2 en2,
          Frozen<Ty, En1, Sym, Fk1, Att1> q,
          Connection conn,
          Map<En2, String> sql,
          boolean useActiveDomain) {
    // Integer k = maxTempSize();
    if (q.gens.isEmpty() && q.sks.isEmpty()) {
      // There is no row to extend, which is where the others have their conditions checked
      for (var eq : q.eqsAsIterable()) {
        if (!I.dp().eq(null, trans1x(null, eq.first, I, q), trans1x(null, eq.second, I, q))) {
          return new Pair<>(Collections.emptyList(), Collections.emptyList());
        }
      }
      return new Pair<>(Collections.emptyList(), Collections.singletonList(new Row<>(en2)));
    }
    if (sql != null) {
      for (var z : Q.ens.values()) {
        if (!z.sks().isEmpty()) {
          throw new RuntimeException("FROM clauses can't bind types in SQL.  Given: " + q);
        }
      }
      return evalSql(
          en2,
          q,
          I.algebra().intifyX((int) options.getOrDefault(CqlOption.start_ids_at)),
          conn,
          sql.get(en2));
    }

    Collection<Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>>> ret =
        new LinkedList<>();
    List<String> plan = q.order(options, I);
    boolean useIndices = useIndices() && q.gens.size() > 1 && I.algebra().hasFreeTypeAlgebra();
    ret.add(new Row<>(en2));
    Collection<Object> done = new THashSet<>(plan.size());
    for (var v : plan) {
      Chc<En1, Ty> x =
          q.gens().containsKey(v) ? Chc.inLeft(q.gens.get(v)) : Chc.inRight(q.sks.get(v));
      ret = EvalAlgebra.extend(ret, v, q, I, useIndices, x, done, useActiveDomain);
      // System.out.println("XXOn " + v + " have " + ret.size() + " to start");

      done.add(v);
    }
    // System.out.println("plan " + plan);
    // System.out.println("order " + Q.ens.get(en2).order);
    return new Pair<>(plan, ret);
  }

  private Pair<
          List<String>,
          Collection<Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>>>>
      evalSql(
          En2 en2,
          Frozen<Ty, En1, Sym, Fk1, Att1> q,
          Pair<TObjectIntMap<X>, TIntObjectMap<X>> pair,
          Connection conn,
          String sql) {

    // The SQL has a variable more for each path of foreign keys, which the rows do not get
    var order = new LinkedList<String>();
    q.gens().keySet(order::add);
    try (var stmt = conn.createStatement()) {
      var rs = stmt.executeQuery(sql);
      var ret =
          new LinkedList<Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>>>();
      // ResultSetMetaData rsmd = rs.getMetaData();
      while (rs.next()) {
        Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>> r = new Row<>(en2);
        for (var v : order) {
          var x = pair.second.get(rs.getInt(v));
          if (x == null) {
            rs.close();
            throw new RuntimeException("Encountered a NULL generator");
          }
          r = new Row<>(r, v, Chc.inLeft(x), r.en2(), Chc.inLeft(q.gens.get(v)));
        }
        ret.add(r);
      }
      rs.close();
      return new Pair<>(order, ret);
    } catch (SQLException ex) {
      ex.printStackTrace();
      throw new RuntimeException(ex);
    }
  }

  static <Ty, En1, Sym, Fk1, Att1, Gen, Sk, X, Y, En2> List<Pair<Fk1, X>> getAccessPath(
      String v,
      Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>> tuple,
      Frozen<Ty, En1, Sym, Fk1, Att1> q2,
      Instance<Ty, En1, Sym, Fk1, Att1, Gen, Sk, X, Y> i2,
      Collection<Object> done) {
    List<Pair<Fk1, X>> ret = new LinkedList<>();
    var xxx = Term.Gen(v);
    q2.eqs(
        (a, b) -> {
          if (a.fk() != null && a.arg.equals(xxx)) {
            Optional<Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>> rhs = trans1(tuple, a, i2, q2, done);
            rhs.ifPresent(
                value -> {
                  var x = i2.algebra().nf(value.convert());
                  ret.add(new Pair<>(a.fk(), x));
                });
          } else if (b.fk() != null && b.arg.equals(xxx)) {
            Optional<Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>> lhs = trans1(tuple, b, i2, q2, done);
            lhs.ifPresent(
                value -> {
                  var x = i2.algebra().nf(value.convert());
                  ret.add(new Pair<>(b.fk(), x));
                });
          }
        });
    return ret;
  }

  static <Ty, En1, Sym, Fk1, Att1, Gen, Sk, X, Y, En2> List<Pair<Att1, Object>> getAccessPath2(
      String v,
      Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>> tuple,
      Frozen<Ty, En1, Sym, Fk1, Att1> q2,
      Instance<Ty, En1, Sym, Fk1, Att1, Gen, Sk, X, Y> i2,
      Collection<Object> done) {
    List<Pair<Att1, Object>> ret = new LinkedList<>();
    var xxx = Term.Gen(v);
    q2.eqs(
        (a, b) -> {
          if (a.att() != null && a.arg.equals(xxx)) {
            Optional<Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>> rhs = trans1(tuple, b, i2, q2, done);
            rhs.ifPresent(
                value -> {
                  var x = i2.algebra().intoY(value.convert());
                  if (x.obj() != null) {
                    ret.add(new Pair<>(a.att(), x.obj()));
                  }
                });
          } else if (b.att() != null && b.arg.equals(xxx)) {
            Optional<Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>> lhs = trans1(tuple, a, i2, q2, done);
            lhs.ifPresent(
                value -> {
                  var x = i2.algebra().intoY(value.convert());
                  if (x.obj() != null) {
                    ret.add(new Pair<>(b.att(), x.obj()));
                  }
                });
          }
        });
    return ret;
  }

  public static <Ty, En1, Sym, Fk1, Att1, Gen, Sk, En2, X, Y>
      Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk> trans1x(
          Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>> tuple,
          Term<Ty, En1, Sym, Fk1, Att1, String, String> first,
          Instance<Ty, En1, Sym, Fk1, Att1, Gen, Sk, X, Y> i2,
          Frozen<Ty, En1, Sym, Fk1, Att1> Q) {
    if (first.var != null) {
      return first.convert();
    }
    if (first.gen() != null) {
      var en1 = Q.gens.get(first.gen());
      // System.out.println(tuple);
      // System.out.println(first);
      Util.assertNotNull(tuple, first);

      var t = tuple.get(first.gen()).l;
      // if (t == null) {
      // System.out.println(tuple);
      // }
      return i2.algebra().repr(en1, t).convert();
    } else if (first.sk() != null) {
      var z = tuple.get(first.sk());
      return !z.left ? z.r : Util.anomaly();
    } else if (first.obj() != null) {
      return first.asObj();
    } else if (first.fk() != null) {
      Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk> arg = trans1x(tuple, first.arg, i2, Q);
      return Term.Fk(first.fk(), arg);
    } else if (first.att() != null) {
      Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk> arg = trans1x(tuple, first.arg, i2, Q);
      return Term.Att(first.att(), arg);
    } else if (first.sym() != null) {
      var args = new ArrayList<Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>(first.args.size());
      for (var arg : first.args) {
        Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk> arg2 = trans1x(tuple, arg, i2, Q);
        args.add(arg2);
      }
      return Term.Sym(first.sym(), args);
    }
    throw new RuntimeException("Anomaly: please report");
  }

  static <Ty, En1, Sym, Fk1, Att1, Gen, Sk, En2, X, Y>
      Optional<Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>> trans1(
          Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>> tuple,
          Term<Ty, En1, Sym, Fk1, Att1, String, String> first,
          Instance<Ty, En1, Sym, Fk1, Att1, Gen, Sk, X, Y> i2,
          Frozen<Ty, En1, Sym, Fk1, Att1> Q,
          Collection<Object> done) {
    // if (!tuple.asMap().keySet().equals(done)) {
    // System.out.println(tuple + " and " + done);
    // Util.anomaly();
    // }

    if (first.gen() != null) {
      // if (!tuple.containsKey(first.gen())) {
      // return Optional.empty();
      // }
      if (!done.contains(first.gen())) {
        return Optional.empty();
      }
      var en1 = Q.gens.get(first.gen());
      return Optional.of(i2.algebra().repr(en1, tuple.get(first.gen()).l).convert());
    } else if (first.sk() != null) {
      // if (!tuple.containsKey(first.sk())) {
      // return Optional.empty();
      // }
      if (!done.contains(first.sk())) {
        return Optional.empty();
      }
      var z = tuple.get(first.sk());
      return !z.left ? Optional.of(z.r) : Util.anomaly();
    } else if (first.obj() != null) {
      return Optional.of(first.asObj());
    } else if (first.fk() != null) {
      Optional<Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>> arg = trans1(tuple, first.arg, i2, Q, done);
      if (!arg.isPresent()) {
        return Optional.empty();
      }
      return Optional.of(Term.Fk(first.fk(), arg.get()));
    } else if (first.att() != null) {
      Optional<Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>> arg = trans1(tuple, first.arg, i2, Q, done);
      if (!arg.isPresent()) {
        return Optional.empty();
      }
      return Optional.of(Term.Att(first.att(), arg.get()));
    } else if (first.sym() != null) {
      var args = new ArrayList<Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>(first.args.size());
      for (var arg : first.args) {
        Optional<Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>> arg2 = trans1(tuple, arg, i2, Q, done);
        if (!arg2.isPresent()) {
          return Optional.empty();
        }
        args.add(arg2.get());
      }
      return Optional.of(Term.Sym(first.sym(), args));
    }
    throw new RuntimeException("Anomaly: please report");
  }

  @Override
  public boolean hasFreeTypeAlgebra() {
    return I.algebra().hasFreeTypeAlgebra();
  }

  @Override
  public boolean hasFreeTypeAlgebraOnJava() {
    return I.algebra().hasFreeTypeAlgebraOnJava();
  }

  // TODO CQL slowness hurts chase
  public static <En2, X, Y, Ty, En1, Sym, Fk1, Att1, Gen, Sk>
      Collection<Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>>> extend(
          Collection<Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>>> tuples,
          String v,
          Frozen<Ty, En1, Sym, Fk1, Att1> q,
          Instance<Ty, En1, Sym, Fk1, Att1, Gen, Sk, X, Y> I,
          boolean useIndices,
          Chc<En1, Ty> enOrTy,
          Collection<Object> done,
          boolean useActiveDomain) {
    List<Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>>> ret =
        new LinkedList<>();

    Iterator<Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>> dom;
    for (var tuple : tuples) {
      if (useIndices && enOrTy.left) {
        List<Pair<Fk1, X>> l1 = EvalAlgebra.getAccessPath(v, tuple, q, I, done);
        List<Pair<Att1, Object>> l2 = EvalAlgebra.getAccessPath2(v, tuple, q, I, done);
        dom = Chc.leftIterator(I.algebra().en_indexed(q.gens.get(v), l1, l2).iterator());
      } else {
        dom = I.enOrTy(enOrTy, useActiveDomain);
      }
      done.add(v);

      outer:
      while (dom.hasNext()) {
        var x = dom.next();

        Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>> row =
            new Row<>(tuple, v, x, tuple.en2(), enOrTy);

        for (var eq : q.eqsAsIterable()) {
          Optional<Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>> lhs =
              EvalAlgebra.trans1(row, eq.first, I, q, done);
          Optional<Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>> rhs =
              EvalAlgebra.trans1(row, eq.second, I, q, done);
          if (!lhs.isPresent() || !rhs.isPresent()) {
            ret.add(row);
            continue outer;
          }
          if (!I.dp().eq(null, lhs.get(), rhs.get())) {
            continue outer;
          }
        }
        ret.add(row);
      }
      done.remove(v);
    }

    return ret;
  }

  public String talgToString() {
    return I.algebra().talgToString();
  }

  @Override
  public int size(En2 en) {
    return ens.get(en).second.size();
  }

  @Override
  public Chc<Y, Pair<Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>>, Att2>>
      reprT_prot(Y y) {
    return Chc.inLeft(y);
  }

  @Override
  public boolean hasNulls() {
    return I.algebra().hasNulls();
  }
}
