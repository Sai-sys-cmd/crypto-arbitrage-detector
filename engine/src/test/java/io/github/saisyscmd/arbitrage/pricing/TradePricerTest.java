package io.github.saisyscmd.arbitrage.pricing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import io.github.saisyscmd.arbitrage.book.BookSnapshot;
import io.github.saisyscmd.arbitrage.book.PriceLevel;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TradePricerTest {

  private final TradePricer pricer =
      new TradePricer(
          new PricingProperties(
              1000, Map.of("kraken", new PricingProperties.Fees(0.01, Map.of("USDT/USD", 0.002)))));

  @Test
  void sellingTakesTheFeeOutOfTheProceeds() {

    TradeRate rate = pricer.sell(fiveForSaleAt100("BTC/USD"), 1).orElseThrow();

    assertThat(rate.beforeFee()).isCloseTo(100, within(1e-9));
    assertThat(rate.afterFee()).isCloseTo(99, within(1e-9));
  }

  @Test
  void buyingAddsTheFeeToTheCost() {

    TradeRate rate = pricer.buy(fiveForSaleAt100("BTC/USD"), 202).orElseThrow();

    assertThat(202 * rate.beforeFee()).isCloseTo(2.02, within(1e-9));
    assertThat(202 * rate.afterFee()).isCloseTo(2, within(1e-9));
  }

  @Test
  void somePairsHaveTheirOwnFee() {

    TradeRate rate = pricer.sell(fiveForSaleAt100("USDT/USD"), 1).orElseThrow();

    assertThat(rate.afterFee()).isCloseTo(99.8, within(1e-9));
  }

  @Test
  void hasNoRateWhenTheBookIsTooThin() {
    assertThat(pricer.sell(fiveForSaleAt100("BTC/USD"), 6)).isEmpty();
    assertThat(pricer.buy(fiveForSaleAt100("BTC/USD"), 501)).isEmpty();
  }

  private static Market fiveForSaleAt100(String symbol) {
    List<PriceLevel> side = List.of(new PriceLevel(new BigDecimal("100"), new BigDecimal("5")));
    return new Market("kraken", symbol, new BookSnapshot(side, side));
  }
}
