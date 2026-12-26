package io.github.saisyscmd.arbitrage.book;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class OrderBookTest {

  private final OrderBook book = new OrderBook();

  @Test
  void bestBidIsTheHighestBuyPrice() {
    book.setBid(decimal("99.50"), decimal("1"));
    book.setBid(decimal("100.00"), decimal("3"));

    assertThat(book.bestBid()).contains(decimal("100.00"));
  }

  @Test
  void bestAskIsTheLowestSellPrice() {
    book.setAsk(decimal("101.00"), decimal("5"));
    book.setAsk(decimal("100.50"), decimal("2"));

    assertThat(book.bestAsk()).contains(decimal("100.50"));
  }

  @Test
  void zeroQuantityRemovesTheBid() {
    book.setBid(decimal("100.00"), decimal("3"));
    book.setBid(decimal("99.50"), decimal("1"));

    book.setBid(decimal("100.00"), decimal("0.00000000"));

    assertThat(book.bestBid()).contains(decimal("99.50"));
  }

  @Test
  void zeroQuantityRemovesTheAsk() {
    book.setAsk(decimal("100.50"), decimal("2"));
    book.setAsk(decimal("101.00"), decimal("5"));

    book.setAsk(decimal("100.50"), decimal("0.00000000"));

    assertThat(book.bestAsk()).contains(decimal("101.00"));
  }

  @Test
  void emptyBookHasNoBestPrices() {
    assertThat(book.bestBid()).isEmpty();
    assertThat(book.bestAsk()).isEmpty();
  }

  private static BigDecimal decimal(String value) {
    return new BigDecimal(value);
  }
}
