package io.github.saisyscmd.arbitrage.coinbase;

import io.github.saisyscmd.arbitrage.coinbase.CoinbaseMessage.Event;
import io.github.saisyscmd.arbitrage.feed.ExchangeFeed;
import io.github.saisyscmd.arbitrage.feed.FeedListener;
import io.github.saisyscmd.arbitrage.feed.FeedProperties;
import io.github.saisyscmd.arbitrage.feed.WebSocketConnection;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class CoinbaseFeed extends ExchangeFeed {

  private static final long NONE = -1;

  private final CoinbaseBooks books;
  private final List<String> productIds;
  private final JsonMapper json;
  private long lastSequence = NONE;

  @Autowired
  public CoinbaseFeed(FeedProperties properties, JsonMapper json, List<FeedListener> listeners) {
    this(properties, json, listeners, new CoinbaseBooks(properties.symbols()));
  }

  private CoinbaseFeed(
      FeedProperties properties,
      JsonMapper json,
      List<FeedListener> listeners,
      CoinbaseBooks books) {
    super("coinbase", properties.coinbase().url(), books, properties, listeners);
    this.books = books;
    this.productIds =
        properties.symbols().stream().map(symbol -> symbol.replace('/', '-')).toList();
    this.json = json;
  }

  @Override
  protected void subscribe(WebSocketConnection connection)
      throws IOException, InterruptedException {
    lastSequence = NONE;
    send(connection, Map.of("type", "subscribe", "channel", "heartbeats"));
    send(connection, Map.of("type", "subscribe", "channel", "level2", "product_ids", productIds));
  }

  @Override
  protected void handle(WebSocketConnection connection, String text) throws IOException {
    CoinbaseMessage message = json.readValue(text, CoinbaseMessage.class);
    if (message.isError()) {
      throw new IOException("request rejected: " + message.message());
    }
    checkSequence(message.sequenceNum());
    books.handle(message);
    if (message.isBook()) {
      message.events().stream()
          .filter(Event::isSnapshot)
          .forEach(event -> logLoaded(event.symbol()));
    }
  }

  // Coinbase has no checksum. Its messages are numbered instead, so a jump means one was lost and
  // the books can't be trusted.
  private void checkSequence(long sequence) throws IOException {
    if (lastSequence != NONE && sequence != lastSequence + 1) {
      throw new IOException("expected message " + (lastSequence + 1) + " but got " + sequence);
    }
    lastSequence = sequence;
  }

  private void send(WebSocketConnection connection, Map<String, Object> request)
      throws IOException, InterruptedException {
    connection.send(json.writeValueAsString(request));
  }
}
