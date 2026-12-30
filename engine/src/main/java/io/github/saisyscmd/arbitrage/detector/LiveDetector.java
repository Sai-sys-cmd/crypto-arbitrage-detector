package io.github.saisyscmd.arbitrage.detector;

import io.github.saisyscmd.arbitrage.feed.ExchangeFeed;
import java.time.Instant;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnBooleanProperty("detector.enabled")
class LiveDetector {

  private final List<ExchangeFeed> feeds;
  private final LoopScanner scanner;
  private List<Instant> lastUpdates = List.of();

  LiveDetector(List<ExchangeFeed> feeds, LoopScanner scanner) {
    this.feeds = feeds;
    this.scanner = scanner;
  }

  // waits for one check to finish before starting the next, so it can't fall behind
  @Scheduled(fixedDelayString = "${detector.interval}")
  void check() {

    List<Instant> updates = feeds.stream().map(ExchangeFeed::lastUpdate).toList();

    if (updates.equals(lastUpdates)) {
      return;
    }

    lastUpdates = updates;
    scanner.scan(Instant.now());
  }
}
