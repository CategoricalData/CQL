package catdata.cql;

import catdata.Chc;
import catdata.Pair;
import catdata.provers.DPKB;
import catdata.provers.KBExp;
import catdata.provers.KBTheory;
import catdata.provers.MonoidalProver;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * {@link MonoidalFreeDP} with the questions that apply free symbols decided (issue 141). It takes
 * the theories that {@link MonoidalFreeDP} takes, and {@link CqlProver} uses it where the option
 * {@code prover} or {@code second_prover} is {@code monoidal_fixed}. {@link MonoidalFreeDP} itself
 * is as it was: {@code monoidal}, and the automatic choice of a prover, still give it.
 *
 * <p>Such a theory has equations that use only symbols of at most one argument, each equation in at
 * most one variable, over a signature that may also have symbols of two or more arguments. No
 * equation mentions those, so they are free. To a prover a function that a type side computes in
 * Java is a symbol without equations, so one of two or more arguments is such a symbol.
 *
 * <p>The equations are decided by {@link MonoidalProver}, which knows only the symbols of at most
 * one argument. A question of such symbols in at most one variable goes to it as it is. Any other
 * question is put to it in this way: each variable, and each application of a free symbol, is
 * replaced by a constant that the prover has no equation for, two applications by the same constant
 * exactly when they apply the same symbol to arguments that are equal, argument by argument, in the
 * same sense. What is left is a question between two terms of unary symbols over constants.
 *
 * <p>This is exact. In the free algebra of the theory, the applications of the free symbols are
 * free generators over the unary part: {@code f(s) = f(t)} holds only if the arguments are equal,
 * and nothing else holds between them than what the unary equations say of any constants. So {@code
 * s(s(plus(zero, zero))) = plus(zero, zero)} follows from {@code s(s(x)) = x} as {@code s(s(c)) =
 * c} does, and where the unary equations make a type a single value, {@code plus(a, b) = times(c,
 * d)} holds there.
 *
 * <p>A type may have no term, and then an equation in a variable of that type says nothing about
 * the terms without it: from {@code a(x) = zero} and {@code a(x) = one} for {@code x} of a type
 * without a term, {@code zero = one} does not follow. Two things keep this. A constant that stands
 * for a variable gives its type a term, so the questions whose variables have types without a term
 * are asked of a copy of the unary prover kept for those types, and the constants never reach the
 * prover that answers the other questions. And a type that has a term only through a free symbol,
 * as {@code M} has {@code pair(zero, zero)}, gets a constant in the unary prover, which could not
 * know otherwise that the type has a term.
 */
