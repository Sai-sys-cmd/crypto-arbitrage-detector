package io.github.saisyscmd.arbitrage.pricing;

import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("pricing")
public record PricingProperties(double tradeSizeUsd, Map<String, Fees> fees) {

  public record Fees(double taker, @DefaultValue Map<String, Double> pairOverrides) {}

  public double takerFee(String exchange, String symbol) {
    Fees exchangeFees = fees.get(exchange);
    return exchangeFees.pairOverrides().getOrDefault(symbol, exchangeFees.taker());
  }
}
