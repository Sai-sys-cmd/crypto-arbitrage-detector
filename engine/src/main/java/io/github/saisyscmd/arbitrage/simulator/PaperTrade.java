package io.github.saisyscmd.arbitrage.simulator;

import io.github.saisyscmd.arbitrage.detector.Loop;
import io.github.saisyscmd.arbitrage.features.TradeFeatures;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

// afterDelay is empty if one of the trades couldn't be filled
public record PaperTrade(
    Loop found,
    Instant foundAt,
    List<TradeFeatures> features,
    Optional<Loop> afterDelay,
    Instant finishedAt) {

  public boolean survived() {
    return afterDelay.isPresent() && afterDelay.get().profitBeforeFees() > 0;
  }
}
