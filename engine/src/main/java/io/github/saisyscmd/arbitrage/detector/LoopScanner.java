package io.github.saisyscmd.arbitrage.detector;

import io.github.saisyscmd.arbitrage.features.FeatureBuilder;
import io.github.saisyscmd.arbitrage.features.MarketHistory;
import io.github.saisyscmd.arbitrage.features.TradeFeatures;
import io.github.saisyscmd.arbitrage.feed.ExchangeFeed;
import io.github.saisyscmd.arbitrage.feed.FeedProperties;
import io.github.saisyscmd.arbitrage.graph.GraphBuilder;
import io.github.saisyscmd.arbitrage.graph.TradeGraph;
import io.github.saisyscmd.arbitrage.pricing.Market;
import io.github.saisyscmd.arbitrage.pricing.PricingProperties;
import io.github.saisyscmd.arbitrage.scoring.LoopScorer;
import io.github.saisyscmd.arbitrage.simulator.PaperTrade;
import io.github.saisyscmd.arbitrage.simulator.PaperTrader;
import io.github.saisyscmd.arbitrage.storage.LoopStore;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class LoopScanner {

  private static final Logger log = LoggerFactory.getLogger(LoopScanner.class);
  private static final int BOOK_DEPTH = 25;

  private final List<ExchangeFeed> feeds;
  private final List<String> symbols;
  private final GraphBuilder graphBuilder;
  private final LoopDetector detector;
  private final MarketHistory history;
  private final FeatureBuilder featureBuilder;
  private final LoopScorer scorer;
  private final PaperTrader paperTrader;
  private final LoopStore store;
  private final ApplicationEventPublisher events;
  private final double tradeSizeUsd;

  public LoopScanner(
      List<ExchangeFeed> feeds,
      FeedProperties feedProperties,
      GraphBuilder graphBuilder,
      LoopDetector detector,
      MarketHistory history,
      FeatureBuilder featureBuilder,
      LoopScorer scorer,
      PaperTrader paperTrader,
      LoopStore store,
      ApplicationEventPublisher events,
      PricingProperties pricingProperties) {
    this.feeds = feeds;
    this.symbols = feedProperties.symbols();
    this.graphBuilder = graphBuilder;
    this.detector = detector;
    this.history = history;
    this.featureBuilder = featureBuilder;
    this.scorer = scorer;
    this.paperTrader = paperTrader;
    this.store = store;
    this.events = events;
    this.tradeSizeUsd = pricingProperties.tradeSizeUsd();
  }

  // takes the time as an input so a replay can use the recorded time
  public void scan(Instant now, Consumer<Loop> onFound) {

    List<Market> markets = markets();
    TradeGraph graph = graphBuilder.build(markets);
    history.add(markets, now);

    // before the slow database part
    for (Loop loop : detector.findNew(graph, now)) {
      onFound.accept(loop);
      logLoop(loop);

      List<TradeFeatures> features = featureBuilder.describe(loop, markets, now);
      paperTrader.start(loop, features, scorer.score(loop, features), now);
    }

    for (PaperTrade trade : paperTrader.finishDue(graph, now)) {
      logResult(trade);
      store.save(trade);
      events.publishEvent(trade);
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
        "Traded {} after {} ms, score {}: {} USD became {} USD before fees, {} USD after",
        trade.found(),
        delay,
        trade.score().map(score -> String.format("%.2f", score.score())).orElse("missing"),
        dollars(trade.found().profitBeforeFees()),
        dollars(after.profitBeforeFees()),
        dollars(after.profitAfterFees()));
  }

  private String dollars(double profit) {
    return String.format("%.2f", profit * tradeSizeUsd);
  }
}
