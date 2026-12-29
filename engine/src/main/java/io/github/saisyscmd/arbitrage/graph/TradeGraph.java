package io.github.saisyscmd.arbitrage.graph;

import java.util.List;
import java.util.stream.Stream;

public record TradeGraph(List<Edge> edges) {

  public List<Node> nodes() {
    return edges.stream().flatMap(edge -> Stream.of(edge.from(), edge.to())).distinct().toList();
  }
}
