package io.github.saisyscmd.arbitrage.feed;

import io.github.saisyscmd.arbitrage.book.OrderBook;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;

/** Streams one exchange's messages into its order books, reconnecting whenever that fails. */
public abstract class ExchangeFeed implements SmartLifecycle {

  protected final Logger log = LoggerFactory.getLogger(getClass());

  private final String exchange;
  private final URI url;
  private final ExchangeBooks books;
  private final FeedProperties properties;
  private final HttpClient httpClient = HttpClient.newHttpClient();
  private volatile Thread thread;

  protected ExchangeFeed(String exchange, URI url, ExchangeBooks books, FeedProperties properties) {
    this.exchange = exchange;
    this.url = url;
    this.books = books;
    this.properties = properties;
  }

  protected abstract void subscribe(WebSocketConnection connection)
      throws IOException, InterruptedException;

  /** Handles one message. Throwing an IOException drops the connection and starts again. */
  protected abstract void handle(WebSocketConnection connection, String text)
      throws IOException, InterruptedException;

  public OrderBook book(String symbol) {
    return books.get(symbol);
  }

  @Override
  public void start() {
    thread = Thread.ofPlatform().name(exchange + "-feed").start(this::run);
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

  protected void logLoaded(String symbol) {
    OrderBook book = books.get(symbol);
    log.info(
        "Loaded {} from {}: best bid {}, best ask {}",
        symbol,
        exchange,
        book.bestBid().orElse(null),
        book.bestAsk().orElse(null));
  }

  private void run() {
    try {
      while (true) {
        streamUntilDisconnected();
        books.clearAll();
        Thread.sleep(properties.reconnectDelay());
      }
    } catch (InterruptedException e) {
      log.info("Stopped {} feed", exchange);
    }
  }

  private void streamUntilDisconnected() throws InterruptedException {
    try (WebSocketConnection connection = new WebSocketConnection(httpClient, url)) {
      subscribe(connection);
      while (true) {
        handle(connection, connection.next(properties.silenceTimeout()));
      }
    } catch (IOException e) {
      log.warn("Lost {} connection: {}", exchange, e.getMessage());
    } catch (RuntimeException e) {
      log.error("{} feed failed, reconnecting", exchange, e);
    }
  }
}
