package catdata.cql;

import catdata.Chc;
import catdata.Util;
import catdata.cql.Collage.CCollage;
import catdata.cql.CqlOptions.CqlOption;
import catdata.provers.CompletionProver;
import catdata.provers.CongruenceProverUniform;
import catdata.provers.DPKB;
import catdata.provers.EProver;
import catdata.provers.EgglogProver;
import catdata.provers.FailProver;
import catdata.provers.FreeProver;
import catdata.provers.KBExp;
import catdata.provers.ProgramProver;
import catdata.provers.VampireProver;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

// TODO: cql cache hashcode for term?

// TODO: cql maybe easier to check queries by translation into mappings?

// TODO: cql add abort functionality

// no java here!
public class CqlProver<Ty, En, Sym, Fk, Att, Gen, Sk> implements DP<Ty, En, Sym, Fk, Att, Gen, Sk> {

  private final KBtoDP<Ty, En, Sym, Fk, Att, Gen, Sk> dp;

  public enum ProverName {
    auto,
    monoidal,
    monoidal_fixed,
    program,
    completion,
    congruence,
    fail,
    free,
    e,
    vampire,
    egglog
  }

  // these provers say that x = y when that is true when all java symbols are
  // treated as free,
  // or if x and y reduce to the same java normal form. as such, the provers won't
  // actually
  // decide, for example, that e = 2 -> e + 1 = 3. So the DP is not necessarily a
  // decision
  // procedure for the input theory + java - or even any theory at all, because
  // you may not have
  // x = y and y = z -> x = z when java is involved.

