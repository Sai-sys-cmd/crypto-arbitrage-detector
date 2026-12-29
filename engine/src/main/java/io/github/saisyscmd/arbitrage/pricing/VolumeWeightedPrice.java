package io.github.saisyscmd.arbitrage.pricing;

import io.github.saisyscmd.arbitrage.book.PriceLevel;
import java.util.List;
import java.util.OptionalDouble;

// empty if there isn't enough on the book to fill the trade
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
