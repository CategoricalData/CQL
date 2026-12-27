package catdata.cql.exp;

import catdata.InteriorLabel;
import catdata.LocStr;
import catdata.Pair;
import catdata.Quad;
import catdata.Raw;
import catdata.Util;
import catdata.cql.ColimitSchema;
import catdata.cql.CqlOptions;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.Kind;
import catdata.cql.Schema;
import catdata.cql.exp.SchExp.SchExpVar;
import gnu.trove.map.hash.THashMap;
import gnu.trove.set.hash.THashSet;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import org.apache.commons.collections4.list.TreeList;

public class ColimSchExpQuotient extends ColimSchExp implements Raw {

  @Override
  public <R, P, E extends Exception> R accept(P param, ColimSchExpVisitor<R, P, E> v) throws E {
    return v.visit(param, this);
  }

  @Override
  protected void allowedOptions(Set<CqlOption> set) {
    set.add(CqlOption.allow_java_eqs_unsafe);
    set.add(CqlOption.simplify_names);
    set.add(CqlOption.left_bias);
  }

  private Map<String, List<InteriorLabel<Object>>> raw = new THashMap<>(Collections.emptyMap());

  @Override
  public Map<String, List<InteriorLabel<Object>>> raw() {
    return raw;
  }

  public final TyExp ty;

  public final Map<String, SchExp> nodes;

  public final Set<Quad<String, String, String, String>> eqEn;

  public final Set<Quad<String, String, RawTerm, RawTerm>> eqTerms;

  public final Set<Pair<List<String>, List<String>>> eqTerms2;

  @Override
  public Map<String, String> options() {
    return options;
  }

  public Map<String, String> options;

  public ColimSchExpQuotient(
      TyExp ty,
      List<LocStr> nodes,
      List<Pair<Integer, Quad<String, String, String, String>>> eqEn,
      List<Pair<Integer, Quad<String, String, RawTerm, RawTerm>>> eqTerms,
      List<Pair<Integer, Pair<List<String>, List<String>>>> eqTerms2,
      List<Pair<String, String>> options) {
    this.ty = ty;
    this.nodes = new LinkedHashMap<>(nodes.size());
    this.eqEn =
        LocStr.proj2(eqEn).stream()
            .map(x -> new Quad<>(x.first, (x.second), x.third, (x.fourth)))
            .collect(Collectors.toSet());
    this.eqTerms = LocStr.proj2(eqTerms);
    this.eqTerms2 = LocStr.proj2(eqTerms2);
    this.options = Util.toMapSafely(options);
    for (var n : nodes) {
      if (this.nodes.containsKey(n.str)) {
        throw new RuntimeException(
            "In schema colimit "
                + this
                + " duplicate schema "
                + n
                + " - please create new schema variable if necessary.");
      }
      this.nodes.put(n.str, new SchExpVar(n.str));
    }

    List<InteriorLabel<Object>> f = new TreeList<>();
    for (var p : eqEn) {
      f.add(
          new InteriorLabel<>(
                  "entities",
                  p.second,
                  p.first,
                  x -> x.first + "." + x.second + " = " + x.third + "." + x.fourth)
              .conv());
    }
    raw.put("entities", f);

    f = new TreeList<>();
    for (var p : eqTerms) {
      f.add(
          new InteriorLabel<>("path eqs", p.second, p.first, x -> x.third + " = " + x.fourth)
              .conv());
    }
    raw.put("path eqs", f);

    f = new TreeList<>();
    for (var p : eqTerms2) {
      f.add(
          new InteriorLabel<>(
                  "obs eqs",
                  p.second,
                  p.first,
                  x -> Util.sep(x.first, ".") + " = " + Util.sep(x.second, "."))
              .conv());
    }
    raw.put("obs eqs", f);
  }

  @Override
  public synchronized ColimitSchema<String> eval0(CqlEnv env, boolean isC) {
    Map<String, Schema<String, String, Sym, Fk, Att>> nodes0 = new THashMap<>();
    Set<String> ens = new THashSet<>(nodes.size());
    for (var n : nodes.keySet()) {
      var w = nodes.get(n);
      var z = w.eval(env, isC);
      nodes0.put(n, z);
      ens.addAll(nodes0.get(n).ens.stream().map(x -> (n + "_" + x)).collect(Collectors.toSet()));
    }

    return new ColimitSchema<>(
        nodes.keySet(),
        ty.eval(env, isC),
        nodes0,
        eqEn,
        eqTerms,
        eqTerms2,
        new CqlOptions(options, env.defaults));
  }

