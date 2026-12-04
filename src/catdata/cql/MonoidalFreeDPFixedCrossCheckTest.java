package catdata.cql;

import static catdata.cql.CqlTestHelpers.ops;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import catdata.Chc;
import catdata.Pair;
import catdata.cql.AqlOptions.AqlOption;
import catdata.cql.AqlProver.ProverName;
import catdata.cql.Collage.CCollage;
import catdata.cql.exp.Sym;
import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * The monoidal prover with the questions that apply free symbols decided, against CQL's other
 * provers, on random theories of the kind it takes (issue 141): one type, constants, symbols of one
 * argument, and symbols of two and three arguments that no equation mentions. Two families, each of
 * theories that CQL's string completion finishes on:
 *
 * <ul>
 *   <li>{@code known}: equations that, read from left to right, rewrite every term to a unique
 *       normal form (each left side longer than its right side, no two left sides overlapping), so
 *       the answer to every question is known here, without a prover;
 *   <li>{@code ground}: equations without variables, which {@code congruence} decides exactly.
 * </ul>
 *
 * <p>Each theory has twelve questions: six pairs made equal by construction, by one to four uses of
 * its equations in either direction anywhere inside a term, under the free symbols too; and six
 * random pairs. The questions' variables are named apart from the equations' ({@code q1}, {@code
 * q2} against {@code x}): the program prover skips an equation whose variable has the name of a
 * question's, which is a matter of its own.
 *
 * <p>Every prover is asked through CQL's entry point for a type side, as {@code prover} chooses it.
 * {@code completion}, {@code program} and {@code egglog} may refuse a theory; where one answers,
 * its answer is compared. egglog's "not equal" only says that its bounded rounds found no proof, so
 * only its "equal" is compared.
 */
class MonoidalFreeDPFixedCrossCheckTest {

  private static final String N = "N";
  private static final int THEORIES = 150;
  private static final int EGGLOG_THEORIES = 40;

  /** A term: a variable, or a symbol with its arguments. */
  record Tm(String head, List<Tm> args, boolean var) {
    static Tm v(String x) {
      return new Tm(x, List.of(), true);
    }

    static Tm f(String f, Tm... args) {
      return new Tm(f, List.of(args), false);
    }
  }

  /** An equation: the symbols of one argument of each side, outermost first, and its end. */
  record Rule(List<String> lw, String le, List<String> rw, String re) {}

  record Question(List<String> vars, Tm lhs, Tm rhs, Boolean known) {}

  record Theory(
      String id,
      List<String> unary,
      List<String> consts,
      Map<String, Integer> free,
      List<Rule> rules,
      List<Question> questions) {}

  private static Tm spine(List<String> word, Tm end) {
    Tm t = end;
    for (int i = word.size() - 1; i >= 0; i--) {
      t = Tm.f(word.get(i), t);
    }
    return t;
  }

  private static Tm end(String e, Tm x) {
    return e.equals("x") ? x : Tm.f(e);
  }

  /** What word is applied to in t, if t is word applied to something (end x) or to constant e. */
  private static Tm match(List<String> word, String e, Tm t) {
    for (String u : word) {
      if (t.var() || !t.head().equals(u) || t.args().size() != 1) {
        return null;
      }
      t = t.args().get(0);
    }
    if (e.equals("x")) {
      return t;
    }
    return !t.var() && t.head().equals(e) && t.args().isEmpty() ? t : null;
  }

  private static boolean overlap(List<String> a, List<String> b, boolean same) {
    for (int n = 1; n < Math.min(a.size(), b.size()) + (same ? 0 : 1); n++) {
      if (a.subList(a.size() - n, a.size()).equals(b.subList(0, n))) {
        return true;
      }
    }
    if (!same && a.size() <= b.size()) {
      for (int i = 0; i + a.size() <= b.size(); i++) {
        if (b.subList(i, i + a.size()).equals(a)) {
          return true;
        }
      }
    }
    return false;
  }

  private static <X> X pick(Random r, List<X> xs) {
    return xs.get(r.nextInt(xs.size()));
  }

  private static List<String> word(Random r, List<String> unary, int n) {
    List<String> w = new ArrayList<>();
    for (int i = 0; i < n; i++) {
      w.add(pick(r, unary));
    }
    return w;
  }

