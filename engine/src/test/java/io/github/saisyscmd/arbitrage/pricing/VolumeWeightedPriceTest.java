package io.github.saisyscmd.arbitrage.pricing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import io.github.saisyscmd.arbitrage.book.PriceLevel;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class VolumeWeightedPriceTest {

  private static final List<PriceLevel> BIDS = List.of(level("100", "1"), level("99", "2"));
  private static final List<PriceLevel> ASKS = List.of(level("101", "1"), level("102", "2"));

  @Test
  void smallSaleGetsTheBestBid() {
    assertThat(VolumeWeightedPrice.toSell(BIDS, 0.5)).hasValue(100);
  }

  @Test
  void largerSaleAveragesTheLevelsItUses() {
    assertThat(VolumeWeightedPrice.toSell(BIDS, 2)).hasValue(99.5);
  }

  @Test
  void smallPurchasePaysTheBestAsk() {
    assertThat(VolumeWeightedPrice.toBuy(ASKS, 50.5)).hasValue(101);
  }

  @Test
  void largerPurchaseAveragesTheLevelsItUses() {

    double costOfTwo = 101 + 102;

    assertThat(VolumeWeightedPrice.toBuy(ASKS, costOfTwo).getAsDouble())
        .isCloseTo(101.5, within(1e-9));
  }

  @Test
  void tradeCanUseTheWholeBook() {
    assertThat(VolumeWeightedPrice.toSell(BIDS, 3)).isPresent();
    assertThat(VolumeWeightedPrice.toBuy(ASKS, 101 + 2 * 102)).isPresent();
  }

  @Test
  void hasNoPriceWhenTheBookIsTooThin() {
    assertThat(VolumeWeightedPrice.toSell(BIDS, 3.01)).isEmpty();
    assertThat(VolumeWeightedPrice.toBuy(ASKS, 306)).isEmpty();
    assertThat(VolumeWeightedPrice.toSell(List.of(), 1)).isEmpty();
  }

  private static PriceLevel level(String price, String quantity) {
    return new PriceLevel(new BigDecimal(price), new BigDecimal(quantity));
  }
}
