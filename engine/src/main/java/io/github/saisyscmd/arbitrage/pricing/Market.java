package io.github.saisyscmd.arbitrage.pricing;

import io.github.saisyscmd.arbitrage.book.BookSnapshot;

public record Market(String exchange, String symbol, BookSnapshot book) {

  public String base() {
    return symbol.substring(0, symbol.indexOf('/'));
  }

  public String quote() {
    return symbol.substring(symbol.indexOf('/') + 1);
  }
}
