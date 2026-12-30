package io.github.saisyscmd.arbitrage.metrics;

import io.github.saisyscmd.arbitrage.feed.ExchangeFeed;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnBooleanProperty("detector.enabled")
class MetricsStatus {

  private static final Logger log = LoggerFactory.getLogger(MetricsStatus.class);

  private final EngineMetrics metrics;
  private final List<ExchangeFeed> feeds;
  private final long started = System.nanoTime();

  MetricsStatus(EngineMetrics metrics, List<ExchangeFeed> feeds) {
    this.metrics = metrics;
    this.feeds = feeds;
  }

  // everything is since the engine started
  @Scheduled(initialDelayString = "60s", fixedRateString = "60s")
  void logStatus() {

    double seconds = (System.nanoTime() - started) / 1e9;
    long updates = feeds.stream().mapToLong(ExchangeFeed::updateCount).sum();

    log.info(
        "{} s: {} book updates per second, {} loops, latency p50 {} ms, p99 {} ms",
        Math.round(seconds),
        Math.round(updates / seconds),
        metrics.loopCount(),
        String.format("%.1f", metrics.latencyMillis(0.5)),
        String.format("%.1f", metrics.latencyMillis(0.99)));
  }
}
