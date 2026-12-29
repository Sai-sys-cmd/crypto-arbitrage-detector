package io.github.saisyscmd.arbitrage.coinbase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import io.github.saisyscmd.arbitrage.feed.FeedProperties;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.time.Duration;
import java.util.List;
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
    classes = CoinbaseFeedTest.FakeCoinbaseServer.class,
    webEnvironment = WebEnvironment.RANDOM_PORT)
class CoinbaseFeedTest {

  @Autowired private FakeCoinbase coinbase;
  @LocalServerPort private int port;
  private CoinbaseFeed feed;

  @BeforeEach
  void connectToFakeCoinbase() {

    coinbase.bidPrice = "100";
    URI url = URI.create("ws://localhost:" + port + "/coinbase");

    feed =
        new CoinbaseFeed(
            new FeedProperties(
                true,
                List.of("BTC/USD"),
                Duration.ofSeconds(5),
                Duration.ofMillis(50),
                null,
                new FeedProperties.Coinbase(url)),
            new JsonMapper(),
            List.of());

    feed.start();
    awaitBestBid("100");
  }

  @AfterEach
  void stopFeed() {
    feed.stop();
  }

  @Test
  void appliesUpdatesThatArriveInOrder() throws IOException {

    coinbase.sendUpdate("101");
    coinbase.sendUpdate("102");

    awaitBestBid("102");
  }

  @Test
  void startsOverAfterALostMessage() throws IOException {

    coinbase.bidPrice = "50";
    coinbase.loseAMessage();
    coinbase.sendUpdate("103");

    awaitBestBid("50");
  }

  @Test
  void triesAgainAfterARejectedSubscribe() throws IOException {

    coinbase.bidPrice = "60";
    coinbase.rejectNextSubscribe = true;
    coinbase.loseAMessage();
    coinbase.sendUpdate("104");

    awaitBestBid("60");
    assertThat(coinbase.rejectNextSubscribe).isFalse();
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
  static class FakeCoinbaseServer {

    @Bean
    FakeCoinbase fakeCoinbase() {
      return new FakeCoinbase();
    }

    @Bean
    WebSocketConfigurer fakeCoinbaseEndpoint(FakeCoinbase fakeCoinbase) {
      return registry -> registry.addHandler(fakeCoinbase, "/coinbase");
    }
  }
}
