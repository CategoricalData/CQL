package catdata.provers;

import catdata.Chc;
import catdata.Pair;
import catdata.cql.Algebra;
import catdata.cql.CqlOptions;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.CqlProver;
import catdata.cql.CqlProver.ProverName;
import catdata.cql.DP;
import catdata.cql.Head;
import catdata.cql.Schema;
import catdata.cql.Term;
import catdata.cql.exp.Att;
import catdata.cql.exp.Fk;
import catdata.cql.exp.Sym;
import catdata.cql.fdm.InitialAlgebra;
import catdata.provers.EgglogProver.Model;
import catdata.provers.EgglogProver.Sexp;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.RandomAccess;
import java.util.Set;
import java.util.function.Function;

/**
 * An instance that egglog computed, made from the tables of a {@link Model} and nothing else. A row
 * of an entity is its number, counted through the entities in the order of the schema; a foreign
 * key and an attribute give what their tables give. A value is a term of the type side over
 * labelled nulls and over the attributes of the rows whose value is nothing else, so the values
 * need no equations: those that CQL's {@link InitialAlgebra} would make of the same rows, it would
 * solve, one value at a time. Whether two values are equal is answered, as for any instance, by the
 * prover that the option {@code second_prover} names.
 *
 * <p>What the generators and the labelled nulls of the instance are, each use of egglog says for
 * itself.
 */
