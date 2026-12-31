"""Prints the simple rules the model has to beat.

Usage: python -m arbitrage_model.baselines
"""

import pandas as pd

from arbitrage_model import loops
from arbitrage_model.evaluation import Result, evaluate, evaluate_best, print_table
from arbitrage_model.split import Split, print_split, split_by_time


def baselines(split: Split) -> list[Result]:
    test = split.test
    same_score = pd.Series(1.0, index=test.index)

    return [
        evaluate("every loop", test, same_score, cutoff=1),
        *evaluate_best(
            "gap size",
            test,
            test["profit_before_fees"],
            split.validation["profit_before_fees"],
        ),
    ]


def main() -> None:
    found, _ = loops.load()
    split = split_by_time(found)

    print_split(split)
    print()
    print_table(baselines(split))


if __name__ == "__main__":
    main()
