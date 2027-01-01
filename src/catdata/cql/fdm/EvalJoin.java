package catdata.cql.fdm;

import catdata.Chc;
import catdata.Triple;
import catdata.cql.Algebra;
import catdata.cql.CqlOptions;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.Frozen;
import catdata.cql.Instance;
import catdata.cql.Term;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Finds the rows of one entity of a query: the values for the variables of its FROM clause that
 * meet the conditions of its WHERE clause.
 *
 * <p>The variables are taken one after another, and each row so far is extended by the values that
 * fit it. A condition such as {@code a.name = b.name} is not tried on every pair of a row and a
 * {@code b}: the {@code b}s go into a table by their name, in one pass, and each row looks its own
 * name up (a hash join). The next variable is always the one that leaves the fewest rows, which the
 * tables tell before the rows are made. So the time grows as the rows that are read and found, and
 * not as the product of the entities.
 *
 * <p><b>Unknown values.</b> Rows, known values and labelled nulls can be looked up alike, as long
 * as two of them are equal only when they are the same. Where the equations of the type side or of
 * the instance can say more than that ({@link #canBeLookedUp}), the prover is asked.
 */
final class EvalJoin<Ty, En1, Sym, Fk1, Att1, Gen, Sk, X, Y, En2> {

  private final Frozen<Ty, En1, Sym, Fk1, Att1> q;

  private final Instance<Ty, En1, Sym, Fk1, Att1, Gen, Sk, X, Y> I;

  private final Algebra<Ty, En1, Sym, Fk1, Att1, Gen, Sk, X, Y> alg;

  /** Whether to look values up; otherwise every pair is tried. */
  private final boolean useTables;

  private final boolean activeDomain;

  /** Whether the type algebra has no equations but those of the type side. */
  private final boolean free;

  /** The types of which the type side has an equation with a variable for a side. */
  private final Set<Ty> loose = new HashSet<>();

  /** The variables that the rows have a value for, in the order in which they got it. */
  final List<String> order = new ArrayList<>();

  private Collection<Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>>> rows;

  /**
   * Finds the rows.
   *
   * @param options {@code eval_reorder_joins}: whether to choose the order of the variables, which
   *     otherwise is that of the FROM clause; {@code eval_use_indices}: whether to look values up
   */
  EvalJoin(
      En2 en2,
      Frozen<Ty, En1, Sym, Fk1, Att1> q,
      Instance<Ty, En1, Sym, Fk1, Att1, Gen, Sk, X, Y> I,
      CqlOptions options) {
    this.q = q;
    this.I = I;
    alg = I.algebra();
    useTables = (boolean) options.getOrDefault(CqlOption.eval_use_indices);
    activeDomain = (boolean) options.getOrDefault(CqlOption.active_domain);
    var eqs = I.schema().typeSide.eqs;
    free =
        alg.talg().eqsNoDefns().stream()
            .allMatch(eq -> eqs.contains(new Triple<>(Map.of(), eq.first, eq.second)));
    for (var eq : eqs) {
      for (var side : List.of(eq.second, eq.third)) {
        if (side.var != null) {
          loose.add(eq.first.get(side.var));
        }
      }
    }

    List<Condition<Term<Ty, En1, Sym, Fk1, Att1, String, String>>> conditions = new ArrayList<>();
    q.eqs((l, r) -> conditions.add(new Condition<>(l, r, variables(l), variables(r))));
    var empty = new Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>>(en2);
    rows =
        hold(conditions.stream().filter(c -> c.variables().isEmpty()).toList(), empty)
            ? List.of(empty)
            : List.of();
    List<Variable> todo = new ArrayList<>();
    for (var v : q.order) {
      todo.add(
          new Variable(
              v, sort(v), conditions.stream().filter(c -> c.variables().contains(v)).toList()));
    }
    boolean reorder = (boolean) options.getOrDefault(CqlOption.eval_reorder_joins);
    while (!todo.isEmpty()) {
      var next = reorder && todo.size() > 1 && !rows.isEmpty() ? cheapest(todo) : todo.get(0);
      todo.remove(next);
      rows = next.extend();
      order.add(next.name);
    }
  }

  /**
   * The rows, each with its variables in the order that {@link Frozen#orderInRows} gives. So what a
   * row prints does not tell the order of the joins, which changes with the data.
   */
  Collection<Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>>> rows() {
    var names = q.orderInRows();
    if (order.equals(names)) {
      return rows;
    }
    List<Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>>> ret =
        new ArrayList<>(rows.size());
    for (var row : rows) {
      var r = new Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>>(row.en2());
      for (var v : names) {
        r = new Row<>(r, v, row.get(v), row.en2(), sort(v));
      }
      ret.add(r);
    }
    return ret;
  }

  private Chc<En1, Ty> sort(String v) {
    return q.gens.containsKey(v) ? Chc.inLeft(q.gens.get(v)) : Chc.inRight(q.sks.get(v));
  }

  /**
   * The variable that leaves the fewest rows, or the first of those that do. The variables of a
   * type come after those of an entity, since a type can have many values.
   */
  private Variable cheapest(List<Variable> todo) {
    Variable ret = null;
    long least = Long.MAX_VALUE;
    for (var v : todo) {
      long n = v.sort.left ? v.count(least) : Long.MAX_VALUE;
      if (ret == null || n < least) {
        ret = v;
        least = n;
      }
    }
    return ret;
  }

  /** A condition of the WHERE clause, and the variables of its two sides. */
  private record Condition<T>(T left, T right, Set<String> ofLeft, Set<String> ofRight) {

    Set<String> variables() {
      Set<String> ret = new HashSet<>(ofLeft);
      ret.addAll(ofRight);
      return ret;
    }

    Condition<T> flip() {
      return new Condition<>(right, left, ofRight, ofLeft);
    }
  }

  private static Set<String> variables(Term<?, ?, ?, ?, ?, String, String> t) {
    Set<String> ret = new HashSet<>();
    t.gens(ret);
    t.sks(ret);
    return ret;
  }

  /** A variable that the rows have no value for yet. */
  private final class Variable {

    private final String name;

    private final Chc<En1, Ty> sort;

    /** The conditions that it is in. */
    private final List<Condition<Term<Ty, En1, Sym, Fk1, Att1, String, String>>> conditions;

    /** The values that meet the conditions on it alone. */
    private List<Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>> values;

    private Table table;

    Variable(
        String name,
        Chc<En1, Ty> sort,
        List<Condition<Term<Ty, En1, Sym, Fk1, Att1, String, String>>> conditions) {
      this.name = name;
      this.sort = sort;
      this.conditions = conditions;
    }

    private Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>> row(
        Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>> row,
        Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>> x) {
      return new Row<>(row, name, x, row.en2(), sort);
    }

    private List<Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>> values() {
      if (values == null) {
        values = new ArrayList<>();
        var own = conditions.stream().filter(c -> c.variables().size() == 1).toList();
        for (var it = I.enOrTy(sort, activeDomain); it.hasNext(); ) {
          var x = it.next();
          if (hold(own, row(new Row<>(null), x))) {
            values.add(x);
          }
        }
      }
      return values;
    }

    /**
     * The conditions between this variable and those of the rows.
     *
     * @param joins whether to give those by which its values can be looked up, with this variable
     *     alone on the left and those of the rows on the right; or the others
     */
    private List<Condition<Term<Ty, En1, Sym, Fk1, Att1, String, String>>> conditions(
        boolean joins) {
      List<Condition<Term<Ty, En1, Sym, Fk1, Att1, String, String>>> ret = new ArrayList<>();
      for (var c : conditions) {
        var others = c.variables();
        others.remove(name);
        if (others.isEmpty() || !order.containsAll(others)) {
          continue;
        }
        var d = c.ofLeft().equals(others) ? c.flip() : c;
        boolean join = useTables && d.ofLeft().size() == 1 && d.ofRight().equals(others);
        if (join == joins) {
          ret.add(d);
        }
      }
      return ret;
    }

    /** Its values by the joins that there are by now. */
    private Table table() {
      var joins = conditions(true);
      if (table == null || table.joins.size() != joins.size()) {
        table = new Table(joins);
        for (var x : values()) {
          table.add(row(new Row<>(null), x), x);
        }
      }
      return table;
    }

    /**
     * How many rows there are to try with this variable. Counting stops at the limit, where another
     * variable has less.
     */
    long count(long limit) {
      var t = table();
      if (t.joins.isEmpty()) {
        return (long) rows.size() * values.size();
      }
      long ret = 0;
      for (var row : rows) {
        for (var found : t.find(row)) {
          ret += found.values().size();
        }
        if (ret >= limit) {
          break;
        }
      }
      return ret;
    }

    /** The rows with the values of this variable that fit them. */
    List<Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>>> extend() {
      List<Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>>> ret =
          new ArrayList<>();
      if (rows.isEmpty()) {
        return ret;
      }
      var t = table();
      var tests = conditions(false);
      for (var row : rows) {
        for (var found : t.find(row)) {
          for (var x : found.values()) {
            var next = row(row, x);
            if ((found.known() || hold(t.joins, next)) && hold(tests, next)) {
              ret.add(next);
            }
          }
        }
      }
      return ret;
    }
  }

  /**
   * The values of a variable by what they are in its joins with the rows: a tree with a level for
   * each join. A branch is what the left of the join is, or null where that cannot be looked up.
   */
  private final class Table {

    private final List<Condition<Term<Ty, En1, Sym, Fk1, Att1, String, String>>> joins;

    private final Node<Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>> root = new Node<>();

    Table(List<Condition<Term<Ty, En1, Sym, Fk1, Att1, String, String>>> joins) {
      this.joins = joins;
    }

    void add(
        Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>> row,
        Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>> x) {
      var node = root;
      for (var join : joins) {
        node = node.branch(key(join.left(), row));
      }
      node.values.add(x);
    }

    /** The values that can fit a row: no others do. */
    List<Found<Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>>> find(
        Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>> row) {
      List<Found<Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>>> ret = new ArrayList<>(1);
      find(row, 0, root, true, ret);
      return ret;
    }

    private void find(
        Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>> row,
        int level,
        Node<Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>> node,
        boolean known,
        List<Found<Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>>> ret) {
      if (level == joins.size()) {
        ret.add(new Found<>(node.values, known));
        return;
      }
      var key = key(joins.get(level).right(), row);
      if (key == null) {
        node.branches.values().forEach(n -> find(row, level + 1, n, false, ret));
        return;
      }
      if (node.branches.containsKey(key)) {
        find(row, level + 1, node.branches.get(key), known, ret);
      }
      if (node.branches.containsKey(null)) {
        find(row, level + 1, node.branches.get(null), false, ret);
      }
    }

    /** What a side of a join is on a row, or null if that cannot be looked up. */
    private Object key(
        Term<Ty, En1, Sym, Fk1, Att1, String, String> t,
        Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>> row) {
      if (isRow(t)) {
        return rowOf(t, row);
      }
      var y = valueOf(t, row);
      return canBeLookedUp(y) ? y : null;
    }
  }

  /** Values that can fit a row, and whether it is known that they meet the joins. */
  private record Found<V>(List<V> values, boolean known) {}

  private static final class Node<V> {

    private final List<V> values = new ArrayList<>(1);

    private Map<Object, Node<V>> branches = Collections.emptyMap();

    Node<V> branch(Object key) {
      if (branches.isEmpty()) {
        branches = new HashMap<>();
      }
      return branches.computeIfAbsent(key, k -> new Node<>());
    }
  }

  private boolean hold(
      List<Condition<Term<Ty, En1, Sym, Fk1, Att1, String, String>>> conditions,
      Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>> row) {
    for (var c : conditions) {
      if (!holds(c, row)) {
        return false;
      }
    }
    return true;
  }

  private boolean holds(
      Condition<Term<Ty, En1, Sym, Fk1, Att1, String, String>> c,
      Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>> row) {
    if (isRow(c.left())) {
      return rowOf(c.left(), row).equals(rowOf(c.right(), row));
    }
    var l = valueOf(c.left(), row);
    var r = valueOf(c.right(), row);
    if (l.equals(r)) {
      return true;
    }
    return !(canBeLookedUp(l) && canBeLookedUp(r)) && I.dp().eq(null, alg.reprT(l), alg.reprT(r));
  }

  private static boolean isRow(Term<?, ?, ?, ?, ?, String, String> t) {
    return t.gen() != null || t.fk() != null;
  }

  private X rowOf(
      Term<Ty, En1, Sym, Fk1, Att1, String, String> t,
      Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>> row) {
    return t.gen() != null ? row.get(t.gen()).l : alg.fk(t.fk(), rowOf(t.arg, row));
  }

  private Term<Ty, Void, Sym, Void, Void, Void, Y> valueOf(
      Term<Ty, En1, Sym, Fk1, Att1, String, String> t,
      Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>> row) {
    if (t.att() != null) {
      return alg.att(t.att(), rowOf(t.arg, row));
    } else if (t.sk() != null) {
      return I.schema().typeSide.js.reduce(alg.intoY(row.get(t.sk()).r));
    } else if (t.sym() != null) {
      List<Term<Ty, Void, Sym, Void, Void, Void, Y>> args = new ArrayList<>(t.args.size());
      for (var arg : t.args) {
        args.add(valueOf(arg, row));
      }
      return I.schema().typeSide.js.reduce(Term.Sym(t.sym(), args));
    }
    return t.convert();
  }

  /**
   * Whether a value is equal to another such value only when the two are the same. Without
   * equations that is so for all. Those of the type side do not equate two known values, and can
   * equate two labelled nulls only by an equation with a variable for a side.
   */
  private boolean canBeLookedUp(Term<Ty, Void, Sym, Void, Void, Void, Y> t) {
    return free
        && (I.schema().typeSide.eqs.isEmpty()
            || t.obj() != null
            || t.sk() != null && !loose.contains(alg.talg().sks.get(t.sk())));
  }
}
