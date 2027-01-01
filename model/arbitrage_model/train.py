"""Trains the model and compares it to the simple rules on the last day.

Usage: python -m arbitrage_model.train
"""

from pathlib import Path

import lightgbm as lgb
import pandas as pd

from arbitrage_model import features, loops
from arbitrage_model.baselines import baselines
from arbitrage_model.evaluation import Result, evaluate_best, print_table
from arbitrage_model.split import Split, print_split, split_by_time

TRAINED = Path(__file__).parent.parent / "trained"
MODEL = TRAINED / "survival.txt"
CUTOFF = TRAINED / "cutoff.txt"

SETTINGS = {
    "objective": "binary",
    "learning_rate": 0.1,
    "num_leaves": 31,
    "min_data_in_leaf": 200,
    "seed": 1,
    "deterministic": True,
    "force_row_wise": True,
    "verbose": -1,
}


def train(inputs: pd.DataFrame, split: Split) -> lgb.Booster:
    training = lgb.Dataset(inputs.loc[split.train.index], split.train["survived"])

    validation = lgb.Dataset(
        inputs.loc[split.validation.index],
        split.validation["survived"],
        reference=training,
    )

    # stops adding trees once they no longer help on the validation loops
    return lgb.train(
        SETTINGS,
        training,
        num_boost_round=2000,
        valid_sets=[validation],
        callbacks=[lgb.early_stopping(50, verbose=False)],
    )


def score(model: lgb.Booster, inputs: pd.DataFrame) -> pd.Series:
    return pd.Series(model.predict(inputs), index=inputs.index)


# the middle validation score, so the model says yes to about half of the loops
def best_half_cutoff(model: lgb.Booster, inputs: pd.DataFrame, split: Split) -> float:
    return score(model, inputs.loc[split.validation.index]).median()


def results(model: lgb.Booster, inputs: pd.DataFrame, split: Split) -> list[Result]:
    return evaluate_best(
        "model",
        split.test,
        score(model, inputs.loc[split.test.index]),
        score(model, inputs.loc[split.validation.index]),
    )


# if the scores mean something, loops with a higher score should last more often
def lasted_by_score(scores: pd.Series, survived: pd.Series) -> pd.DataFrame:
    tenth = (scores * 10).astype(int).clip(upper=9)

    return survived.groupby(tenth).agg(["size", "mean"])


def print_by_score(scores: pd.Series, survived: pd.Series) -> None:
    print("how many lasted, by score")

    for tenth, row in lasted_by_score(scores, survived).iterrows():
        scored = f"{tenth * 10}-{tenth * 10 + 10}%"
        print(f"  {scored:<8}{int(row['size']):>8,} loops{row['mean']:>8.1%}")


def print_importance(model: lgb.Booster) -> None:
    gain = pd.Series(model.feature_importance("gain"), index=model.feature_name())
    share = (gain / gain.sum()).sort_values(ascending=False)

    print("what the model relies on")

    for name, value in share.items():
        print(f"  {name:<26}{value:>6.1%}")


def main() -> None:
    found, trades = loops.load()
    inputs = features.build(found, trades)
    split = split_by_time(found)

    model = train(inputs, split)

    TRAINED.mkdir(exist_ok=True)
    model.save_model(MODEL)
    CUTOFF.write_text(f"{best_half_cutoff(model, inputs, split)}\n")

    print_split(split)
    print()
    print_table(baselines(split) + results(model, inputs, split))
    print()
    print_by_score(score(model, inputs.loc[split.test.index]), split.test["survived"])
    print()
    print_importance(model)


if __name__ == "__main__":
    main()
