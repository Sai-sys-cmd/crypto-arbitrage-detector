package io.github.saisyscmd.arbitrage.features;

import io.github.saisyscmd.arbitrage.book.PriceLevel;
import io.github.saisyscmd.arbitrage.detector.Loop;
import io.github.saisyscmd.arbitrage.graph.DollarValues;
import io.github.saisyscmd.arbitrage.graph.Edge;
import io.github.saisyscmd.arbitrage.pricing.Market;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class FeatureBuilder {

  private final MarketHistory history;

  public FeatureBuilder(MarketHistory history) {
    this.history = history;
  }

  // one for each trade, in the same order
  public List<TradeFeatures> describe(Loop loop, List<Market> markets, Instant now) {
    return loop.trades().stream().map(trade -> describe(trade, markets, now)).toList();
  }

  private TradeFeatures describe(Edge trade, List<Market> markets, Instant now) {

    List<Market> sameExchange =
        markets.stream()
            .filter(market -> market.exchange().equals(trade.from().exchange()))
            .toList();

    Market market =
        sameExchange.stream()
            .filter(candidate -> isFor(candidate, trade))
            .findFirst()
            .orElseThrow();

    double coinValue = DollarValues.from(sameExchange).get(market.base());

    // selling takes the bids, buying takes the asks
    boolean selling = trade.from().currency().equals(market.base());
    List<PriceLevel> bids = market.book().bids();
    List<PriceLevel> asks = market.book().asks();
    List<PriceLevel> ours = selling ? bids : asks;
    List<PriceLevel> theirs = selling ? asks : bids;

    double ourBest = quantity(ours.subList(0, 1));
    double theirBest = quantity(theirs.subList(0, 1));
    double move = history.recentMove(market);
    Duration priceAge = selling ? history.bidAge(market, now) : history.askAge(market, now);

    return new TradeFeatures(
        ourBest * coinValue,
        quantity(ours) * coinValue,
        ourBest / (ourBest + theirBest),
        (market.bestAsk() - market.bestBid()) / market.midPrice(),
        history.volatility(market),
        priceAge.toMillis(),
        selling ? move : -move);
  }

  private static boolean isFor(Market market, Edge trade) {

    String from = trade.from().currency();
    String to = trade.to().currency();

    return market.base().equals(from) && market.quote().equals(to)
        || market.base().equals(to) && market.quote().equals(from);
  }

  private static double quantity(List<PriceLevel> levels) {
    return levels.stream().mapToDouble(level -> level.quantity().doubleValue()).sum();
  }
}