  private static Tm term(Random r, Theory th, List<String> vars, int depth) {
    double d = r.nextDouble();
    if (depth == 0 || d < 0.2) {
      List<Tm> leaves = new ArrayList<>();
      th.consts().forEach(c -> leaves.add(Tm.f(c)));
      vars.forEach(x -> leaves.add(Tm.v(x)));
      return pick(r, leaves);
    }
    if (d < 0.65) {
      return Tm.f(pick(r, th.unary()), term(r, th, vars, depth - 1));
    }
    String f = pick(r, new ArrayList<>(th.free().keySet()));
    Tm[] args = new Tm[th.free().get(f)];
    for (int i = 0; i < args.length; i++) {
      args[i] = term(r, th, vars, depth - 1);
    }
    return Tm.f(f, args);
  }

  private static void positions(Tm t, List<Integer> path, List<List<Integer>> out) {
    out.add(new ArrayList<>(path));
    for (int i = 0; i < t.args().size(); i++) {
      path.add(i);
      positions(t.args().get(i), path, out);
      path.remove(path.size() - 1);
    }
  }

  private static Tm at(Tm t, List<Integer> path) {
    for (int i : path) {
      t = t.args().get(i);
    }
    return t;
  }

  private static Tm replace(Tm t, List<Integer> path, int k, Tm s) {
    if (k == path.size()) {
      return s;
    }
    List<Tm> args = new ArrayList<>(t.args());
    args.set(path.get(k), replace(args.get(path.get(k)), path, k + 1, s));
    return new Tm(t.head(), args, false);
  }

  /** One use of an equation somewhere in t, in either direction; null if none applies. */
  private static Tm step(Random r, Tm t, List<Rule> rules) {
    List<List<Integer>> paths = new ArrayList<>();
    positions(t, new ArrayList<>(), paths);
    List<Pair<List<Integer>, Tm>> cands = new ArrayList<>();
    for (List<Integer> p : paths) {
      Tm s = at(t, p);
      for (Rule q : rules) {
        for (Rule d : List.of(q, new Rule(q.rw(), q.re(), q.lw(), q.le()))) {
          if (!d.le().equals("x") && d.re().equals("x")) {
            continue;
          }
          Tm m = match(d.lw(), d.le(), s);
          if (m != null) {
            cands.add(new Pair<>(p, spine(d.rw(), end(d.re(), m))));
          }
        }
      }
    }
    if (cands.isEmpty()) {
      return null;
    }
    Pair<List<Integer>, Tm> c = pick(r, cands);
    return replace(t, c.first, 0, c.second);
  }

  /** The normal form under the equations read from left to right (family known only). */
  private static Tm nf(Tm t, List<Rule> rules) {
    if (!t.var() && !t.args().isEmpty()) {
      List<Tm> args = new ArrayList<>();
      t.args().forEach(a -> args.add(nf(a, rules)));
      t = new Tm(t.head(), args, false);
    }
    for (Rule q : rules) {
      Tm m = match(q.lw(), q.le(), t);
      if (m != null) {
        return nf(spine(q.rw(), end(q.re(), m)), rules);
      }
    }
    return t;
  }

  private static void vars(Tm t, List<String> out) {
    if (t.var()) {
      if (!out.contains(t.head())) {
        out.add(t.head());
      }
      return;
    }
    t.args().forEach(a -> vars(a, out));
  }

