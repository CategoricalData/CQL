package catdata.provers;

import catdata.Chc;
import catdata.Pair;
import catdata.Util;
import catdata.cql.Algebra;
import catdata.cql.Collage;
import catdata.cql.Collage.CCollage;
import catdata.cql.CqlOptions;
import catdata.cql.DP;
import catdata.cql.Head;
import catdata.cql.Instance;
import catdata.cql.Mapping;
import catdata.cql.Term;
import catdata.cql.exp.Att;
import catdata.cql.exp.Fk;
import catdata.cql.exp.Sym;
import catdata.provers.EgglogProver.FactWriter;
import catdata.provers.EgglogProver.Model;
import catdata.provers.EgglogProver.Program;
import catdata.provers.EgglogProver.Session;
import catdata.provers.EgglogProver.Sexp;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * The sigma of an instance I along a mapping F, which is the left Kan extension of I along F,
 * computed by egglog as the completion of the cograph of F (Meyers, Spivak and Wisnesky, Fast left
 * Kan extensions using the chase, definition 30 and lemma 11).
 *
 * <p><b>Cograph.</b> For F from a schema C to a schema D, the cograph has all of C and of D, a
 * function from each entity c of C to F(c), and for each foreign key and attribute of C an equation
 * which says that those functions agree with F ({@link Mapping#collage}). I generates an instance
 * on it, whose part on C is I and whose part on D is the sigma.
 *
 * <p><b>Program.</b> egglog is given D as {@link EgglogProver} writes any theory. Of C it is given
 * the functions alone: the rows of I are known, so a row of c is a number, and {@code (A0_c 17)} is
 * its image in F(c). Each equation of the cograph is then a fact for each row, such as {@code
 * (union (F2_g (A0_c 17)) (A1_d 4))} for a foreign key from c to d that F takes to g and that sends
 * row 17 to row 4. egglog reads the facts from files, so the commands are few whatever the size of
 * I.
 *
 * <p>The equations of the type side are left out. They make no two rows equal, since a schema has
 * no function from a type to an entity, and with them egglog can go on without end where the sigma
 * is finite; without them it ends if and only if the sigma is finite. Which values are equal is
 * settled afterwards, as {@link EgglogAlgebra} says.
 *
 * <p><b>Result.</b> The number of the row that each image is comes back as a table for each entity
 * of C. So the sigma has the generators and the labelled nulls of I, as CQL's own has, and its rows
 * are shown by terms over them.
 */
public final class EgglogSigma<Gen, Sk> extends EgglogAlgebra<Gen, Sk> {

  /** The row that each generator is. */
  private final Map<Gen, Integer> rowOf = new HashMap<>();

  /** The value that each labelled null of I is. */
  private final Map<Sk, Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>>>
      nulls = new HashMap<>();

  /** For each entity, its rows as terms over the generators. */
  private final Map<String, List<Term<Void, String, Void, Fk, Void, Gen, Void>>> terms =
      new HashMap<>();

  private final Function<Gen, Object> printGen;
  private final BiFunction<String, Sk, Object> printSk;

  private <X, Y> EgglogSigma(
      Cograph<Gen, Sk, X, Y> cograph,
      Model model,
      CqlOptions ops,
      Function<Gen, Object> printGen,
      BiFunction<String, Sk, Object> printSk) {
    super("Egglog-sigma", model, ops, cograph::labelledNull);
    this.printGen = printGen;
    this.printSk = printSk;
    for (var en : schema().ens) {
      List<Term<Void, String, Void, Fk, Void, Gen, Void>> rows = new ArrayList<>(size(en));
      for (var row : model.rows.get(Chc.<String, String>inRight(en))) {
        rows.add(cograph.term(row));
      }
      terms.put(en, rows);
    }
    var instance = cograph.I;
    instance
        .gens()
        .entrySet(
            (gen, c) -> {
              var source = cograph.sources.get(c);
              int[] images = model.cells.get(source.image());
              int row = images[source.numbers().get(instance.algebra().gen(gen))];
              rowOf.put(gen, en(cograph.F.ens.get(c)).get(row));
            });
    instance
        .sks()
        .entrySet(
            (sk, ty) -> {
              var constant = model.names.constantOf(Head.SkHead(sk));
              int row = model.cells.get(constant.constructor())[constant.number()];
              var term = model.rows.get(Chc.<String, String>inLeft(ty)).get(row);
              nulls.put(sk, valueOf(model, term, cograph::labelledNull));
            });
  }

  /**
   * Computes the sigma of an instance along a mapping with the egglog at a path. The answer is its
   * algebra and what decides its equations; egglog has ended by then.
   *
   * @param printGen how a generator of the instance is shown
   * @param printSk how a labelled null of the instance is shown
   */
  @SuppressWarnings("unchecked")
  public static <Ty, En1, Sym, Fk1, Att1, En2, Fk2, Att2, Gen, Sk, X, Y>
      Pair<
              Algebra<Ty, En2, Sym, Fk2, Att2, Gen, Sk, Integer, Chc<Sk, Pair<Integer, Att2>>>,
              DP<Ty, En2, Sym, Fk2, Att2, Gen, Sk>>
          sigma(
              String exePath,
              Mapping<Ty, En1, Sym, Fk1, Att1, En2, Fk2, Att2> F,
              Instance<Ty, En1, Sym, Fk1, Att1, Gen, Sk, X, Y> I,
              CqlOptions ops,
              Function<Gen, Object> printGen,
              BiFunction<Ty, Sk, Object> printSk) {
    Session.requireFile(exePath);
    Cograph<Gen, Sk, X, Y> cograph = Cograph.of(F, I);
    Model model;
    try (var egglog = Session.start(exePath)) {
      egglog.load(cograph.program);
      egglog.run(List.of("(run-schedule (saturate (run)))"));
      model = new Model(egglog, cograph.program.names, cograph.F.dst, cograph.numbered);
    }
    Object ret =
        new EgglogSigma<>(
            cograph, model, ops, printGen, (BiFunction<String, Sk, Object>) (Object) printSk);
    return new Pair<>(
        (Algebra<Ty, En2, Sym, Fk2, Att2, Gen, Sk, Integer, Chc<Sk, Pair<Integer, Att2>>>) ret,
        (DP<Ty, En2, Sym, Fk2, Att2, Gen, Sk>) ret);
  }

  /** The egglog program whose saturation is the sigma of an instance along a mapping. */
  public static String toEgglog(
      Mapping<?, ?, ?, ?, ?, ?, ?, ?> F, Instance<?, ?, ?, ?, ?, ?, ?, ?, ?> I) {
    return Cograph.of(F, I).program.text();
  }

  @Override
  public Integer gen(Gen gen) {
    var x = rowOf.get(gen);
    if (x == null) {
      throw new RuntimeException("The sigma has no generator " + gen + ".");
    }
    return x;
  }

  @Override
  public Term<String, Void, Sym, Void, Void, Void, Chc<Sk, Pair<Integer, Att>>> sk(Sk sk) {
    var value = nulls.get(sk);
    if (value == null) {
      throw new RuntimeException("The sigma has no labelled null " + sk + ".");
    }
    return value;
  }

  @Override
  public Term<Void, String, Void, Fk, Void, Gen, Void> repr(String en, Integer x) {
    return terms.get(en).get(en(en).indexOf(x));
  }

  @Override
  public Object printX(String en, Integer x) {
    return repr(en, x).toString(Util.voidFn(), gen -> printGen.apply(gen).toString(), false);
  }

  @Override
  public Object printY(String ty, Chc<Sk, Pair<Integer, Att>> y) {
    return y.left
        ? printSk.apply(ty, y.l)
        : printX(schema().atts.get(y.r.second).first, y.r.first) + "." + y.r.second;
  }

  /**
   * An entity of C: the rows of I in it by number, the number of each, and the egglog name of the
   * function that takes the number of a row to its image.
   */
  private record Source<X>(String en, List<X> rows, Map<X, Integer> numbers, String image) {}

  /** The program of a mapping F and an instance I, and what its names and numbers stand for. */
  private static final class Cograph<Gen, Sk, X, Y> {
    final Mapping<String, String, Sym, Fk, Att, String, Fk, Att> F;
    final Instance<String, String, Sym, Fk, Att, Gen, Sk, X, Y> I;
    final Program program;

    /** Each entity of C, and each again by the egglog name of its function. */
    final Map<String, Source<X>> sources = new HashMap<>();

    private final Map<String, Source<X>> sourceOf = new HashMap<>();

    /** The names of the functions and of the labelled nulls, whose rows are read back. */
    final List<String> numbered = new ArrayList<>();

    /** Mappings and instances have CQL's own names for types, entities and symbols. */
    @SuppressWarnings("unchecked")
    static <Gen, Sk, X, Y> Cograph<Gen, Sk, X, Y> of(
        Mapping<?, ?, ?, ?, ?, ?, ?, ?> F, Instance<?, ?, ?, ?, ?, Gen, Sk, X, Y> I) {
      return new Cograph<>(
          (Mapping<String, String, Sym, Fk, Att, String, Fk, Att>) F,
          (Instance<String, String, Sym, Fk, Att, Gen, Sk, X, Y>) I);
    }

    private Cograph(
        Mapping<String, String, Sym, Fk, Att, String, Fk, Att> F,
        Instance<String, String, Sym, Fk, Att, Gen, Sk, X, Y> I) {
      this.F = F;
      this.I = I;
      Collage<String, String, Sym, Fk, Att, Void, Void> target = new CCollage<>(F.dst.collage());
      target.eqs().removeIf(eq -> eq.ctx.values().stream().allMatch(sort -> sort.left));
      program = EgglogProver.program(target.toKB());
      for (var c : sorted(F.src.ens)) {
        declareImages(c);
      }
      I.sks().entrySet((sk, ty) -> declareConstant(Head.SkHead(sk), ty));

      var A = I.algebra();
      for (var f : sorted(F.src.fks.keySet())) {
        var from = sources.get(F.src.fks.get(f).first);
        var to = sources.get(F.src.fks.get(f).second);
        Term<String, String, Sym, Fk, Att, Void, Void> path =
            Term.Fks(F.fks.get(f).second, Term.Var("x"));
        for (var x : from.rows()) {
          union(fact -> image(fact, path, from, x), fact -> image(fact, to, A.fk(f, x)));
        }
      }
      for (var a : sorted(F.src.atts.keySet())) {
        var from = sources.get(F.src.atts.get(a).first);
        for (var x : from.rows()) {
          var value = A.att(a, x);
          // Where the value is the attribute of the row itself, I says nothing about it.
          if (!isGenerator(value, Chc.inRight(new Pair<>(x, a)))) {
            union(fact -> image(fact, F.atts.get(a).third, from, x), fact -> value(fact, value));
          }
        }
      }
      I.sks()
          .keySet(
              sk -> {
                var value = A.sk(sk);
                if (!isGenerator(value, Chc.inLeft(sk))) {
                  union(fact -> labelledNull(fact, sk), fact -> value(fact, value));
                }
              });
      for (var eq : A.talg().eqsNoDefns()) {
        union(fact -> value(fact, eq.first), fact -> value(fact, eq.second));
      }
    }

    /** By name, so that the same mapping and instance are the same program in every run. */
    private static <N> List<N> sorted(Collection<N> names) {
      List<N> ret = new ArrayList<>(names);
      ret.sort(Comparator.comparing(String::valueOf));
      return ret;
    }

    /** Numbers the rows of an entity of C, and puts the image of each into its universe in D. */
    private void declareImages(String c) {
      List<X> rows = new ArrayList<>();
      Map<X, Integer> numbers = new HashMap<>();
      for (var x : I.algebra().en(c)) {
        numbers.put(x, rows.size());
        rows.add(x);
      }
      Chc<String, String> sort = Chc.inRight(F.ens.get(c));
      var image = program.names.declareImages(c, rows, sort);
      program.lines.add("(constructor " + image + " (i64) " + program.names.sort(sort) + ")");
      for (int i = 0; i < rows.size(); i++) {
        program.add(program.names.member(image, i, sort));
      }
      var source = new Source<>(c, rows, numbers, image);
      sources.put(c, source);
      sourceOf.put(image, source);
      numbered.add(image);
    }

    private void declareConstant(Head<?, ?, ?, ?, ?, ?, ?> constant, String ty) {
      Chc<String, String> sort = Chc.inLeft(ty);
      program.lines.addAll(program.names.declareConstant(constant, sort));
      program.add(program.names.member(constant, sort));
      var constructor = program.names.constantOf(constant).constructor();
      if (constant.sk() != null && !numbered.contains(constructor)) {
        numbered.add(constructor);
      }
    }

    /** Numbers a value of a Java type the first time that a fact has it. */
    private void declareValue(Head<String, ?, ?, ?, ?, ?, ?> head) {
      if (head.obj() != null && program.names.constantOf(head) == null) {
        declareConstant(head, head.ty());
      }
    }

    /** Whether a value of I is this generator of its type algebra, and no other term. */
    private boolean isGenerator(
        Term<String, Void, Sym, Void, Void, Void, Y> value, Chc<Sk, Pair<X, Att>> generator) {
      return value.sk() != null && I.algebra().reprT_prot(value.sk()).equals(generator);
    }

    /** Adds the fact that two terms, each written by what is given, are one. */
    private void union(Consumer<FactWriter> left, Consumer<FactWriter> right) {
      var fact = new FactWriter(program.names).text("(union ");
      left.accept(fact);
      fact.text(" ");
      right.accept(fact);
      program.add(fact.text(")").fact());
    }

    /** The image of a row. */
    private void image(FactWriter fact, Source<X> source, X x) {
      fact.numbered(source.image(), source.numbers().get(x));
    }

    /** A term of D, with the image of a row for its variable. */
    private void image(
        FactWriter fact,
        Term<String, String, Sym, Fk, Att, Void, Void> term,
        Source<X> source,
        X x) {
      fact.term(
          term,
          part -> {
            if (part.isVar()) {
              image(fact, source, x);
              return true;
            }
            declareValue(part.f());
            return false;
          });
    }

    private void labelledNull(FactWriter fact, Sk sk) {
      Term<String, String, Sym, Fk, Att, Gen, Sk> term = Term.Sk(sk);
      fact.term(term);
    }

    /** A value of I. An attribute of a row is what F makes of it, at the image of the row. */
    private void value(FactWriter fact, Term<String, Void, Sym, Void, Void, Void, Y> value) {
      fact.term(
          value,
          part -> {
            if (part.f().sk() == null) {
              declareValue(part.f());
              return false;
            }
            var generator = I.algebra().reprT_prot(part.f().sk());
            if (generator.left) {
              labelledNull(fact, generator.l);
            } else {
              var a = generator.r.second;
              var source = sources.get(F.src.atts.get(a).first);
              image(fact, F.atts.get(a).third, source, generator.r.first);
            }
            return true;
          });
    }

    /** The labelled null of I that a term which egglog printed is. */
    @SuppressWarnings("unchecked")
    Sk labelledNull(Sexp term) {
      return ((Head<String, String, Sym, Fk, Att, Gen, Sk>) program.names.cql(term)).sk();
    }

    /** The term over the generators of I that a term which egglog printed for a row is. */
    @SuppressWarnings("unchecked")
    Term<Void, String, Void, Fk, Void, Gen, Void> term(Sexp row) {
      var source = sourceOf.get(row.head);
      if (source == null) {
        var head = (Head<String, String, Sym, Fk, Att, Gen, Sk>) program.names.cql(row);
        return Term.Fk(head.fk(), term(row.args.get(0)));
      }
      var x = source.rows().get(row.args.get(0).number());
      Term<String, String, Sym, Fk, Att, Gen, Sk> term = I.algebra().repr(source.en(), x).convert();
      return F.trans(term).convert();
    }
  }
}
