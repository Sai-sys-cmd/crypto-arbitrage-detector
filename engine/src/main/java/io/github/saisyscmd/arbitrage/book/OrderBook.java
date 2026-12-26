package io.github.saisyscmd.arbitrage.book;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;

public class OrderBook {

  private final TreeMap<BigDecimal, BigDecimal> bids = new TreeMap<>(Comparator.reverseOrder());
  private final TreeMap<BigDecimal, BigDecimal> asks = new TreeMap<>();

  public void setBid(BigDecimal price, BigDecimal quantity) {
    setLevel(bids, price, quantity);
  }

  public void setAsk(BigDecimal price, BigDecimal quantity) {
    setLevel(asks, price, quantity);
  }

  public Optional<BigDecimal> bestBid() {
    return bestPrice(bids);
  }

  public Optional<BigDecimal> bestAsk() {
    return bestPrice(asks);
  }

  public List<PriceLevel> topBids(int count) {
    return topLevels(bids, count);
  }

  public List<PriceLevel> topAsks(int count) {
    return topLevels(asks, count);
  }

  public void trimToDepth(int depth) {
    trim(bids, depth);
    trim(asks, depth);
  }

  private static void setLevel(
      TreeMap<BigDecimal, BigDecimal> side, BigDecimal price, BigDecimal quantity) {
    if (quantity.signum() == 0) {
      side.remove(price);
    } else {
      side.put(price, quantity);
    }
  }

  private static Optional<BigDecimal> bestPrice(TreeMap<BigDecimal, BigDecimal> side) {
    return side.isEmpty() ? Optional.empty() : Optional.of(side.firstKey());
  }

  private static List<PriceLevel> topLevels(TreeMap<BigDecimal, BigDecimal> side, int count) {
    return side.entrySet().stream()
        .limit(count)
        .map(level -> new PriceLevel(level.getKey(), level.getValue()))
        .toList();
  }

  private static void trim(TreeMap<BigDecimal, BigDecimal> side, int depth) {
    while (side.size() > depth) {
      side.pollLastEntry();
    }
  }
}
