package io.github.saisyscmd.arbitrage.graph;

public record Node(String currency, String exchange) {

  @Override
  public String toString() {
    return currency + "@" + exchange;
  }
}
