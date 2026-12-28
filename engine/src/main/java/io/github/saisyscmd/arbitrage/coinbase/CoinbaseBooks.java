package io.github.saisyscmd.arbitrage.coinbase;

import io.github.saisyscmd.arbitrage.book.OrderBook;
import io.github.saisyscmd.arbitrage.coinbase.CoinbaseMessage.Event;
import io.github.saisyscmd.arbitrage.feed.ExchangeBooks;
import java.util.List;

final class CoinbaseBooks extends ExchangeBooks {

  // Coinbase sends every level once and never repeats the deep ones, so none can be dropped.
  CoinbaseBooks(List<String> symbols) {
    super(symbols, OrderBook.UNLIMITED_DEPTH);
  }

  void handle(CoinbaseMessage message) {
    if (message.isBook()) {
      message.events().forEach(this::apply);
    }
  }

  private void apply(Event event) {
    OrderBook book = get(event.symbol());
    if (event.isSnapshot()) {
      book.load(event.bidLevels(), event.askLevels());
    } else if (book.isLoaded()) {
      book.apply(event.bidLevels(), event.askLevels());
    }
  }
}
