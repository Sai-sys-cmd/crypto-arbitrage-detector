package io.github.saisyscmd.arbitrage.kraken;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class KrakenBooksTest {

  private static final String SYMBOL = "BTC/USD";

  // Messages and checksums from https://docs.kraken.com/api/docs/guides/spot-ws-book-v2
  private static final String SNAPSHOT =
      """
      {"channel":"book","type":"snapshot","data":[{"symbol":"BTC/USD",
      "bids":[{"price":45283.5,"qty":0.10000000},{"price":45283.4,"qty":1.54582015},
      {"price":45282.1,"qty":0.10000000},{"price":45281.0,"qty":0.10000000},
      {"price":45280.3,"qty":1.54592586},{"price":45279.0,"qty":0.07990000},
      {"price":45277.6,"qty":0.03310103},{"price":45277.5,"qty":0.30000000},
      {"price":45277.3,"qty":1.54602737},{"price":45276.6,"qty":0.15445238}],
      "asks":[{"price":45285.2,"qty":0.00100000},{"price":45286.4,"qty":1.54571953},
      {"price":45286.6,"qty":1.54571109},{"price":45289.6,"qty":1.54560911},
      {"price":45290.2,"qty":0.15890660},{"price":45291.8,"qty":1.54553491},
      {"price":45294.7,"qty":0.04454749},{"price":45296.1,"qty":0.35380000},
      {"price":45297.5,"qty":0.09945542},{"price":45299.5,"qty":0.18772827}],
      "checksum":3310070434}]}
      """;

  private static final String UPDATE_WITH_WRONG_CHECKSUM =
      """
      {"channel":"book","type":"update","data":[{"symbol":"BTC/USD",
      "bids":[{"price":45284.0,"qty":1.00000000}],"asks":[],"checksum":1}]}
      """;

  private final JsonMapper json = new JsonMapper();
  private final KrakenBooks books = new KrakenBooks(List.of(SYMBOL), 10);

  @Test
  void loadsASnapshotWithAMatchingChecksum() {
    assertThat(handle(SNAPSHOT)).isEmpty();

    assertThat(books.get(SYMBOL).bestBid()).contains(new BigDecimal("45283.5"));
    assertThat(books.get(SYMBOL).bestAsk()).contains(new BigDecimal("45285.2"));
  }

  @Test
  void emptiesTheBookWhenTheChecksumIsWrong() {
    handle(SNAPSHOT);

    assertThat(handle(UPDATE_WITH_WRONG_CHECKSUM)).containsExactly(SYMBOL);

    assertThat(books.get(SYMBOL).bestBid()).isEmpty();
    assertThat(books.get(SYMBOL).bestAsk()).isEmpty();
  }

  @Test
  void ignoresUpdatesUntilTheNewSnapshotArrives() {
    handle(SNAPSHOT);
    handle(UPDATE_WITH_WRONG_CHECKSUM);

    assertThat(handle(UPDATE_WITH_WRONG_CHECKSUM)).isEmpty();
    assertThat(books.get(SYMBOL).bestBid()).isEmpty();

    handle(SNAPSHOT);
    assertThat(books.get(SYMBOL).bestBid()).contains(new BigDecimal("45283.5"));
  }

  @Test
  void ignoresMessagesThatAreNotAboutBooks() {
    assertThat(handle("{\"channel\":\"heartbeat\"}")).isEmpty();
    assertThat(
            handle(
                """
                {"channel":"status","type":"update","data":[{"version":"2.0.10",
                "system":"online","api_version":"v2","connection_id":123}]}
                """))
        .isEmpty();
  }

  private List<String> handle(String text) {
    return books.handle(json.readValue(text, KrakenMessage.class));
  }
}
