package io.github.saisyscmd.arbitrage.graph;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class BellmanFord {

  // so rounding errors don't count as profit
  private static final double TOLERANCE = 1e-9;

  private static final int NONE = -1;

  public List<Edge> findLoop(TradeGraph graph) {

    List<Edge> edges = graph.edges();

    if (edges.isEmpty()) {
      return List.of();
    }

    // every node gets a number, arrays are way faster than looking nodes up in a map
    Map<Node, Integer> numbers = new HashMap<>();

    for (Node node : graph.nodes()) {
      numbers.put(node, numbers.size());
    }

    int[] from = edges.stream().mapToInt(edge -> numbers.get(edge.from())).toArray();
    int[] to = edges.stream().mapToInt(edge -> numbers.get(edge.to())).toArray();
    double[] weights = edges.stream().mapToDouble(Edge::weight).toArray();

    double[] best = new double[numbers.size()];
    int[] cameFrom = new int[numbers.size()];
    int lastImproved = NONE;

    Arrays.fill(cameFrom, NONE);

    for (int round = 0; round < best.length; round++) {
      lastImproved = NONE;

      for (int i = 0; i < weights.length; i++) {
        double total = best[from[i]] + weights[i];

        if (total < best[to[i]] - TOLERANCE) {
          best[to[i]] = total;
          cameFrom[to[i]] = i;
          lastImproved = to[i];
        }
      }

      if (lastImproved == NONE) {
        return List.of();
      }
    }

    return walkBack(lastImproved, cameFrom, from, edges);
  }

  private List<Edge> walkBack(int node, int[] cameFrom, int[] from, List<Edge> edges) {

    // this node might be past the loop, so go back until we're inside it
    for (int i = 0; i < cameFrom.length; i++) {

      // only happens if the profit is about as small as the tolerance
      if (cameFrom[node] == NONE) {
        return List.of();
      }

      node = from[cameFrom[node]];
    }

    LinkedList<Edge> loop = new LinkedList<>();
    int start = node;

    do {
      loop.addFirst(edges.get(cameFrom[node]));
      node = from[cameFrom[node]];
    } while (node != start);

    return loop;
  }
}
