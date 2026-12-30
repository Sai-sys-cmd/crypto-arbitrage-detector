package io.github.saisyscmd.arbitrage.detector;

import io.github.saisyscmd.arbitrage.feed.ExchangeFeed;
import io.github.saisyscmd.arbitrage.feed.FeedProperties;
import io.github.saisyscmd.arbitrage.graph.GraphBuilder;
import io.github.saisyscmd.arbitrage.graph.TradeGraph;
import io.github.saisyscmd.arbitrage.pricing.Market;
import io.github.saisyscmd.arbitrage.pricing.PricingProperties;
import io.github.saisyscmd.arbitrage.simulator.PaperTrade;
import io.github.saisyscmd.arbitrage.simulator.PaperTrader;
import io.github.saisyscmd.arbitrage.storage.LoopStore;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnBooleanProperty("detector.enabled")
class LiveDetector {

  private static final Logger log = LoggerFactory.getLogger(LiveDetector.class);
  private static final int BOOK_DEPTH = 25;

  private final List<ExchangeFeed> feeds;
  private final List<String> symbols;
  private final GraphBuilder graphBuilder;
  private final LoopDetector detector;
  private final PaperTrader paperTrader;
  private final LoopStore store;
  private final double tradeSizeUsd;
  private List<Instant> lastUpdates = List.of();

  LiveDetector(
      List<ExchangeFeed> feeds,
      FeedProperties feedProperties,
      GraphBuilder graphBuilder,
      LoopDetector detector,
      PaperTrader paperTrader,
      LoopStore store,
      PricingProperties pricingProperties) {
    this.feeds = feeds;
    this.symbols = feedProperties.symbols();
    this.graphBuilder = graphBuilder;
    this.detector = detector;
    this.paperTrader = paperTrader;
    this.store = store;
    this.tradeSizeUsd = pricingProperties.tradeSizeUsd();
  }

  // waits for one check to finish before starting the next, so it can't fall behind
  @Scheduled(fixedDelayString = "${detector.interval}")
  void check() {

    List<Instant> updates = feeds.stream().map(ExchangeFeed::lastUpdate).toList();

    if (updates.equals(lastUpdates)) {
      return;
    }

    lastUpdates = updates;

    TradeGraph graph = graphBuilder.build(markets());
    Instant now = Instant.now();

    for (PaperTrade trade : paperTrader.finishDue(graph, now)) {
      logResult(trade);
      store.save(trade);
    }

    for (Loop loop : detector.findNew(graph, now)) {
      logLoop(loop);
      paperTrader.start(loop, now);
    }
  }

  private List<Market> markets() {

    List<Market> markets = new ArrayList<>();

    for (ExchangeFeed feed : feeds) {
      for (String symbol : symbols) {
        markets.add(new Market(feed.exchange(), symbol, feed.book(symbol).snapshot(BOOK_DEPTH)));
      }
    }

    return markets;
  }

  private void logLoop(Loop loop) {
    log.info(
        "Found {}: {} USD before fees, {} USD after",
        loop,
        dollars(loop.profitBeforeFees()),
        dollars(loop.profitAfterFees()));
  }

  private void logResult(PaperTrade trade) {

    long delay = Duration.between(trade.foundAt(), trade.finishedAt()).toMillis();

    if (trade.afterDelay().isEmpty()) {
      log.info("Couldn't fill {} after {} ms", trade.found(), delay);
      return;
    }

    Loop after = trade.afterDelay().get();

    log.info(
        "Traded {} after {} ms: {} USD became {} USD before fees, {} USD after",
        trade.found(),
        delay,
        dollars(trade.found().profitBeforeFees()),
        dollars(after.profitBeforeFees()),
        dollars(after.profitAfterFees()));
  }

  private String dollars(double profit) {
    return String.format("%.2f", profit * tradeSizeUsd);
  }
}
