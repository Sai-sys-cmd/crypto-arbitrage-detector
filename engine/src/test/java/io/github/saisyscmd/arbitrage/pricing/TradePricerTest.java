package io.github.saisyscmd.arbitrage.pricing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import io.github.saisyscmd.arbitrage.book.PriceLevel;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TradePricerTest {

  private static final List<PriceLevel> AT_100 =
      List.of(new PriceLevel(new BigDecimal("100"), new BigDecimal("5")));

  private final TradePricer pricer =
      new TradePricer(
          new PricingProperties(
              Map.of("kraken", new PricingProperties.Fees(0.01, Map.of("USDT/USD", 0.002)))));

  @Test
  void sellingTakesTheFeeOutOfTheProceeds() {
    assertThat(pricer.sellRate("kraken", "BTC/USD", AT_100, 1).getAsDouble())
        .isCloseTo(99, within(1e-9));
  }

  @Test
  void buyingAddsTheFeeToTheCost() {
    double coins = 202 * pricer.buyRate("kraken", "BTC/USD", AT_100, 202).getAsDouble();

    assertThat(coins).isCloseTo(2, within(1e-9));
  }

  @Test
  void feeComesOutOfTheMoneySpentSoItNeedsNoExtraDepth() {
    double costOfWholeBook = 5 * 100 * 1.01;

    assertThat(pricer.buyRate("kraken", "BTC/USD", AT_100, costOfWholeBook - 0.01)).isPresent();
    assertThat(pricer.buyRate("kraken", "BTC/USD", AT_100, costOfWholeBook + 0.01)).isEmpty();
  }

  @Test
  void somePairsHaveTheirOwnFee() {
    assertThat(pricer.sellRate("kraken", "USDT/USD", AT_100, 1).getAsDouble())
        .isCloseTo(99.8, within(1e-9));
  }

  @Test
  void hasNoRateWhenTheBookIsTooThin() {
    assertThat(pricer.sellRate("kraken", "BTC/USD", AT_100, 6)).isEmpty();
  }
}
