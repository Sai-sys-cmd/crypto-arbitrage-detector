package io.github.saisyscmd.arbitrage.kraken;

import io.github.saisyscmd.arbitrage.book.OrderBook;
import io.github.saisyscmd.arbitrage.feed.WebSocketConnection;
import java.io.IOException;
import java.net.http.HttpClient;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class KrakenFeed implements SmartLifecycle {

  private static final Logger log = LoggerFactory.getLogger(KrakenFeed.class);

  private final KrakenProperties properties;
  private final JsonMapper json;
  private final KrakenBooks books;
  private final HttpClient httpClient = HttpClient.newHttpClient();
  private volatile Thread thread;

  public KrakenFeed(KrakenProperties properties, JsonMapper json) {
    this.properties = properties;
    this.json = json;
    this.books = new KrakenBooks(properties.symbols(), properties.depth());
  }

  public OrderBook book(String symbol) {
    return books.get(symbol);
  }

  @Override
  public void start() {
    thread = Thread.ofPlatform().name("kraken-feed").start(this::run);
  }

  @Override
  public void stop() {
    thread.interrupt();
    try {
      thread.join();
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  @Override
  public boolean isRunning() {
    return thread != null && thread.isAlive();
  }

  @Override
  public boolean isAutoStartup() {
    return properties.enabled();
  }

  private void run() {
    try {
      while (true) {
        streamUntilDisconnected();
        books.clearAll();
        Thread.sleep(properties.reconnectDelay());
      }
    } catch (InterruptedException e) {
      log.info("Kraken feed stopped");
    }
  }

  private void streamUntilDisconnected() throws InterruptedException {
    try (WebSocketConnection connection = new WebSocketConnection(httpClient, properties.url())) {
      request(connection, "subscribe", properties.symbols());
      while (true) {
        handle(connection, connection.next(properties.silenceTimeout()));
      }
    } catch (IOException e) {
      log.warn("Kraken disconnected: {}", e.getMessage());
    } catch (RuntimeException e) {
      log.error("Kraken feed failed, reconnecting", e);
    }
  }

  private void handle(WebSocketConnection connection, String text)
      throws IOException, InterruptedException {
    KrakenMessage message = json.readValue(text, KrakenMessage.class);
    if (message.error() != null) {
      log.warn("Kraken rejected a request: {}", message.error());
    }
    List<String> outOfSync = books.handle(message);
    if (!outOfSync.isEmpty()) {
      log.warn("Checksum mismatch, reloading {}", outOfSync);
      request(connection, "unsubscribe", outOfSync);
      request(connection, "subscribe", outOfSync);
    } else if (message.isBook() && message.isSnapshot()) {
      message.data().forEach(data -> logLoaded(data.symbol()));
    }
  }

  private void request(WebSocketConnection connection, String method, List<String> symbols)
      throws IOException, InterruptedException {
    Map<String, Object> params =
        Map.of("channel", "book", "symbol", symbols, "depth", properties.depth());
    connection.send(json.writeValueAsString(Map.of("method", method, "params", params)));
  }

  private void logLoaded(String symbol) {
    OrderBook book = books.get(symbol);
    log.info(
        "Loaded {} from Kraken: best bid {}, best ask {}",
        symbol,
        book.bestBid().orElse(null),
        book.bestAsk().orElse(null));
  }
}
