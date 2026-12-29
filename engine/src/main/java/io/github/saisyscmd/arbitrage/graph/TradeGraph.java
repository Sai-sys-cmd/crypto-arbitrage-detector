package io.github.saisyscmd.arbitrage.graph;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

public record TradeGraph(List<Edge> edges) {

  public List<Node> nodes() {
    return edges.stream().flatMap(edge -> Stream.of(edge.from(), edge.to())).distinct().toList();
  }

  public Optional<Edge> find(Node from, Node to) {
    return edges.stream()
        .filter(edge -> edge.from().equals(from) && edge.to().equals(to))
        .findFirst();
  }
}
