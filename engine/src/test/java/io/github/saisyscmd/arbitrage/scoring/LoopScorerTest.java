package io.github.saisyscmd.arbitrage.scoring;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import io.github.saisyscmd.arbitrage.detector.Loop;
import io.github.saisyscmd.arbitrage.features.TradeFeatures;
import io.github.saisyscmd.arbitrage.graph.Edge;
import io.github.saisyscmd.arbitrage.graph.Node;
import io.github.saisyscmd.arbitrage.pricing.TradeRate;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class LoopScorerTest {

  private static final Node KRAKEN_USD = new Node("USD", "kraken");
  private static final Node KRAKEN_BTC = new Node("BTC", "kraken");
  private static final Node COINBASE_USD = new Node("USD", "coinbase");
  private static final Node COINBASE_BTC = new Node("BTC", "coinbase");

  // $1000 turns into $1500, moving between exchanges isn't a trade
  private static final Loop LOOP =
      new Loop(
          List.of(
              new Edge(KRAKEN_USD, KRAKEN_BTC, new TradeRate(0.5, 0.4)),
              new Edge(KRAKEN_BTC, COINBASE_BTC, new TradeRate(1, 1)),
              new Edge(COINBASE_BTC, COINBASE_USD, new TradeRate(3, 2)),
              new Edge(COINBASE_USD, KRAKEN_USD, new TradeRate(1, 1))));

  private static final List<TradeFeatures> FEATURES =
      List.of(
          new TradeFeatures(5000, 90000, 0.8, 0.25, Optional.of(0.5), 250, 0.125),
          new TradeFeatures(300, 40000, 0.1, 0.5, Optional.empty(), 0, 0));

  private final JsonMapper json = new JsonMapper();

  private HttpServer model;
  private volatile String received;
  private volatile int status = 200;
  private volatile String answer = "{\"score\":0.71,\"approved\":true}";

  @BeforeEach
  void startModel() throws IOException {

    model = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);

    model.createContext(
        "/score",
        exchange -> {
          received = new String(exchange.getRequestBody().readAllBytes(), UTF_8);

          byte[] body = answer.getBytes(UTF_8);
          exchange.sendResponseHeaders(status, body.length);
          exchange.getResponseBody().write(body);
          exchange.close();
        });

    model.start();
  }

  @AfterEach
  void stopModel() {
    model.stop(0);
  }

  @Test
  void getsTheScoreFromTheModel() {
    assertThat(score()).contains(new Score(0.71, true));
  }

  @Test
  void sendsWhatThePythonSideExpects() {

    score();

    String expected =
        """
        {
          "profit_before_fees": 0.5,
          "trades": [
            {
              "exchange": "kraken", "best_level_usd": 5000.0, "depth_usd": 90000.0,
              "imbalance": 0.8, "spread": 0.25, "volatility": 0.5,
              "price_age_ms": 250, "recent_move": 0.125
            },
            {
              "exchange": "coinbase", "best_level_usd": 300.0, "depth_usd": 40000.0,
              "imbalance": 0.1, "spread": 0.5, "volatility": null,
              "price_age_ms": 0, "recent_move": 0.0
            }
          ]
        }
        """;

    assertThat(json.readTree(received)).isEqualTo(json.readTree(expected));
  }

  @Test
  void hasNoScoreWhenTheModelFails() {

    status = 500;

    assertThat(score()).isEmpty();
  }

  @Test
  void hasNoScoreWhenTheAnswerIsNotJson() {

    answer = "oops";

    assertThat(score()).isEmpty();
  }

  @Test
  void worksAgainOnceTheModelIsBack() {

    LoopScorer scorer = scorer(true);
    status = 500;
    scorer.score(LOOP, FEATURES).join();
    status = 200;

    assertThat(scorer.score(LOOP, FEATURES).join()).contains(new Score(0.71, true));
  }

  @Test
  void hasNoScoreWhenTheModelIsNotRunning() {

    model.stop(0);

    assertThat(score()).isEmpty();
  }

  @Test
  void asksNothingWhenTurnedOff() {

    assertThat(scorer(false).score(LOOP, FEATURES).join()).isEmpty();
    assertThat(received).isNull();
  }

  private Optional<Score> score() {

    CompletableFuture<Optional<Score>> score = scorer(true).score(LOOP, FEATURES);

    return score.orTimeout(5, TimeUnit.SECONDS).join();
  }

  private LoopScorer scorer(boolean enabled) {

    URI url = URI.create("http://localhost:" + model.getAddress().getPort() + "/score");

    return new LoopScorer(new ScoringProperties(enabled, url, Duration.ofSeconds(2)), json);
  }
}
