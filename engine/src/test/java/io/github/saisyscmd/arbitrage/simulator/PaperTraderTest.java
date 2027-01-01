package io.github.saisyscmd.arbitrage.simulator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import io.github.saisyscmd.arbitrage.detector.Loop;
import io.github.saisyscmd.arbitrage.graph.Edge;
import io.github.saisyscmd.arbitrage.graph.Node;
import io.github.saisyscmd.arbitrage.graph.TradeGraph;
import io.github.saisyscmd.arbitrage.pricing.TradeRate;
import io.github.saisyscmd.arbitrage.scoring.Score;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;

class PaperTraderTest {

  private static final Instant START = Instant.parse("2026-12-29T22:00:00Z");
  private static final CompletableFuture<Optional<Score>> NO_SCORE =
      CompletableFuture.completedFuture(Optional.empty());

  private static final Node KRAKEN_USD = new Node("USD", "kraken");
  private static final Node KRAKEN_BTC = new Node("BTC", "kraken");
  private static final Node COINBASE_USD = new Node("USD", "coinbase");
  private static final Node COINBASE_BTC = new Node("BTC", "coinbase");

  private final PaperTrader trader =
      new PaperTrader(new SimulatorProperties(Duration.ofMillis(300), List.of()));

  @Test
  void waitsForTheDelay() {

    trader.start(loop(50000, 50100), List.of(), NO_SCORE, START);

    assertThat(trader.finishDue(graph(50000, 50100), START.plusMillis(299))).isEmpty();
    assertThat(trader.finishDue(graph(50000, 50100), START.plusMillis(300))).hasSize(1);
  }

  @Test
  void finishesEachTradeOnce() {

    trader.start(loop(50000, 50100), List.of(), NO_SCORE, START);
    trader.finishDue(graph(50000, 50100), START.plusMillis(300));

    assertThat(trader.finishDue(graph(50000, 50100), START.plusMillis(350))).isEmpty();
  }

  @Test
  void usesThePricesAfterTheDelay() {

    trader.start(loop(50000, 50100), List.of(), NO_SCORE, START);

    PaperTrade trade = trader.finishDue(graph(50000, 50050), START.plusMillis(310)).getFirst();

    assertThat(trade.found().profitBeforeFees()).isCloseTo(0.002, within(1e-9));
    assertThat(trade.afterDelay().orElseThrow().profitBeforeFees()).isCloseTo(0.001, within(1e-9));
    assertThat(trade.survived()).isTrue();
    assertThat(trade.foundAt()).isEqualTo(START);
    assertThat(trade.finishedAt()).isEqualTo(START.plusMillis(310));
  }

  @Test
  void doesNotSurviveIfThePriceMovedTooFar() {

    trader.start(loop(50000, 50100), List.of(), NO_SCORE, START);

    PaperTrade trade = trader.finishDue(graph(50000, 49950), START.plusMillis(300)).getFirst();

    assertThat(trade.afterDelay().orElseThrow().profitBeforeFees()).isNegative();
    assertThat(trade.survived()).isFalse();
  }

  @Test
  void doesNotSurviveIfATradeCannotBeFilled() {

    trader.start(loop(50000, 50100), List.of(), NO_SCORE, START);

    // coinbase dropped out
    TradeGraph krakenOnly = new TradeGraph(List.of(edge(KRAKEN_USD, KRAKEN_BTC, 1 / 50000.0)));
    PaperTrade trade = trader.finishDue(krakenOnly, START.plusMillis(300)).getFirst();

    assertThat(trade.afterDelay()).isEmpty();
    assertThat(trade.survived()).isFalse();
  }

  @Test
  void onlyFinishesTheOnesThatAreDue() {

    trader.start(loop(50000, 50100), List.of(), NO_SCORE, START);
    trader.start(loop(50000, 50200), List.of(), NO_SCORE, START.plusMillis(100));

    assertThat(trader.finishDue(graph(50000, 50100), START.plusMillis(350))).hasSize(1);
    assertThat(trader.finishDue(graph(50000, 50100), START.plusMillis(400))).hasSize(1);
  }

