package io.github.saisyscmd.arbitrage.pricing;

import io.github.saisyscmd.arbitrage.book.PriceLevel;
import java.util.List;
import java.util.OptionalDouble;

/**
 * The average price of a trade that takes the best level first, then the next, until it is filled.
 * Empty if the book doesn't hold enough to fill it.
 */
final class VolumeWeightedPrice {

  private VolumeWeightedPrice() {}

  static OptionalDouble toSell(List<PriceLevel> bids, double baseAmount) {
    double remaining = baseAmount;
    double received = 0;
    for (PriceLevel level : bids) {
      double sold = Math.min(remaining, level.quantity().doubleValue());
      received += sold * level.price().doubleValue();
      remaining -= sold;
      if (remaining <= 0) {
        return OptionalDouble.of(received / baseAmount);
      }
    }
    return OptionalDouble.empty();
  }

  static OptionalDouble toBuy(List<PriceLevel> asks, double quoteAmount) {
    double remaining = quoteAmount;
    double bought = 0;
    for (PriceLevel level : asks) {
      double price = level.price().doubleValue();
      double spent = Math.min(remaining, price * level.quantity().doubleValue());
      bought += spent / price;
      remaining -= spent;
      if (remaining <= 0) {
        return OptionalDouble.of(quoteAmount / bought);
      }
    }
    return OptionalDouble.empty();
  }
}
