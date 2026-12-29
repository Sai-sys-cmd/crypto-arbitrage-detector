package io.github.saisyscmd.arbitrage.book;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;

class OrderBookTest {

  private final OrderBook book = new OrderBook(10);

  @Test
  void bestBidIsTheHighestBuyPrice() {

    book.apply(List.of(level("99.50", "1"), level("100.00", "3")), List.of());

    assertThat(book.bestBid()).contains(new BigDecimal("100.00"));
  }

  @Test
  void bestAskIsTheLowestSellPrice() {

    book.apply(List.of(), List.of(level("101.00", "5"), level("100.50", "2")));

    assertThat(book.bestAsk()).contains(new BigDecimal("100.50"));
  }

  @Test
  void zeroQuantityRemovesTheLevel() {

    book.load(
        List.of(level("100.00", "3"), level("99.50", "1")),
        List.of(level("100.50", "2"), level("101.00", "5")));

    book.apply(List.of(level("100.00", "0.00000000")), List.of(level("100.50", "0.00000000")));

    assertThat(book.bestBid()).contains(new BigDecimal("99.50"));
    assertThat(book.bestAsk()).contains(new BigDecimal("101.00"));
  }

  @Test
  void updateReplacesTheQuantityAtAPrice() {

    book.load(List.of(level("100.00", "3")), List.of());

    book.apply(List.of(level("100.00", "7")), List.of());

    assertThat(book.snapshot(10).bids()).containsExactly(level("100.00", "7"));
  }

  @Test
  void emptyBookHasNoBestPrices() {
    assertThat(book.bestBid()).isEmpty();
    assertThat(book.bestAsk()).isEmpty();
  }

  @Test
  void loadThrowsAwayTheOldBook() {

    book.load(List.of(level("100.00", "3")), List.of(level("100.50", "2")));

    book.load(List.of(level("90.00", "1")), List.of(level("91.00", "1")));

    assertThat(book.snapshot(10))
        .isEqualTo(new BookSnapshot(List.of(level("90.00", "1")), List.of(level("91.00", "1"))));
  }

  @Test
  void isLoadedOnlyBetweenLoadAndClear() {

    assertThat(book.isLoaded()).isFalse();

    book.load(List.of(level("100.00", "3")), List.of());
    assertThat(book.isLoaded()).isTrue();

    book.clear();
    assertThat(book.isLoaded()).isFalse();
    assertThat(book.bestBid()).isEmpty();
  }

  @Test
  void keepsOnlyTheBestPricesUpToMaxDepth() {

    OrderBook shallowBook = new OrderBook(2);

    shallowBook.load(
        List.of(level("99.00", "1"), level("100.00", "3"), level("99.50", "2")),
        List.of(level("102.00", "6"), level("100.50", "4"), level("101.00", "5")));

    assertThat(shallowBook.snapshot(10))
        .isEqualTo(
            new BookSnapshot(
                List.of(level("100.00", "3"), level("99.50", "2")),
                List.of(level("100.50", "4"), level("101.00", "5"))));
  }

  @Test
  void readersNeverSeeAHalfAppliedMessage() {

    book.load(List.of(level("100.00", "1")), List.of(level("100.50", "1")));
    CompletableFuture<Void> writer = CompletableFuture.runAsync(this::movePriceUpAndDown);

    while (!writer.isDone()) {
      BookSnapshot seen = book.snapshot(1);
      assertThat(seen.bids().getFirst().price()).isLessThan(seen.asks().getFirst().price());
    }

    writer.join();
  }

  private void movePriceUpAndDown() {
    for (int i = 0; i < 50_000; i++) {
      book.apply(
          List.of(level("101.00", "1"), level("100.00", "0")),
          List.of(level("101.50", "1"), level("100.50", "0")));

      book.apply(
          List.of(level("100.00", "1"), level("101.00", "0")),
          List.of(level("100.50", "1"), level("101.50", "0")));
    }
  }

  private static PriceLevel level(String price, String quantity) {
    return new PriceLevel(new BigDecimal(price), new BigDecimal(quantity));
  }
}
