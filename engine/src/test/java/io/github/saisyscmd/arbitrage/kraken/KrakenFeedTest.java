package io.github.saisyscmd.arbitrage.kraken;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import io.github.saisyscmd.arbitrage.feed.FeedListener;
import io.github.saisyscmd.arbitrage.feed.FeedProperties;
import io.github.saisyscmd.arbitrage.feed.ReceivedMessage;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(
    classes = KrakenFeedTest.FakeKrakenServer.class,
    webEnvironment = WebEnvironment.RANDOM_PORT)
class KrakenFeedTest {

  @Autowired private FakeKraken kraken;
  @LocalServerPort private int port;
  private KrakenFeed feed;

  @BeforeEach
  void connectToFakeKraken() {
    kraken.requests.clear();
    kraken.bidPrice = "100.0";
    feed = new KrakenFeed(properties(Duration.ofSeconds(5)), new JsonMapper(), List.of());
    feed.start();
    awaitBestBid("100.0");
  }

  @AfterEach
  void stopFeed() {
    feed.stop();
  }

  @Test
  void remembersTheOldestUpdateUntilItIsTaken() {

    await().until(() -> feed.updateCount() == 1);

    assertThat(feed.takeOldestUpdate()).isPresent();
    assertThat(feed.takeOldestUpdate()).isEmpty();
  }

  @Test
  void reconnectsAndReloadsAfterADroppedConnection() throws IOException {

    kraken.bidPrice = "200.0";
    kraken.dropConnection();

    awaitBestBid("200.0");
  }

  @Test
  void tellsListenersAboutConnectionsAndMessages() throws IOException {

    feed.stop();
    List<String> events = new CopyOnWriteArrayList<>();

    feed =
        new KrakenFeed(
            properties(Duration.ofSeconds(5)), new JsonMapper(), List.of(listenerInto(events)));

    feed.start();
    awaitBestBid("100.0");

    kraken.dropConnection();

    await()
        .atMost(Duration.ofSeconds(5))
        .untilAsserted(() ->
            assertThat(events)
                .startsWith("connected", "received", "disconnected", "connected", "received"));
  }

  @Test
  void resubscribesAfterAWrongChecksum() throws IOException {

    kraken.requests.clear();
    kraken.bidPrice = "300.0";
    kraken.sendUpdateWithWrongChecksum();

    awaitBestBid("300.0");
    assertThat(kraken.requests).hasSize(2);
    assertThat(kraken.requests.get(0)).contains("\"unsubscribe\"");
    assertThat(kraken.requests.get(1)).contains("\"subscribe\"");
  }

  @Test
  void reconnectsWhenKrakenGoesSilent() {

    feed.stop();
    feed = new KrakenFeed(properties(Duration.ofMillis(200)), new JsonMapper(), List.of());
    feed.start();
    awaitBestBid("100.0");

    kraken.bidPrice = "400.0";

    awaitBestBid("400.0");
  }

  private static FeedListener listenerInto(List<String> events) {
    return new FeedListener() {
      @Override
      public void connected(String exchange, Instant at) {
        events.add("connected");
      }

      @Override
      public void received(String exchange, ReceivedMessage message) {
        events.add("received");
      }

      @Override
      public void disconnected(String exchange, Instant at) {
        events.add("disconnected");
      }
    };
  }

  private FeedProperties properties(Duration silenceTimeout) {

    URI url = URI.create("ws://localhost:" + port + "/kraken");

    return new FeedProperties(
        true,
        List.of("BTC/USD"),
        silenceTimeout,
        Duration.ofMillis(50),
        new FeedProperties.Kraken(url, 10),
        null);
  }

  private void awaitBestBid(String price) {
    await()
        .atMost(Duration.ofSeconds(5))
        .pollInterval(Duration.ofMillis(5))
        .untilAsserted(
            () -> assertThat(feed.book("BTC/USD").bestBid()).contains(new BigDecimal(price)));
  }

  @Configuration
  @EnableAutoConfiguration
  @EnableWebSocket
  static class FakeKrakenServer {

    @Bean
    FakeKraken fakeKraken() {
      return new FakeKraken();
    }

    @Bean
    WebSocketConfigurer fakeKrakenEndpoint(FakeKraken fakeKraken) {
      return registry -> registry.addHandler(fakeKraken, "/kraken");
    }
  }
}
