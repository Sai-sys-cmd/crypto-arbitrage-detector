import lightgbm as lgb
import numpy as np
import pandas as pd
import pytest

from arbitrage_model.split import Split
from arbitrage_model.train import (
    best_half_cutoff,
    lasted_by_score,
    results,
    score,
    train,
)


@pytest.fixture
def inputs() -> pd.DataFrame:
    random = np.random.default_rng(1)

    return pd.DataFrame(
        {"gap": random.uniform(size=6000), "noise": random.uniform(size=6000)}
    )


@pytest.fixture
def split(inputs) -> Split:
    # big gaps survive, small ones don't
    survived = inputs["gap"] > 0.5
    profit = survived.map({True: 0.001, False: -0.001})

    loops = pd.DataFrame(
        {
            "survived": survived,
            "delayed_profit_before_fees": profit,
            "delayed_profit_after_fees": profit - 0.01,
        }
    )

    return Split(loops[:3000], loops[3000:4500], loops[4500:])


def test_learns_which_loops_survive(inputs, split):
    half, tenth = results(train(inputs, split), inputs, split)

    assert half.precision > 0.95
    assert half.recall > 0.9
    assert tenth.precision == 1


def test_cutoff_says_yes_to_half_of_the_validation_loops(inputs, split):
    model = train(inputs, split)
    scores = score(model, inputs.loc[split.validation.index])

    approved = (scores >= best_half_cutoff(model, inputs, split)).mean()

    assert approved == pytest.approx(0.5, abs=0.01)


def test_never_learns_from_the_test_loops(inputs, split):
    before = score(train(inputs, split), inputs)

    flipped = split.test.assign(survived=~split.test["survived"])
    after = score(train(inputs, Split(split.train, split.validation, flipped)), inputs)

    pd.testing.assert_series_equal(before, after)


def test_a_saved_model_gives_the_same_scores(inputs, split, tmp_path):
    model = train(inputs, split)
    model.save_model(tmp_path / "model.txt")

    loaded = lgb.Booster(model_file=tmp_path / "model.txt")

    pd.testing.assert_series_equal(score(loaded, inputs), score(model, inputs))


def test_groups_loops_by_score():
    scores = pd.Series([0.12, 0.19, 0.85, 1.0])
    survived = pd.Series([False, True, True, True])

    groups = lasted_by_score(scores, survived)

    assert list(groups.index) == [1, 8, 9]
    assert list(groups["size"]) == [2, 1, 1]
    assert list(groups["mean"]) == [0.5, 1, 1]
