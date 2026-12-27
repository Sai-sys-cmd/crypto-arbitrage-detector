package io.github.saisyscmd.arbitrage.kraken;

import io.github.saisyscmd.arbitrage.book.OrderBook;
import io.github.saisyscmd.arbitrage.kraken.KrakenMessage.BookData;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Keeps one order book per symbol in step with Kraken's messages. */
final class KrakenBooks {

  private final Map<String, OrderBook> books;
  private final Set<String> loaded = new HashSet<>();

  KrakenBooks(List<String> symbols, int depth) {
    books =
        symbols.stream()
            .collect(
                Collectors.toUnmodifiableMap(Function.identity(), symbol -> new OrderBook(depth)));
  }

  OrderBook get(String symbol) {
    return books.get(symbol);
  }

  /** Returns the symbols whose book stopped matching Kraken's and needs a new snapshot. */
  List<String> handle(KrakenMessage message) {
    if (!message.isBook()) {
      return List.of();
    }
    List<String> outOfSync = new ArrayList<>();
    for (BookData data : message.data()) {
      if (!applyAndVerify(data, message.isSnapshot())) {
        clear(data.symbol());
        outOfSync.add(data.symbol());
      }
    }
    return outOfSync;
  }

  void clearAll() {
    books.keySet().forEach(this::clear);
  }

  private boolean applyAndVerify(BookData data, boolean isSnapshot) {
    OrderBook book = books.get(data.symbol());
    if (isSnapshot) {
      book.load(data.bidLevels(), data.askLevels());
      loaded.add(data.symbol());
    } else if (loaded.contains(data.symbol())) {
      book.apply(data.bidLevels(), data.askLevels());
    } else {
      // Updates sent before the new snapshot arrives don't fit an empty book.
      return true;
    }
    return KrakenChecksum.of(book) == data.checksum();
  }

  private void clear(String symbol) {
    books.get(symbol).load(List.of(), List.of());
    loaded.remove(symbol);
  }
}
