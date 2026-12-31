import pandas as pd
import pytest

from arbitrage_model import features


@pytest.fixture
def loops() -> pd.DataFrame:
    return pd.DataFrame(
        {
            "found_at": pd.to_datetime(
                ["2026-12-28 13:59:59", "2026-12-28 14:00:00"], utc=True
            ),
            "profit_before_fees": [0.002, 0.001],
        },
        index=[7, 3],
    )


@pytest.fixture
def trades() -> pd.DataFrame:
    return pd.DataFrame(
        {
            "loop_id": [3, 3, 7, 7, 7],
            "exchange": ["kraken", "coinbase", "kraken", "kraken", "coinbase"],
            "best_level_usd": [500.0, 9000.0, 100.0, 200.0, 300.0],
            "depth_usd": [8000.0, 7000.0, 3000.0, 2000.0, 9000.0],
            "imbalance": [0.5, 0.9, 0.7, 0.2, 0.4],
            "spread": [0.001, 0.002, 0.001, 0.001, 0.001],
            "volatility": [0.0001, None, 0.0002, 0.0003, 0.0001],
            "price_age_ms": [250, 40, 0, 5000, 100],
            "recent_move": [0.003, -0.001, 0.0, 0.0, 0.002],
        }
    )


def test_every_loop_becomes_one_row_in_the_same_order(loops, trades):
    assert list(features.build(loops, trades).index) == [7, 3]


def test_adds_up_the_trades_of_each_loop(loops, trades):
    row = features.build(loops, trades).loc[7]

    assert row["gap"] == 0.002
    assert row["trades"] == 3
    assert row["kraken_trades"] == 2
    assert row["smallest_best_level_usd"] == 100
    assert row["smallest_depth_usd"] == 2000
    assert row["worst_imbalance"] == 0.2
    assert row["total_spread"] == pytest.approx(0.003)
    assert row["highest_volatility"] == 0.0003
    assert row["newest_price_ms"] == 0
    assert row["oldest_price_ms"] == 5000
    assert row["biggest_move"] == 0.002
    assert row["hour"] == 13


def test_moves_in_opposite_directions_cancel_out(loops, trades):
    row = features.build(loops, trades).loc[3]

    assert row["biggest_move"] == 0.003
    assert row["total_move"] == pytest.approx(0.002)


def test_ignores_a_trade_without_volatility(loops, trades):
    assert features.build(loops, trades).loc[3, "highest_volatility"] == 0.0001


def test_only_uses_what_was_known_when_the_loop_was_found(loops, trades):
    loops["survived"] = [True, False]
    loops["delayed_profit_before_fees"] = [0.001, -0.001]

    before = features.build(loops, trades)
    loops["survived"] = [False, True]
    loops["delayed_profit_before_fees"] = [-0.5, 0.5]

    pd.testing.assert_frame_equal(features.build(loops, trades), before)
