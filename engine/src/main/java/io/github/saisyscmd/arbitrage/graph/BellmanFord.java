package io.github.saisyscmd.arbitrage.graph;

import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class BellmanFord {

  // so rounding errors don't count as profit
  private static final double TOLERANCE = 1e-9;

  public List<Edge> findLoop(TradeGraph graph) {

    if (graph.edges().isEmpty()) {
      return List.of();
    }

    Map<Node, Double> best = new HashMap<>();
    Map<Node, Edge> cameFrom = new HashMap<>();
    Node lastImproved = null;

    for (Node node : graph.nodes()) {
      best.put(node, 0.0);
    }

    for (int round = 0; round < best.size(); round++) {
      lastImproved = null;

      for (Edge edge : graph.edges()) {
        double total = best.get(edge.from()) + edge.weight();

        if (total < best.get(edge.to()) - TOLERANCE) {
          best.put(edge.to(), total);
          cameFrom.put(edge.to(), edge);
          lastImproved = edge.to();
        }
      }

      if (lastImproved == null) {
        return List.of();
      }
    }

    return walkBack(lastImproved, cameFrom, best.size());
  }

  private List<Edge> walkBack(Node node, Map<Node, Edge> cameFrom, int steps) {

    // this node might be past the loop, so go back until we're inside it
    for (int i = 0; i < steps; i++) {
      Edge edge = cameFrom.get(node);

      // only happens if the profit is about as small as the tolerance
      if (edge == null) {
        return List.of();
      }

      node = edge.from();
    }

    LinkedList<Edge> loop = new LinkedList<>();
    Node start = node;

    do {
      Edge edge = cameFrom.get(node);
      loop.addFirst(edge);
      node = edge.from();
    } while (!node.equals(start));

    return loop;
  }
}
