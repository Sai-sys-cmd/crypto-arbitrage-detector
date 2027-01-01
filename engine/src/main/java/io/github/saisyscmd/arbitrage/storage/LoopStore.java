package io.github.saisyscmd.arbitrage.storage;

import io.github.saisyscmd.arbitrage.detector.Loop;
import io.github.saisyscmd.arbitrage.features.TradeFeatures;
import io.github.saisyscmd.arbitrage.graph.Edge;
import io.github.saisyscmd.arbitrage.scoring.Score;
import io.github.saisyscmd.arbitrage.simulator.DelayedLoop;
import io.github.saisyscmd.arbitrage.simulator.PaperTrade;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class LoopStore {

  private final JdbcClient jdbc;
  private final String source;

  public LoopStore(JdbcClient jdbc, @Value("${storage.source}") String source) {
    this.jdbc = jdbc;
    this.source = source;
  }

  // all or nothing, so a loop never ends up without its trades
  @Transactional
  public void save(PaperTrade trade) {

    long id = insertLoop(trade);
    List<Edge> trades = trade.found().trades();

    for (int position = 0; position < trades.size(); position++) {
      insertTrade(id, position, trades.get(position), trade.features().get(position));
    }

    for (DelayedLoop delayed : trade.otherDelays()) {
      insertDelay(id, trade.foundAt(), delayed);
    }
  }

  // so replaying twice doesn't save everything twice
  @Transactional
  public void deleteSource() {
    deleteBefore(Instant.now());
  }

  @Transactional
  public void deleteBefore(Instant time) {

    for (String table : List.of("loop_delays", "loop_trades")) {
      jdbc.sql(
              """
              delete from %s where loop_id in
                (select id from loops where source = :source and found_at < :time)
              """
                  .formatted(table))
          .param("source", source)
          .param("time", utc(time))
          .update();
    }

    jdbc.sql("delete from loops where source = :source and found_at < :time")
        .param("source", source)
        .param("time", utc(time))
        .update();
  }

  private long insertLoop(PaperTrade trade) {

    Loop found = trade.found();

    return jdbc.sql(
            """
            insert into loops (source, path, found_at, profit_before_fees, profit_after_fees, finished_at,
              delayed_profit_before_fees, delayed_profit_after_fees, survived, score, approved)
            values (:source, :path, :foundAt, :before, :after, :finishedAt,
              :delayedBefore, :delayedAfter, :survived, :score, :approved)
            returning id
            """)
        .param("source", source)
        .param("path", found.toString())
        .param("foundAt", utc(trade.foundAt()))
        .param("before", found.profitBeforeFees())
        .param("after", found.profitAfterFees())
        .param("finishedAt", utc(trade.finishedAt()))
        .param("delayedBefore", trade.afterDelay().map(Loop::profitBeforeFees).orElse(null))
        .param("delayedAfter", trade.afterDelay().map(Loop::profitAfterFees).orElse(null))
        .param("survived", trade.survived())
        .param("score", trade.score().map(Score::score).orElse(null))
        .param("approved", trade.score().map(Score::approved).orElse(null))
        .query(Long.class)
        .single();
  }

  private void insertTrade(long loopId, int position, Edge trade, TradeFeatures features) {
    jdbc.sql(
            """
            insert into loop_trades (loop_id, position, exchange, sold, bought,
              rate_before_fee, rate_after_fee, best_level_usd, depth_usd, imbalance, spread,
              volatility, price_age_ms, recent_move)
            values (:loopId, :position, :exchange, :sold, :bought, :beforeFee, :afterFee,
              :bestLevelUsd, :depthUsd, :imbalance, :spread, :volatility, :priceAge, :recentMove)
            """)
        .param("loopId", loopId)
        .param("position", position)
        .param("exchange", trade.from().exchange())
        .param("sold", trade.from().currency())
        .param("bought", trade.to().currency())
        .param("beforeFee", trade.rate().beforeFee())
        .param("afterFee", trade.rate().afterFee())
        .param("bestLevelUsd", features.bestLevelUsd())
        .param("depthUsd", features.depthUsd())
        .param("imbalance", features.imbalance())
        .param("spread", features.spread())
        .param("volatility", features.volatility().orElse(null))
        .param("priceAge", features.priceAgeMillis())
        .param("recentMove", features.recentMove())
        .update();
  }

  private void insertDelay(long loopId, Instant foundAt, DelayedLoop delayed) {
    jdbc.sql(
            """
            insert into loop_delays (loop_id, delay_ms, waited_ms, profit_before_fees, profit_after_fees)
            values (:loopId, :delay, :waited, :beforeFees, :afterFees)
            """)
        .param("loopId", loopId)
        .param("delay", delayed.delay().toMillis())
        .param("waited", Duration.between(foundAt, delayed.pricedAt()).toMillis())
        .param("beforeFees", delayed.loop().map(Loop::profitBeforeFees).orElse(null))
        .param("afterFees", delayed.loop().map(Loop::profitAfterFees).orElse(null))
        .update();
  }

  private static OffsetDateTime utc(Instant time) {
    return time.atOffset(ZoneOffset.UTC);
  }
}
