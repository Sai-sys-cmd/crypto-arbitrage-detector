package io.github.saisyscmd.arbitrage.feed;

import io.github.saisyscmd.arbitrage.book.OrderBook;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** One exchange's order books, looked up by symbols like BTC/USD whatever the exchange uses. */
public abstract class ExchangeBooks {

  private final Map<String, OrderBook> books;

  protected ExchangeBooks(List<String> symbols, int maxDepth) {
    books =
        symbols.stream()
            .collect(
                Collectors.toUnmodifiableMap(
                    Function.identity(), symbol -> new OrderBook(maxDepth)));
  }

  public final OrderBook get(String symbol) {
    return books.get(symbol);
  }

  final int count() {
    return books.size();
  }

  final int loadedCount() {
    return (int) books.values().stream().filter(OrderBook::isLoaded).count();
  }

  final void clearAll() {
    books.values().forEach(OrderBook::clear);
  }
}