public class MonoidalFreeDPFixed<Ty, En, Sym, Fk, Att, Gen, Sk>
    extends DPKB<Chc<Ty, En>, Head<Ty, En, Sym, Fk, Att, Gen, Sk>, String> {

  /** Whether some symbol has two or more arguments. */
  private final boolean anyFree;

  /** Answers the questions whose variables all have types that have a term. */
  private final World main;

  /** Answer the other questions, by the types of their variables that have no term. */
  private final Map<Set<Chc<Ty, En>>, World> others = new LinkedHashMap<>();

  /**
   * By type without a term: whether the unary symbols reach, from a variable of it, every type that
   * all the symbols reach. Then the unary prover can take a question in that variable as it is.
   */
  private final Map<Chc<Ty, En>, Boolean> plain = new LinkedHashMap<>();

  private int made = 0;

  @Override
  public String toString() {
    return main.prover.toString();
  }

  public MonoidalFreeDPFixed(
      KBTheory<Chc<Ty, En>, Head<Ty, En, Sym, Fk, Att, Gen, Sk>, String> th) {
    super(th);
    if (!MonoidalFreeDP.ok(th)) {
      throw new RuntimeException("Not monoidal: " + th);
    }
    boolean free = false;
    for (Pair<List<Chc<Ty, En>>, Chc<Ty, En>> type : th.syms.values()) {
      free = free || type.first.size() > 1;
    }
    anyFree = free;
    main = new World(Collections.emptySet());
  }

  @Override
  public synchronized boolean eq(
      Map<String, Chc<Ty, En>> ctx,
      KBExp<Head<Ty, En, Sym, Fk, Att, Gen, Sk>, String> lhs,
      KBExp<Head<Ty, En, Sym, Fk, Att, Gen, Sk>, String> rhs) {
    Set<Chc<Ty, En>> assumed = Collections.emptySet();
    for (Chc<Ty, En> type : ctx.values()) {
      if (!main.valued.contains(type)) {
        if (assumed.isEmpty()) {
          assumed = new LinkedHashSet<>();
        }
        assumed.add(type);
      }
    }
    if (ctx.size() <= 1
        && MonoidalFreeDP.ok(lhs)
        && MonoidalFreeDP.ok(rhs)
        && (assumed.isEmpty() || plain(assumed.iterator().next()))) {
      return main.prover.eq(ctx, lhs, rhs);
    }
    World world = assumed.isEmpty() ? main : others.computeIfAbsent(assumed, World::new);
    Question question = new Question(ctx, world);
    return world.prover.eq(Collections.emptyMap(), question.unary(lhs), question.unary(rhs));
  }

  private boolean plain(Chc<Ty, En> type) {
    if (!anyFree) {
      return true;
    }
    Boolean known = plain.get(type);
    if (known == null) {
      Set<Chc<Ty, En>> byAll = new LinkedHashSet<>(main.valued);
      byAll.add(type);
      kb.inhabGen(byAll);
      Set<Chc<Ty, En>> byUnary = new LinkedHashSet<>(main.valued);
      byUnary.add(type);
      main.prover.kb.inhabGen(byUnary);
      known = byUnary.containsAll(byAll);
      plain.put(type, known);
    }
    return known;
  }

  /**
   * The unary prover on its own copy of the unary part of the theory, for the questions whose
   * variables have exactly these types without a term. Here each of them has a constant.
   */
  private final class World {
    private final Set<Chc<Ty, En>> assumed;
    private final DPKB<Chc<Ty, En>, Head<Ty, En, Sym, Fk, Att, Gen, Sk>, String> prover;

    /**
     * The constants that stand for the variables and for the applications of free symbols of a
     * question, by type. They are made as questions need them, and used again for every question.
     */
    private final Map<Chc<Ty, En>, List<KBExp<Head<Ty, En, Sym, Fk, Att, Gen, Sk>, String>>>
        standIns = new LinkedHashMap<>();

    /** The types that have a term of the whole theory, given a variable of each assumed type. */
    private Set<Chc<Ty, En>> valued;

    World(Set<Chc<Ty, En>> assumed) {
      this.assumed = assumed;
      KBTheory<Chc<Ty, En>, Head<Ty, En, Sym, Fk, Att, Gen, Sk>, String> local = new KBTheory<>(kb);
      Iterator<Head<Ty, En, Sym, Fk, Att, Gen, Sk>> it = local.syms.keySet().iterator();
      while (it.hasNext()) {
        Head<Ty, En, Sym, Fk, Att, Gen, Sk> h = it.next();
        if (local.syms.get(h).first.size() > 1) {
          it.remove();
        }
      }
      prover = new MonoidalProver<>(local);
      for (Chc<Ty, En> type : assumed) {
        standIn(type, 0);
      }
      settle();
    }

    /** The n-th constant of the type that stands for something in a question. */
    KBExp<Head<Ty, En, Sym, Fk, Att, Gen, Sk>, String> standIn(Chc<Ty, En> type, int n) {
      List<KBExp<Head<Ty, En, Sym, Fk, Att, Gen, Sk>, String>> ofType =
          standIns.computeIfAbsent(type, t -> new ArrayList<>());
      while (ofType.size() <= n) {
        ofType.add(fresh(type));
      }
      return ofType.get(n);
    }

    private KBExp<Head<Ty, En, Sym, Fk, Att, Gen, Sk>, String> fresh(Chc<Ty, En> type) {
      KBExp<Head<Ty, En, Sym, Fk, Att, Gen, Sk>, String> c = kb.factory.freshConst(type, made++);
      prover.add(c.f(), type);
      return c;
    }

    /**
     * Finds the types that have a term, and gives the unary prover a constant where it has none.
     */
    private void settle() {
      Set<Chc<Ty, En>> byAll = new LinkedHashSet<>(assumed);
      kb.inhabGen(byAll);
      if (anyFree) {
        Set<Chc<Ty, En>> byUnary = prover.kb.inhabGen();
        for (Chc<Ty, En> type : byAll) {
          if (!byUnary.contains(type)) {
            fresh(type);
          }
        }
      }
      valued = byAll;
      plain.clear();
    }

    void add(Head<Ty, En, Sym, Fk, Att, Gen, Sk> c, Chc<Ty, En> t) {
      prover.add(c, t);
      if (!valued.contains(t)) {
        settle();
      }
    }
  }

  /** One question: which constant stands for each of its variables and applications. */
  private final class Question {
    private final Map<String, Chc<Ty, En>> ctx;
    private final World world;
    private final Map<String, KBExp<Head<Ty, En, Sym, Fk, Att, Gen, Sk>, String>> variables =
        new LinkedHashMap<>();
    private final List<Application> applications = new ArrayList<>();
    private final Map<Chc<Ty, En>, Integer> used = new LinkedHashMap<>();

    Question(Map<String, Chc<Ty, En>> ctx, World world) {
      this.ctx = ctx;
      this.world = world;
    }

    /** The term with a constant in place of each variable and each application of a free symbol. */
    KBExp<Head<Ty, En, Sym, Fk, Att, Gen, Sk>, String> unary(
        KBExp<Head<Ty, En, Sym, Fk, Att, Gen, Sk>, String> e) {
      if (e.isVar()) {
        KBExp<Head<Ty, En, Sym, Fk, Att, Gen, Sk>, String> c = variables.get(e.getVar());
        if (c == null) {
          Chc<Ty, En> type = ctx.get(e.getVar());
          if (type == null) {
            throw new RuntimeException("The question has no type for the variable " + e.getVar());
          }
          c = next(type);
          variables.put(e.getVar(), c);
        }
        return c;
      }
      List<KBExp<Head<Ty, En, Sym, Fk, Att, Gen, Sk>, String>> args = e.getArgs();
      if (args.isEmpty()) {
        return e;
      }
      List<KBExp<Head<Ty, En, Sym, Fk, Att, Gen, Sk>, String>> unaryArgs =
          new ArrayList<>(args.size());
      for (KBExp<Head<Ty, En, Sym, Fk, Att, Gen, Sk>, String> arg : args) {
        unaryArgs.add(unary(arg));
      }
      if (args.size() == 1) {
        return kb.factory.KBApp(e.f(), unaryArgs);
      }
      for (Application known : applications) {
        if (known.is(e.f(), unaryArgs)) {
          return known.constant;
        }
      }
      Pair<List<Chc<Ty, En>>, Chc<Ty, En>> type = kb.syms.get(e.f());
      if (type == null) {
        throw new RuntimeException("The theory has no symbol " + e.f());
      }
      Application application = new Application(e.f(), unaryArgs, next(type.second));
      applications.add(application);
      return application.constant;
    }

    /** A constant of the type that this question has not used yet. */
    private KBExp<Head<Ty, En, Sym, Fk, Att, Gen, Sk>, String> next(Chc<Ty, En> type) {
      return world.standIn(type, used.merge(type, 1, Integer::sum) - 1);
    }

    /** A free symbol applied to arguments, and the constant that stands for it. */
    private final class Application {
      private final Head<Ty, En, Sym, Fk, Att, Gen, Sk> symbol;
      private final List<KBExp<Head<Ty, En, Sym, Fk, Att, Gen, Sk>, String>> args;
      private final KBExp<Head<Ty, En, Sym, Fk, Att, Gen, Sk>, String> constant;

      Application(
          Head<Ty, En, Sym, Fk, Att, Gen, Sk> symbol,
          List<KBExp<Head<Ty, En, Sym, Fk, Att, Gen, Sk>, String>> args,
          KBExp<Head<Ty, En, Sym, Fk, Att, Gen, Sk>, String> constant) {
        this.symbol = symbol;
        this.args = args;
        this.constant = constant;
      }

      /** The same symbol, on arguments that the unary equations prove equal one by one. */
      boolean is(
          Head<Ty, En, Sym, Fk, Att, Gen, Sk> f,
          List<KBExp<Head<Ty, En, Sym, Fk, Att, Gen, Sk>, String>> others) {
        if (!symbol.equals(f)) {
          return false;
        }
        Iterator<KBExp<Head<Ty, En, Sym, Fk, Att, Gen, Sk>, String>> it = args.iterator();
        Iterator<KBExp<Head<Ty, En, Sym, Fk, Att, Gen, Sk>, String>> jt = others.iterator();
        while (it.hasNext()) {
          if (!world.prover.eq(Collections.emptyMap(), it.next(), jt.next())) {
            return false;
          }
        }
        return true;
      }
    }
  }

  @Override
  public synchronized void add(Head<Ty, En, Sym, Fk, Att, Gen, Sk> c, Chc<Ty, En> t) {
    this.kb.syms.put(c, new Pair<>(Collections.emptyList(), t));
    main.add(c, t);
    for (World world : others.values()) {
      world.add(c, t);
    }
  }

  @Override
  public boolean supportsTrivialityCheck() {
    return false;
  }
}
