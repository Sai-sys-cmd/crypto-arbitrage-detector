package io.github.saisyscmd.arbitrage.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import io.github.saisyscmd.arbitrage.detector.Loop;
import io.github.saisyscmd.arbitrage.features.TradeFeatures;
import io.github.saisyscmd.arbitrage.graph.Edge;
import io.github.saisyscmd.arbitrage.graph.Node;
import io.github.saisyscmd.arbitrage.pricing.TradeRate;
import io.github.saisyscmd.arbitrage.scoring.Score;
import io.github.saisyscmd.arbitrage.simulator.DelayedLoop;
import io.github.saisyscmd.arbitrage.simulator.PaperTrade;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

// runs against a real postgres, skipped if docker is closed
@SpringBootTest(
    properties = {"feeds.enabled=false", "detector.enabled=false", "spring.flyway.enabled=true"})
@Testcontainers(disabledWithoutDocker = true)
class LoopStoreTest {

  @Container @ServiceConnection
  private static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18");

  private static final Instant FOUND_AT = Instant.parse("2026-12-29T22:00:00.123Z");
  private static final Instant FINISHED_AT = FOUND_AT.plusMillis(310);

  private static final Optional<Score> SCORE = Optional.of(new Score(0.71, true));

  private static final Node KRAKEN_USD = new Node("USD", "kraken");
  private static final Node KRAKEN_BTC = new Node("BTC", "kraken");
  private static final Node COINBASE_USD = new Node("USD", "coinbase");
  private static final Node COINBASE_BTC = new Node("BTC", "coinbase");

  private static final List<TradeFeatures> FEATURES =
      List.of(
          new TradeFeatures(5000, 90000, 0.8, 0.0002, Optional.of(0.0001), 250, 0.0003),
          new TradeFeatures(300, 40000, 0.1, 0.0001, Optional.empty(), 0, 0));

  @Autowired private LoopStore store;
  @Autowired private JdbcClient jdbc;

  @BeforeEach
  void clearTables() {
    jdbc.sql("truncate loops, loop_trades, loop_delays").update();
  }

  @Test
  void savesALoopWithItsResult() {

    store.save(
        new PaperTrade(
            loop(50100),
            FOUND_AT,
            FEATURES,
            SCORE,
            Optional.of(loop(50050)),
            FINISHED_AT,
            List.of()));

    Map<String, Object> row = jdbc.sql("select * from loops").query().singleRow();

    assertThat(row)
        .containsEntry(
            "path", "USD@kraken -> BTC@kraken -> BTC@coinbase -> USD@coinbase -> USD@kraken")
        .containsEntry("found_at", Timestamp.from(FOUND_AT))
        .containsEntry("finished_at", Timestamp.from(FINISHED_AT))
        .containsEntry("survived", true)
        .containsEntry("score", 0.71)
        .containsEntry("approved", true);

    assertThat((double) row.get("profit_before_fees")).isCloseTo(0.002, within(1e-9));
    assertThat((double) row.get("delayed_profit_before_fees")).isCloseTo(0.001, within(1e-9));
    assertThat((double) row.get("delayed_profit_after_fees")).isNegative();
  }

  @Test
  void savesTheTradesInOrder() {

    store.save(
        new PaperTrade(
            loop(50100),
            FOUND_AT,
            FEATURES,
            SCORE,
            Optional.of(loop(50050)),
            FINISHED_AT,
            List.of()));

    List<String> trades =
        jdbc.sql(
                "select exchange || ' ' || sold || ' to ' || bought from loop_trades"
                    + " order by position")
            .query(String.class)
            .list();

    assertThat(trades).containsExactly("kraken USD to BTC", "coinbase BTC to USD");
  }

  @Test
  void savesTheFeaturesOfEachTrade() {

    store.save(
        new PaperTrade(
            loop(50100),
            FOUND_AT,
            FEATURES,
            SCORE,
            Optional.of(loop(50050)),
            FINISHED_AT,
            List.of()));

    List<Map<String, Object>> rows =
        jdbc.sql("select * from loop_trades order by position").query().listOfRows();

    assertThat(rows.getFirst())
        .containsEntry("best_level_usd", 5000.0)
        .containsEntry("depth_usd", 90000.0)
        .containsEntry("imbalance", 0.8)
        .containsEntry("spread", 0.0002)
        .containsEntry("volatility", 0.0001)
        .containsEntry("price_age_ms", 250L)
        .containsEntry("recent_move", 0.0003);

    assertThat(rows.getLast()).containsEntry("volatility", null);
  }

