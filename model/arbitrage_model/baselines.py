"""Prints the simple rules the model has to beat.

Usage: python -m arbitrage_model.baselines
"""

import pandas as pd

from arbitrage_model import loops
from arbitrage_model.evaluation import Result, evaluate, print_table
from arbitrage_model.split import Split, split_by_time


def baselines(split: Split) -> list[Result]:
    test = split.test

    # the bigger half of the gaps, decided without looking at the test loops
    cutoff = split.validation["profit_before_fees"].median()

    return [
        evaluate(
            "every loop", test["survived"], pd.Series(1.0, index=test.index), cutoff=1
        ),
        evaluate("big gaps only", test["survived"], test["profit_before_fees"], cutoff),
    ]


def main() -> None:
    found, _ = loops.load()
    split = split_by_time(found)

    for name in ("train", "validation", "test"):
        part = getattr(split, name)
        first = f"{part['found_at'].min():%b %d %H:%M}"
        last = f"{part['found_at'].max():%b %d %H:%M}"

        print(f"{name:<12}{len(part):>9,} loops   {first} to {last} UTC")

    print()
    print_table(baselines(split))


if __name__ == "__main__":
    main()
