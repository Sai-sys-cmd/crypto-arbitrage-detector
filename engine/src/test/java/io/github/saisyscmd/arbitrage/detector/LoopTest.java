package io.github.saisyscmd.arbitrage.detector;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import io.github.saisyscmd.arbitrage.graph.Edge;
import io.github.saisyscmd.arbitrage.graph.Node;
import io.github.saisyscmd.arbitrage.pricing.TradeRate;
import java.util.List;
import org.junit.jupiter.api.Test;

class LoopTest {

  private static final Node KRAKEN_USD = new Node("USD", "kraken");
  private static final Node KRAKEN_BTC = new Node("BTC", "kraken");
  private static final Node COINBASE_USD = new Node("USD", "coinbase");
  private static final Node COINBASE_BTC = new Node("BTC", "coinbase");

  // buy at 50000 and sell at 50100, with a 1% fee on both
  private final Edge buy =
      new Edge(KRAKEN_USD, KRAKEN_BTC, new TradeRate(1 / 50000.0, 1 / 50500.0));
  private final Edge moveBtc = new Edge(KRAKEN_BTC, COINBASE_BTC, new TradeRate(1, 1));
  private final Edge sell = new Edge(COINBASE_BTC, COINBASE_USD, new TradeRate(50100, 49599));
  private final Edge moveUsd = new Edge(COINBASE_USD, KRAKEN_USD, new TradeRate(1, 1));
  private final Loop loop = new Loop(List.of(buy, moveBtc, sell, moveUsd));

  @Test
  void multipliesTheRatesToGetTheProfit() {
    assertThat(loop.profitBeforeFees()).isCloseTo(0.002, within(1e-9));
    assertThat(loop.profitAfterFees()).isCloseTo(49599 / 50500.0 - 1, within(1e-9));
  }

  @Test
  void movingACoinIsNotATrade() {
    assertThat(loop.trades()).containsExactly(buy, sell);
  }

  @Test
  void printsThePath() {
    assertThat(loop)
        .hasToString("USD@kraken -> BTC@kraken -> BTC@coinbase -> USD@coinbase -> USD@kraken");
  }
}
