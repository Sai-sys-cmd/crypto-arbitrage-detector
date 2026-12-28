package io.github.saisyscmd.arbitrage.coinbase;

import io.github.saisyscmd.arbitrage.book.PriceLevel;
import java.math.BigDecimal;
import java.util.List;
import tools.jackson.databind.PropertyNamingStrategies.SnakeCaseStrategy;
import tools.jackson.databind.annotation.JsonNaming;

@JsonNaming(SnakeCaseStrategy.class)
record CoinbaseMessage(
    String type, String message, String channel, Long sequenceNum, List<Event> events) {

  boolean isError() {
    return "error".equals(type);
  }

  boolean isBook() {
    return "l2_data".equals(channel);
  }

  @JsonNaming(SnakeCaseStrategy.class)
  record Event(String type, String productId, List<Update> updates) {

    boolean isSnapshot() {
      return "snapshot".equals(type);
    }

    String symbol() {
      return productId.replace('-', '/');
    }

    List<PriceLevel> bidLevels() {
      return levels("bid");
    }

    List<PriceLevel> askLevels() {
      return levels("offer");
    }

    private List<PriceLevel> levels(String side) {
      return updates.stream()
          .filter(update -> update.side().equals(side))
          .map(update -> new PriceLevel(update.priceLevel(), update.newQuantity()))
          .toList();
    }
  }

  @JsonNaming(SnakeCaseStrategy.class)
  record Update(String side, BigDecimal priceLevel, BigDecimal newQuantity) {}
}
