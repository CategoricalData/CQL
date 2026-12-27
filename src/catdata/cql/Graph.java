package catdata.cql;

import java.util.Objects;

import catdata.graph.DMG;

public class Graph<N, E> implements Semantics {

  /** return size of nodes plus size of edges */
  @Override
  public int size() {
    return dmg.nodes.size() + dmg.edges.size();
  }

  public final DMG<N, E> dmg;

  public Graph(DMG<N, E> dmg) {
    this.dmg = dmg;
  }

  @Override
  public Kind kind() {
    return Kind.GRAPH;
  }

  @Override
  public int hashCode() {
    return Objects.hash(dmg);
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if ((obj == null) || (getClass() != obj.getClass())) return false;
    Graph<?, ?> other = (Graph<?, ?>) obj;
    if (!Objects.equals(dmg, other.dmg)) {
      return false;
    }
    return true;
  }

  @Override
  public String toString() {
    return dmg.toString();
  }
}
