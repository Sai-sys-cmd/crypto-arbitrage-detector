package io.github.saisyscmd.arbitrage.pricing;

import io.github.saisyscmd.arbitrage.book.BookSnapshot;

public record Market(String exchange, String symbol, BookSnapshot book) {

  public String base() {
    return symbol.substring(0, symbol.indexOf('/'));
  }

  public String quote() {
    return symbol.substring(symbol.indexOf('/') + 1);
  }

  // false while the book is still loading
  public boolean hasPrices() {
    return !book.bids().isEmpty() && !book.asks().isEmpty();
  }

  public double bestBid() {
    return book.bids().getFirst().price().doubleValue();
  }

  public double bestAsk() {
    return book.asks().getFirst().price().doubleValue();
  }

  public double midPrice() {
    return (bestBid() + bestAsk()) / 2;
  }
}
