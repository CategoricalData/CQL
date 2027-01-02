package catdata.provers;

import catdata.Chc;
import catdata.Pair;
import catdata.cql.CqlOptions;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.Frozen;
import catdata.cql.Instance;
import catdata.cql.Query;
import catdata.cql.Term;
import catdata.cql.fdm.EvalAlgebra;
import catdata.cql.fdm.Row;
import catdata.provers.EgglogProver.Names;
import catdata.provers.EgglogProver.Session;
import catdata.provers.EgglogProver.Sexp;
import catdata.provers.EgglogProver.TempFiles;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToIntFunction;

/**
 * The rows of the result of a query on an instance I, found by egglog. A query gives each entity of
 * its target a FROM and a WHERE clause, and the rows of the entity are the ways to give each
 * variable of the one a row of I so that the other holds. That is a Horn clause, and so is a rule
 * of egglog's.
 *
 * <p><b>Program.</b> egglog holds numbers alone. The rows of each entity of I are numbered, and so
 * are its values, two values by one number if and only if I proves them equal ({@link Values}).
 * Each entity that the query uses is a relation that egglog reads from a file ({@link Table}): the
 * numbers of its rows, with a column for each foreign key and attribute that the query uses. An
 * entity of the target is a table with a column for each variable, and one rule fills it. The pairs
 * of people p and q who have the same boss, with q called Al, are
 *
 * <pre>{@code
 * (rule ((E0_Person V0_p V2_p_boss _) (E0_Person V1_q V3_q_boss V4_q_name)
 *     (= V2_p_boss V3_q_boss) (= V4_q_name 0))
 *   ((set (Q0_Pair V0_p V1_q) ())))
 * }</pre>
 *
 * <p>where 0 is Al: the values that the query names are numbered before those of I, so that the
 * rules do not depend on what else I holds. {@code Q0_Pair} is a function to {@code Unit} and not a
 * relation, since egglog writes each row of a relation as a term, which takes longer than to find
 * it.
 *
 * <p><b>Functions.</b> egglog computes no function of a type side. A condition on one variable that
 * applies one, such as {@code upper(p.name) = "AL"}, is a column that is 1 in the rows for which I
 * proves it. In a condition on two, such as {@code upper(p.name) = q.name}, the side that applies
 * the function is a column of the values that CQL computes for it. This leaves the conditions that
 * compute a value from the values of two rows, which CQL checks on each row that egglog finds.
 */
public final class EgglogEval<Ty, En1, Sym, Fk1, Att1, Gen, Sk, En2, Fk2, Att2, X, Y> {

  private final Query<Ty, En1, Sym, Fk1, Att1, En2, Fk2, Att2> Q;
  private final Instance<Ty, En1, Sym, Fk1, Att1, Gen, Sk, X, Y> I;
  private final CqlOptions ops;
  private final Values values;
  private final Map<Chc<En1, Ty>, Table> tables = new LinkedHashMap<>();
  private final List<Rule> rules = new ArrayList<>();
  private final Map<En2, Block> entities = new LinkedHashMap<>();

  private EgglogEval(
      Query<Ty, En1, Sym, Fk1, Att1, En2, Fk2, Att2> Q,
      Instance<Ty, En1, Sym, Fk1, Att1, Gen, Sk, X, Y> I,
      CqlOptions ops) {
    this.Q = Q;
    this.I = I;
    this.ops = ops;
    values = new Values();
    for (var en : Names.sorted(Q.ens.keySet())) {
      entities.put(en, new Block(en, Q.ens.get(en)));
    }
    for (var att : Names.sorted(Q.atts.keySet())) {
      var from = Q.ens.get(Q.dst.atts.get(att).first);
      var as = Q.atts.get(att);
      if (variables(as).isEmpty()) {
        number(from, as);
      }
    }
  }

