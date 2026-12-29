package io.github.saisyscmd.arbitrage.simulator;

import io.github.saisyscmd.arbitrage.detector.Loop;
import java.time.Instant;
import java.util.Optional;

// afterDelay is empty if one of the trades couldn't be filled
public record PaperTrade(
    Loop found, Instant foundAt, Optional<Loop> afterDelay, Instant finishedAt) {

  public boolean survived() {
    return afterDelay.isPresent() && afterDelay.get().profitBeforeFees() > 0;
  }
}
