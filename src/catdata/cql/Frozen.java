package catdata.cql;

import catdata.Chc;
import catdata.Pair;
import catdata.Util;
import catdata.cql.It.ID;
import catdata.cql.fdm.SlowInitialAlgebra;
import gnu.trove.set.hash.THashSet;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

public class Frozen<Ty, En1, Sym, Fk1, Att1>
    extends Instance<Ty, En1, Sym, Fk1, Att1, String, String, ID, Chc<String, Pair<ID, Att1>>> {

  // private final Collage<Ty, En, Sym, Fk, Att, Gen, Sk> col = new Collage<>();

  public final Map<String, En1> gens;
  public final Map<String, Ty> sks;

  public final Set<
          Pair<
              Term<Ty, En1, Sym, Fk1, Att1, String, String>,
              Term<Ty, En1, Sym, Fk1, Att1, String, String>>>
      eqs;
  public final Schema<Ty, En1, Sym, Fk1, Att1> schema;

  private DP<Ty, En1, Sym, Fk1, Att1, String, String> dp;

  public final CqlOptions options;
  public final List<String> order;

  public Frozen(
      Map<String, Chc<En1, Ty>> gens,
      Collection<Eq<Ty, En1, Sym, Fk1, Att1, String, String>> eqs,
      Schema<Ty, En1, Sym, Fk1, Att1> schema,
      CqlOptions options,
      List<String> order) {
    Util.assertNotNull(options);
    this.gens = new LinkedHashMap<>();
    this.sks = new LinkedHashMap<>();
    this.order = order; // new ArrayList<>(order);
    // Collections.reverse(this.order);
    for (var v : gens.keySet()) {
      var t = gens.get(v);
      if (t.left) {
        this.gens.put(v, t.l);
      } else {
        this.sks.put(v, t.r);
      }
    }
    // System.out.println("BBB " + order);
    this.eqs = new THashSet<>(eqs.size());
    for (var x : eqs) {
      this.eqs.add(new Pair<>(x.lhs, x.rhs));
    }
    this.schema = schema;
    this.options = options;

    validateNoTalg();
  }

  @Override
  public Schema<Ty, En1, Sym, Fk1, Att1> schema() {
    return schema;
  }

  @Override
  public IMap<String, En1> gens() {
    return Instance.mapToIMap(gens);
  }

  @Override
  public IMap<String, Ty> sks() {
    return Instance.mapToIMap(sks);
  }

  @Override
  public synchronized void eqs(
      BiConsumer<
              Term<Ty, En1, Sym, Fk1, Att1, String, String>,
              Term<Ty, En1, Sym, Fk1, Att1, String, String>>
          f) {
    eqs.forEach(x -> f.accept(x.first, x.second));
  }

  @Override
  public synchronized DP<Ty, En1, Sym, Fk1, Att1, String, String> dp() {
    if (dp != null) {
      return dp;
    }
    dp = CqlProver.createInstance(options, collage(), schema);
    return dp;
  }

  private SlowInitialAlgebra<Ty, En1, Sym, Fk1, Att1, String, String, ID> hidden;

  @Override
  public synchronized Algebra<
          Ty, En1, Sym, Fk1, Att1, String, String, ID, Chc<String, Pair<ID, Att1>>>
      algebra() {
    if (hidden != null) {
      return hidden;
    }
    hidden =
        new SlowInitialAlgebra<>(
            x -> dp(), schema, gens, sks, eqs, new It(), x -> x, x -> x, options);
    return hidden;
  }

  @Override
  public boolean requireConsistency() {
    return false;
  }

  @Override
  public boolean allowUnsafeJava() {
    return true;
  }

  /**
   * The order in which each row of a result has the variables, however the rows were found. A row
   * prints the variable that it got last first, so this is the FROM clause from its end.
   */
  public List<String> orderInRows() {
    List<String> ret = new ArrayList<>(order);
    Collections.reverse(ret);
    return ret;
  }

  public Collection<
          Pair<
              Term<Ty, En1, Sym, Fk1, Att1, String, String>,
              Term<Ty, En1, Sym, Fk1, Att1, String, String>>>
      eqsAsIterable() {
    return eqs;
  }
}