  /** Has the egglog at a path find the rows of the result; it has ended by the return. */
  public static <Ty, En1, Sym, Fk1, Att1, Gen, Sk, En2, Fk2, Att2, X, Y>
      EgglogEval<Ty, En1, Sym, Fk1, Att1, Gen, Sk, En2, Fk2, Att2, X, Y> eval(
          String exePath,
          Query<Ty, En1, Sym, Fk1, Att1, En2, Fk2, Att2> Q,
          Instance<Ty, En1, Sym, Fk1, Att1, Gen, Sk, X, Y> I,
          CqlOptions ops) {
    Session.requireFile(exePath);
    var ret = new EgglogEval<>(Q, I, ops);
    ret.run(exePath);
    return ret;
  }

  /**
   * The egglog program whose saturation is the result of a query on an instance: the rows of each
   * entity, and for each foreign key and attribute of the target a table of each row and what it is
   * sent to. CQL itself computes the latter from the rows, so {@link #eval} asks for the rows
   * alone.
   *
   * <p>A query has no such program if it has a condition or an attribute that egglog cannot be
   * given, as the class says.
   */
  public static <Ty, En1, Sym, Fk1, Att1, Gen, Sk, En2, Fk2, Att2, X, Y> String toEgglog(
      Query<Ty, En1, Sym, Fk1, Att1, En2, Fk2, Att2> Q,
      Instance<Ty, En1, Sym, Fk1, Att1, Gen, Sk, X, Y> I) {
    var program = new EgglogEval<>(Q, I, CqlOptions.initialOptions);
    for (var block : program.entities.values()) {
      program.addRows(block);
      if (!block.left.isEmpty()) {
        var eq = block.left.get(0);
        throw noProgram("the condition " + eq.first + " = " + eq.second + " of " + block.en);
      }
    }
    program.addForeignKeysAndAttributes();
    return program.text();
  }

  private static RuntimeException noProgram(String what) {
    return new RuntimeException(
        "The query has no egglog program, since egglog cannot compute " + what + ".");
  }

  /**
   * The rows of an entity of the target, after the order in which each has the variables. They are
   * the rows that CQL's own joins find, in the order in which these find them without {@code
   * eval_reorder_joins}.
   */
  public Pair<
          List<String>,
          Collection<Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>>>>
      rows(En2 en) {
    var block = entities.get(en);
    return new Pair<>(block.order, block.rows);
  }

  /** Runs the program, and makes the rows of each entity from what egglog writes. */
  private void run(String exePath) {
    entities.values().forEach(this::addRows);
    try (var files = new TempFiles();
        var egglog = Session.start(exePath)) {
      List<String> commands = new ArrayList<>();
      for (var table : tables.values()) {
        var file = files.file(table.name, ".tsv");
        table.write(file);
        commands.add(table.declaration());
        commands.add("(input " + table.name + " " + Session.quoted(file.toString()) + ")");
      }
      for (var rule : rules) {
        commands.add(rule.declaration());
        commands.add(rule.text());
      }
      commands.add("(run 1)");
      Map<Block, Path> written = new LinkedHashMap<>();
      for (var block : entities.values()) {
        var file = files.file(block.name, ".csv");
        written.put(block, file);
        commands.add(
            "(print-function "
                + block.name
                + " :file "
                + Session.quoted(file.toString())
                + " :mode csv)");
      }
      egglog.run(commands);
      for (var block : written.entrySet()) {
        block.getKey().read(block.getValue());
      }
    } catch (IOException e) {
      throw new RuntimeException("CQL cannot exchange files with egglog: " + e.getMessage(), e);
    }
  }

  /** The program as commands alone: a row that egglog would read from a file is a command too. */
  private String text() {
    var sb = new StringBuilder();
    for (var table : tables.values()) {
      sb.append(table.declaration()).append('\n');
      table.write(sb);
    }
    for (var rule : rules) {
      sb.append(rule.declaration()).append('\n').append(rule.text()).append('\n');
    }
    return sb.toString();
  }