  @Test
  void leavesTheResultEmptyIfItCouldNotBeFilled() {

    store.save(
        new PaperTrade(
            loop(50100), FOUND_AT, FEATURES, SCORE, Optional.empty(), FINISHED_AT, List.of()));

    Map<String, Object> row = jdbc.sql("select * from loops").query().singleRow();

    assertThat(row)
        .containsEntry("delayed_profit_before_fees", null)
        .containsEntry("delayed_profit_after_fees", null)
        .containsEntry("survived", false);
  }

  @Test
  void leavesTheScoreEmptyIfTheModelDidNotAnswer() {

    store.save(
        new PaperTrade(
            loop(50100),
            FOUND_AT,
            FEATURES,
            Optional.empty(),
            Optional.empty(),
            FINISHED_AT,
            List.of()));

    assertThat(jdbc.sql("select score from loops").query().singleRow())
        .containsEntry("score", null);
  }

  @Test
  void savesTheOtherDelays() {

    DelayedLoop fast =
        new DelayedLoop(Duration.ofMillis(50), FOUND_AT.plusMillis(62), Optional.of(loop(50075)));

    DelayedLoop slow =
        new DelayedLoop(Duration.ofSeconds(1), FOUND_AT.plusMillis(1010), Optional.empty());

    store.save(
        new PaperTrade(
            loop(50100),
            FOUND_AT,
            FEATURES,
            SCORE,
            Optional.of(loop(50050)),
            FINISHED_AT,
            List.of(fast, slow)));

    List<Map<String, Object>> rows =
        jdbc.sql("select * from loop_delays order by delay_ms").query().listOfRows();

    assertThat(rows).hasSize(2);
    assertThat(rows.getFirst()).containsEntry("delay_ms", 50).containsEntry("waited_ms", 62);
    assertThat((double) rows.getFirst().get("profit_before_fees")).isCloseTo(0.0015, within(1e-9));
    assertThat((double) rows.getFirst().get("profit_after_fees")).isNegative();

    assertThat(rows.getLast())
        .containsEntry("delay_ms", 1000)
        .containsEntry("profit_before_fees", null)
        .containsEntry("profit_after_fees", null);
  }

  @Test
  void onlyDeletesItsOwnSource() {

    DelayedLoop delayed =
        new DelayedLoop(Duration.ofMillis(50), FINISHED_AT, Optional.of(loop(50050)));

    PaperTrade trade =
        new PaperTrade(
            loop(50100),
            FOUND_AT,
            FEATURES,
            SCORE,
            Optional.of(loop(50050)),
            FINISHED_AT,
            List.of(delayed));

    LoopStore replayStore = new LoopStore(jdbc, "replay");

    store.save(trade);
    replayStore.save(trade);
    replayStore.deleteSource();

    assertThat(jdbc.sql("select source from loops").query(String.class).list())
        .containsExactly("live");

    assertThat(jdbc.sql("select count(*) from loop_delays").query(Long.class).single()).isOne();
  }

  @Test
  void onlyDeletesOldLoops() {

    for (Instant foundAt : List.of(FOUND_AT, FOUND_AT.plusSeconds(60))) {
      store.save(
          new PaperTrade(
              loop(50100), foundAt, FEATURES, SCORE, Optional.empty(), FINISHED_AT, List.of()));
    }

    store.deleteBefore(FOUND_AT.plusSeconds(60));

    assertThat(jdbc.sql("select found_at from loops").query(Timestamp.class).list())
        .containsExactly(Timestamp.from(FOUND_AT.plusSeconds(60)));

    assertThat(jdbc.sql("select count(*) from loop_trades").query(Long.class).single())
        .isEqualTo(2);
  }

  @Test
  void savesNothingIfOneOfTheTradesFails() {

    // the second trade has no currency, so the database refuses it
    Edge broken = new Edge(new Node(null, "coinbase"), COINBASE_USD, new TradeRate(1, 1));
    Loop loop = new Loop(List.of(loop(50100).edges().getFirst(), broken));

    assertThatThrownBy(() ->
            store.save(
                new PaperTrade(
                    loop, FOUND_AT, FEATURES, SCORE, Optional.empty(), FINISHED_AT, List.of())))
        .hasMessageContaining("sold");

    assertThat(jdbc.sql("select count(*) from loops").query(Long.class).single()).isZero();
  }

  // buy at 50000 on kraken, sell on coinbase, 0.8% fee on both
  private static Loop loop(double sellPrice) {
    return new Loop(
        List.of(
            new Edge(KRAKEN_USD, KRAKEN_BTC, new TradeRate(1 / 50000.0, 1 / 50400.0)),
            new Edge(KRAKEN_BTC, COINBASE_BTC, new TradeRate(1, 1)),
            new Edge(COINBASE_BTC, COINBASE_USD, new TradeRate(sellPrice, sellPrice * 0.992)),
            new Edge(COINBASE_USD, KRAKEN_USD, new TradeRate(1, 1))));
  }
}
