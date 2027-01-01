package io.github.saisyscmd.arbitrage.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import io.github.saisyscmd.arbitrage.book.PriceLevel;
import io.github.saisyscmd.arbitrage.detector.Loop;
import io.github.saisyscmd.arbitrage.feed.ExchangeFeed;
import io.github.saisyscmd.arbitrage.graph.Edge;
import io.github.saisyscmd.arbitrage.graph.Node;
import io.github.saisyscmd.arbitrage.pricing.TradeRate;
import io.github.saisyscmd.arbitrage.scoring.Score;
import io.github.saisyscmd.arbitrage.simulator.PaperTrade;
import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(
    webEnvironment = WebEnvironment.RANDOM_PORT,
    properties = {"feeds.enabled=false", "detector.enabled=false"})
class DashboardApiTest {

  private static final Node USD = new Node("USD", "kraken");
  private static final Node BTC = new Node("BTC", "kraken");

  @LocalServerPort private int port;
  @Autowired private List<ExchangeFeed> feeds;
  @Autowired private ApplicationEventPublisher events;

  private final JsonMapper json = new JsonMapper();
  private final BlockingQueue<JsonNode> received = new LinkedBlockingQueue<>();
  private StompSession session;

  @BeforeEach
  void connect() throws Exception {

    WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());

    session =
        client
            .connectAsync("ws://localhost:" + port + "/ws", new StompSessionHandlerAdapter() {})
            .get(5, TimeUnit.SECONDS);
  }

  @AfterEach
  void disconnect() {
    session.disconnect();
    feeds.forEach(feed -> feed.book("BTC/USD").clear());
  }

  @Test
  void sendsEveryFinishedLoop() {

    subscribe("/topic/loops");

    // the subscription takes a moment to start
    await()
        .untilAsserted(() -> {
          events.publishEvent(trade());
          assertThat(received.poll(100, TimeUnit.MILLISECONDS)).isNotNull();
        });

    events.publishEvent(trade());
    JsonNode loop = await().until(received::poll, message -> message != null);

    assertThat(loop.get("path").toString())
        .isEqualTo("[\"USD@kraken\",\"BTC@kraken\",\"USD@kraken\"]");
    assertThat(loop.get("foundAt").asString()).isEqualTo("2026-12-31T12:00:00Z");
    assertThat(loop.get("score").asDouble()).isEqualTo(0.71);
    assertThat(loop.get("approved").asBoolean()).isTrue();
    assertThat(loop.get("delayedProfitBeforeFees").isNull()).isTrue();
  }

  @Test
  void ignoresLoopsSentByVisitors() {

    subscribe("/topic/loops");

    await()
        .untilAsserted(() -> {
          events.publishEvent(trade());
          assertThat(received.poll(100, TimeUnit.MILLISECONDS)).isNotNull();
        });

    session.send("/topic/loops", "{\"fake\":true}".getBytes());

    await()
        .during(Duration.ofMillis(500))
        .untilAsserted(() -> assertThat(received).noneMatch(message -> message.has("fake")));
  }

  @Test
  void onlyAllowsTheDashboardsWebsite() throws Exception {
    assertThat(statusFor("http://localhost:5173")).isEqualTo(200);
    assertThat(statusFor("https://example.com")).isEqualTo(403);
  }

  @Test
  void onlySendsPricesThatChanged() {

    subscribe("/topic/prices");

    // sends a new price until the subscription has started
    BigDecimal[] bid = {new BigDecimal(50000)};

    JsonNode prices =
        await()
            .until(
                () -> {
                  bid[0] = bid[0].add(BigDecimal.ONE);
                  load("kraken", bid[0]);

                  return received.poll(300, TimeUnit.MILLISECONDS);
                },
                message -> message != null);

    assertThat(prices).hasSize(1);
    assertThat(prices.get(0).get("exchange").asString()).isEqualTo("kraken");
    assertThat(prices.get(0).get("symbol").asString()).isEqualTo("BTC/USD");
    assertThat(prices.get(0).get("bid").asDouble()).isGreaterThan(50000);
  }

  @Test
  void listsEveryMarketEvenBeforeItHasPrices() throws Exception {

    load("coinbase", new BigDecimal(50000));

    JsonNode prices = get("/api/prices");

    assertThat(prices).hasSize(60);
    assertThat(prices.valueStream().filter(price -> !price.get("bid").isNull())).hasSize(1);
  }

  @Test
  void showsHowManyBooksAreLoaded() throws Exception {

    load("coinbase", new BigDecimal(50000));

    JsonNode stats = get("/api/stats");

    assertThat(stats.get("booksLoaded").asInt()).isEqualTo(1);
    assertThat(stats.get("books").asInt()).isEqualTo(60);
    assertThat(stats.get("latencyP99Ms").isNumber()).isTrue();
  }

  private void subscribe(String topic) {
    session.subscribe(
        topic,
        new StompFrameHandler() {

          @Override
          public Type getPayloadType(StompHeaders headers) {
            return byte[].class;
          }

          @Override
          public void handleFrame(StompHeaders headers, Object payload) {
            received.add(json.readTree((byte[]) payload));
          }
        });
  }

  private JsonNode get(String path) throws Exception {

    HttpRequest request =
        HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).build();

    try (HttpClient client = HttpClient.newHttpClient()) {
      return json.readTree(client.send(request, BodyHandlers.ofString()).body());
    }
  }

  private int statusFor(String origin) throws Exception {

    HttpRequest request =
        HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/prices"))
            .header("Origin", origin)
            .build();

    try (HttpClient client = HttpClient.newHttpClient()) {
      return client.send(request, BodyHandlers.discarding()).statusCode();
    }
  }

  private void load(String exchange, BigDecimal bid) {

    ExchangeFeed feed =
        feeds.stream().filter(f -> f.exchange().equals(exchange)).findFirst().orElseThrow();

    feed.book("BTC/USD")
        .load(
            List.of(new PriceLevel(bid, BigDecimal.ONE)),
            List.of(new PriceLevel(bid.add(BigDecimal.TEN), BigDecimal.ONE)));
  }

  private static PaperTrade trade() {

    Instant foundAt = Instant.parse("2026-12-31T12:00:00Z");

    Loop loop =
        new Loop(
            List.of(
                new Edge(USD, BTC, new TradeRate(1.001, 0.99)),
                new Edge(BTC, USD, new TradeRate(1, 1))));

    return new PaperTrade(
        loop,
        foundAt,
        List.of(),
        Optional.of(new Score(0.71, true)),
        Optional.empty(),
        foundAt.plusMillis(300),
        List.of());
  }
}
