package io.github.saisyscmd.arbitrage.kraken;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.saisyscmd.arbitrage.book.OrderBook;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class KrakenChecksumTest {

  // Book and expected checksum from https://docs.kraken.com/api/docs/guides/spot-ws-book-v2
  private static final long DOCUMENTED_CHECKSUM = 3310070434L;

  private final OrderBook book = new OrderBook();

  @BeforeEach
  void loadDocumentedBook() {
    bid("45283.5", "0.10000000");
    bid("45283.4", "1.54582015");
    bid("45282.1", "0.10000000");
    bid("45281.0", "0.10000000");
    bid("45280.3", "1.54592586");
    bid("45279.0", "0.07990000");
    bid("45277.6", "0.03310103");
    bid("45277.5", "0.30000000");
    bid("45277.3", "1.54602737");
    bid("45276.6", "0.15445238");

    ask("45285.2", "0.00100000");
    ask("45286.4", "1.54571953");
    ask("45286.6", "1.54571109");
    ask("45289.6", "1.54560911");
    ask("45290.2", "0.15890660");
    ask("45291.8", "1.54553491");
    ask("45294.7", "0.04454749");
    ask("45296.1", "0.35380000");
    ask("45297.5", "0.09945542");
    ask("45299.5", "0.18772827");
  }

  @Test
  void matchesTheExampleInKrakensDocs() {
    assertThat(KrakenChecksum.of(book)).isEqualTo(DOCUMENTED_CHECKSUM);
  }

  @Test
  void changesWhenOneQuantityIsWrong() {
    bid("45283.5", "0.10000001");

    assertThat(KrakenChecksum.of(book)).isNotEqualTo(DOCUMENTED_CHECKSUM);
  }

  @Test
  void ignoresLevelsBelowTheTopTen() {
    bid("45000.0", "1.00000000");
    ask("46000.0", "1.00000000");

    assertThat(KrakenChecksum.of(book)).isEqualTo(DOCUMENTED_CHECKSUM);
  }

  private void bid(String price, String quantity) {
    book.setBid(new BigDecimal(price), new BigDecimal(quantity));
  }

  private void ask(String price, String quantity) {
    book.setAsk(new BigDecimal(price), new BigDecimal(quantity));
  }
}
