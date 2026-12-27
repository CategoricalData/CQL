package catdata.cql.exp;

import catdata.Chc;
import catdata.InteriorLabel;
import catdata.LocStr;
import catdata.Pair;
import catdata.Raw;
import catdata.Util;
import catdata.cql.CqlOptions;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.Instance;
import catdata.cql.Kind;
import catdata.cql.Transform;
import catdata.cql.fdm.ColimitInstance;
import catdata.graph.DMG;
import gnu.trove.map.hash.THashMap;
import gnu.trove.set.hash.THashSet;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import org.apache.commons.collections4.list.TreeList;

public class InstExpColim<Gen, Sk, X, Y>
    extends InstExp<
        Pair<String, Gen>, Pair<String, Sk>, Integer, Chc<Pair<String, Sk>, Pair<Integer, Att>>>
    implements Raw {

  @Override
  public void mapSubExps(Consumer<Exp<?>> f) {
    schema.map(f);
    shape.map(f);
    for (var x : nodes.values()) {
      x.map(f);
    }
    for (var x : edges.values()) {
      x.map(f);
    }
  }

  public <R, P, E extends Exception> R accept(P param, InstExpVisitor<R, P, E> v) throws E {
    return v.visit(param, this);
  }

  private Map<String, List<InteriorLabel<Object>>> raw = new THashMap<>(Collections.emptyMap());

  @SuppressWarnings("unchecked")
  @Override
  public Collection<InstExp<?, ?, ?, ?>> direct(CqlTyping G) {
    return (Collection<InstExp<?, ?, ?, ?>>) ((Object) nodes.values());
  }

  @Override
  public Map<String, List<InteriorLabel<Object>>> raw() {
    return raw;
  }

  public final SchExp schema;

  public final GraphExp shape;

  public final Map<String, InstExp<Gen, Sk, X, Y>> nodes;
  public final Map<String, TransExp<Gen, Sk, Gen, Sk, X, Y, X, Y>> edges;

  public final Map<String, String> options;

  @Override
  public Map<String, String> options() {
    return options;
  }

  public InstExpColim(
      GraphExp shape,
      SchExp schema,
      List<Pair<LocStr, InstExp<Gen, Sk, X, Y>>> nodes,
      List<Pair<LocStr, TransExp<Gen, Sk, Gen, Sk, X, Y, X, Y>>> edges,
      List<Pair<String, String>> options) {
    this.schema = schema;
    this.shape = shape;
    this.nodes = Util.toMapSafely(LocStr.list2(nodes));
    this.edges = Util.toMapSafely(LocStr.list2(edges));
    this.options = Util.toMapSafely(options);

    List<InteriorLabel<Object>> f = new TreeList<>();
    for (var p : nodes) {
      f.add(
          new InteriorLabel<>(
                  "nodes",
                  new Pair<>(p.first.str, p.second),
                  p.first.loc,
                  x -> x.first + " -> " + x.second)
              .conv());
    }
    raw.put("nodes", f);

    f = new LinkedList<>();
    for (var p : edges) {
      f.add(
          new InteriorLabel<>(
                  "edges",
                  new Pair<>(p.first.str, p.second),
                  p.first.loc,
                  x -> x.first + " -> " + x.second)
              .conv());
    }
    raw.put("edges", f);
  }

  @Override
  public int hashCode() {
    return Objects.hash(edges, nodes, options, schema, shape);
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if ((obj == null) || (getClass() != obj.getClass())) return false;
    InstExpColim<?, ?, ?, ?> other = (InstExpColim<?, ?, ?, ?>) obj;
    if (!Objects.equals(edges, other.edges)) {
      return false;
    }
    if (!Objects.equals(nodes, other.nodes)) {
      return false;
    }
    if (!Objects.equals(options, other.options)) {
      return false;
    }
    if (!Objects.equals(schema, other.schema)) {
      return false;
    }
    if (!Objects.equals(shape, other.shape)) {
      return false;
    }
    return true;
  }

  @Override
  public String toString() {
    var sb =
        new StringBuilder()
            .append("colimit ")
            .append(shape)
            .append(" ")
            .append(schema)
            .append(" {");
    if (!nodes.isEmpty()) {
      sb.append("\n\tnodes\n\t\t")
          .append(Util.sep(nodes, " -> ", "\n\t\t"))
          .append("\n\tedges\n\t\t")
          .append(Util.sep(edges, " -> ", "\n\t\t"));
    }
    return sb.append("}").toString();
  }

  @Override
  public synchronized Instance<
          String,
          String,
          Sym,
          Fk,
          Att,
          Pair<String, Gen>,
          Pair<String, Sk>,
          Integer,
          Chc<Pair<String, Sk>, Pair<Integer, Att>>>
      eval0(CqlEnv env, boolean isC) {
    Map<String, Instance<String, String, Sym, Fk, Att, Gen, Sk, X, Y>> nodes0 = Util.mk();
    Map<String, Transform<String, String, Sym, Fk, Att, Gen, Sk, Gen, Sk, X, Y, X, Y>> edges0 =
        Util.mk();

    for (var n : nodes.keySet()) {
      nodes0.put(n, nodes.get(n).eval(env, isC));
    }
    for (var e : edges.keySet()) {
      edges0.put(e, edges.get(e).eval(env, isC));
    }

    if (isC) {
      throw new IgnoreException();
    }

    return new ColimitInstance<>(
        schema.eval(env, false),
        shape.eval(env, false).dmg,
        nodes0,
        edges0,
        new CqlOptions(options, env.defaults));
  }

  @Override
  public SchExp type(CqlTyping G) {
    for (var n : nodes.keySet()) {
      if (!G.eq(nodes.get(n).type(G), schema)) {
        throw new RuntimeException(
            "The instance for "
                + n
                + " has schema "
                + nodes.get(n).type(G)
                + ", not "
                + schema
                + " as expected");
      }
    }
    if (!(Boolean) new CqlOptions(options, G.prog.options).getOrDefault(CqlOption.static_typing)) {
      return schema;
    }

    var g = shape.resolve(G.prog).dmg;

    for (var e : g.edges.keySet()) {
      var reqdSrc = nodes.get(g.edges.get(e).first);
      var reqdDst = nodes.get(g.edges.get(e).second);

      InstExp<Gen, Sk, X, Y> givenSrc = edges.get(e).type(G).first;
	  InstExp<Gen, Sk, X, Y> givenDst = edges.get(e).type(G).second;

      if (!reqdSrc.equals(givenSrc)) {
        throw new RuntimeException(
            "On " + e + ", its source is " + givenSrc + " but should be " + reqdSrc);
      } else if (!reqdDst.equals(givenDst)) {
        throw new RuntimeException(
            "On " + e + ", its target is " + givenDst + " but should be " + reqdDst);
      }
    }

    return schema;
  }

  @Override
  public Collection<Pair<String, Kind>> deps() {
    Collection<Pair<String, Kind>> ret = new THashSet<>();
    ret.addAll(schema.deps());
    ret.addAll(shape.deps());
    for (var p : nodes.values()) {
      ret.addAll(p.deps());
    }
    for (var p : edges.values()) {
      ret.addAll(p.deps());
    }
    return ret;
  }

  @Override
  protected void allowedOptions(Set<CqlOption> set) {
    set.add(CqlOption.require_consistency);
    set.add(CqlOption.allow_java_eqs_unsafe);
    set.addAll(CqlOptions.proverOptionNames());
  }
}