  private CqlProver(
      CqlOptions ops,
      Collage<Ty, En, Sym, Fk, Att, Gen, Sk> col,
      CqlJs<Ty, Sym> js,
      boolean doTrivialityCheck) {
    ProverName name = (ProverName) ops.getOrDefault(CqlOption.prover);
    long timeout = (Long) ops.getOrDefault(CqlOption.timeout);
    Integer shouldSimplifyMax = (Integer) ops.getOrDefault(CqlOption.prover_simplify_max);
    boolean shouldSimplify = col.eqs().size() < shouldSimplifyMax;
    boolean allowNew = (boolean) ops.getOrDefault(CqlOption.prover_allow_fresh_constants);

    Function<Term<Ty, En, Sym, Fk, Att, Gen, Sk>, Term<Ty, En, Sym, Fk, Att, Gen, Sk>> fn;
    Collage<Ty, En, Sym, Fk, Att, Gen, Sk> col_simpl;
    Collage<Ty, En, Sym, Fk, Att, Gen, Sk> col_big;

    if (col.eqs().size() == 0 && name.equals(ProverName.auto)) {
      shouldSimplify = false;
      name = ProverName.free;
    }

    if (shouldSimplify) {
      CollageSimplifier<Ty, En, Sym, Fk, Att, Gen, Sk> simp = new CollageSimplifier<>(col);
      col_simpl = simp.simplified;
      col_big = col;
      fn = simp.simp;
    } else {
      col_simpl = col;
      col_big = col;
      fn = Function.identity();
    }

    if (name.equals(ProverName.auto)) {
      name = auto(ops, col_simpl);
      if (name == null) {
        RuntimeException ex =
            new RuntimeException(
                "Cannot automatically chose prover: theory is not free, ground, monoidal, or program.  Possible solutions include: \n\n0) Upgrade to Conexus CQL \n\n1) use the completion prover, possibly with an explicit precedence (see KB example) \n\n2) Reorient equations from left to right to obtain a size-reducing orthogonal rewrite system \n\n3) Remove all equations involving function symbols of arity > 1 \n\n4) Remove all type side and schema equations \n\n5) disable checking of equations in queries using dont_validate_unsafe=true as an option \n\n6) adding options program_allow_nontermination_unsafe=true \n\n7) Switching to the e prover, as described in the CQL manual \n\n8) emailing support, info@conexus.ai\n\n\n"
                    + col_simpl);
        ex.printStackTrace();
        throw ex;
      }
    }

    DPKB<Chc<Ty, En>, Head<Ty, En, Sym, Fk, Att, Gen, Sk>, String> dpkb;
    switch (name) {
      case auto:
        throw new RuntimeException("Anomaly: please report");
      case fail:
        dpkb = new FailProver<>(null);
        break;
      case free:
        dpkb = new FreeProver<>(col_simpl.toKB());
        break;
      case congruence:
        dpkb = new CongruenceProverUniform<>(col_simpl.toKB());
        break;
      case program:
        boolean check =
            !(Boolean) ops.getOrDefault(CqlOption.dont_verify_is_appropriate_for_prover_unsafe);
        boolean check2 = !(Boolean) ops.getOrDefault(CqlOption.program_allow_nonconfluence_unsafe);
        check = check && check2;
        boolean allowNonTerm =
            (Boolean) ops.getOrDefault(CqlOption.program_allow_nontermination_unsafe);
        try {
          if (!allowNonTerm) {
            col_simpl = reorient(col_simpl);
          }
        } catch (Exception ex) {
          throw new RuntimeException(
              ex.getMessage()
                  + "\n\nPossible solution: add options program_allow_nontermination_unsafe=true, or prover=completion");
        }
        dpkb = new ProgramProver<>(check, VarIt.it(), col_simpl.toKB());
        break;
      case completion:
        String str = (String) ops.getOrDefault(CqlOption.completion_precedence);

        List<Head<Ty, En, Sym, Fk, Att, Gen, Sk>> prec = null;
        if (str != null) {
          List<String> z = Arrays.asList(str.trim().split("\\s+"));
          prec = new ArrayList<>(z.size());
          Collage<
                  String,
                  String,
                  catdata.cql.exp.Sym,
                  catdata.cql.exp.Fk,
                  catdata.cql.exp.Att,
                  String,
                  String>
              col2 =
                  (Collage<
                          String,
                          String,
                          catdata.cql.exp.Sym,
                          catdata.cql.exp.Fk,
                          catdata.cql.exp.Att,
                          String,
                          String>)
                      col;
          for (String x : z) {
            try {
              Head o = catdata.cql.exp.RawTerm.toHeadNoPrim(x, col2);
              prec.add(o);
            } catch (Exception ex) {
            }
          }
        }

        dpkb = new CompletionProver<>(ops, col_simpl.toKB(), prec);
        break;
      case monoidal:
        dpkb = new catdata.cql.MonoidalFreeDP<>(col_simpl.toKB());
        break;
      case monoidal_fixed:
        dpkb = new catdata.cql.MonoidalFreeDPFixed<>(col_simpl.toKB());
        break;
      case e:
        String exePath = (String) ops.getOrDefault(CqlOption.e_path);
        boolean auto = (boolean) ops.getOrDefault(CqlOption.e_use_auto);
        dpkb = new EProver<>(exePath, col_simpl.toKB(), timeout, auto);
        break;
      case vampire:
        exePath = (String) ops.getOrDefault(CqlOption.vampire_path);
        dpkb = new VampireProver<>(exePath, col_simpl.toKB(), timeout);
        break;
      case egglog:
        Integer bound = (Integer) ops.getOrDefault(CqlOption.egglog_bound);
        exePath = (String) ops.getOrDefault(CqlOption.egglog_path);
        dpkb = new EgglogProver<>(exePath, col_simpl.toKB(), bound);
        break;

      default:
        throw new RuntimeException("Anomaly: please report");
    }
    ;

    if (doTrivialityCheck
        && (boolean) ops.getOrDefault(CqlOption.triviality_check_best_effort)
        && dpkb.supportsTrivialityCheck()) {
      List<Chc<Ty, En>> trivial = Util.list();
      try {
        String x = (Util.uniqueName()), y = (Util.uniqueName());
        KBExp<Head<Ty, En, Sym, Fk, Att, Gen, Sk>, String> l = dpkb.kb.factory.KBVar(x),
            r = dpkb.kb.factory.KBVar(y);
        for (Chc<Ty, En> sort : dpkb.kb.inhabGen()) {
          Map<String, Chc<Ty, En>> m = Util.mk();
          m.put(x, sort);
          m.put(y, sort);
          if (dpkb.eq(m, l, r)) {
            trivial.add(sort);
          }
        }
      } catch (Exception e) {
        throw new RuntimeException(
            "Error in triviality check: "
                + e.getMessage()
                + "\nConsider setting the option triviality_check_best_effort = false",
            e);
      }
      if (!trivial.isEmpty()) {
        throw new RuntimeException(
            "Trivial sorts detected: " + Util.map(trivial, Chc::toStringMash));
      }
    }

    dp = new KBtoDP<>(js, fn, dpkb, allowNew, col_big);
  }