  /** Adds the rule for the rows of a block. */
  private void addRows(Block block) {
    var rule = new Rule(block.name, block);
    for (var v : block.from.order) {
      rule.atom(block.variable(v));
    }
    for (var eq : block.where) {
      var variables = variables(eq.first);
      variables.addAll(variables(eq.second));
      // one question to the prover for each row, where numbers take one for each two values
      var type = block.from.type(eq.first);
      if (variables.size() == 1
          && (applies(eq.first)
              || applies(eq.second)
              || type.left && values.asked.containsKey(type.l))) {
        rule.equal(rule.proved(eq, variables.iterator().next()), "1");
        continue;
      }
      var l = rule.term(eq.first);
      var r = rule.term(eq.second);
      if (l == null || r == null) {
        block.left.add(eq);
      } else {
        rule.equal(l, r);
      }
    }
    rules.add(rule);
  }

  /** Adds a rule for each foreign key and attribute of the target: a row, and what it goes to. */
  private void addForeignKeysAndAttributes() {
    for (var fk : Names.sorted(Q.dst.fks.keySet())) {
      var from = entities.get(Q.dst.fks.get(fk).first);
      var to = entities.get(Q.dst.fks.get(fk).second);
      var rule = new Rule("G" + rules.size() + Names.kept(fk), from);
      rule.premise.add(row(from.name, from.names.values()));
      for (var v : to.names.keySet()) {
        var sort = to.sort(v);
        var number =
            sort.left
                ? rule.number(Q.fks.get(fk).gens().apply(v, sort.l).convert())
                : rule.element(sort, Q.fks.get(fk).sks().apply(v, sort.r));
        if (number == null) {
          throw noProgram("the " + v + " of the foreign key " + fk);
        }
        rule.head.add(number);
      }
      rules.add(rule);
    }
    for (var att : Names.sorted(Q.dst.atts.keySet())) {
      var from = entities.get(Q.dst.atts.get(att).first);
      var rule = new Rule("B" + rules.size() + Names.kept(att), from);
      rule.premise.add(row(from.name, from.names.values()));
      var number = rule.term(Q.atts.get(att));
      if (number == null) {
        throw noProgram("the attribute " + att);
      }
      rule.head.add(number);
      rules.add(rule);
    }
  }

  /** The variables of a term, those that range over rows and those that range over values. */
  private static Set<String> variables(Term<?, ?, ?, ?, ?, String, String> term) {
    Set<String> ret = new HashSet<>(term.gens());
    term.sks(ret);
    return ret;
  }

  /** Whether a term applies a function of the type side to a variable, or to the value of a row. */
  private static boolean applies(Term<?, ?, ?, ?, ?, String, String> term) {
    return term.sym() != null && !variables(term).isEmpty();
  }

  /** The number of the value of a term without variables. */
  private int number(
      Frozen<Ty, En1, Sym, Fk1, Att1> from,
      Term<Ty, En1, Sym, Fk1, Att1, String, String> constant) {
    return values.number(from.type(constant).l, I.algebra().intoY(constant.convert()));
  }

  /** A row of a table, as egglog writes it: the name of the table and the numbers. */
  private static String row(String table, Collection<String> numbers) {
    var sb = new StringBuilder("(").append(table);
    for (var number : numbers) {
      sb.append(' ').append(number);
    }
    return sb.append(')').toString();
  }

  private Table table(Chc<En1, Ty> sort) {
    return tables.computeIfAbsent(sort, Table::new);
  }

  /**
   * What a variable can range over, the rows of an entity or the values of a type, as a relation
   * that egglog reads. It has the number of each, which is its place in the order in which CQL goes
   * through them, and a column for what else of each the rules use.
   */
  private final class Table {
    final Chc<En1, Ty> sort;
    final String name;
    final List<Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>> elements = new ArrayList<>();
    final Map<X, Integer> numbers = new HashMap<>();

