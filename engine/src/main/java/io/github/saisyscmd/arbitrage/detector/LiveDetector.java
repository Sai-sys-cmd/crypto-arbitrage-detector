package io.github.saisyscmd.arbitrage.detector;

import io.github.saisyscmd.arbitrage.feed.ExchangeFeed;
import io.github.saisyscmd.arbitrage.metrics.EngineMetrics;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnBooleanProperty("detector.enabled")
class LiveDetector {

  private final List<ExchangeFeed> feeds;
  private final LoopScanner scanner;
  private final EngineMetrics metrics;

  LiveDetector(List<ExchangeFeed> feeds, LoopScanner scanner, EngineMetrics metrics) {
    this.feeds = feeds;
    this.scanner = scanner;
    this.metrics = metrics;
  }

  // waits for one check to finish before starting the next, so it can't fall behind
  @Scheduled(fixedDelayString = "${detector.interval}")
  void check() {

    Optional<Instant> oldestUpdate =
        feeds.stream()
            .map(ExchangeFeed::takeOldestUpdate)
            .flatMap(Optional::stream)
            .min(Instant::compareTo);

    if (oldestUpdate.isEmpty()) {
      return;
    }

    // counts from the update that waited the longest, so this is the worst case
    scanner.scan(Instant.now(), loop -> metrics.recordLatency(oldestUpdate.get(), Instant.now()));
  }
}
