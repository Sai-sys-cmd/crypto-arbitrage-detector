import math

import pandas as pd
import pytest

from arbitrage_model.study import (
    break_even_fee,
    break_even_table,
    dollars_table,
    dollars_with_fee,
    fee_table,
    only,
    survival_table,
)


def test_takes_the_fee_off_every_trade():
    dollars = dollars_with_fee(pd.Series([0.01]), pd.Series([2]), 0.005)

    # 1010 * 0.995 * 0.995
    assert dollars[0] == pytest.approx(-0.07475)


def test_no_fee_leaves_the_profit_alone():
    dollars = dollars_with_fee(pd.Series([0.001]), pd.Series([4]), 0)

    assert dollars[0] == pytest.approx(1)


def test_average_loop_makes_nothing_at_the_break_even_fee():
    profit = pd.Series([0.002, -0.0005, 0.001])
    trades = pd.Series([2, 3, 4])

    fee = break_even_fee(profit, trades)

    assert 0 < fee < 0.001
    assert dollars_with_fee(profit, trades, fee).mean() == pytest.approx(0, abs=1e-6)


def test_has_no_break_even_fee_if_it_loses_without_fees():
    assert math.isnan(break_even_fee(pd.Series([0.001, -0.002]), pd.Series([2, 2])))


def test_higher_fees_always_make_less():
    picks = {"every loop": pd.Index([1, 2])}
    profit = pd.Series([0.001, 0.002], index=[1, 2])
    trades = pd.Series([2, 4], index=[1, 2])

    fees = fee_table(profit, trades, picks)["every loop"]

    assert fees["no fees"] == pytest.approx(1.5)
    assert fees.is_monotonic_decreasing


def test_compares_the_delays():
    picks = {"every loop": pd.Index([1, 2]), "first": pd.Index([1])}

    # the second loop couldn't be filled after 300 ms
    profits = pd.DataFrame({0: [0.002, 0.001], 300: [0.001, None]}, index=[1, 2])

    survival = survival_table(profits, picks)
    dollars = dollars_table(profits, picks)

    assert survival.loc[0, "every loop"] == 1
    assert survival.loc[300, "every loop"] == 0.5
    assert survival.loc[300, "first"] == 1
    assert dollars.loc[0, "every loop"] == pytest.approx(1.5)
    assert dollars.loc[300, "every loop"] == pytest.approx(1)


def test_has_a_break_even_fee_for_every_delay():
    picks = {"every loop": pd.Index([1, 2])}
    trades = pd.Series([2, 2], index=[1, 2])
    profits = pd.DataFrame({0: [0.002, 0.001], 300: [0.001, None]}, index=[1, 2])

    fees = break_even_table(profits, trades, picks)["every loop"]

    # two trades have to cost about half of the average gap each
    assert fees[0] == pytest.approx(0.00075, rel=0.01)
    assert fees[300] == pytest.approx(0.0005, rel=0.01)


def test_leaves_out_picks_without_a_result():
    picks = only({"every loop": pd.Index([1, 2, 3])}, pd.Index([1, 3]))

    assert list(picks["every loop"]) == [1, 3]
