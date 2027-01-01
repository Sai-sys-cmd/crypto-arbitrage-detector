package io.github.saisyscmd.arbitrage.api;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;

// every open dashboard keeps asking for this, so the database only adds it up once in a while
@Component
class RecentProfit {

  private static final Duration WINDOW = Duration.ofDays(1);
  private static final Duration REUSE_FOR = Duration.ofSeconds(5);

  private final LoopHistory history;
  private List<ProfitPoint> points;
  private Instant loadedAt = Instant.MIN;

  RecentProfit(LoopHistory history) {
    this.history = history;
  }

  synchronized List<ProfitPoint> points() {

    Instant now = Instant.now();

    if (loadedAt.isBefore(now.minus(REUSE_FOR))) {
      points = history.profitSince(now.minus(WINDOW));
      loadedAt = now;
    }

    return points;
  }
}