abstract class EgglogAlgebra<Gen, Sk>
    extends Algebra<String, String, Sym, Fk, Att, Gen, Sk, Integer, Chc<Sk, Pair<Integer, Att>>>
    implements DP<String, String, Sym, Fk, Att, Gen, Sk> {

  private final Schema<String, String, Sym, Fk, Att> schema;

  private final String name;

  /** The rows of each entity. */
  private final Map<String, Numbers> rows = new HashMap<>();

  /** For each foreign key, the number of the row that each row is sent to. */
  private final Map<Fk, int[]> fks = new HashMap<>();

  /** For each attribute, the value of each row. */
  private final Map<
          Att, List<Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>>>>
      atts = new HashMap<>();

  private final TAlg<String, Sym, Chc<Sk, Pair<Integer, Att>>> talg =
      new TAlg<>(new LinkedHashMap<>(), new ArrayList<>());

  /**
   * The term that each value defined by an equation is ({@link #define}), and, once it is asked
   * for, the same term with the values defined in it substituted.
   */
  private final Map<
          Chc<Sk, Pair<Integer, Att>>,
          Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>>>
      defined = new HashMap<>();

  private final Map<
          Chc<Sk, Pair<Integer, Att>>,
          Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>>>
      substituted = new HashMap<>();

  private final DP<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>> values;

  /**
   * Makes the instance.
   *
   * @param name what shows, with the prover of its values, how the instance decides an equation
   * @param labelledNull the labelled null that a term which egglog printed stands for: one of the
   *     instance that egglog was given, or the witness of a constraint
   */
  EgglogAlgebra(String name, Model model, CqlOptions ops, Function<Sexp, Sk> labelledNull) {
    this.name = name;
    schema = model.schema;
    int rowsBefore = 0;
    for (var en : schema.ens) {
      int size = model.rows.get(Chc.<String, String>inRight(en)).size();
      rows.put(en, new Numbers(rowsBefore, size));
      rowsBefore += size;
    }
    for (var fk : schema.fks.entrySet()) {
      int[] to = model.cells.get(Head.FkHead(fk.getKey()));
      int offset = rows.get(fk.getValue().second).from;
      int[] column = new int[to.length];
      for (int i = 0; i < to.length; i++) {
        column[i] = offset + to[i];
      }
      fks.put(fk.getKey(), column);
    }
    // The value of each row of a type that is the value of an attribute, as a term.
    Map<String, List<Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>>>> made =
        new HashMap<>();
    for (var att : schema.atts.entrySet()) {
      var terms = model.rows.get(Chc.inLeft(att.getValue().second));
      var done =
          made.computeIfAbsent(
              att.getValue().second,
              type -> new ArrayList<>(Collections.nCopies(terms.size(), null)));
      for (int v : model.cells.get(Head.AttHead(att.getKey()))) {
        if (done.get(v) == null) {
          done.set(v, value(model, terms.get(v), labelledNull));
        }
      }
    }

    // A labelled null of the instance that is the value of no attribute is a value of the result
    // all the same, as in CQL's own chase, and so is the witness of a constraint: every row of a
    // type that egglog prints as one or the other.
    for (var ty : schema.typeSide.tys) {
      for (var term : model.rows.get(Chc.inLeft(ty))) {
        var head = model.names.cql(term);
        if (head == null || head instanceof Head<?, ?, ?, ?, ?, ?, ?> h && h.sk() != null) {
          value(model, term, labelledNull);
        }
      }
    }

    // The equations that the values do not show, as CQL's own chase keeps them: one that defines
    // a labelled null, or the attribute of a row, by a term without it puts that term in its
    // place, as the type algebra of an instance does. The first equation that can define a value
    // does, so the smallest terms come first.
    List<
            Pair<
                Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>>,
                Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>>>>
        equations = new ArrayList<>();
    for (var equation : model.equations) {
      equations.add(
          new Pair<>(
              value(model, equation[0], labelledNull), value(model, equation[1], labelledNull)));
    }
    equations.sort(Comparator.comparingInt(equation -> equation.first.size()));
    define(equations);
    for (var done : made.values()) {
      done.replaceAll(term -> term == null ? null : computed(term));
    }
    for (var att : schema.atts.entrySet()) {
      var done = made.get(att.getValue().second);
      int[] to = model.cells.get(Head.AttHead(att.getKey()));
      List<Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>>> column =
          new ArrayList<>(to.length);
      for (int v : to) {
        column.add(done.get(v));
      }
      atts.put(att.getKey(), column);
    }

    // The other equations are the type algebra's, apart from those that the type side proves.
    var prover = (ProverName) ops.getOrDefault(CqlOption.second_prover);
    var options =
        new CqlOptions(
            new CqlOptions(ops, CqlOption.prover, prover), CqlOption.completion_precedence, null);
    var free =
        CqlProver.createInstance(
            options, talg.toCollage(schema.typeSide, true), Schema.terminal(schema.typeSide));
    var left = remaining(equations, free);
    if (left.isEmpty()) {
      values = free;
    } else {
      talg.eqsNoDefns().addAll(left);
      values =
          CqlProver.createInstance(
              options, talg.toCollage(schema.typeSide, true), Schema.terminal(schema.typeSide));
    }
  }

  /**
   * Solves the equations that define a labelled null or the attribute of a row by a term in which
   * it does not occur, one at a time until none is left, as CQL's type algebras are simplified.
   */
  private void define(
      List<
              Pair<
                  Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>>,
                  Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>>>>
          equations) {
    for (boolean changed = true; changed; ) {
      changed = false;
      for (var equation : equations) {
        var l = substitute(equation.first);
        var r = substitute(equation.second);
        if (l.sk() != null && talg.sks.containsKey(l.sk()) && !r.contains(Head.SkHead(l.sk()))) {
          define(l.sk(), r);
          changed = true;
        } else if (r.sk() != null
            && talg.sks.containsKey(r.sk())
            && !l.contains(Head.SkHead(r.sk()))) {
          define(r.sk(), l);
          changed = true;
        }
      }
    }
  }

  private void define(
      Chc<Sk, Pair<Integer, Att>> y,
      Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>> term) {
    talg.sks.remove(y);
    defined.put(y, term);
    substituted.clear();
  }

  /**
   * A term with each value that an equation defines replaced by its definition, and so on in that
   * definition. A definition is substituted once until the next value is defined, so that many
   * definitions take time in proportion to their number.
   */
  private Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>> substitute(
      Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>> term) {
    if (defined.isEmpty()) {
      return term;
    } else if (term.sk() != null) {
      var definition = defined.get(term.sk());
      if (definition == null) {
        return term;
      }
      var ret = substituted.get(term.sk());
      if (ret == null) {
        ret = substitute(definition);
        substituted.put(term.sk(), ret);
      }
      return ret;
    } else if (term.sym() == null || term.args.isEmpty()) {
      return term;
    }
    List<Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>>> args =
        new ArrayList<>(term.args.size());
    boolean changed = false;
    for (var arg : term.args) {
      var s = substitute(arg);
      args.add(s);
      changed = changed || s != arg;
    }
    return changed ? Term.Sym(term.sym(), args) : term;
  }

  /** A term with the values that equations define substituted, and computed where Java can. */
  private Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>> computed(
      Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>> term) {
    var t = substitute(term);
    return schema.typeSide.js.java_tys.isEmpty() ? t : schema.typeSide.js.reduce(t);
  }

  /** The value of this instance that a term which egglog printed for a row of a type is. */
  final Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>> valueOf(
      Model model, Sexp term, Function<Sexp, Sk> labelledNull) {
    return computed(value(model, term, labelledNull));
  }

  /**
   * The equations left once those that define a value are solved: those of the type algebra. An
   * equation that holds once the values are substituted, or that the type side proves, is dropped;
   * one between two different values computed in Java is refused, as CQL refuses it. Of the terms
   * that are one value, each of the others is equal to the smallest, so that an equation makes a
   * term smaller, as the prover called program asks, and no two of them rewrite one term.
   */
  private List<
          Pair<
              Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>>,
              Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>>>>
      remaining(
          List<
                  Pair<
                      Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>>,
                      Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>>>>
              equations,
          DP<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>> free) {
    List<
            Pair<
                Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>>,
                Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>>>>
        ret = new ArrayList<>();
    Set<String> contradictions = new LinkedHashSet<>();
    Map<
            Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>>,
            Set<Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>>>>
        equal = new LinkedHashMap<>();
    for (var equation : equations) {
      var l = substitute(equation.first);
      var r = substitute(equation.second);
      var a = schema.typeSide.js.reduce(l);
      var b = schema.typeSide.js.reduce(r);
      if (l.equals(r) || a.equals(b)) {
        continue;
      }
      if (a.obj() != null && b.obj() != null) {
        contradictions.add(a + " = " + b);
      } else {
        equal.computeIfAbsent(r, value -> new LinkedHashSet<>(List.of(value))).add(l);
      }
    }
    if (!contradictions.isEmpty()) {
      throw new RuntimeException("Contradictions: \n" + String.join("\n", contradictions));
    }
    for (var terms : equal.values()) {
      var smallest = Collections.min(terms, Comparator.comparingInt(Term::size));
      for (var term : terms) {
        if (term != smallest && !free.eq(null, term, smallest)) {
          ret.add(new Pair<>(term, smallest));
        }
      }
    }
    return ret;
  }

  /**
   * A value as a term of the type side. A labelled null of the instance and the witness of a
   * constraint are labelled nulls; an attribute of a row is that attribute of that row. Each is a
   * generator of the type algebra, but for those that an equation defines.
   */
  @SuppressWarnings("unchecked")
  private Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>> value(
      Model model, Sexp value, Function<Sexp, Sk> labelledNull) {
    Head<String, String, Sym, Fk, Att, ?, ?> h =
        (Head<String, String, Sym, Fk, Att, ?, ?>) model.names.cql(value);
    if (h == null || h.sk() != null) {
      return generator(
          Chc.inLeft(labelledNull.apply(value)),
          ((Chc<String, String>) model.names.result(value)).l);
    } else if (h.obj() != null) {
      return Term.Obj(h.obj(), h.ty());
    } else if (h.sym() != null) {
      List<Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>>> args =
          new ArrayList<>();
      for (var arg : model.names.isConstant(value) ? List.<Sexp>of() : value.args) {
        args.add(value(model, arg, labelledNull));
      }
      return Term.Sym(h.sym(), args);
    } else if (h.att() != null) {
      var en = schema.atts.get(h.att()).first;
      var row = model.rowOf.get(en).get(value.args.get(0).text());
      return generator(
          Chc.inRight(new Pair<>(rows.get(en).from + row, h.att())),
          schema.atts.get(h.att()).second);
    }
    throw new RuntimeException("egglog printed, as a value, " + model.names.shown(value));
  }

  private Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>> generator(
      Chc<Sk, Pair<Integer, Att>> y, String ty) {
    if (!defined.containsKey(y)) {
      talg.sks.put(y, ty);
    }
    return Term.Sk(y);
  }

  @Override
  public Schema<String, String, Sym, Fk, Att> schema() {
    return schema;
  }

  /** As in CQL's {@link InitialAlgebra}. */
  @Override
  public boolean hasNulls() {
    return talg().sks.isEmpty();
  }

  @Override
  public List<Integer> en(String en) {
    return rows.get(en);
  }

  @Override
  public Integer fk(Fk fk, Integer x) {
    return fks.get(fk)[x - rows.get(schema.fks.get(fk).first).from];
  }

  @Override
  public Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>> att(
      Att att, Integer x) {
    return atts.get(att).get(x - rows.get(schema.atts.get(att).first).from);
  }

  @Override
  public int size(String en) {
    return rows.get(en).size();
  }

  @Override
  protected TAlg<String, Sym, Chc<Sk, Pair<Integer, Att>>> talg0() {
    return talg;
  }

  @Override
  public Chc<Sk, Pair<Integer, Att>> reprT_prot(Chc<Sk, Pair<Integer, Att>> y) {
    return y;
  }

  @Override
  public synchronized boolean eq(
      Map<String, Chc<String, String>> ctx,
      Term<String, String, Sym, Fk, Att, Gen, Sk> lhs,
      Term<String, String, Sym, Fk, Att, Gen, Sk> rhs) {
    if (ctx != null && !ctx.isEmpty()) {
      throw new RuntimeException("Cannot answer a non-ground equation");
    } else if (lhs.hasTypeType()) {
      return values.eq(null, intoY(lhs), intoY(rhs));
    }
    return intoX(lhs).equals(intoX(rhs));
  }

  @Override
  public String toStringProver() {
    return name + "\n\n-------------\n\n" + values.toStringProver();
  }

  /** The numbers from one number on, which are the rows of an entity. */
  private static final class Numbers extends AbstractList<Integer> implements RandomAccess {
    private final int from;
    private final int size;

    Numbers(int from, int size) {
      this.from = from;
      this.size = size;
    }

    @Override
    public Integer get(int i) {
      return from + Objects.checkIndex(i, size);
    }

    @Override
    public int size() {
      return size;
    }

    @Override
    public boolean contains(Object o) {
      return o instanceof Integer i && i >= from && i < from + size;
    }

    @Override
    public int indexOf(Object o) {
      return contains(o) ? (Integer) o - from : -1;
    }

    @Override
    public int lastIndexOf(Object o) {
      return indexOf(o);
    }
  }
}