    /** The columns, each by what it holds. */
    final Map<List<?>, int[]> columns = new LinkedHashMap<>();

    Table(Chc<En1, Ty> sort) {
      this.sort = sort;
      name = "E" + tables.size() + Names.kept(sort);
      I.enOrTy(sort, (Boolean) ops.getOrDefault(CqlOption.active_domain))
          .forEachRemaining(
              x -> {
                if (x.left) {
                  numbers.put(x.l, elements.size());
                }
                elements.add(x);
              });
    }

    /** Adds a column with a number for each element, if the table does not have it. */
    void add(List<?> what, ToIntFunction<Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>> number) {
      if (!columns.containsKey(what)) {
        columns.put(what, elements.stream().mapToInt(number).toArray());
      }
    }

    String declaration() {
      return "(relation " + name + " (i64" + " i64".repeat(columns.size()) + "))";
    }

    void write(Path file) throws IOException {
      try (var out = Files.newBufferedWriter(file, StandardCharsets.US_ASCII)) {
        for (int n = 0; n < elements.size(); n++) {
          out.write(row(n, '\t').append('\n').toString());
        }
      }
    }

    void write(StringBuilder text) {
      for (int n = 0; n < elements.size(); n++) {
        text.append('(').append(name).append(' ').append(row(n, ' ')).append(")\n");
      }
    }

    private StringBuilder row(int n, char separator) {
      var ret = new StringBuilder().append(n);
      for (int[] column : columns.values()) {
        ret.append(separator).append(column[n]);
      }
      return ret;
    }
  }

  /** A row of a table in the premise of a rule: the name of its number, and of some columns. */
  private final class Atom {
    final Table table;
    final String number;
    final Map<List<?>, String> columns = new HashMap<>();

    Atom(Table table, String number) {
      this.table = table;
      this.number = number;
    }

    /** The atom, with {@code _}, which can be any number, for each other column of the table. */
    String text() {
      List<String> numbers = new ArrayList<>(List.of(number));
      for (var column : table.columns.keySet()) {
        numbers.add(columns.getOrDefault(column, "_"));
      }
      return row(table.name, numbers);
    }
  }

  /**
   * A rule, which fills a table of the result. Its premise has an atom for each row that it speaks
   * of: what a variable of the FROM clause is, and what a foreign key sends such a row to. It is
   * written once all rules are made, since only then every column that they use is known.
   */
  private final class Rule {
    final String name;
    final Block block;

    /** What the premise begins with. */
    final List<String> premise = new ArrayList<>();

    private final List<Atom> atoms = new ArrayList<>();
    private final List<String> equations = new ArrayList<>();

    /** The numbers that go into the table where the premise holds. */
    final List<String> head;

    /** The atom of each row, by the term of the query that the row is. */
    private final Map<Term<Ty, En1, Sym, Fk1, Att1, String, String>, Atom> atomOf = new HashMap<>();

    private int variables;

    Rule(String name, Block block) {
      this.name = name;
      this.block = block;
      head = new ArrayList<>(block.names.values());
      variables = head.size();
    }

    String declaration() {
      return "(function " + name + " (" + "i64 ".repeat(head.size()).trim() + ") Unit :no-merge)";
    }

    String text() {
      List<String> all = new ArrayList<>(premise);
      atoms.forEach(atom -> all.add(atom.text()));
      all.addAll(equations);
      var action = "(set " + row(name, head) + " ())";
      return all.isEmpty() ? action : "(rule (" + String.join(" ", all) + ") (" + action + "))";
    }

    void equal(String left, String right) {
      equations.add("(= " + left + " " + right + ")");
    }

    private Atom add(Table table, String number) {
      var ret = new Atom(table, number);
      atoms.add(ret);
      return ret;
    }

