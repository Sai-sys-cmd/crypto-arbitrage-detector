package io.github.saisyscmd.arbitrage.simulator;

import io.github.saisyscmd.arbitrage.detector.Loop;
import io.github.saisyscmd.arbitrage.features.TradeFeatures;
import io.github.saisyscmd.arbitrage.scoring.Score;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

// score is empty if the model didn't answer in time, afterDelay if a trade couldn't be filled
public record PaperTrade(
    Loop found,
    Instant foundAt,
    List<TradeFeatures> features,
    Optional<Score> score,
    Optional<Loop> afterDelay,
    Instant finishedAt,
    List<DelayedLoop> otherDelays) {

  public boolean survived() {
    return afterDelay.isPresent() && afterDelay.get().profitBeforeFees() > 0;
  }
}
