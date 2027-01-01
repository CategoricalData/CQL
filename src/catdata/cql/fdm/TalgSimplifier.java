package catdata.cql.fdm;

import catdata.Chc;
import catdata.Pair;
import catdata.Util;
import catdata.cql.Algebra;
import catdata.cql.Algebra.TAlg;
import catdata.cql.Head;
import catdata.cql.Schema;
import catdata.cql.Term;
import gnu.trove.map.hash.THashMap;
import gnu.trove.set.hash.THashSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public class TalgSimplifier<Ty, En, Sym, Fk, Att, Gen, Sk, X, Y> {

  class Step {
    public TAlg<Ty, Sym, Chc<Sk, Pair<X, Att>>> in;

    public TAlg<Ty, Sym, Chc<Sk, Pair<X, Att>>> out;

    // public final Map<Head<Ty, Void, Sym, Void, Void, Void, Chc<Sk, Pair<X,
    // Att>>>, Term<Ty, Void, Sym, Void, Void, Void, Chc<Sk, Pair<X, Att>>>> s0 =
    // subst;
    volatile boolean changed;

    public Step(TAlg<Ty, Sym, Chc<Sk, Pair<X, Att>>> col) {
      in = col;
      out = col;
    }

    public Step(Step s) {
      this.in = s.out;

      out = new TAlg<>(new THashMap<>(s.out.sks.size()), new THashSet<>(s.out.eqsNoDefns().size()));
      out.sks.putAll(this.in.sks);

      if (!talg_h1()) {
        changed = false;
        out = in;
        return;
      }

      changed = true;
      Set<String> errs = new HashSet<>();
      Iterator<
              Pair<
                  Term<Ty, Void, Sym, Void, Void, Void, Chc<Sk, Pair<X, Att>>>,
                  Term<Ty, Void, Sym, Void, Void, Void, Chc<Sk, Pair<X, Att>>>>>
          it = new Util.FilterTransfomIterator<>(in.eqsNoDefns().iterator(), x -> fn(x, errs));
      while (it.hasNext()) {
        out.eqsNoDefns().add(it.next());
      }
      if (!errs.isEmpty()) {
        throw new RuntimeException("Contradictions: \n" + Util.sep(errs, "\n"));
      }
    }

    private synchronized Optional<
            Pair<
                Term<Ty, Void, Sym, Void, Void, Void, Chc<Sk, Pair<X, Att>>>,
                Term<Ty, Void, Sym, Void, Void, Void, Chc<Sk, Pair<X, Att>>>>>
        fn(
            Pair<
                    Term<Ty, Void, Sym, Void, Void, Void, Chc<Sk, Pair<X, Att>>>,
                    Term<Ty, Void, Sym, Void, Void, Void, Chc<Sk, Pair<X, Att>>>>
                x,
            Set<String> errs) {
      Term<Ty, Void, Sym, Void, Void, Void, Chc<Sk, Pair<X, Att>>> l = simpl(x.first);
      Term<Ty, Void, Sym, Void, Void, Void, Chc<Sk, Pair<X, Att>>> r = simpl(x.second);

      if (l.equals(r)) {
        return Optional.empty();
      }
      var a = sch.typeSide.js.reduce(l);
      var b = sch.typeSide.js.reduce(r);
      if (a.equals(b)) {
        return Optional.empty();
      }
      boolean condition = a.obj() != null && b.obj() != null && !a.equals(b);
      if (condition) {
        errs.add(a + " = " + b);
      }

      return Optional.of(new Pair<>(l, r));
    }

    public synchronized void validate() {
      for (var x : subst.keySet()) {
        var y = subst.get(x);
        out.type(sch.typeSide, y);
        in.type(sch.typeSide, toTerm(x));
      }
    }

    private synchronized boolean talg_h1() {
      boolean b = false;
      for (var eq : in.eqsNoDefns()) {
        b = talg_h(eq) || b;
      }
      return b;
    }

    private synchronized boolean talg_h(
        Pair<
                Term<Ty, Void, Sym, Void, Void, Void, Chc<Sk, Pair<X, Att>>>,
                Term<Ty, Void, Sym, Void, Void, Void, Chc<Sk, Pair<X, Att>>>>
            eq) {
      var l = simpl(eq.first);

      if (l.sk() != null && out.sks.containsKey(l.sk())) {
        var r = simpl(eq.second);

        if (!r.contains(Head.SkHead(l.sk()))) {
          out.sks.remove(l.sk());
          compose(l.sk(), r);
          return true;
        }
        return false;
      }
      var r = simpl(eq.second);
      if (!(r.sk() != null && out.sks.containsKey(r.sk()) && !l.contains(Head.SkHead(r.sk())))) {
        return false; // !l.equals(eq.lhs) || !r.equals(eq.rhs);
      }
      out.sks.remove(r.sk());
      compose(r.sk(), l);
      return true;
    }

    @SuppressWarnings("unchecked")
    private synchronized void compose(
        Chc<Sk, Pair<X, Att>> sk,
        Term<Ty, Void, Sym, Void, Void, Void, Chc<Sk, Pair<X, Att>>> replacer) {

      Head<Ty, Void, Sym, Void, Void, Void, Chc<Sk, Pair<X, Att>>> hSk = Head.SkHead(sk);
      // Only the definitions that mention sk change, so only those are rewritten. Rewriting every
      // definition for each unknown that goes takes time that grows with the square of their
      // number.
      var changed = mentions.remove(sk);
      if (changed == null) {
        changed = new HashSet<>();
      }
      for (var defined : changed) {
        Head<Ty, Void, Sym, Void, Void, Void, Chc<Sk, Pair<X, Att>>> h = Head.SkHead(defined);
        subst.put(h, subst.get(h).replaceHead(hSk, Collections.EMPTY_LIST, replacer));
      }
      subst.put(hSk, replacer);
      changed.add(sk);
      // Each of them, and sk itself, now mentions what replacer mentions.
      for (var unknown : replacer.sks()) {
        mentions.computeIfAbsent(unknown, k -> new HashSet<>()).addAll(changed);
      }
    }

    @Override
    public String toString() {
      return "Step [out=" + out + " and " + subst + "]";
    }
  }

  public Term<Ty, Void, Sym, Void, Void, Void, Chc<Sk, Pair<X, Att>>> toTerm(
      Head<Ty, Void, Sym, Void, Void, Void, Chc<Sk, Pair<X, Att>>> head) {
    if (head.obj() != null) {
      return Term.Obj(head.obj(), head.ty());
    } else if (head.sk() != null) {
      return Term.Sk(head.sk());
    }
    return Util.anomaly();
  }

  // private final Collage<Ty, En, Sym, Fk, Att, Gen, Sk> col;
  // private final TAlg<Ty, Sym, Chc<Sk, Pair<X, Att>>> in = new Collage<>();

  public synchronized Term<Ty, En, Sym, Fk, Att, Gen, Sk> unflatten(
      Term<Ty, Void, Sym, Void, Void, Void, Chc<Sk, Pair<X, Att>>> term) {
    if (term.obj() != null) {
      return term.convert();
    } else if (term.sym() != null) {
      List<Term<Ty, En, Sym, Fk, Att, Gen, Sk>> l = new ArrayList<>(term.args.size());
      for (var t : term.args) {
        l.add(unflatten(t));
      }
      return Term.Sym(term.sym(), l);
    } else if (term.sk() != null) {
      return term.sk().left
          ? Term.Sk(term.sk().l)
          : Term.Att(
              term.sk().r.second,
              alg.repr(alg.schema().atts.get(term.sk().r.second).first, term.sk().r.first)
                  .convert());
    }
    throw new RuntimeException("Anomaly: please report");
  }

  public synchronized Term<Ty, Void, Sym, Void, Void, Void, Chc<Sk, Pair<X, Att>>> transX(
      Term<Ty, En, Sym, Fk, Att, Gen, Sk> term) {
    if (term.obj() != null) {
      return term.convert();
    } else if (term.sym() != null) {
      List<Term<Ty, Void, Sym, Void, Void, Void, Chc<Sk, Pair<X, Att>>>> l =
          new ArrayList<>(term.args.size());
      for (var y : term.args) {
        l.add(transX(y));
      }
      return Term.Sym(term.sym(), l);
    } else if (term.sk() != null) {
      return Term.Sk(Chc.inLeft(term.sk()));
    } else if (term.att() != null) {
      var xx = alg.nf(term.arg.asArgForAtt());
      return Term.Sk(Chc.inRight(new Pair<>(xx, term.att())));
    } else if (term.var != null) {
      return term.convert();
    }
    throw new RuntimeException(
        "Anomaly: please report: "
            + term
            + ", gen "
            + term.gen()
            + " fk "
            + term.fk()
            + ", var "
            + term.var);
  }

  public Step talg;

  private final Map<
          Head<Ty, Void, Sym, Void, Void, Void, Chc<Sk, Pair<X, Att>>>,
          Term<Ty, Void, Sym, Void, Void, Void, Chc<Sk, Pair<X, Att>>>>
      subst;

  /**
   * For each unknown that is still there, the unknowns already defined whose definitions mention
   * it. Only the rounds of the constructor use it, and it is null once they are over.
   */
  private Map<Chc<Sk, Pair<X, Att>>, Set<Chc<Sk, Pair<X, Att>>>> mentions = new HashMap<>();

  private final Schema<Ty, En, Sym, Fk, Att> sch;
  private final Algebra<Ty, En, Sym, Fk, Att, Gen, Sk, X, Y> alg;

  public TalgSimplifier(
      Algebra<Ty, En, Sym, Fk, Att, Gen, Sk, X, Y> alg,
      Iterator<Pair<Term<Ty, En, Sym, Fk, Att, Gen, Sk>, Term<Ty, En, Sym, Fk, Att, Gen, Sk>>> it,
      Map<Sk, Ty> colsks,
      int reduce) {
    this.alg = alg;

    subst = new THashMap<>(alg.estimateNullSize(.1f));
    this.sch = alg.schema();

    TAlg<Ty, Sym, Chc<Sk, Pair<X, Att>>> in =
        new TAlg<>(new THashMap<>(alg.estimateNullSize(.1f)), new LinkedList<>());

    talg_h0(in, it, colsks);
    // in.validate();

    talg = new Step(in);
    // subst.putAll(talg.subst);

    for (int i = 0; i < reduce; i++) {
      talg = new Step(talg);
      if (!talg.changed) {
        break;
      }
    }
    mentions = null;
  }

  private synchronized void talg_h0(
      TAlg<Ty, Sym, Chc<Sk, Pair<X, Att>>> in,
      Iterator<Pair<Term<Ty, En, Sym, Fk, Att, Gen, Sk>, Term<Ty, En, Sym, Fk, Att, Gen, Sk>>> it,
      Map<Sk, Ty> colsks) {
    colsks.forEach((a, b) -> in.sks.put(Chc.inLeftNC(a), b));
    for (var en : alg.schema().ens) {
      for (var x : alg.en(en)) {
        for (var att : sch.attsFrom(en)) {
          in.sks.put(Chc.inRightNC(new Pair<>(x, att)), sch.atts.get(att).second);
        }
      }
    }
    //    in.validate();
    while (it.hasNext()) {
      var eq = it.next();
      // System.out.println("&&&& " + eq);
      if (!eq.first.hasTypeType()) {
        continue; // entity
      }

      var l = transX(eq.first);
      var r = transX(eq.second);

      if (!l.equals(r)) {
        in.eqsNoDefns().add(new Pair<>(l, r));
      }
    }
    for (var eq : alg.schema().eqs) {
      if (!sch.type(eq.first, eq.second).left) {
        continue;
      }
      // System.out.println("processing schema eq " + eq);
      for (var x : alg.en(eq.first.second)) {
        Term<Ty, En, Sym, Fk, Att, Void, Void> q = alg.repr(eq.first.second, x).convert();
        Map<String, Term<Ty, En, Sym, Fk, Att, Void, Void>> map =
            Collections.singletonMap(eq.first.first, q);

        var l = transX(eq.second.subst(map).convert());
        var r = transX(eq.third.subst(map).convert());

        if (!l.equals(r)) {
          // System.out.println("-- " + l + " = " + r);
          in.eqsNoDefns().add(new Pair<>(l, r));
          // in.validate();
        }
      }
    }
  }

  public Term<Ty, Void, Sym, Void, Void, Void, Chc<Sk, Pair<X, Att>>> simpl(
      Term<Ty, Void, Sym, Void, Void, Void, Chc<Sk, Pair<X, Att>>> t) {
    return t.replaceHead(subst, null);
  }

  @Override
  public String toString() {
    return talg.out + "\n\nDefinitions:\n" + Util.sep(subst, " -> ", "\n");
  }
}
