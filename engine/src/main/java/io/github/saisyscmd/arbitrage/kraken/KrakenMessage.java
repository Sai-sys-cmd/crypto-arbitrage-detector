package io.github.saisyscmd.arbitrage.kraken;

import io.github.saisyscmd.arbitrage.book.PriceLevel;
import java.math.BigDecimal;
import java.util.List;

record KrakenMessage(String channel, String type, List<BookData> data, String error) {

  boolean isBook() {
    return "book".equals(channel);
  }

  boolean isSnapshot() {
    return "snapshot".equals(type);
  }

  record BookData(String symbol, List<Level> bids, List<Level> asks, Long checksum) {

    List<PriceLevel> bidLevels() {
      return toPriceLevels(bids);
    }

    List<PriceLevel> askLevels() {
      return toPriceLevels(asks);
    }

    private static List<PriceLevel> toPriceLevels(List<Level> levels) {
      return levels.stream().map(level -> new PriceLevel(level.price(), level.qty())).toList();
    }
  }

  record Level(BigDecimal price, BigDecimal qty) {}
}
