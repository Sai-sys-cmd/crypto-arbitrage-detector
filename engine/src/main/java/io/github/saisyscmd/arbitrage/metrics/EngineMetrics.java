package io.github.saisyscmd.arbitrage.metrics;

import io.github.saisyscmd.arbitrage.feed.ExchangeFeed;
import io.micrometer.core.instrument.FunctionCounter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.distribution.ValueAtPercentile;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;

@Component
public class EngineMetrics {

  private final Timer latency;
  private final List<ExchangeFeed> feeds;
  private final long started = System.nanoTime();

  public EngineMetrics(MeterRegistry registry, List<ExchangeFeed> feeds) {

    this.feeds = feeds;

    // the default only remembers the last few minutes
    latency =
        Timer.builder("signal.latency")
            .description("from an update arriving to a loop being found")
            .publishPercentiles(0.5, 0.99)
            .percentilePrecision(3)
            .distributionStatisticExpiry(Duration.ofDays(1))
            .register(registry);

    for (ExchangeFeed feed : feeds) {
      FunctionCounter.builder("book.updates", feed, ExchangeFeed::updateCount)
          .tag("exchange", feed.exchange())
          .register(registry);
    }
  }

  public void recordLatency(Instant updateArrived, Instant loopFound) {
    latency.record(Duration.between(updateArrived, loopFound));
  }

  public long loopCount() {
    return latency.count();
  }

  public long updatesPerSecond() {

    double seconds = (System.nanoTime() - started) / 1e9;
    long updates = feeds.stream().mapToLong(ExchangeFeed::updateCount).sum();

    return Math.round(updates / seconds);
  }

  public double latencyMillis(double percentile) {

    for (ValueAtPercentile value : latency.takeSnapshot().percentileValues()) {
      if (value.percentile() == percentile) {
        return value.value(TimeUnit.MILLISECONDS);
      }
    }

    throw new IllegalArgumentException("not measuring percentile " + percentile);
  }
}
