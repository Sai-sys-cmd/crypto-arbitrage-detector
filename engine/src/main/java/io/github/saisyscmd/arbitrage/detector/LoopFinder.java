package io.github.saisyscmd.arbitrage.detector;

import io.github.saisyscmd.arbitrage.graph.BellmanFord;
import io.github.saisyscmd.arbitrage.graph.Edge;
import io.github.saisyscmd.arbitrage.graph.TradeGraph;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class LoopFinder {

  private final BellmanFord bellmanFord;

  public LoopFinder(BellmanFord bellmanFord) {
    this.bellmanFord = bellmanFord;
  }

  // bellman ford only gives one loop, so take out its trades and look again
  public List<Loop> findAll(TradeGraph graph) {

    List<Loop> loops = new ArrayList<>();
    List<Edge> edges = new ArrayList<>(graph.edges());
    List<Edge> found = bellmanFord.findLoop(graph);

    while (!found.isEmpty()) {
      Loop loop = new Loop(found);
      loops.add(loop);

      edges.removeAll(loop.trades());
      found = bellmanFord.findLoop(new TradeGraph(edges));
    }

    return loops;
  }
}
