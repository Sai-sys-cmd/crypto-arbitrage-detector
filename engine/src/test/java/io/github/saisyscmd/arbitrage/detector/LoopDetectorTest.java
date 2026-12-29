package io.github.saisyscmd.arbitrage.detector;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.saisyscmd.arbitrage.book.BookSnapshot;
import io.github.saisyscmd.arbitrage.book.PriceLevel;
import io.github.saisyscmd.arbitrage.graph.BellmanFord;
import io.github.saisyscmd.arbitrage.graph.GraphBuilder;
import io.github.saisyscmd.arbitrage.graph.TradeGraph;
import io.github.saisyscmd.arbitrage.pricing.Market;
import io.github.saisyscmd.arbitrage.pricing.PricingProperties;
import io.github.saisyscmd.arbitrage.pricing.PricingProperties.Fees;
import io.github.saisyscmd.arbitrage.pricing.TradePricer;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LoopDetectorTest {

  private static final Instant START = Instant.parse("2026-12-29T06:00:00Z");

  private static final Market KRAKEN_BTC = market("kraken", "BTC/USD", "49990", "50000");
  private static final Market KRAKEN_ETH = market("kraken", "ETH/USD", "2999", "3000");

  // cheaper on kraken
  private static final List<Market> BTC_GAP =
      List.of(KRAKEN_BTC, market("coinbase", "BTC/USD", "50100", "50110"));

  // cheaper on coinbase
  private static final List<Market> OPPOSITE_BTC_GAP =
      List.of(KRAKEN_BTC, market("coinbase", "BTC/USD", "49890", "49900"));

  private static final List<Market> NO_GAP =
      List.of(KRAKEN_BTC, market("coinbase", "BTC/USD", "49990", "50000"));

  private static final List<Market> BTC_AND_ETH_GAPS =
      List.of(
          KRAKEN_BTC,
          KRAKEN_ETH,
          market("coinbase", "BTC/USD", "50100", "50110"),
          market("coinbase", "ETH/USD", "2989", "2990"));

  private final LoopDetector detector =
      new LoopDetector(
          new LoopFinder(new BellmanFord()),
          new DetectorProperties(true, Duration.ofMillis(50), Duration.ofSeconds(5)));

  @Test
  void findsALoopAndItsProfit() {

    List<Loop> loops = detector.findNew(graph(BTC_GAP), START);

    assertThat(loops).hasSize(1);
    assertThat(loops.getFirst().trades()).hasSize(2);
    assertThat(loops.getFirst().profitBeforeFees()).isBetween(0.0019, 0.0021);
    assertThat(loops.getFirst().profitAfterFees()).isNegative();
  }

  @Test
  void findsNothingWhenThePricesMatch() {
    assertThat(detector.findNew(graph(NO_GAP), START)).isEmpty();
  }

  @Test
  void findsLoopsThatAreOpenAtTheSameTime() {

    List<Loop> loops = detector.findNew(graph(BTC_AND_ETH_GAPS), START);

    // could be two loops or one that goes through both coins
    assertThat(loops.stream().flatMap(loop -> loop.trades().stream())).hasSize(4);
    assertThat(loops).allSatisfy(loop -> assertThat(loop.profitBeforeFees()).isPositive());
  }

  @Test
  void onlyReportsAnOpenLoopOnce() {

    assertThat(detector.findNew(graph(BTC_GAP), START)).hasSize(1);

    for (int second = 1; second <= 20; second++) {
      assertThat(detector.findNew(graph(BTC_GAP), START.plusSeconds(second))).isEmpty();
    }
  }

  @Test
  void aShortFlickerIsStillTheSameLoop() {

    detector.findNew(graph(BTC_GAP), START);
    detector.findNew(graph(NO_GAP), START.plusSeconds(1));

    assertThat(detector.findNew(graph(BTC_GAP), START.plusSeconds(2))).isEmpty();
  }

  @Test
  void reportsALoopAgainAfterItWasGoneForAWhile() {

    detector.findNew(graph(BTC_GAP), START);
    detector.findNew(graph(NO_GAP), START.plusSeconds(1));

    assertThat(detector.findNew(graph(BTC_GAP), START.plusSeconds(6))).hasSize(1);
  }

  @Test
  void theOppositeDirectionIsADifferentLoop() {

    detector.findNew(graph(BTC_GAP), START);

    assertThat(detector.findNew(graph(OPPOSITE_BTC_GAP), START.plusSeconds(1))).hasSize(1);
  }

  private static TradeGraph graph(List<Market> markets) {

    Fees fees = new Fees(0.008, Map.of());
    PricingProperties pricing =
        new PricingProperties(1000, Map.of("kraken", fees, "coinbase", fees));

    return new GraphBuilder(new TradePricer(pricing), pricing).build(markets);
  }

  private static Market market(String exchange, String symbol, String bid, String ask) {
    return new Market(exchange, symbol, new BookSnapshot(List.of(level(bid)), List.of(level(ask))));
  }

  private static PriceLevel level(String price) {
    return new PriceLevel(new BigDecimal(price), new BigDecimal("9"));
  }
}
