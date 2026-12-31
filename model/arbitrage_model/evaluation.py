from dataclasses import dataclass

import pandas as pd
from sklearn.metrics import average_precision_score, precision_score, recall_score


@dataclass(frozen=True)
class Result:
    name: str
    picked: int
    precision: float
    recall: float
    pr_auc: float
    before_fees: float
    after_fees: float


def evaluate(
    name: str, loops: pd.DataFrame, scores: pd.Series, cutoff: float
) -> Result:
    survived = loops["survived"]
    picked = scores >= cutoff
    taken = loops[picked]

    return Result(
        name=name,
        picked=int(picked.sum()),
        precision=precision_score(survived, picked, zero_division=0),
        recall=recall_score(survived, picked),
        pr_auc=average_precision_score(survived, scores),
        before_fees=1000 * taken["delayed_profit_before_fees"].mean(),
        after_fees=1000 * taken["delayed_profit_after_fees"].mean(),
    )


def evaluate_best(
    name: str,
    loops: pd.DataFrame,
    scores: pd.Series,
    validation_scores: pd.Series,
) -> list[Result]:
    # the cutoffs are decided without looking at the test loops
    half = validation_scores.quantile(0.5)
    tenth = validation_scores.quantile(0.9)

    return [
        evaluate(f"{name}, best half", loops, scores, half),
        evaluate(f"{name}, best 10%", loops, scores, tenth),
    ]


def print_table(results: list[Result]) -> None:
    print(
        f"{'':<20}{'picked':>10}{'precision':>12}{'recall':>10}{'pr-auc':>10}"
        f"{'before fees':>14}{'after fees':>13}"
    )

    for result in results:
        print(
            f"{result.name:<20}{result.picked:>10,}{result.precision:>12.1%}"
            f"{result.recall:>10.1%}{result.pr_auc:>10.3f}"
            f"{result.before_fees:>14.3f}{result.after_fees:>13.2f}"
        )

    print()
    print("fees columns: average dollars per $1,000 loop after the 300 ms delay")
