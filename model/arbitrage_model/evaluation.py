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


def evaluate(
    name: str, survived: pd.Series, scores: pd.Series, cutoff: float
) -> Result:
    picked = scores >= cutoff

    return Result(
        name=name,
        picked=int(picked.sum()),
        precision=precision_score(survived, picked, zero_division=0),
        recall=recall_score(survived, picked),
        pr_auc=average_precision_score(survived, scores),
    )


def print_table(results: list[Result]) -> None:
    print(f"{'':<24}{'picked':>10}{'precision':>12}{'recall':>10}{'pr-auc':>10}")

    for result in results:
        print(
            f"{result.name:<24}{result.picked:>10,}{result.precision:>12.1%}"
            f"{result.recall:>10.1%}{result.pr_auc:>10.3f}"
        )
