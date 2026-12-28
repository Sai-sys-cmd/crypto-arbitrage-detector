package io.github.saisyscmd.arbitrage.pricing;

import io.github.saisyscmd.arbitrage.book.PriceLevel;
import java.util.List;
import java.util.OptionalDouble;
import org.springframework.stereotype.Component;

/**
 * Works out what a trade really pays, using the volume-weighted price and the taker fee. The fee is
 * charged in the quote currency: added to the cost of a buy and taken out of a sale.
 */
@Component
public class TradePricer {

  private final PricingProperties properties;

  public TradePricer(PricingProperties properties) {
    this.properties = properties;
  }

  /** Quote currency received for each unit of base currency sold. */
  public OptionalDouble sellRate(
      String exchange, String symbol, List<PriceLevel> bids, double baseAmount) {
    double fee = properties.takerFee(exchange, symbol);
    OptionalDouble price = VolumeWeightedPrice.toSell(bids, baseAmount);
    return price.isEmpty() ? price : OptionalDouble.of(price.getAsDouble() * (1 - fee));
  }

  /** Base currency received for each unit of quote currency spent, including the fee. */
  public OptionalDouble buyRate(
      String exchange, String symbol, List<PriceLevel> asks, double quoteAmount) {
    double costWithFee = 1 + properties.takerFee(exchange, symbol);
    OptionalDouble price = VolumeWeightedPrice.toBuy(asks, quoteAmount / costWithFee);
    return price.isEmpty() ? price : OptionalDouble.of(1 / (price.getAsDouble() * costWithFee));
  }
}
