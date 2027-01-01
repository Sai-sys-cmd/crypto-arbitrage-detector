package io.github.saisyscmd.arbitrage.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import io.github.saisyscmd.arbitrage.api.ProfitPoint.Total;
import io.github.saisyscmd.arbitrage.detector.Loop;
import io.github.saisyscmd.arbitrage.features.TradeFeatures;
import io.github.saisyscmd.arbitrage.graph.Edge;
import io.github.saisyscmd.arbitrage.graph.Node;
import io.github.saisyscmd.arbitrage.pricing.TradeRate;
import io.github.saisyscmd.arbitrage.scoring.Score;
import io.github.saisyscmd.arbitrage.simulator.PaperTrade;
import io.github.saisyscmd.arbitrage.storage.LoopStore;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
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

// skipped if docker is closed
@SpringBootTest(
    properties = {"feeds.enabled=false", "detector.enabled=false", "spring.flyway.enabled=true"})
@Testcontainers(disabledWithoutDocker = true)
class LoopHistoryTest {

  @Container @ServiceConnection
  private static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18");

  private static final Instant NOON = Instant.parse("2026-12-31T12:00:00Z");
  private static final Node USD = new Node("USD", "kraken");
  private static final Node BTC = new Node("BTC", "kraken");

  private static final Optional<Score> YES = Optional.of(new Score(0.8, true));
  private static final Optional<Score> NO = Optional.of(new Score(0.3, false));

  @Autowired private LoopHistory history;
  @Autowired private LoopStore store;
  @Autowired private JdbcClient jdbc;

  @BeforeEach
  void clearTables() {
    jdbc.sql("truncate loops, loop_trades, loop_delays").update();
  }

  @Test
  void givesTheNewestLoopsFirst() {

    save(NOON, 1.001, YES);
    save(NOON.plusSeconds(20), 1.002, NO);
    save(NOON.plusSeconds(10), 1.003, YES);

    assertThat(history.newest(2))
        .extracting(LoopView::foundAt)
        .containsExactly(NOON.plusSeconds(20), NOON.plusSeconds(10));
  }

  @Test
  void readsBackWhatWasSaved() {

    PaperTrade trade = save(NOON, 1.001, YES);

    LoopView loop = history.newest(1).getFirst();

    assertThat(loop).isEqualTo(LoopView.of(trade));
    assertThat(loop.path()).containsExactly("USD@kraken", "BTC@kraken", "USD@kraken");
    assertThat(loop.approved()).isTrue();
  }

  @Test
  void readsALoopWithoutAScoreOrResult() {

    PaperTrade trade =
        new PaperTrade(
            loop(1.001),
            NOON,
            features(),
            Optional.empty(),
            Optional.empty(),
            NOON.plusMillis(300),
            List.of());

    store.save(trade);

    assertThat(history.newest(1)).containsExactly(LoopView.of(trade));
  }

  @Test
  void addsUpTheProfitMinuteByMinute() {

    save(NOON.plusSeconds(5), 1.002, YES);
    save(NOON.plusSeconds(50), 0.999, NO);
    save(NOON.plusSeconds(65), 1.003, YES);

    List<ProfitPoint> points = history.profitSince(NOON);

    assertThat(points).extracting(ProfitPoint::minute).containsExactly(NOON, NOON.plusSeconds(60));

    assertTotal(points.getFirst().everyLoop(), 2, 1, 0.001);
    assertTotal(points.getFirst().approved(), 1, 1, 0.002);
    assertTotal(points.getLast().everyLoop(), 3, 2, 0.004);
    assertTotal(points.getLast().approved(), 2, 2, 0.005);
  }

  @Test
  void leavesOutOldLoopsAndOnesWithoutAScore() {

    save(NOON.minusSeconds(1), 1.002, YES);
    save(NOON, 1.002, Optional.empty());

    assertThat(history.profitSince(NOON)).isEmpty();
  }

  private static void assertTotal(Total total, long loops, long survived, double beforeFees) {
    assertThat(total.loops()).isEqualTo(loops);
    assertThat(total.survived()).isEqualTo(survived);
    assertThat(total.beforeFees()).isCloseTo(beforeFees, within(1e-9));
    assertThat(total.afterFees()).isLessThan(beforeFees);
  }

  private PaperTrade save(Instant foundAt, double rate, Optional<Score> score) {

    PaperTrade trade =
        new PaperTrade(
            loop(1.004),
            foundAt,
            features(),
            score,
            Optional.of(loop(rate)),
            foundAt.plusMillis(300),
            List.of());

    store.save(trade);

    return trade;
  }

  private static List<TradeFeatures> features() {
    return Collections.nCopies(2, new TradeFeatures(1, 1, 0.5, 0, Optional.empty(), 0, 0));
  }

  private static Loop loop(double rate) {
    return new Loop(
        List.of(
            new Edge(USD, BTC, new TradeRate(rate, rate * 0.992)),
            new Edge(BTC, USD, new TradeRate(1, 0.992))));
  }
}
