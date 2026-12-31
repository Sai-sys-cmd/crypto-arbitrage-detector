from dataclasses import dataclass
from datetime import timedelta

import pandas as pd

# a full day, so it has every hour in it
TEST = timedelta(hours=24)
VALIDATION = timedelta(hours=12)


@dataclass(frozen=True)
class Split:
    train: pd.DataFrame
    validation: pd.DataFrame
    test: pd.DataFrame


def split_by_time(
    loops: pd.DataFrame, validation: timedelta = VALIDATION, test: timedelta = TEST
) -> Split:
    test_start = loops["found_at"].max() - test
    validation_start = test_start - validation

    # a loop's result has to be known before the next part starts
    return Split(
        train=loops[loops["finished_at"] < validation_start],
        validation=loops[
            (loops["found_at"] >= validation_start)
            & (loops["finished_at"] < test_start)
        ],
        test=loops[loops["found_at"] >= test_start],
    )


def print_split(split: Split) -> None:
    for name in ("train", "validation", "test"):
        part = getattr(split, name)
        first = f"{part['found_at'].min():%b %d %H:%M}"
        last = f"{part['found_at'].max():%b %d %H:%M}"

        print(f"{name:<12}{len(part):>9,} loops   {first} to {last} UTC")
