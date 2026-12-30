package io.github.saisyscmd.arbitrage.features;

import io.github.saisyscmd.arbitrage.pricing.Market;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

// remembers the last minute of prices
@Component
public class MarketHistory {

  private static final Duration SAMPLE_EVERY = Duration.ofSeconds(1);
  private static final Duration LONGEST_GAP = Duration.ofSeconds(5);
  private static final int MOST_SAMPLES = 60;
  private static final int FEWEST_SAMPLES = 10;

  private final Map<String, List<Double>> samples = new HashMap<>();
  private final Map<String, BestPrice> bestBids = new HashMap<>();
  private final Map<String, BestPrice> bestAsks = new HashMap<>();
  private Instant lastSample = Instant.MIN;

  public void add(List<Market> markets, Instant now) {

    // prices from before a gap would look like one huge jump
    if (now.isAfter(lastSample.plus(LONGEST_GAP))) {
      samples.clear();
      bestBids.clear();
      bestAsks.clear();
    }

    boolean sampleNow = !now.isBefore(lastSample.plus(SAMPLE_EVERY));

    for (Market market : markets) {
      if (!market.hasPrices()) {
        samples.remove(key(market));
        bestBids.remove(key(market));
        bestAsks.remove(key(market));
        continue;
      }

      bestBids.merge(key(market), new BestPrice(market.bestBid(), now), BestPrice::keepIfSame);
      bestAsks.merge(key(market), new BestPrice(market.bestAsk(), now), BestPrice::keepIfSame);

      if (sampleNow) {
        addSample(market);
      }
    }

    if (sampleNow) {
      lastSample = now;
    }
  }

  // standard deviation of the price change from one second to the next
  public Optional<Double> volatility(Market market) {

    List<Double> prices = samples.getOrDefault(key(market), List.of());

    if (prices.size() < FEWEST_SAMPLES) {
      return Optional.empty();
    }

    int changes = prices.size() - 1;
    double sum = 0;
    double sumOfSquares = 0;

    for (int i = 1; i < prices.size(); i++) {
      double change = Math.log(prices.get(i) / prices.get(i - 1));
      sum += change;
      sumOfSquares += change * change;
    }

    double mean = sum / changes;

    return Optional.of(Math.sqrt(Math.max(0, sumOfSquares / changes - mean * mean)));
  }

  public double recentMove(Market market) {

    List<Double> prices = samples.getOrDefault(key(market), List.of());

    if (prices.size() < 2) {
      return 0;
    }

    return market.midPrice() / prices.get(prices.size() - 2) - 1;
  }

  public Duration bidAge(Market market, Instant now) {
    return Duration.between(bestBids.get(key(market)).since(), now);
  }

  public Duration askAge(Market market, Instant now) {
    return Duration.between(bestAsks.get(key(market)).since(), now);
  }

  private void addSample(Market market) {

    List<Double> prices = samples.computeIfAbsent(key(market), key -> new ArrayList<>());
    prices.add(market.midPrice());

    if (prices.size() > MOST_SAMPLES) {
      prices.removeFirst();
    }
  }

  private static String key(Market market) {
    return market.exchange() + " " + market.symbol();
  }

  private record BestPrice(double price, Instant since) {

    BestPrice keepIfSame(BestPrice newer) {
      return price == newer.price ? this : newer;
    }
  }
}