  static Theory theory(String family, int seed) {
    Random r = new Random(seed * 7919L + (family.equals("known") ? 1 : 2));
    List<String> unary = new ArrayList<>();
    for (int i = 1; i <= 2 + r.nextInt(2); i++) {
      unary.add("u" + i);
    }
    List<String> consts = new ArrayList<>();
    for (int i = 1; i <= 2 + r.nextInt(2); i++) {
      consts.add("c" + i);
    }
    Map<String, Integer> free = new LinkedHashMap<>();
    free.put("p", 2);
    if (r.nextDouble() < 0.5) {
      free.put("q", 3);
    }
    if (r.nextDouble() < 0.3) {
      free.put("r", 2);
    }
    List<Rule> rules = new ArrayList<>();
    if (family.equals("known")) {
      List<List<String>> pats = new ArrayList<>();
      int k = 1 + r.nextInt(3);
      for (int j = 0; j < k; j++) {
        for (int tries = 0; tries < 30; tries++) {
          int n = 1 + r.nextInt(3);
          List<String> lw = word(r, unary, n);
          boolean ground = r.nextDouble() < 0.25;
          String le = ground ? pick(r, consts) : "x";
          if (!ground && n == 1 && r.nextDouble() < 0.7) {
            continue;
          }
          List<String> rw = word(r, unary, r.nextInt(n));
          String re = ground || r.nextDouble() >= 0.75 ? pick(r, consts) : "x";
          List<String> l = new ArrayList<>(lw);
          if (ground) {
            l.add(le);
          }
          boolean bad = overlap(l, l, true);
          for (List<String> p : pats) {
            bad = bad || overlap(l, p, false) || overlap(p, l, false);
          }
          if (bad) {
            continue;
          }
          pats.add(l);
          rules.add(new Rule(lw, le, rw, re));
          break;
        }
      }
    } else {
      int k = 1 + r.nextInt(4);
      for (int j = 0; j < k; j++) {
        rules.add(
            new Rule(
                word(r, unary, 1 + r.nextInt(3)),
                pick(r, consts),
                word(r, unary, r.nextInt(3)),
                pick(r, consts)));
      }
    }
    Theory th = new Theory(family + "-" + seed, unary, consts, free, rules, new ArrayList<>());
    List<String> qv = family.equals("known") ? List.of("q1", "q2") : List.of();
    int tries = 0;
    while (th.questions().size() < 12 && tries++ < 400) {
      Tm a = term(r, th, qv, 1 + r.nextInt(4));
      Tm b;
      Boolean known = null;
      if (th.questions().size() % 2 == 0) {
        b = a;
        int n = 1 + r.nextInt(4);
        for (int i = 0; i < n; i++) {
          Tm c = step(r, b, rules);
          if (c == null) {
            break;
          }
          b = c;
        }
        if (b.equals(a)) {
          continue;
        }
        known = true;
      } else {
        b = term(r, th, qv, 1 + r.nextInt(4));
      }
      if (family.equals("known")) {
        boolean k = nf(a, rules).equals(nf(b, rules));
        if (known != null) {
          assertTrue(k, th.id() + ": the normal forms of a pair made equal differ");
        }
        known = k;
      }
      List<String> vs = new ArrayList<>();
      vars(a, vs);
      vars(b, vs);
      th.questions().add(new Question(vs, a, b, known));
    }
    return th;
  }

  private static Term<String, Void, Sym, Void, Void, Void, Void> cql(Tm t, Map<String, Sym> syms) {
    if (t.var()) {
      return Term.Var(t.head());
    }
    List<Term<String, Void, Sym, Void, Void, Void, Void>> args = new ArrayList<>();
    t.args().forEach(a -> args.add(cql(a, syms)));
    return Term.Sym(syms.get(t.head()), args);
  }

  private static Map<String, Chc<String, Void>> ctx(List<String> vs) {
    Map<String, Chc<String, Void>> m = new LinkedHashMap<>();
    vs.forEach(x -> m.put(x, Chc.inLeft(N)));
    return m;
  }

  /**
   * The answers of one prover to the questions of a theory: TRUE, FALSE, or null for each question
   * it did not answer; null in place of the list if it refused the theory.
   */
  static List<Boolean> answers(Theory th, ProverName name, String egglog) {
    Collage<String, Void, Sym, Void, Void, Void, Void> col = new CCollage<>();
    col.tys().add(N);
    Map<String, Sym> syms = new LinkedHashMap<>();
    List<String> all = new ArrayList<>(th.unary());
    all.addAll(th.consts());
    for (String f : all) {
      List<String> dom = th.unary().contains(f) ? List.of(N) : List.of();
      syms.put(f, Sym.Sym(f, new Pair<>(dom, N)));
    }
    th.free()
        .forEach(
            (f, n) -> {
              List<String> dom = new ArrayList<>();
              for (int i = 0; i < n; i++) {
                dom.add(N);
              }
              syms.put(f, Sym.Sym(f, new Pair<>(dom, N)));
            });
    syms.values().forEach(f -> col.syms().put(f, f.ty));
    for (Rule q : th.rules()) {
      Tm x = Tm.v("x");
      boolean hasX = q.le().equals("x") || q.re().equals("x");
      col.eqs()
          .add(
              new Eq<>(
                  ctx(hasX ? List.of("x") : List.of()),
                  cql(spine(q.lw(), end(q.le(), x)), syms),
                  cql(spine(q.rw(), end(q.re(), x)), syms)));
    }
    AqlOptions o = new AqlOptions(ops(), AqlOption.prover, name);
    if (egglog != null) {
      o = new AqlOptions(o, AqlOption.egglog_path, egglog);
    }
    DP<String, Void, Sym, Void, Void, Void, Void> dp;
    try {
      dp =
          AqlProver.createTypeSide(
              o, col, new AqlJs<>(o, col.syms(), Map.of(), Map.of(), Map.of()));
    } catch (RuntimeException ex) {
      return null;
    }
    List<Boolean> out = new ArrayList<>();
    for (Question q : th.questions()) {
      Boolean b;
      try {
        b = dp.eq(ctx(q.vars()), cql(q.lhs(), syms), cql(q.rhs(), syms));
      } catch (RuntimeException ex) {
        b = null;
      }
      out.add(b);
    }
    return out;
  }

