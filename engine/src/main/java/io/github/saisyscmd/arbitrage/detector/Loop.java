package io.github.saisyscmd.arbitrage.detector;

import io.github.saisyscmd.arbitrage.graph.Edge;
import io.github.saisyscmd.arbitrage.graph.TradeGraph;
import io.github.saisyscmd.arbitrage.pricing.TradeRate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.ToDoubleFunction;
import java.util.stream.Collectors;

public record Loop(List<Edge> edges) {

  public List<Edge> trades() {
    return edges.stream().filter(Edge::isTrade).toList();
  }

  // 0.002 means $1000 turns into $1002
  public double profitBeforeFees() {
    return profit(TradeRate::beforeFee);
  }

  public double profitAfterFees() {
    return profit(TradeRate::afterFee);
  }

  // the same trades at the graph's prices, empty if one of them isn't possible anymore
  public Optional<Loop> repriceOn(TradeGraph graph) {

    List<Edge> repriced = new ArrayList<>();

    for (Edge edge : edges) {
      Optional<Edge> current = graph.find(edge.from(), edge.to());

      if (current.isEmpty()) {
        return Optional.empty();
      }

      repriced.add(current.get());
    }

    return Optional.of(new Loop(repriced));
  }

  @Override
  public String toString() {
    return edges.stream().map(edge -> edge.from() + " -> ").collect(Collectors.joining())
        + edges.getFirst().from();
  }

  private double profit(ToDoubleFunction<TradeRate> rate) {

    double result = 1;

    for (Edge edge : edges) {
      result *= rate.applyAsDouble(edge.rate());
    }

    return result - 1;
  }
}