    /** The atom of what a variable, or a path of foreign keys from one, is. */
    Atom atom(Term<Ty, En1, Sym, Fk1, Att1, String, String> term) {
      var ret = atomOf.get(term);
      if (ret == null) {
        var sort =
            term.fk() == null
                ? block.sort(term.gen() == null ? term.sk() : term.gen())
                : Chc.<En1, Ty>inLeft(Q.src.fks.get(term.fk()).second);
        ret = add(table(sort), number(term));
        atomOf.put(term, ret);
      }
      return ret;
    }

    /** The name of the number of what a variable, or a path of foreign keys from one, is. */
    String number(Term<Ty, En1, Sym, Fk1, Att1, String, String> term) {
      if (term.fk() == null) {
        return block.names.get(term.gen() == null ? term.sk() : term.gen());
      }
      var atom = atom(term.arg);
      var to = table(Chc.inLeft(Q.src.fks.get(term.fk()).second)).numbers;
      List<?> what = List.of("foreign key", term.fk());
      atom.table.add(what, x -> to.get(I.algebra().fk(term.fk(), x.l)));
      return column(atom, what, term);
    }

    private String column(Atom atom, List<?> what, Object named) {
      return atom.columns.computeIfAbsent(what, w -> Names.variable(variables++, named));
    }

    /**
     * A side of a condition, or the value of an attribute: the name of its number, or the number
     * itself, and null where egglog cannot have it, because it is computed from the values of two
     * rows.
     */
    String term(Term<Ty, En1, Sym, Fk1, Att1, String, String> term) {
      if (term.gen() != null || term.fk() != null) {
        return number(term);
      } else if (term.att() != null) {
        var atom = atom(term.arg);
        var type = Q.src.atts.get(term.att()).second;
        List<?> what = List.of("attribute", term.att());
        atom.table.add(what, x -> values.number(type, I.algebra().att(term.att(), x.l)));
        return column(atom, what, term);
      } else if (term.sk() != null) {
        return value(atom(term), term);
      }
      var variables = variables(term);
      if (variables.isEmpty()) {
        return String.valueOf(EgglogEval.this.number(block.from, term));
      }
      return variables.size() == 1 ? computed(term, variables.iterator().next()) : null;
    }

    /** The name of the number of the value that an element of a type is. */
    private String value(Atom atom, Object named) {
      List<?> what = List.of("value");
      atom.table.add(what, x -> values.number(atom.table.sort.r, I.algebra().intoY(x.r)));
      return column(atom, what, named);
    }

    /** The name of the number of the element of a type that a term is, or null. */
    String element(Chc<En1, Ty> type, Term<Ty, En1, Sym, Fk1, Att1, String, String> term) {
      if (term.sk() != null) {
        return number(term);
      }
      var value = term(term);
      if (value == null) {
        return null;
      }
      var element = add(table(type), Names.variable(variables++, term));
      equal(value(element, term), value);
      return element.number;
    }

    /** The name of the number of the value that CQL computes for a term over one variable. */
    private String computed(Term<Ty, En1, Sym, Fk1, Att1, String, String> term, String v) {
      var atom = atom(block.variable(v));
      var type = block.from.type(term).l;
      List<?> what = List.of("value", term, v);
      atom.table.add(
          what,
          x ->
              values.number(
                  type,
                  I.algebra().intoY(EvalAlgebra.trans1x(block.only(v, x), term, I, block.from))));
      return column(atom, what, term);
    }

    /** The name of what is 1 where I proves a condition on one variable, and otherwise 0. */
    String proved(
        Pair<
                Term<Ty, En1, Sym, Fk1, Att1, String, String>,
                Term<Ty, En1, Sym, Fk1, Att1, String, String>>
            eq,
        String v) {
      var atom = atom(block.variable(v));
      List<?> what = List.of("condition", eq, v);
      atom.table.add(what, x -> block.proves(eq, block.only(v, x)) ? 1 : 0);
      return column(atom, what, eq.first + " = " + eq.second);
    }
  }

