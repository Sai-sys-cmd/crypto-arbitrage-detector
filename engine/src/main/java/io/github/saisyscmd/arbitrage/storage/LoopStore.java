package io.github.saisyscmd.arbitrage.storage;

import io.github.saisyscmd.arbitrage.detector.Loop;
import io.github.saisyscmd.arbitrage.graph.Edge;
import io.github.saisyscmd.arbitrage.simulator.PaperTrade;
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
      insertTrade(id, position, trades.get(position));
    }
  }

  // so replaying twice doesn't save everything twice
  @Transactional
  public void deleteSource() {

    jdbc.sql(
            "delete from loop_trades where loop_id in (select id from loops where source = :source)")
        .param("source", source)
        .update();

    jdbc.sql("delete from loops where source = :source").param("source", source).update();
  }

  private long insertLoop(PaperTrade trade) {

    Loop found = trade.found();

    return jdbc.sql(
            """
            insert into loops (source, path, found_at, profit_before_fees, profit_after_fees, finished_at,
              delayed_profit_before_fees, delayed_profit_after_fees, survived)
            values (:source, :path, :foundAt, :before, :after, :finishedAt,
              :delayedBefore, :delayedAfter, :survived)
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
        .query(Long.class)
        .single();
  }

  private void insertTrade(long loopId, int position, Edge trade) {
    jdbc.sql(
            """
            insert into loop_trades (loop_id, position, exchange, sold, bought,
              rate_before_fee, rate_after_fee)
            values (:loopId, :position, :exchange, :sold, :bought, :beforeFee, :afterFee)
            """)
        .param("loopId", loopId)
        .param("position", position)
        .param("exchange", trade.from().exchange())
        .param("sold", trade.from().currency())
        .param("bought", trade.to().currency())
        .param("beforeFee", trade.rate().beforeFee())
        .param("afterFee", trade.rate().afterFee())
        .update();
  }

  private static OffsetDateTime utc(Instant time) {
    return time.atOffset(ZoneOffset.UTC);
  }
}
