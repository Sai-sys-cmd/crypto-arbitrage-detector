package io.github.saisyscmd.arbitrage.api;

import io.github.saisyscmd.arbitrage.feed.ExchangeFeed;
import io.github.saisyscmd.arbitrage.metrics.EngineMetrics;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
class DashboardController {

  private static final int LOOP_COUNT = 50;
  private static final Duration PROFIT_WINDOW = Duration.ofDays(1);

  private final CurrentPrices prices;
  private final LoopHistory history;
  private final EngineMetrics metrics;
  private final List<ExchangeFeed> feeds;

  DashboardController(
      CurrentPrices prices, LoopHistory history, EngineMetrics metrics, List<ExchangeFeed> feeds) {
    this.prices = prices;
    this.history = history;
    this.metrics = metrics;
    this.feeds = feeds;
  }

  @GetMapping("/prices")
  List<Price> prices() {
    return prices.all();
  }

  @GetMapping("/loops")
  List<LoopView> loops() {
    return history.newest(LOOP_COUNT);
  }

  @GetMapping("/profit")
  List<ProfitPoint> profit() {
    return history.profitSince(Instant.now().minus(PROFIT_WINDOW));
  }

  @GetMapping("/stats")
  EngineStats stats() {
    return new EngineStats(
        metrics.loopCount(),
        metrics.updatesPerSecond(),
        metrics.latencyMillis(0.5),
        metrics.latencyMillis(0.99),
        feeds.stream().mapToInt(ExchangeFeed::loadedBookCount).sum(),
        feeds.stream().mapToInt(ExchangeFeed::bookCount).sum());
  }
}
