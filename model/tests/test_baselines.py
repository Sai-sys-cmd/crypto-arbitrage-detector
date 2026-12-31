import pandas as pd
import pytest

from arbitrage_model.baselines import baselines
from arbitrage_model.split import Split


def loops(gaps: list[float], survived: list[bool]) -> pd.DataFrame:
    return pd.DataFrame(
        {
            "profit_before_fees": gaps,
            "survived": survived,
            "delayed_profit_before_fees": [0.001 if s else -0.001 for s in survived],
            "delayed_profit_after_fees": [-0.01 for _ in survived],
        }
    )


@pytest.fixture
def split() -> Split:
    return Split(
        train=loops([], []),
        validation=loops([0.1, 0.2, 0.3], [True, True, True]),
        test=loops([0.05, 0.1, 0.2, 0.9], [True, False, False, True]),
    )


def test_taking_every_loop_gives_the_base_rate(split):
    every_loop, _, _ = baselines(split)

    assert every_loop.picked == 4
    assert every_loop.precision == 0.5
    assert every_loop.recall == 1
    assert every_loop.pr_auc == 0.5


def test_gap_cutoffs_come_from_the_validation_loops(split):
    _, half, tenth = baselines(split)

    # 0.2 is the middle of the validation gaps, so it picks 0.2 and 0.9
    assert half.picked == 2
    assert half.precision == 0.5
    assert half.recall == 0.5

    assert tenth.picked == 1
    assert tenth.precision == 1


def test_averages_the_profit_of_the_picked_loops(split):
    every_loop, _, tenth = baselines(split)

    assert every_loop.before_fees == pytest.approx(0)
    assert tenth.before_fees == pytest.approx(1)
    assert tenth.after_fees == pytest.approx(-10)
