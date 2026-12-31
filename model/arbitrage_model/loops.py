import os

import pandas as pd
import psycopg

DATABASE_URL = os.environ.get(
    "DATABASE_URL", "postgresql://arbitrage:arbitrage@localhost:5432/arbitrage"
)

# waiting over a second instead of 300 ms means the recording had a hole there
REPLAYED = "source = 'replay' and finished_at - found_at <= interval '1 second'"

LOOPS = f"""
    select id, found_at, finished_at, profit_before_fees, profit_after_fees,
        delayed_profit_before_fees, delayed_profit_after_fees, survived
    from loops
    where {REPLAYED}
    order by found_at, id
"""

TRADES = f"""
    select loop_id, exchange, best_level_usd, depth_usd, imbalance, spread,
        volatility, price_age_ms, recent_move
    from loop_trades
    where loop_id in (select id from loops where {REPLAYED})
"""


def load() -> tuple[pd.DataFrame, pd.DataFrame]:
    with psycopg.connect(DATABASE_URL) as connection:
        # so both queries see the same loops even if a replay is running
        connection.isolation_level = psycopg.IsolationLevel.REPEATABLE_READ

        loops = query(connection, LOOPS).set_index("id")
        trades = query(connection, TRADES)

    return loops, trades


def query(connection: psycopg.Connection, sql: str) -> pd.DataFrame:
    cursor = connection.execute(sql)
    columns = [column.name for column in cursor.description]

    return pd.DataFrame(cursor.fetchall(), columns=columns)