  private static <Sk, En, Fk, Ty, Att, Sym, Gen> ProverName auto(
      CqlOptions ops, Collage<Ty, En, Sym, Fk, Att, Gen, Sk> col) {
    if (col.eqs().isEmpty()) {
      return ProverName.free;
    } else if (col.isGround()) {
      return ProverName.congruence;
    } else if (MonoidalFreeDP.ok(col)) {
      return ProverName.monoidal;
    } else if (!(Boolean) ops.getOrDefault(CqlOption.program_allow_nontermination_unsafe)
            && reorientable(col)
            && ProgramProver.isProgram(VarIt.it(), reorient(col).toKB(), false)
        || (Boolean) ops.getOrDefault(CqlOption.program_allow_nontermination_unsafe)
            && ProgramProver.isProgram(VarIt.it(), col.toKB(), false)) {
      return ProverName.program;
    }
    return null;
  }

  private static <Ty, En, Sym, Fk, Att, Gen, Sk> boolean reorientable(
      Collage<Ty, En, Sym, Fk, Att, Gen, Sk> col) {
    try {
      reorient(col);
    } catch (Exception ex) {
      return false;
    }
    return true;
  }

  private static <Ty, En, Sym, Fk, Att, Gen, Sk> Collage<Ty, En, Sym, Fk, Att, Gen, Sk> reorient(
      Collage<Ty, En, Sym, Fk, Att, Gen, Sk> col) {
    Collage<Ty, En, Sym, Fk, Att, Gen, Sk> ret = new CCollage<>(col);
    ret.eqs().clear();
    for (Eq<Ty, En, Sym, Fk, Att, Gen, Sk> eq : col.eqs()) {
      if (size(eq.lhs) < size(eq.rhs)) {
        ret.eqs().add(new Eq<>(eq.ctx, eq.rhs, eq.lhs));
      } else if (size(eq.lhs) > size(eq.rhs) && numOccs(eq.lhs, eq.rhs)) {
        ret.eqs().add(eq);
      } else {
        throw new RuntimeException("Cannot orient " + eq + " in a size reducing manner.");
      }
    }
    return ret;
  }

  private static <Ty, En, Sym, Fk, Att, Gen, Sk> boolean numOccs(
      Term<Ty, En, Sym, Fk, Att, Gen, Sk> lhs, Term<Ty, En, Sym, Fk, Att, Gen, Sk> rhs) {
    for (String v : lhs.vars()) {
      if (!(lhs.vars().stream().filter((x) -> x.equals(v)).count()
          >= rhs.vars().stream().filter((x) -> x.equals(v)).count())) {
        return false;
      }
    }
    return true;
  }

  private static <Ty, En, Sym, Fk, Att, Gen, Sk> int size(Term<Ty, En, Sym, Fk, Att, Gen, Sk> e) {
    if (e.obj() != null || e.gen() != null || e.sk() != null || e.var != null) {
      return 1;
    } else if (e.att() != null || e.fk() != null) {
      return 1 + size(e.arg);
    }
    int ret = 1;
    for (Term<Ty, En, Sym, Fk, Att, Gen, Sk> arg : e.args) {
      ret += size(arg);
    }
    return ret;
  }

  @Override
  public String toString() {
    return dp.toStringProver();
  }

  @Override
  public String toStringProver() {
    return dp.toStringProver();
  }

  @Override
  public synchronized boolean eq(
      Map<String, Chc<Ty, En>> ctx,
      Term<Ty, En, Sym, Fk, Att, Gen, Sk> lhs,
      Term<Ty, En, Sym, Fk, Att, Gen, Sk> rhs) {
    return dp.eq(ctx, lhs, rhs);
  }

  public static <Ty, En, Sym, Fk, Att, Gen, Sk> DP<Ty, En, Sym, Fk, Att, Gen, Sk> createInstance(
      CqlOptions options,
      Collage<Ty, En, Sym, Fk, Att, Gen, Sk> col,
      Schema<Ty, En, Sym, Fk, Att> schema) {
    return new CqlProver<>(options, col, schema.typeSide.js, false);
  }

  public static <Ty, En, Sym, Fk, Att> DP<Ty, En, Sym, Fk, Att, Void, Void> createSchema(
      CqlOptions options,
      Collage<Ty, En, Sym, Fk, Att, Void, Void> col,
      TypeSide<Ty, Sym> typeSide) {
    return new CqlProver<>(options, col, typeSide.js, true);
  }

  public static <Ty, Sym> DP<Ty, Void, Sym, Void, Void, Void, Void> createTypeSide(
      CqlOptions options, Collage<Ty, Void, Sym, Void, Void, Void, Void> col, CqlJs<Ty, Sym> js) {
    return new CqlProver<>(options, col, js, true);
  }
}