  @Override
  public String toString() {
    final var sb = new StringBuilder();

    if (nodes.keySet().isEmpty() & eqEn.isEmpty() && eqTerms.isEmpty() && eqTerms2.isEmpty()) {
      return sb.append("coproduct : ").append(this.ty).toString();
    }

    if (eqEn.isEmpty() && eqTerms.isEmpty() && eqTerms2.isEmpty()) {
      return sb.append("coproduct ")
          .append(Util.sep(nodes.keySet(), " + "))
          .append(" : ")
          .append(this.ty)
          .toString();
    }
    sb.append("quotient ")
        .append(Util.sep(nodes.keySet(), " + "))
        .append(" : ")
        .append(this.ty)
        .append(" ")
        .append(" {\n");

    if (!eqEn.isEmpty()) {
      sb.append("\tentity_equations")
          .append(
              this.eqEn.stream()
                  .map(x -> x.first + "." + x.second + " = " + x.third + "." + x.fourth)
                  .collect(Collectors.joining("\n\t\t", "\n\t\t", "\n")));
    }

    if (!eqTerms2.isEmpty()) {
      sb.append("\tpath_equations")
          .append(
              this.eqTerms2.stream()
                  .map(x -> Util.sep(x.first, ".") + " = " + Util.sep(x.second, "."))
                  .collect(Collectors.joining("\n\t\t", "\n\t\t", "\n")));
    }

    if (!eqTerms.isEmpty()) {
      sb.append("\tobservation_equations")
          .append(
              this.eqTerms.stream()
                  .map(x -> "forall " + x.first + ". " + x.third + " = " + x.fourth)
                  .collect(Collectors.joining("\n\t\t", "\n\t\t", "\n")));
    }

    if (!options.isEmpty()) {
      sb.append("\toptions")
          .append(
              this.options.entrySet().stream()
                  .map(sym -> sym.getKey() + " = " + sym.getValue())
                  .collect(Collectors.joining("\n\t\t", "\n\t\t", "\n")));
    }
    return sb.append("\n}").toString();
  }

  @Override
  public Collection<Pair<String, Kind>> deps() {
    Set<Pair<String, Kind>> ret = new THashSet<>();
    ret.addAll(ty.deps());
    for (var v : nodes.values()) {
      ret.addAll(v.deps());
    }
    return ret;
  }

  @Override
  public int hashCode() {
    return Objects.hash(eqEn, eqTerms, eqTerms2, nodes, options, ty);
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if ((obj == null) || (getClass() != obj.getClass())) return false;
    var other = (ColimSchExpQuotient) obj;
    if (!Objects.equals(eqEn, other.eqEn)) {
      return false;
    }
    if (!Objects.equals(eqTerms, other.eqTerms)) {
      return false;
    }
    if (!Objects.equals(eqTerms2, other.eqTerms2)) {
      return false;
    }
    if (!Objects.equals(nodes, other.nodes)) {
      return false;
    }
    if (!Objects.equals(options, other.options)) {
      return false;
    }
    if (!Objects.equals(ty, other.ty)) {
      return false;
    }
    return true;
  }

  @Override
  public SchExp getNode(String n, CqlTyping G) {
    return nodes.get(n);
  }

  @Override
  public Set<String> type(CqlTyping G) {
    ty.type(G);
    for (var n : nodes.keySet()) {
      var w = nodes.get(n).type(G);
      if (!w.equals(ty)) {
        // throw new RuntimeException("Schema for " + n + " is on typeside " + w + " and
        // not on " + ty);
      }
    }
    return nodes.keySet();
  }

  @Override
  public Set<Pair<SchExp, SchExp>> gotos(ColimSchExp ths) {
    Set<Pair<SchExp, SchExp>> ret = new THashSet<>(nodes.size());
    var t = new SchExpColim(ths);
    for (var s : nodes.values()) {
      ret.add(new Pair<>(s, t));
    }
    return ret;
  }

  @Override
  public TyExp typeOf(CqlTyping G) {
    ty.type(G);
    for (var n : nodes.keySet()) {
      var w = nodes.get(n).type(G);
      if (!w.equals(ty)) {
        //	throw new RuntimeException("Schema for " + n + " is on typeside " + w + " and not on " +
        // ty);
      }
    }
    return ty;
  }

  @Override
  public void mapSubExps(Consumer<Exp<?>> f) {
    ty.map(f);
    for (var x : nodes.values()) {
      x.map(f);
    }
  }
}
