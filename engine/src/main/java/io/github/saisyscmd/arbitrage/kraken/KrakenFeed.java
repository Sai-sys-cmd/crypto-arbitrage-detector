package io.github.saisyscmd.arbitrage.kraken;

import io.github.saisyscmd.arbitrage.feed.ExchangeFeed;
import io.github.saisyscmd.arbitrage.feed.FeedListener;
import io.github.saisyscmd.arbitrage.feed.FeedProperties;
import io.github.saisyscmd.arbitrage.feed.MessageSender;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class KrakenFeed extends ExchangeFeed {

  private final KrakenBooks books;
  private final List<String> symbols;
  private final int depth;
  private final JsonMapper json;

  @Autowired
  public KrakenFeed(FeedProperties properties, JsonMapper json, List<FeedListener> listeners) {
    this(
        properties,
        json,
        listeners,
        new KrakenBooks(properties.symbols(), properties.kraken().depth()));
  }

  private KrakenFeed(
      FeedProperties properties, JsonMapper json, List<FeedListener> listeners, KrakenBooks books) {
    super("kraken", properties.kraken().url(), books, properties, listeners);
    this.books = books;
    this.symbols = properties.symbols();
    this.depth = properties.kraken().depth();
    this.json = json;
  }

  @Override
  protected void subscribe(MessageSender sender) throws IOException, InterruptedException {
    request(sender, "subscribe", symbols);
  }

  @Override
  protected boolean handle(MessageSender sender, String text)
      throws IOException, InterruptedException {

    KrakenMessage message = json.readValue(text, KrakenMessage.class);

    if (message.error() != null) {
      log.warn("Kraken rejected a request: {}", message.error());
    }

    List<String> outOfSync = books.handle(message);

    if (!outOfSync.isEmpty()) {
      log.warn("Checksum mismatch, reloading {}", outOfSync);

      request(sender, "unsubscribe", outOfSync);
      request(sender, "subscribe", outOfSync);
    } else if (message.isBook() && message.isSnapshot()) {
      message.data().forEach(data -> logLoaded(data.symbol()));
    }

    return message.isBook();
  }

  private void request(MessageSender sender, String method, List<String> symbols)
      throws IOException, InterruptedException {
    Map<String, Object> params = Map.of("channel", "book", "symbol", symbols, "depth", depth);
    sender.send(json.writeValueAsString(Map.of("method", method, "params", params)));
  }
}