  @Test
  void keepsAScoreThatArrivedDuringTheDelay() {

    CompletableFuture<Optional<Score>> score = new CompletableFuture<>();
    trader.start(loop(50000, 50100), List.of(), score, START);
    score.complete(Optional.of(new Score(0.71, true)));

    PaperTrade trade = trader.finishDue(graph(50000, 50100), START.plusMillis(300)).getFirst();

    assertThat(trade.score()).contains(new Score(0.71, true));
  }

  @Test
  void doesNotWaitForALateScore() {

    trader.start(loop(50000, 50100), List.of(), new CompletableFuture<>(), START);

    PaperTrade trade = trader.finishDue(graph(50000, 50100), START.plusMillis(300)).getFirst();

    assertThat(trade.score()).isEmpty();
    assertThat(trade.survived()).isTrue();
  }

  @Test
  void alsoPricesTheLoopAfterTheOtherDelays() {

    PaperTrader slowAndFast =
        new PaperTrader(
            new SimulatorProperties(
                Duration.ofMillis(300), List.of(Duration.ofSeconds(1), Duration.ofMillis(50))));

    slowAndFast.start(loop(50000, 50100), List.of(), NO_SCORE, START);

    assertThat(slowAndFast.finishDue(graph(50000, 50075), START.plusMillis(60))).isEmpty();
    assertThat(slowAndFast.finishDue(graph(50000, 50050), START.plusMillis(310))).isEmpty();

    PaperTrade trade =
        slowAndFast.finishDue(graph(50000, 49950), START.plusMillis(1010)).getFirst();

    // the normal result is still the one after 300 ms
    assertThat(trade.afterDelay().orElseThrow().profitBeforeFees()).isCloseTo(0.001, within(1e-9));
    assertThat(trade.finishedAt()).isEqualTo(START.plusMillis(310));

    DelayedLoop fast = trade.otherDelays().getFirst();
    DelayedLoop slow = trade.otherDelays().getLast();

    assertThat(trade.otherDelays()).hasSize(2);
    assertThat(fast.delay()).isEqualTo(Duration.ofMillis(50));
    assertThat(fast.pricedAt()).isEqualTo(START.plusMillis(60));
    assertThat(fast.loop().orElseThrow().profitBeforeFees()).isCloseTo(0.0015, within(1e-9));
    assertThat(slow.delay()).isEqualTo(Duration.ofSeconds(1));
    assertThat(slow.loop().orElseThrow().profitBeforeFees()).isCloseTo(-0.001, within(1e-9));
  }

  @Test
  void ignoresAScoreThatOnlyArrivesDuringALongerDelay() {

    PaperTrader slow =
        new PaperTrader(
            new SimulatorProperties(Duration.ofMillis(300), List.of(Duration.ofSeconds(1))));

    CompletableFuture<Optional<Score>> score = new CompletableFuture<>();
    slow.start(loop(50000, 50100), List.of(), score, START);
    slow.finishDue(graph(50000, 50100), START.plusMillis(300));
    score.complete(Optional.of(new Score(0.71, true)));

    PaperTrade trade = slow.finishDue(graph(50000, 50100), START.plusSeconds(1)).getFirst();

    assertThat(trade.score()).isEmpty();
  }

  private static Loop loop(double buyPrice, double sellPrice) {
    return new Loop(graph(buyPrice, sellPrice).edges());
  }

  // buy on kraken, sell on coinbase
  private static TradeGraph graph(double buyPrice, double sellPrice) {
    return new TradeGraph(
        List.of(
            edge(KRAKEN_USD, KRAKEN_BTC, 1 / buyPrice),
            edge(KRAKEN_BTC, COINBASE_BTC, 1),
            edge(COINBASE_BTC, COINBASE_USD, sellPrice),
            edge(COINBASE_USD, KRAKEN_USD, 1)));
  }

  private static Edge edge(Node from, Node to, double rate) {
    return new Edge(from, to, new TradeRate(rate, rate));
  }
}
