package io.github.saisyscmd.arbitrage.features;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import io.github.saisyscmd.arbitrage.book.BookSnapshot;
import io.github.saisyscmd.arbitrage.book.PriceLevel;
import io.github.saisyscmd.arbitrage.detector.Loop;
import io.github.saisyscmd.arbitrage.graph.Edge;
import io.github.saisyscmd.arbitrage.graph.Node;
import io.github.saisyscmd.arbitrage.pricing.Market;
import io.github.saisyscmd.arbitrage.pricing.TradeRate;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class FeatureBuilderTest {

  private static final Instant NOW = Instant.parse("2026-12-30T22:00:00Z");

  private static final Market KRAKEN =
      market(
          "kraken",
          List.of(level("49990", "0.3"), level("49980", "1")),
          List.of(level("50010", "0.1"), level("50020", "0.4")));

  private static final Market COINBASE =
      market(
          "coinbase",
          List.of(level("50095", "0.2"), level("50090", "2")),
          List.of(level("50105", "0.2")));

  private final MarketHistory history = new MarketHistory();
  private final FeatureBuilder builder = new FeatureBuilder(history);

  @Test
  void buyingLooksAtTheAsks() {

    TradeFeatures buy = describe().getFirst();

    // 0.1 BTC at $50000
    assertThat(buy.bestLevelUsd()).isCloseTo(5000, within(1e-6));
    assertThat(buy.depthUsd()).isCloseTo(25000, within(1e-6));
    assertThat(buy.imbalance()).isCloseTo(0.25, within(1e-9));
    assertThat(buy.spread()).isCloseTo(20 / 50000.0, within(1e-12));
  }

  @Test
  void sellingLooksAtTheBids() {

    TradeFeatures sell = describe().getLast();

    assertThat(sell.bestLevelUsd()).isCloseTo(0.2 * 50100, within(1e-6));
    assertThat(sell.depthUsd()).isCloseTo(2.2 * 50100, within(1e-6));
    assertThat(sell.imbalance()).isCloseTo(0.5, within(1e-9));
  }

  @Test
  void usesTheAgeOfTheSideItTrades() {

    Market oldAsk = market("kraken", List.of(level("49000", "1")), List.of(level("50010", "0.1")));

    history.add(List.of(oldAsk, COINBASE), NOW.minusMillis(700));

    // the ask stayed, the bid is new
    assertThat(describe().getFirst().priceAgeMillis()).isEqualTo(700);
  }

  @Test
  void aHigherPriceIsGoodForSellingAndBadForBuying() {

    Market krakenBefore =
        market("kraken", List.of(level("49890", "1")), List.of(level("49910", "1")));

    Market coinbaseBefore =
        market("coinbase", List.of(level("49995", "1")), List.of(level("50005", "1")));

    history.add(List.of(krakenBefore, coinbaseBefore), NOW.minusSeconds(1));

    // 49900 -> 50000 where we buy, 50000 -> 50100 where we sell
    assertThat(describe().getFirst().recentMove()).isCloseTo(-100 / 49900.0, within(1e-9));
    assertThat(describe().getLast().recentMove()).isCloseTo(100 / 50000.0, within(1e-9));
  }

  private List<TradeFeatures> describe() {

    List<Market> markets = List.of(KRAKEN, COINBASE);
    history.add(markets, NOW);

    return builder.describe(loop(), markets, NOW);
  }

  // buy on kraken, sell on coinbase
  private static Loop loop() {

    Node krakenUsd = new Node("USD", "kraken");
    Node krakenBtc = new Node("BTC", "kraken");
    Node coinbaseBtc = new Node("BTC", "coinbase");
    Node coinbaseUsd = new Node("USD", "coinbase");
    TradeRate rate = new TradeRate(1, 1);

    return new Loop(
        List.of(
            new Edge(krakenUsd, krakenBtc, rate),
            new Edge(krakenBtc, coinbaseBtc, rate),
            new Edge(coinbaseBtc, coinbaseUsd, rate),
            new Edge(coinbaseUsd, krakenUsd, rate)));
  }

  private static Market market(String exchange, List<PriceLevel> bids, List<PriceLevel> asks) {
    return new Market(exchange, "BTC/USD", new BookSnapshot(bids, asks));
  }

  private static PriceLevel level(String price, String quantity) {
    return new PriceLevel(new BigDecimal(price), new BigDecimal(quantity));
  }
}
