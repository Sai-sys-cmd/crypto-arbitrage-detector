package io.github.saisyscmd.arbitrage.book;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;

/**
 * One trading pair's order book. The feed thread writes while other threads read, so a message is
 * applied under a single lock. Otherwise a reader could see new bids next to old asks, which looks
 * like a profit that never existed.
 */
public class OrderBook {

  public static final int UNLIMITED_DEPTH = Integer.MAX_VALUE;

  private final TreeMap<BigDecimal, BigDecimal> bids = new TreeMap<>(Comparator.reverseOrder());
  private final TreeMap<BigDecimal, BigDecimal> asks = new TreeMap<>();
  private final int maxDepth;
  private boolean loaded;

  public OrderBook(int maxDepth) {
    this.maxDepth = maxDepth;
  }

  public synchronized void load(List<PriceLevel> newBids, List<PriceLevel> newAsks) {
    clear();
    apply(newBids, newAsks);
    loaded = true;
  }

  public synchronized void clear() {
    bids.clear();
    asks.clear();
    loaded = false;
  }

  public synchronized boolean isLoaded() {
    return loaded;
  }

  public synchronized void apply(List<PriceLevel> bidChanges, List<PriceLevel> askChanges) {
    applyToSide(bids, bidChanges);
    applyToSide(asks, askChanges);
  }

  public synchronized Optional<BigDecimal> bestBid() {
    return bestPrice(bids);
  }

  public synchronized Optional<BigDecimal> bestAsk() {
    return bestPrice(asks);
  }

  public synchronized BookSnapshot snapshot(int depth) {
    return new BookSnapshot(topLevels(bids, depth), topLevels(asks, depth));
  }

  private void applyToSide(TreeMap<BigDecimal, BigDecimal> side, List<PriceLevel> changes) {
    for (PriceLevel change : changes) {
      setLevel(side, change);
    }
    trim(side);
  }

  private static void setLevel(TreeMap<BigDecimal, BigDecimal> side, PriceLevel level) {
    if (level.quantity().signum() == 0) {
      side.remove(level.price());
    } else {
      side.put(level.price(), level.quantity());
    }
  }

  private void trim(TreeMap<BigDecimal, BigDecimal> side) {
    while (side.size() > maxDepth) {
      side.pollLastEntry();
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
}