  /**
   * The rows that a FROM and a WHERE clause give an entity of the target: a table of egglog's, and
   * what CQL makes of the numbers in it.
   */
  private final class Block {
    final En2 en;
    final String name;
    final Frozen<Ty, En1, Sym, Fk1, Att1> from;

    /** For each variable its name in the rules, in the order of the columns. */
    final Map<String, String> names = new LinkedHashMap<>();

    /** The WHERE clause, by its text, so that the same query is the same program in every run. */
    final List<
            Pair<
                Term<Ty, En1, Sym, Fk1, Att1, String, String>,
                Term<Ty, En1, Sym, Fk1, Att1, String, String>>>
        where;

    /** The conditions that egglog is not given, which CQL checks. */
    final List<
            Pair<
                Term<Ty, En1, Sym, Fk1, Att1, String, String>,
                Term<Ty, En1, Sym, Fk1, Att1, String, String>>>
        left = new ArrayList<>();

    /** The order in which the rows have the variables, which is that of CQL's own joins. */
    final List<String> order;

    final List<Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>>> rows =
        new ArrayList<>();

    Block(En2 en, Frozen<Ty, En1, Sym, Fk1, Att1> from) {
      this.en = en;
      this.from = from;
      order = from.orderInRows();
      name = "Q" + entities.size() + Names.kept(en);
      for (var v : from.order) {
        names.put(v, Names.variable(names.size(), v));
      }
      where = new ArrayList<>(from.eqsAsIterable());
      where.sort(Comparator.comparing(eq -> eq.first + " = " + eq.second));
      for (var eq : where) {
        for (var side : List.of(eq.first, eq.second)) {
          if (variables(side).isEmpty()) {
            number(from, side);
          }
        }
      }
    }

    Term<Ty, En1, Sym, Fk1, Att1, String, String> variable(String v) {
      return from.gens.containsKey(v) ? Term.Gen(v) : Term.Sk(v);
    }

    Chc<En1, Ty> sort(String v) {
      return from.gens.containsKey(v) ? Chc.inLeft(from.gens.get(v)) : Chc.inRight(from.sks.get(v));
    }

    /** A row of one variable. */
    Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>> only(
        String v, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>> x) {
      return new Row<>(new Row<>(en), v, x, en, sort(v));
    }

    /**
     * Makes the rows from the numbers that egglog wrote, and sorts them by what the first variable
     * of the FROM clause is, then the second, and so on, which is the order in which CQL's own
     * joins find them without {@code eval_reorder_joins}.
     */
    void read(Path file) throws IOException {
      int[] places = names.keySet().stream().mapToInt(from.order::indexOf).toArray();
      var found = Sexp.numbers(file, name, places);
      found.sort(Arrays::compare);
      var ranges = from.order.stream().map(v -> table(sort(v))).toList();
      for (int[] numbers : found) {
        Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>> row = new Row<>(en);
        for (int i = numbers.length - 1; i >= 0; i--) {
          var range = ranges.get(i);
          row = new Row<>(row, from.order.get(i), range.elements.get(numbers[i]), en, range.sort);
        }
        if (holds(row)) {
          rows.add(row);
        }
      }
    }

    /** Whether the conditions that egglog was not given hold of a row. */
    boolean holds(Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>> row) {
      return left.stream().allMatch(eq -> proves(eq, row));
    }

    boolean proves(
        Pair<
                Term<Ty, En1, Sym, Fk1, Att1, String, String>,
                Term<Ty, En1, Sym, Fk1, Att1, String, String>>
            eq,
        Row<En2, Chc<X, Term<Ty, En1, Sym, Fk1, Att1, Gen, Sk>>, Chc<En1, Ty>> row) {
      return I.dp()
          .eq(
              null,
              EvalAlgebra.trans1x(row, eq.first, I, from),
              EvalAlgebra.trans1x(row, eq.second, I, from));
    }
  }

