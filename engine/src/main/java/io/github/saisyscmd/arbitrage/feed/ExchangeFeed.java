package io.github.saisyscmd.arbitrage.feed;

import io.github.saisyscmd.arbitrage.book.OrderBook;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;

public abstract class ExchangeFeed implements SmartLifecycle {

  protected final Logger log = LoggerFactory.getLogger(getClass());

  private final String exchange;
  private final URI url;
  private final ExchangeBooks books;
  private final FeedProperties properties;
  private final List<FeedListener> listeners;
  private final HttpClient httpClient = HttpClient.newHttpClient();
  private volatile Thread thread;
  private volatile Instant lastUpdate = Instant.EPOCH;

  protected ExchangeFeed(
      String exchange,
      URI url,
      ExchangeBooks books,
      FeedProperties properties,
      List<FeedListener> listeners) {
    this.exchange = exchange;
    this.url = url;
    this.books = books;
    this.properties = properties;
    this.listeners = listeners;
  }

  protected abstract void subscribe(MessageSender sender) throws IOException, InterruptedException;

  // throw an IOException to force a reconnect
  protected abstract void handle(MessageSender sender, String text)
      throws IOException, InterruptedException;

  // live messages and replayed ones both go through these three
  public void connect(MessageSender sender) throws IOException, InterruptedException {
    books.clearAll();
    subscribe(sender);
  }

  public void process(MessageSender sender, ReceivedMessage message)
      throws IOException, InterruptedException {
    handle(sender, message.text());
    lastUpdate = message.receivedAt();
  }

  public void disconnect() {
    books.clearAll();
  }

  public String exchange() {
    return exchange;
  }

  public int bookCount() {
    return books.count();
  }

  public int loadedBookCount() {
    return books.loadedCount();
  }

  // when the newest message already in the books arrived
  public Instant lastUpdate() {
    return lastUpdate;
  }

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
        disconnect();
        listeners.forEach(listener -> listener.disconnected(exchange, Instant.now()));
        Thread.sleep(properties.reconnectDelay());
      }
    } catch (InterruptedException e) {
      log.info("Stopped {} feed", exchange);
    }
  }

  private void streamUntilDisconnected() throws InterruptedException {
    try (WebSocketConnection connection = new WebSocketConnection(httpClient, url)) {
      listeners.forEach(listener -> listener.connected(exchange, Instant.now()));
      connect(connection);

      while (true) {
        ReceivedMessage message = connection.next(properties.silenceTimeout());
        listeners.forEach(listener -> listener.received(exchange, message));
        process(connection, message);
      }
    } catch (IOException e) {
      log.warn("Lost {} connection: {}", exchange, e.getMessage());
    } catch (RuntimeException e) {
      log.error("{} feed failed, reconnecting", exchange, e);
    }
  }
}
