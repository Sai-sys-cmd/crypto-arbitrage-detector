package io.github.saisyscmd.arbitrage.api;

import io.github.saisyscmd.arbitrage.detector.Loop;
import io.github.saisyscmd.arbitrage.scoring.Score;
import io.github.saisyscmd.arbitrage.simulator.PaperTrade;
import java.time.Instant;
import java.util.List;

// what the dashboard gets, the last four can be null
record LoopView(
    List<String> path,
    Instant foundAt,
    double profitBeforeFees,
    double profitAfterFees,
    boolean survived,
    Double delayedProfitBeforeFees,
    Double delayedProfitAfterFees,
    Double score,
    Boolean approved) {

  static LoopView of(PaperTrade trade) {

    Loop found = trade.found();

    return new LoopView(
        splitPath(found.toString()),
        trade.foundAt(),
        found.profitBeforeFees(),
        found.profitAfterFees(),
        trade.survived(),
        trade.afterDelay().map(Loop::profitBeforeFees).orElse(null),
        trade.afterDelay().map(Loop::profitAfterFees).orElse(null),
        trade.score().map(Score::score).orElse(null),
        trade.score().map(Score::approved).orElse(null));
  }

  static List<String> splitPath(String path) {
    return List.of(path.split(" -> "));
  }
}
