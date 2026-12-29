package io.github.saisyscmd.arbitrage.graph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import io.github.saisyscmd.arbitrage.pricing.TradeRate;
import java.util.List;
import org.junit.jupiter.api.Test;

class BellmanFordTest {

  private static final Node USD = new Node("USD", "kraken");
  private static final Node EUR = new Node("EUR", "kraken");
  private static final Node BTC = new Node("BTC", "kraken");
  private static final Node COINBASE_USD = new Node("USD", "coinbase");
  private static final Node COINBASE_BTC = new Node("BTC", "coinbase");

  private final BellmanFord bellmanFord = new BellmanFord();

  @Test
  void findsALoopAcrossTwoExchanges() {

    // buy at 50000 on kraken, sell at 50100 on coinbase
    Edge buy = edge(USD, BTC, 1 / 50000.0);
    Edge moveBtc = edge(BTC, COINBASE_BTC, 1);
    Edge sell = edge(COINBASE_BTC, COINBASE_USD, 50100);
    Edge moveUsd = edge(COINBASE_USD, USD, 1);

    List<Edge> loop =
        bellmanFord.findLoop(
            graph(
                buy,
                edge(BTC, USD, 49900),
                moveBtc,
                edge(COINBASE_BTC, BTC, 1),
                sell,
                edge(COINBASE_USD, COINBASE_BTC, 1 / 50200.0),
                moveUsd,
                edge(USD, COINBASE_USD, 1)));

    assertThat(loop).containsExactlyInAnyOrder(buy, moveBtc, sell, moveUsd);
    assertInOrder(loop);
  }

  @Test
  void findsALoopThroughThreeCurrencies() {

    // $1 -> 0.80 EUR -> 0.00002 BTC -> $1.002
    Edge first = edge(USD, EUR, 0.8);
    Edge second = edge(EUR, BTC, 1 / 40000.0);
    Edge third = edge(BTC, USD, 50100);

    List<Edge> loop =
        bellmanFord.findLoop(
            graph(
                third,
                edge(EUR, USD, 1.24),
                second,
                edge(BTC, EUR, 39900),
                first,
                edge(USD, BTC, 1 / 50200.0)));

    assertThat(loop).containsExactlyInAnyOrder(first, second, third);
    assertInOrder(loop);
  }

  @Test
  void findsNothingWhenEveryLoopLosesMoney() {

    List<Edge> loop =
        bellmanFord.findLoop(
            graph(
                edge(USD, BTC, 1 / 50000.0),
                edge(BTC, USD, 49900),
                edge(USD, EUR, 0.8),
                edge(EUR, USD, 1.24),
                edge(EUR, BTC, 1 / 40100.0),
                edge(BTC, EUR, 39900)));

    assertThat(loop).isEmpty();
  }

  @Test
  void findsNothingInAnEmptyGraph() {
    assertThat(bellmanFord.findLoop(graph())).isEmpty();
  }

  @Test
  void leavesOutTradesThatAreNotPartOfTheLoop() {

    // EUR leads into the loop and coinbase hangs off the end of it
    Edge buy = edge(USD, BTC, 1 / 50000.0);
    Edge sell = edge(BTC, USD, 50100);

    List<Edge> loop =
        bellmanFord.findLoop(
            graph(
                edge(EUR, USD, 1.24),
                buy,
                sell,
                edge(BTC, COINBASE_BTC, 1),
                edge(COINBASE_BTC, COINBASE_USD, 50000)));

    assertThat(loop).containsExactlyInAnyOrder(buy, sell);
    assertInOrder(loop);
  }

  @Test
  void ignoresRoundingErrors() {

    // breaks even, but java gets -0.00000000000000004 instead of 0
    Edge there = edge(USD, EUR, 1.1);
    Edge back = edge(EUR, USD, 1 / 1.1);

    assertThat(there.weight() + back.weight()).isNegative();
    assertThat(bellmanFord.findLoop(graph(there, back))).isEmpty();
  }

  @Test
  void feesCanTurnALoopIntoALoss() {

    // up 0.2% before fees, but each trade costs 0.8%
    Edge buy = new Edge(USD, BTC, new TradeRate(1 / 50000.0, 1 / 50400.0));
    Edge sell = new Edge(BTC, USD, new TradeRate(50100, 49699.2));

    List<Edge> loop = bellmanFord.findLoop(graph(buy, sell));

    assertThat(loop).containsExactlyInAnyOrder(buy, sell);

    double afterFees =
        loop.stream().mapToDouble(edge -> edge.rate().afterFee()).reduce(1, (a, b) -> a * b);

    assertThat(afterFees).isCloseTo(0.9861, within(0.0001));
  }

  private static void assertInOrder(List<Edge> loop) {

    for (int i = 0; i < loop.size(); i++) {
      Edge next = loop.get((i + 1) % loop.size());

      assertThat(loop.get(i).to()).isEqualTo(next.from());
    }
  }

  private static TradeGraph graph(Edge... edges) {
    return new TradeGraph(List.of(edges));
  }

  private static Edge edge(Node from, Node to, double rate) {
    return new Edge(from, to, new TradeRate(rate, rate));
  }
}