  /**
   * Numbers the values of I, two by one number if and only if I proves them equal. I is asked only
   * where that is open: about the values that the equations without variables lead to one term
   * ({@link #canonical}), such as the equations that I has between its labelled nulls, and about
   * all the values of a type that an equation with variables bears on. The others are equal only if
   * they are one term.
   */
  private final class Values {
    private final Map<Term<Ty, Void, Sym, Void, Void, Void, Y>, Integer> numbers = new HashMap<>();

    /** The equations without variables, solved: each term leads to one that is equal to it. */
    private final Map<
            Term<Ty, Void, Sym, Void, Void, Void, Y>, Term<Ty, Void, Sym, Void, Void, Void, Y>>
        equal = new HashMap<>();

    /** Values that differ, by the term that the equations without variables lead them to. */
    private final Map<
            Term<Ty, Void, Sym, Void, Void, Void, Y>,
            List<Term<Ty, Void, Sym, Void, Void, Void, Y>>>
        alike = new HashMap<>();

    /** Values that differ, for each type that an equation with variables bears on. */
    private final Map<Ty, List<Term<Ty, Void, Sym, Void, Void, Void, Y>>> asked = new HashMap<>();

    private int size = 0;

    Values() {
      var typeSide = I.schema().typeSide;
      List<Pair<Term<Ty, Void, Sym, Void, Void, Void, Y>, Term<Ty, Void, Sym, Void, Void, Void, Y>>>
          equations = new ArrayList<>(I.algebra().talg().eqsNoDefns());
      for (var eq : typeSide.eqs) {
        if (eq.first.isEmpty()) {
          equations.add(new Pair<>(eq.second.convert(), eq.third.convert()));
        } else {
          asked.put(typeSide.type(eq.first, eq.second), new ArrayList<>());
        }
      }
      for (boolean more = !asked.isEmpty(); more; ) {
        more = false;
        for (var f : typeSide.syms.values()) {
          if (!asked.containsKey(f.second) && f.first.stream().anyMatch(asked::containsKey)) {
            asked.put(f.second, new ArrayList<>());
            more = true;
          }
        }
      }
      for (boolean more = true; more; ) {
        more = false;
        for (var eq : equations) {
          var l = canonical(eq.first);
          var r = canonical(eq.second);
          if (l != r) {
            // to the smaller one, or n = s(n) would have no end
            equal.put(size(l) < size(r) ? r : l, size(l) < size(r) ? l : r);
            more = true;
          }
        }
      }
    }

    private Term<Ty, Void, Sym, Void, Void, Void, Y> canonical(
        Term<Ty, Void, Sym, Void, Void, Void, Y> term) {
      var ret = term;
      if (term.sym() != null && !term.args.isEmpty()) {
        ret = Term.Sym(term.sym(), term.args.stream().map(this::canonical).toList());
      }
      var to = ret;
      while (equal.containsKey(to)) {
        to = equal.get(to);
      }
      while (equal.containsKey(ret)) {
        ret = equal.put(ret, to);
      }
      return to;
    }

    private int size(Term<Ty, Void, Sym, Void, Void, Void, Y> term) {
      return term.sym() == null ? 1 : 1 + term.args.stream().mapToInt(this::size).sum();
    }

    int number(Ty type, Term<Ty, Void, Sym, Void, Void, Void, Y> value) {
      var term = I.schema().typeSide.js.reduce(value);
      var number = numbers.get(term);
      if (number == null) {
        number = find(type, term);
        numbers.put(term, number);
      }
      return number;
    }

    /** The number of a value that is equal to this one, or a new number. */
    private int find(Ty type, Term<Ty, Void, Sym, Void, Void, Void, Y> term) {
      var others = asked.get(type);
      if (others == null && !equal.isEmpty()) {
        others = alike.computeIfAbsent(canonical(term), t -> new ArrayList<>());
      }
      if (others != null) {
        for (var other : others) {
          if (I.dp().eq(null, I.reprT(term), I.reprT(other))) {
            return numbers.get(other);
          }
        }
        others.add(term);
      }
      return size++;
    }
  }
}
