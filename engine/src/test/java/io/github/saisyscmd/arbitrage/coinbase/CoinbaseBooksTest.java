package io.github.saisyscmd.arbitrage.coinbase;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.saisyscmd.arbitrage.book.OrderBook;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class CoinbaseBooksTest {

  private static final String SNAPSHOT =
      """
      {"channel":"l2_data","timestamp":"2026-12-28T01:05:11.488926903Z","sequence_num":1,
      "events":[{"type":"snapshot","product_id":"BTC-USD","updates":[
      {"side":"bid","event_time":"2026-12-28T01:05:11Z","price_level":"49226.42","new_quantity":"0.26"},
      {"side":"bid","event_time":"2026-12-28T01:05:11Z","price_level":"49225.6","new_quantity":"0.01"},
      {"side":"offer","event_time":"2026-12-28T01:05:11Z","price_level":"49226.43","new_quantity":"0.5"},
      {"side":"offer","event_time":"2026-12-28T01:05:11Z","price_level":"49230","new_quantity":"1"}]}]}
      """;

  private static final String REMOVE_BEST_PRICES =
      """
      {"channel":"l2_data","timestamp":"2026-12-28T01:05:12.488926903Z","sequence_num":2,
      "events":[{"type":"update","product_id":"BTC-USD","updates":[
      {"side":"bid","event_time":"2026-12-28T01:05:12Z","price_level":"49226.42","new_quantity":"0"},
      {"side":"offer","event_time":"2026-12-28T01:05:12Z","price_level":"49226.43","new_quantity":"0"}]}]}
      """;

  private final JsonMapper json = new JsonMapper();
  private final CoinbaseBooks books = new CoinbaseBooks(List.of("BTC/USD"));
  private final OrderBook book = books.get("BTC/USD");

  @Test
  void loadsASnapshotUnderTheSharedSymbol() {

    handle(SNAPSHOT);

    assertThat(book.bestBid()).contains(new BigDecimal("49226.42"));
    assertThat(book.bestAsk()).contains(new BigDecimal("49226.43"));
  }

  @Test
  void appliesUpdatesToTheRightSide() {

    handle(SNAPSHOT);
    handle(REMOVE_BEST_PRICES);

    assertThat(book.bestBid()).contains(new BigDecimal("49225.6"));
    assertThat(book.bestAsk()).contains(new BigDecimal("49230"));
  }

  @Test
  void ignoresUpdatesThatArriveBeforeTheSnapshot() {

    handle(SNAPSHOT.replace("\"snapshot\"", "\"update\""));

    assertThat(book.bestBid()).isEmpty();
  }

  @Test
  void ignoresOtherChannels() {

    handle(
        """
        {"channel":"subscriptions","sequence_num":0,
        "events":[{"subscriptions":{"heartbeats":["heartbeats"]}}]}
        """);

    handle(
        """
        {"channel":"heartbeats","sequence_num":19,
        "events":[{"current_time":"2026-12-28 01:05:11","heartbeat_counter":7603}]}
        """);

    assertThat(book.isLoaded()).isFalse();
  }

  private void handle(String text) {
    books.handle(json.readValue(text, CoinbaseMessage.class));
  }
}
