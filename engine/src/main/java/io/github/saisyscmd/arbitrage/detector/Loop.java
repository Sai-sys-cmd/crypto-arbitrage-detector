package io.github.saisyscmd.arbitrage.detector;

import io.github.saisyscmd.arbitrage.graph.Edge;
import io.github.saisyscmd.arbitrage.pricing.TradeRate;
import java.util.List;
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
