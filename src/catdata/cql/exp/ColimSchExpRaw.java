package catdata.cql.exp;

import catdata.InteriorLabel;
import catdata.LocStr;
import catdata.Pair;
import catdata.Raw;
import catdata.Util;
import catdata.cql.ColimitSchema;
import catdata.cql.CqlOptions;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.Kind;
import catdata.cql.Mapping;
import catdata.cql.Schema;
import gnu.trove.map.hash.THashMap;
import gnu.trove.set.hash.THashSet;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import org.apache.commons.collections4.list.TreeList;

public class ColimSchExpRaw extends ColimSchExp implements Raw {

  public <R, P, E extends Exception> R accept(P param, ColimSchExpVisitor<R, P, E> v) throws E {
    return v.visit(param, this);
  }

  @Override
  public Set<Pair<SchExp, SchExp>> gotos(ColimSchExp ths) {
    Set<Pair<SchExp, SchExp>> ret = new THashSet<>();
    var t = new SchExpColim(ths);
    for (var s : nodes.values()) {
      ret.add(new Pair<>(s, t));
    }
    return ret;
  }

  private Map<String, List<InteriorLabel<Object>>> raw = new THashMap<>();

  @Override
  public Map<String, List<InteriorLabel<Object>>> raw() {
    return raw;
  }

  public final GraphExp shape;

  public final TyExp ty;

  public final Map<String, SchExp> nodes;

  public final Map<String, MapExp> edges;

  public final Map<String, String> options;

  @Override
  public Map<String, String> options() {
    return options;
  }

  @Override
  public SchExp getNode(String n, CqlTyping G) {
    return nodes.get(n);
  }

  public ColimSchExpRaw(
      GraphExp shape,
      TyExp ty,
      List<Pair<LocStr, SchExp>> nodes,
      List<Pair<LocStr, MapExp>> edges,
      List<Pair<String, String>> options) {
    this.shape = shape;
    this.ty = ty;
    this.nodes = new LinkedHashMap<>();
    for (var xx : LocStr.list2(nodes, x -> x)) {
      if (this.nodes.containsKey(xx.first)) {
        throw new RuntimeException("Duplicate node: " + xx.first);
      }
      this.nodes.put(xx.first, xx.second);
    }
    this.edges = Util.toMapSafely(LocStr.list2(edges, x -> x));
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

    f = new TreeList<>();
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
  public String toString() {
    final var sb = new StringBuilder();
    sb.append("literal " + shape + " : " + ty + " {");
    if (!nodes.isEmpty()) {
      sb.append("\n\tnodes\n\t\t");
      sb.append(Util.sep(nodes, " -> ", "\n\t\t"));
    }
    if (!edges.isEmpty()) {
      sb.append("\n\tedges\n\t\t");
      sb.append(Util.sep(edges, " -> ", "\n\t\t"));
    }
    sb.append("}");
    return sb.toString();
  }

  @Override
  public int hashCode() {
    return Objects.hash(edges, nodes, options, shape, ty);
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if ((obj == null) || (getClass() != obj.getClass())) return false;
    var other = (ColimSchExpRaw) obj;
    if (!Objects.equals(edges, other.edges)) {
      return false;
    }
    if (!Objects.equals(nodes, other.nodes)) {
      return false;
    }
    if (!Objects.equals(options, other.options)) {
      return false;
    }
    if (!Objects.equals(shape, other.shape)) {
      return false;
    }
    if (!Objects.equals(ty, other.ty)) {
      return false;
    }
    return true;
  }

  @Override
  public Collection<Pair<String, Kind>> deps() {
    Collection<Pair<String, Kind>> ret = new THashSet<>();
    for (var k : nodes.values()) {
      ret.addAll(k.deps());
    }
    for (var k : edges.values()) {
      ret.addAll(k.deps());
    }
    ret.addAll(shape.deps());
    ret.addAll(ty.deps());
    return ret;
  }

  @Override
  public synchronized ColimitSchema<String> eval0(CqlEnv env, boolean isC) {
    Map<String, Schema<String, String, Sym, Fk, Att>> nodes0 = new THashMap<>(nodes.size());
    for (var n : nodes.keySet()) {
      nodes0.put(n, nodes.get(n).eval(env, isC));
    }
    Map<String, Mapping<String, String, Sym, Fk, Att, String, Fk, Att>> edges0 =
        new THashMap<>(edges.size());
    for (var e : edges.keySet()) {
      edges0.put(e, edges.get(e).eval(env, isC));
    }
    return new ColimitSchema<>(
        nodes.keySet(),
        shape.eval(env, isC).dmg,
        ty.eval(env, isC),
        nodes0,
        edges0,
        new CqlOptions(options, env.defaults));
  }

  @Override
  public Set<String> type(CqlTyping G) {
    ty.type(G);
    return nodes.keySet();
  }

  @Override
  protected void allowedOptions(Set<CqlOption> set) {
    set.add(CqlOption.allow_java_eqs_unsafe);
    set.add(CqlOption.simplify_names);
    set.add(CqlOption.left_bias);
  }

  @Override
  public TyExp typeOf(CqlTyping G) {
    ty.type(G);
    return ty;
  }

  @Override
  public void mapSubExps(Consumer<Exp<?>> f) {
    ty.map(f);
    shape.map(f);
    for (var k : nodes.values()) {
      k.map(f);
    }
    for (var k : edges.values()) {
      k.map(f);
    }
  }
}
