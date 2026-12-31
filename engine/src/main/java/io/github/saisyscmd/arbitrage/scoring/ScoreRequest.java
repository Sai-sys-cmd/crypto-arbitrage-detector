package io.github.saisyscmd.arbitrage.scoring;

import io.github.saisyscmd.arbitrage.detector.Loop;
import io.github.saisyscmd.arbitrage.features.TradeFeatures;
import io.github.saisyscmd.arbitrage.graph.Edge;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.PropertyNamingStrategies.SnakeCaseStrategy;
import tools.jackson.databind.annotation.JsonNaming;

// has to match the Loop class in model/arbitrage_model/scorer.py
@JsonNaming(SnakeCaseStrategy.class)
record ScoreRequest(double profitBeforeFees, List<Trade> trades) {

  static ScoreRequest of(Loop loop, List<TradeFeatures> features) {

    List<Edge> edges = loop.trades();
    List<Trade> trades = new ArrayList<>();

    for (int i = 0; i < edges.size(); i++) {
      trades.add(Trade.of(edges.get(i).from().exchange(), features.get(i)));
    }

    return new ScoreRequest(loop.profitBeforeFees(), trades);
  }

  @JsonNaming(SnakeCaseStrategy.class)
  record Trade(
      String exchange,
      double bestLevelUsd,
      double depthUsd,
      double imbalance,
      double spread,
      Double volatility,
      long priceAgeMs,
      double recentMove) {

    static Trade of(String exchange, TradeFeatures features) {
      return new Trade(
          exchange,
          features.bestLevelUsd(),
          features.depthUsd(),
          features.imbalance(),
          features.spread(),
          features.volatility().orElse(null),
          features.priceAgeMillis(),
          features.recentMove());
    }
  }
}
