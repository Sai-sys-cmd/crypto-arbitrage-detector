package io.github.saisyscmd.arbitrage.kraken;

import io.github.saisyscmd.arbitrage.book.OrderBook;
import io.github.saisyscmd.arbitrage.feed.ExchangeBooks;
import io.github.saisyscmd.arbitrage.kraken.KrakenMessage.BookData;
import java.util.ArrayList;
import java.util.List;

final class KrakenBooks extends ExchangeBooks {

  KrakenBooks(List<String> symbols, int depth) {
    super(symbols, depth);
  }

  /** Returns the symbols whose book stopped matching Kraken's and needs a new snapshot. */
  List<String> handle(KrakenMessage message) {
    if (!message.isBook()) {
      return List.of();
    }
    List<String> outOfSync = new ArrayList<>();
    for (BookData data : message.data()) {
      OrderBook book = get(data.symbol());
      if (!applyAndVerify(book, data, message.isSnapshot())) {
        book.clear();
        outOfSync.add(data.symbol());
      }
    }
    return outOfSync;
  }

  private static boolean applyAndVerify(OrderBook book, BookData data, boolean isSnapshot) {
    if (isSnapshot) {
      book.load(data.bidLevels(), data.askLevels());
    } else if (book.isLoaded()) {
      book.apply(data.bidLevels(), data.askLevels());
    } else {
      // Updates sent before the new snapshot arrives don't fit an empty book.
      return true;
    }
    return KrakenChecksum.of(book) == data.checksum();
  }
}
