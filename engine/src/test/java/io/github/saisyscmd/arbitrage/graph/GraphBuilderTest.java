package io.github.saisyscmd.arbitrage.graph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import io.github.saisyscmd.arbitrage.book.BookSnapshot;
import io.github.saisyscmd.arbitrage.book.PriceLevel;
import io.github.saisyscmd.arbitrage.pricing.Market;
import io.github.saisyscmd.arbitrage.pricing.PricingProperties;
import io.github.saisyscmd.arbitrage.pricing.TradePricer;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class GraphBuilderTest {

  private static final Node KRAKEN_BTC = new Node("BTC", "kraken");
  private static final Node KRAKEN_USD = new Node("USD", "kraken");
  private static final Node COINBASE_BTC = new Node("BTC", "coinbase");
  private static final Node COINBASE_USD = new Node("USD", "coinbase");

  private final PricingProperties properties =
      new PricingProperties(
          1000,
          Map.of(
              "kraken", new PricingProperties.Fees(0.01, Map.of()),
              "coinbase", new PricingProperties.Fees(0.02, Map.of())));
  private final GraphBuilder builder = new GraphBuilder(new TradePricer(properties), properties);

  @Test
  void eachPairBecomesASaleAndAPurchase() {

    TradeGraph graph = builder.build(List.of(market("kraken", "BTC/USD", "49900", "50000", "9")));

    assertThat(graph.nodes()).containsExactlyInAnyOrder(KRAKEN_BTC, KRAKEN_USD);
    assertThat(graph.edges()).hasSize(2);

    assertThat(edge(graph, KRAKEN_BTC, KRAKEN_USD).rate().beforeFee())
        .isCloseTo(49900, within(1e-6));

    assertThat(edge(graph, KRAKEN_BTC, KRAKEN_USD).rate().afterFee())
        .isCloseTo(49401, within(1e-6));

    assertThat(edge(graph, KRAKEN_USD, KRAKEN_BTC).rate().beforeFee())
        .isCloseTo(0.00002, within(1e-12));
  }

  @Test
  void sameCurrencyIsLinkedAcrossExchangesForFree() {

    TradeGraph graph =
        builder.build(
            List.of(
                market("kraken", "BTC/USD", "49900", "50000", "9"),
                market("coinbase", "BTC/USD", "49950", "50050", "9")));

    assertThat(graph.nodes()).hasSize(4);
    assertThat(graph.edges()).hasSize(8);
    assertThat(edge(graph, KRAKEN_BTC, COINBASE_BTC).weight()).isZero();
    assertThat(edge(graph, COINBASE_USD, KRAKEN_USD).weight()).isZero();
  }

  @Test
  void weightsOfAProfitableLoopAddUpToLessThanZero() {

    TradeGraph graph =
        builder.build(
            List.of(
                market("kraken", "BTC/USD", "49900", "50000", "9"),
                market("coinbase", "BTC/USD", "50100", "50200", "9")));

    double total =
        edge(graph, KRAKEN_USD, KRAKEN_BTC).weight()
            + edge(graph, KRAKEN_BTC, COINBASE_BTC).weight()
            + edge(graph, COINBASE_BTC, COINBASE_USD).weight()
            + edge(graph, COINBASE_USD, KRAKEN_USD).weight();

    assertThat(Math.exp(-total)).isCloseTo(50100.0 / 50000, within(1e-9));
    assertThat(total).isNegative();
  }

  @Test
  void leavesOutTradesTheBookIsTooThinFor() {

    // needs 0.02 BTC but there's only 0.01
    TradeGraph graph =
        builder.build(List.of(market("kraken", "BTC/USD", "49900", "50000", "0.01")));

    assertThat(graph.edges()).isEmpty();
  }

  @Test
  void leavesOutBooksThatAreNotLoaded() {

    Market empty = new Market("coinbase", "BTC/USD", new BookSnapshot(List.of(), List.of()));

    TradeGraph graph =
        builder.build(List.of(market("kraken", "BTC/USD", "49900", "50000", "9"), empty));

    assertThat(graph.nodes()).containsExactlyInAnyOrder(KRAKEN_BTC, KRAKEN_USD);
  }

  @Test
  void sizesTradesInCurrenciesWithoutADollarPair() {

    // $1000 = 800 EUR = 0.02 BTC
    Market dollars = market("kraken", "BTC/USD", "50000", "50000", "9");

    TradeGraph enough =
        builder.build(List.of(market("kraken", "BTC/EUR", "40000", "40000", "0.0201"), dollars));

    TradeGraph tooThin =
        builder.build(List.of(market("kraken", "BTC/EUR", "40000", "40000", "0.0199"), dollars));

    assertThat(enough.edges()).hasSize(4);
    assertThat(tooThin.edges()).hasSize(2);
  }

  private static Edge edge(TradeGraph graph, Node from, Node to) {
    return graph.edges().stream()
        .filter(edge -> edge.from().equals(from) && edge.to().equals(to))
        .findFirst()
        .orElseThrow();
  }

  private static Market market(
      String exchange, String symbol, String bid, String ask, String quantity) {
    return new Market(
        exchange,
        symbol,
        new BookSnapshot(List.of(level(bid, quantity)), List.of(level(ask, quantity))));
  }

  private static PriceLevel level(String price, String quantity) {
    return new PriceLevel(new BigDecimal(price), new BigDecimal(quantity));
  }
}
