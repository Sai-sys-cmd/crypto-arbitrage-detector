package io.github.saisyscmd.arbitrage.pricing;

import java.util.Optional;
import java.util.OptionalDouble;
import org.springframework.stereotype.Component;

// fees are paid in the quote currency (the USD in BTC/USD)
@Component
public class TradePricer {

  private final PricingProperties properties;

  public TradePricer(PricingProperties properties) {
    this.properties = properties;
  }

  public Optional<TradeRate> sell(Market market, double baseAmount) {

    OptionalDouble price = VolumeWeightedPrice.toSell(market.book().bids(), baseAmount);

    if (price.isEmpty()) {
      return Optional.empty();
    }

    double received = price.getAsDouble();

    return Optional.of(new TradeRate(received, received * (1 - takerFee(market))));
  }

  public Optional<TradeRate> buy(Market market, double quoteAmount) {

    OptionalDouble price = VolumeWeightedPrice.toBuy(market.book().asks(), quoteAmount);

    if (price.isEmpty()) {
      return Optional.empty();
    }

    double cost = price.getAsDouble();

    return Optional.of(new TradeRate(1 / cost, 1 / (cost * (1 + takerFee(market)))));
  }

  private double takerFee(Market market) {
    return properties.takerFee(market.exchange(), market.symbol());
  }
}
