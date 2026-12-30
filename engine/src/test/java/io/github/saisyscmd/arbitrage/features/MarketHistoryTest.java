package io.github.saisyscmd.arbitrage.features;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import io.github.saisyscmd.arbitrage.book.BookSnapshot;
import io.github.saisyscmd.arbitrage.book.PriceLevel;
import io.github.saisyscmd.arbitrage.pricing.Market;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class MarketHistoryTest {

  private static final Instant START = Instant.parse("2026-12-30T22:00:00Z");

  private final MarketHistory history = new MarketHistory();

  @Test
  void aPriceThatNeverMovesHasNoVolatility() {

    for (int second = 0; second < 20; second++) {
      history.add(List.of(market(100, 102)), START.plusSeconds(second));
    }

    assertThat(history.volatility(market(100, 102)).orElseThrow()).isZero();
  }

  @Test
  void aJumpyPriceHasMoreVolatility() {

    // up 1%, down 1%, up 1%...
    for (int second = 0; second < 21; second++) {
      history.add(List.of(second % 2 == 0 ? market(99, 101) : market(100, 102)), at(second));
    }

    assertThat(history.volatility(market(99, 101)).orElseThrow())
        .isCloseTo(Math.log(1.01), within(1e-9));
  }

  @Test
  void needsTenSecondsForTheVolatility() {

    for (int second = 0; second < 9; second++) {
      history.add(List.of(market(100, 102)), at(second));
    }

    assertThat(history.volatility(market(100, 102))).isEmpty();

    history.add(List.of(market(100, 102)), at(9));

    assertThat(history.volatility(market(100, 102))).isPresent();
  }

  @Test
  void onlyRemembersTheLastMinute() {

    history.add(List.of(market(50, 52)), START);

    for (int second = 1; second <= 60; second++) {
      history.add(List.of(market(100, 102)), at(second));
    }

    assertThat(history.volatility(market(100, 102)).orElseThrow()).isZero();
  }

  @Test
  void knowsHowLongEachPriceHasBeenTheSame() {

    history.add(List.of(market(100, 102)), START);
    history.add(List.of(market(100, 103)), START.plusMillis(400));
    history.add(List.of(market(100, 103)), START.plusMillis(500));

    Instant now = START.plusMillis(500);

    assertThat(history.bidAge(market(100, 103), now)).isEqualTo(Duration.ofMillis(500));
    assertThat(history.askAge(market(100, 103), now)).isEqualTo(Duration.ofMillis(100));
  }

  @Test
  void seesAPriceThatJustMoved() {

    history.add(List.of(market(99, 101)), START);
    history.add(List.of(market(99, 101)), at(1));

    assertThat(history.recentMove(market(99, 101))).isZero();
    assertThat(history.recentMove(market(100, 102))).isCloseTo(0.01, within(1e-9));
  }

  @Test
  void startsOverAfterAGap() {

    for (int second = 0; second < 20; second++) {
      history.add(List.of(market(100, 102)), at(second));
    }

    // 30 seconds without internet
    history.add(List.of(market(100, 102)), at(50));

    assertThat(history.volatility(market(100, 102))).isEmpty();
    assertThat(history.bidAge(market(100, 102), at(50))).isZero();
  }

  @Test
  void startsOverWhenOneBookIsEmptied() {

    for (int second = 0; second < 20; second++) {
      history.add(List.of(market(100, 102)), at(second));
    }

    Market empty = new Market("kraken", "BTC/USD", new BookSnapshot(List.of(), List.of()));

    history.add(List.of(empty), at(20));
    history.add(List.of(market(100, 102)), at(21));

    assertThat(history.volatility(market(100, 102))).isEmpty();
    assertThat(history.bidAge(market(100, 102), at(21))).isZero();
  }

  private static Instant at(int second) {
    return START.plusSeconds(second);
  }

  private static Market market(double bid, double ask) {
    return new Market(
        "kraken", "BTC/USD", new BookSnapshot(List.of(level(bid)), List.of(level(ask))));
  }

  private static PriceLevel level(double price) {
    return new PriceLevel(BigDecimal.valueOf(price), BigDecimal.ONE);
  }
}
