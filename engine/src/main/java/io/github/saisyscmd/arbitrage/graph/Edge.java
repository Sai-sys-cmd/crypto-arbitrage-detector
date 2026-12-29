package io.github.saisyscmd.arbitrage.graph;

import io.github.saisyscmd.arbitrage.pricing.TradeRate;

public record Edge(Node from, Node to, TradeRate rate) {

  // log turns multiplying into adding, so a loop that makes money adds up to less than 0
  // using the rate before fees since the fees are way bigger than the gaps
  public double weight() {
    return -Math.log(rate.beforeFee());
  }
}
