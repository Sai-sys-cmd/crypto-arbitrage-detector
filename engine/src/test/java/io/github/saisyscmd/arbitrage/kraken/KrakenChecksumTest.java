package io.github.saisyscmd.arbitrage.kraken;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.saisyscmd.arbitrage.book.OrderBook;
import io.github.saisyscmd.arbitrage.book.PriceLevel;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class KrakenChecksumTest {

  // Book and expected checksum from https://docs.kraken.com/api/docs/guides/spot-ws-book-v2
  private static final long DOCUMENTED_CHECKSUM = 3310070434L;

  private final OrderBook book = new OrderBook(25);

  @BeforeEach
  void loadDocumentedBook() {
    book.load(
        List.of(
            level("45283.5", "0.10000000"),
            level("45283.4", "1.54582015"),
            level("45282.1", "0.10000000"),
            level("45281.0", "0.10000000"),
            level("45280.3", "1.54592586"),
            level("45279.0", "0.07990000"),
            level("45277.6", "0.03310103"),
            level("45277.5", "0.30000000"),
            level("45277.3", "1.54602737"),
            level("45276.6", "0.15445238")),
        List.of(
            level("45285.2", "0.00100000"),
            level("45286.4", "1.54571953"),
            level("45286.6", "1.54571109"),
            level("45289.6", "1.54560911"),
            level("45290.2", "0.15890660"),
            level("45291.8", "1.54553491"),
            level("45294.7", "0.04454749"),
            level("45296.1", "0.35380000"),
            level("45297.5", "0.09945542"),
            level("45299.5", "0.18772827")));
  }

  @Test
  void matchesTheExampleInKrakensDocs() {
    assertThat(KrakenChecksum.of(book)).isEqualTo(DOCUMENTED_CHECKSUM);
  }

  @Test
  void changesWhenOneQuantityIsWrong() {
    book.apply(List.of(level("45283.5", "0.10000001")), List.of());

    assertThat(KrakenChecksum.of(book)).isNotEqualTo(DOCUMENTED_CHECKSUM);
  }

  @Test
  void ignoresLevelsBelowTheTopTen() {
    book.apply(List.of(level("45000.0", "1.00000000")), List.of(level("46000.0", "1.00000000")));

    assertThat(KrakenChecksum.of(book)).isEqualTo(DOCUMENTED_CHECKSUM);
  }

  private static PriceLevel level(String price, String quantity) {
    return new PriceLevel(new BigDecimal(price), new BigDecimal(quantity));
  }
}
