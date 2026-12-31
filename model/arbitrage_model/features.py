import pandas as pd


def build(loops: pd.DataFrame, trades: pd.DataFrame) -> pd.DataFrame:
    by_loop = trades.groupby("loop_id")
    on_kraken = trades["exchange"].eq("kraken").groupby(trades["loop_id"])

    # mostly the worst trade in the loop, since one bad trade ruins all of it
    features = pd.DataFrame(
        {
            "trades": by_loop.size(),
            "kraken_trades": on_kraken.sum(),
            "smallest_best_level_usd": by_loop["best_level_usd"].min(),
            "smallest_depth_usd": by_loop["depth_usd"].min(),
            "worst_imbalance": by_loop["imbalance"].min(),
            "total_spread": by_loop["spread"].sum(),
            "highest_volatility": by_loop["volatility"].max(),
            "newest_price_ms": by_loop["price_age_ms"].min(),
            "oldest_price_ms": by_loop["price_age_ms"].max(),
            "biggest_move": by_loop["recent_move"].max(),
            "total_move": by_loop["recent_move"].sum(),
        }
    ).reindex(loops.index)

    features.insert(0, "gap", loops["profit_before_fees"])
    features["hour"] = loops["found_at"].dt.hour

    return features
