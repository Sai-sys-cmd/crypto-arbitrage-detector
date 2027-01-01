package io.github.saisyscmd.arbitrage.api;

import io.github.saisyscmd.arbitrage.api.ProfitPoint.Total;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class LoopHistory {

  private final JdbcClient jdbc;
  private final String source;

  LoopHistory(JdbcClient jdbc, @Value("${storage.source}") String source) {
    this.jdbc = jdbc;
    this.source = source;
  }

  List<LoopView> newest(int count) {
    return jdbc.sql(
            """
            select * from loops
            where source = :source
            order by found_at desc, id desc
            limit :count
            """)
        .param("source", source)
        .param("count", count)
        .query(LoopHistory::toLoop)
        .list();
  }

  // skips loops without a score, otherwise the two totals wouldn't cover the same loops
  List<ProfitPoint> profitSince(Instant start) {
    return jdbc.sql(
            """
            with minutes as (
              select date_trunc('minute', found_at) as minute,
                count(*) as loops,
                count(*) filter (where survived) as survived,
                coalesce(sum(delayed_profit_before_fees), 0) as before_fees,
                coalesce(sum(delayed_profit_after_fees), 0) as after_fees,
                count(*) filter (where approved) as approved_loops,
                count(*) filter (where approved and survived) as approved_survived,
                coalesce(sum(delayed_profit_before_fees) filter (where approved), 0)
                  as approved_before_fees,
                coalesce(sum(delayed_profit_after_fees) filter (where approved), 0)
                  as approved_after_fees
              from loops
              where source = :source and found_at >= :start and approved is not null
              group by minute
            )
            select minute,
              sum(loops) over so_far as loops,
              sum(survived) over so_far as survived,
              sum(before_fees) over so_far as before_fees,
              sum(after_fees) over so_far as after_fees,
              sum(approved_loops) over so_far as approved_loops,
              sum(approved_survived) over so_far as approved_survived,
              sum(approved_before_fees) over so_far as approved_before_fees,
              sum(approved_after_fees) over so_far as approved_after_fees
            from minutes
            window so_far as (order by minute)
            order by minute
            """)
        .param("source", source)
        .param("start", start.atOffset(ZoneOffset.UTC))
        .query(LoopHistory::toProfitPoint)
        .list();
  }

  private static LoopView toLoop(ResultSet row, int number) throws SQLException {
    return new LoopView(
        LoopView.splitPath(row.getString("path")),
        instant(row, "found_at"),
        row.getDouble("profit_before_fees"),
        row.getDouble("profit_after_fees"),
        row.getBoolean("survived"),
        row.getObject("delayed_profit_before_fees", Double.class),
        row.getObject("delayed_profit_after_fees", Double.class),
        row.getObject("score", Double.class),
        row.getObject("approved", Boolean.class));
  }

  private static ProfitPoint toProfitPoint(ResultSet row, int number) throws SQLException {
    return new ProfitPoint(
        instant(row, "minute"),
        new Total(
            row.getLong("loops"),
            row.getLong("survived"),
            row.getDouble("before_fees"),
            row.getDouble("after_fees")),
        new Total(
            row.getLong("approved_loops"),
            row.getLong("approved_survived"),
            row.getDouble("approved_before_fees"),
            row.getDouble("approved_after_fees")));
  }

  private static Instant instant(ResultSet row, String column) throws SQLException {
    return row.getObject(column, OffsetDateTime.class).toInstant();
  }
}
