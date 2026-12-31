import pandas as pd
import pytest

from arbitrage_model.baselines import baselines
from arbitrage_model.split import Split


def loops(gaps: list[float], survived: list[bool]) -> pd.DataFrame:
    return pd.DataFrame({"profit_before_fees": gaps, "survived": survived})


@pytest.fixture
def split() -> Split:
    return Split(
        train=loops([], []),
        validation=loops([0.1, 0.2, 0.3], [True, True, True]),
        test=loops([0.05, 0.1, 0.2, 0.9], [True, False, False, True]),
    )


def test_taking_every_loop_gives_the_base_rate(split):
    every_loop, _ = baselines(split)

    assert every_loop.picked == 4
    assert every_loop.precision == 0.5
    assert every_loop.recall == 1
    assert every_loop.pr_auc == 0.5


def test_gap_cutoff_comes_from_the_validation_loops(split):
    _, big_gaps = baselines(split)

    # 0.2 is the middle of the validation gaps, so it picks 0.2 and 0.9
    assert big_gaps.picked == 2
    assert big_gaps.precision == 0.5
    assert big_gaps.recall == 0.5