  private static List<Boolean> fixed(Theory th) {
    List<Boolean> a = answers(th, ProverName.monoidal_fixed, null);
    assertTrue(a != null && !a.contains(null), th.id() + ": monoidal_fixed did not answer");
    return a;
  }

  @Test
  @Timeout(value = 120, unit = TimeUnit.SECONDS)
  void givesTheKnownAnswers() {
    int questions = 0;
    for (int seed = 1; seed <= THEORIES; seed++) {
      Theory th = theory("known", seed);
      List<Boolean> a = fixed(th);
      for (int i = 0; i < a.size(); i++) {
        assertEquals(th.questions().get(i).known(), a.get(i), th.id() + " question " + i);
        questions++;
      }
    }
    assertTrue(questions > THEORIES * 10, String.valueOf(questions));
  }

  @Test
  @Timeout(value = 120, unit = TimeUnit.SECONDS)
  void givesWhatCongruenceGivesOnGroundTheories() {
    int questions = 0;
    for (int seed = 1; seed <= THEORIES; seed++) {
      Theory th = theory("ground", seed);
      List<Boolean> a = fixed(th);
      List<Boolean> c = answers(th, ProverName.congruence, null);
      assertTrue(c != null && !c.contains(null), th.id() + ": congruence did not answer");
      assertEquals(c, a, th.id());
      for (int i = 0; i < a.size(); i += 2) {
        assertTrue(a.get(i), th.id() + ": a pair made equal, question " + i);
      }
      questions += a.size();
    }
    assertTrue(questions > THEORIES * 10, String.valueOf(questions));
  }

  @Test
  @Timeout(value = 180, unit = TimeUnit.SECONDS)
  void givesWhatCompletionAndProgramGiveWhereTheyAnswer() {
    Map<ProverName, Integer> compared = new LinkedHashMap<>();
    for (String family : List.of("known", "ground")) {
      for (int seed = 1; seed <= THEORIES; seed++) {
        Theory th = theory(family, seed);
        List<Boolean> a = fixed(th);
        for (ProverName p : List.of(ProverName.completion, ProverName.program)) {
          List<Boolean> b = answers(th, p, null);
          if (b == null) {
            continue;
          }
          for (int i = 0; i < a.size(); i++) {
            if (b.get(i) != null) {
              assertEquals(b.get(i), a.get(i), th.id() + " question " + i + " against " + p);
              compared.merge(p, 1, Integer::sum);
            }
          }
        }
      }
    }
    assertTrue(compared.getOrDefault(ProverName.completion, 0) > THEORIES * 10, compared::toString);
    assertTrue(compared.getOrDefault(ProverName.program, 0) > THEORIES * 5, compared::toString);
  }

  /** egglog 3.0.0, as {@code CQL_EGGLOG} names it, which CI builds. */
  @Test
  @Timeout(value = 180, unit = TimeUnit.SECONDS)
  void findsEqualWhateverEgglogProvesEqual() {
    String egglog = System.getenv("CQL_EGGLOG");
    assumeTrue(
        egglog != null && new File(egglog).canExecute(), "CQL_EGGLOG names no egglog executable");
    int proved = 0;
    for (String family : List.of("known", "ground")) {
      for (int seed = 1; seed <= EGGLOG_THEORIES; seed++) {
        Theory th = theory(family, seed);
        List<Boolean> a = fixed(th);
        List<Boolean> e = answers(th, ProverName.egglog, egglog);
        if (e == null) {
          continue;
        }
        for (int i = 0; i < a.size(); i++) {
          if (Boolean.TRUE.equals(e.get(i))) {
            assertTrue(a.get(i), th.id() + " question " + i);
            proved++;
          }
        }
      }
    }
    assertTrue(proved > EGGLOG_THEORIES * 4, String.valueOf(proved));
  }
}
