from datetime import timedelta

import pandas as pd
import pytest

from arbitrage_model.split import split_by_time

START = pd.Timestamp("2026-12-28", tz="UTC")


@pytest.fixture
def loops() -> pd.DataFrame:
    # one a minute for three days, shuffled
    found_at = pd.date_range(START, periods=3 * 24 * 60, freq="min")

    loops = pd.DataFrame(
        {"found_at": found_at, "finished_at": found_at + timedelta(milliseconds=300)}
    )

    return loops.sample(frac=1, random_state=1)


def test_never_trains_on_anything_newer_than_the_test_loops(loops):
    split = split_by_time(loops)

    assert split.train["finished_at"].max() < split.validation["found_at"].min()
    assert split.validation["finished_at"].max() < split.test["found_at"].min()


def test_uses_the_last_day_for_testing(loops):
    split = split_by_time(loops)

    assert split.test["found_at"].max() == loops["found_at"].max()
    assert len(split.test) == 24 * 60 + 1
    assert len(split.validation) == 12 * 60
    assert len(split.train) == len(loops) - 36 * 60 - 1


def test_leaves_out_a_loop_that_finishes_after_the_next_part_started(loops):
    test_start = loops["found_at"].max() - timedelta(hours=24)

    late = pd.DataFrame(
        {
            "found_at": [test_start - timedelta(milliseconds=100)],
            "finished_at": [test_start + timedelta(milliseconds=200)],
        },
        index=[-1],
    )

    split = split_by_time(pd.concat([loops, late]))

    for part in (split.train, split.validation, split.test):
        assert -1 not in part.index
