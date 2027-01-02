package catdata.cql.exp;

import catdata.Chc;
import catdata.InteriorLabel;
import catdata.LocException;
import catdata.LocStr;
import catdata.Pair;
import catdata.Raw;
import catdata.Triple;
import catdata.Util;
import catdata.cql.Collage;
import catdata.cql.Collage.CCollage;
import catdata.cql.CqlOptions;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.Eq;
import catdata.cql.Kind;
import catdata.cql.Query;
import catdata.cql.Schema;
import catdata.cql.Term;
import catdata.cql.exp.QueryExpRaw.Block;
import catdata.cql.exp.QueryExpRaw.PreBlock;
import gnu.trove.map.hash.THashMap;
import gnu.trove.set.hash.THashSet;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

public class QueryExpRawSimple extends QueryExp implements Raw {

  @Override
  public void mapSubExps(Consumer<Exp<?>> f) {
    src.map(f);
  }

  @Override
  public int hashCode() {
    return Objects.hash(block, src);
  }

  public <R, P, E extends Exception> R accept(P params, QueryExpVisitor<R, P, E> v) throws E {
    return v.visit(params, this);
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if (obj == null || !(obj instanceof QueryExpRawSimple other)) return false;
    if (!Objects.equals(block, other.block)) {
      return false;
    }
    if (!Objects.equals(src, other.src)) {
      return false;
    }
    return true;
  }

  private final SchExp src;

  private final Optional<Block> block;

  public QueryExpRawSimple(SchExp src, Integer i, PreBlock block) {
    this.src = src;
    this.block = Optional.of(new Block(block, new LocStr(i, "Q"), block.star));
  }

  public QueryExpRawSimple(SchExp src) {
    this.src = src;
    this.block = Optional.empty();
  }

  public QueryExpRawSimple(SchExp src, Block block) {
    this.src = src;
    this.block = Optional.of(block);
  }

  @Override
  public Map<String, String> options() {
    return block.isEmpty() ? Collections.emptyMap() : block.get().options;
  }

  @Override
  public Map<String, List<InteriorLabel<Object>>> raw() {
    return block.isEmpty() ? Collections.emptyMap() : block.get().raw;
  }

  @Override
  public Pair<SchExp, SchExp> type(CqlTyping G) {
    return new Pair<>(src, new SchExpCod(this));
  }

  @Override
  public Collection<Pair<String, Kind>> deps() {
    return src.deps();
  }

  // TODO cql merge with queryexpraw
  @Override
  public Query<String, String, Sym, Fk, Att, String, Fk, Att> eval0(CqlEnv env, boolean isC) {
    var src0 = src.eval(env, isC);
    Collage<String, String, Sym, Fk, Att, Void, Void> srcCol = src0.collage();
    if (block.isEmpty()) {
      Util.anomaly();
    }
    var parsed = block.get();
    var ops = new CqlOptions(parsed.options, env.defaults);
    var entity = (String) ops.getOrDefault(CqlOption.simple_query_entity);
    var result = entity.equals(parsed.en) ? parsed : new Block(parsed, entity);

    Map<
            String,
            Triple<
                LinkedHashMap<String, Chc<String, String>>,
                Collection<Eq<String, String, Sym, Fk, Att, String, String>>,
                CqlOptions>>
        ens0 = new THashMap<>();
    Map<Att, Term<String, String, Sym, Fk, Att, String, String>> atts0 = new THashMap<>();

    Map<String, Collage<String, String, Sym, Fk, Att, String, String>> cols = new THashMap<>();

    QueryExpRaw.processBlock(result.options, env, src0, ens0, cols, result);

    Collage<String, String, Sym, Fk, Att, Void, Void> colForDst =
        new CCollage<>(src0.typeSide.collage());
    colForDst.getEns().add(entity);
    for (var p : result.atts) {
      Map<String, Chc<String, String>> s = Util.inRight(cols.get(entity).gens());
      var term =
          RawTerm.infer1x(s, p.second, p.second, null, srcCol.convert(), "", src0.typeSide.js)
              .second;
      var ty = srcCol.type(Util.map(s, Pair::new), term.convert());
      if (!ty.left) {
        throw new LocException(
            find("attributes", p),
            "In return clause for " + p.first + ", the type is " + ty.r + ", which is an entity.");
      }
      colForDst.atts().put(p.first, new Pair<>(entity, ty.l));
    }
    if (result.star) {
      for (var x : result.gens) {
        if (src0.ens.contains(x.second)) {
          for (var att : src0.attsFrom(x.second)) {
            var ty = src0.atts.get(att).second;
            colForDst.atts().put(Att.Att(entity, x.first + "_" + att), new Pair<>(entity, ty));
            atts0.put(Att.Att(entity, x.first + "_" + att), Term.Att(att, Term.Gen(x.first)));
          }
        }
      }
    }

    Schema<String, String, Sym, Fk, Att> dst0 = new Schema<>(src0.typeSide, colForDst, ops);

    for (var p : result.atts) {
      Set<String> set = new THashSet<>(result.gens.size());
      for (var z : result.gens) {
        if (src0.typeSide.tys.contains(z.second)) {
          set.add(z.first);
        }
      }
      try {
        QueryExpRaw.processAtt(src0, dst0, ens0, atts0, cols, p, set);
      } catch (RuntimeException ex) {
        ex.printStackTrace();
        throw new LocException(
            find("attributes", p), "In return clause for " + p.first + ", " + ex.getMessage());
      }
    }

    return Query.makeQuery(
        ens0, atts0, Collections.emptyMap(), Collections.emptyMap(), src0, dst0, ops);
  }

  @Override
  public String toString() {
    final var sb = new StringBuilder().append("simple : ").append(src).append(" {\n");
    List<String> temp = new LinkedList<>();

    if (!block.isEmpty()) {
      temp.add(block.get().toString2().trim());
      sb.append("\t\t").append(Util.sep(temp, "\n\n\t\t")).append("\n");
    }

    return sb.toString().trim() + "}";
  }

  @Override
  protected void allowedOptions(Set<CqlOption> set) {
    set.add(CqlOption.dont_validate_unsafe);
    set.add(CqlOption.query_remove_redundancy);
    set.add(CqlOption.require_consistency);
    set.add(CqlOption.allow_java_eqs_unsafe);
    set.add(CqlOption.simple_query_entity);
    set.addAll(CqlOptions.proverOptionNames());
  }
}
