"""Checks what lower fees or faster orders would change on the last day.

Usage: python -m arbitrage_model.study [file to save the chart to]
"""

import math
import sys

import pandas as pd
from scipy.optimize import brentq

from arbitrage_model import features, loops
from arbitrage_model.split import Split, print_split, split_by_time
from arbitrage_model.train import score, train

# taker fees looked up jan 1 2027, the lowest ones need hundreds of millions in volume
FEES = {
    "no fees": 0,
    "0.01%": 0.0001,
    "0.02% coinbase's lowest": 0.0002,
    "0.05% kraken's lowest": 0.0005,
    "0.10%": 0.001,
    "0.80% kraken, new account": 0.008,
    "0.90% coinbase, new account": 0.009,
}


# dollars per $1,000 if every trade in the loop cost this fee
def dollars_with_fee(profit: pd.Series, trades: pd.Series, fee: float) -> pd.Series:
    return 1000 * ((1 + profit) * (1 - fee) ** trades - 1)


# where the average loop makes exactly nothing, empty if it loses even without fees
def break_even_fee(profit: pd.Series, trades: pd.Series) -> float:
    if profit.mean() <= 0:
        return math.nan

    return brentq(lambda fee: dollars_with_fee(profit, trades, fee).mean(), 0, 0.1)


# same cutoffs as train.py
def pick(inputs: pd.DataFrame, split: Split) -> dict[str, pd.Index]:
    model = train(inputs, split)
    scores = score(model, inputs.loc[split.test.index])
    validation_scores = score(model, inputs.loc[split.validation.index])

    return {
        "every loop": split.test.index,
        "model, best half": scores.index[scores >= validation_scores.quantile(0.5)],
        "model, best 10%": scores.index[scores >= validation_scores.quantile(0.9)],
    }


def fee_table(
    profit: pd.Series, trades: pd.Series, picks: dict[str, pd.Index]
) -> pd.DataFrame:
    return pd.DataFrame(
        {
            name: {
                label: dollars_with_fee(profit[ids], trades[ids], fee).mean()
                for label, fee in FEES.items()
            }
            for name, ids in picks.items()
        }
    )


# a loop that couldn't be filled anymore counts as gone
def survival_table(profits: pd.DataFrame, picks: dict[str, pd.Index]) -> pd.DataFrame:
    return pd.DataFrame(
        {name: (profits.loc[ids] > 0).mean() for name, ids in picks.items()}
    )


def dollars_table(profits: pd.DataFrame, picks: dict[str, pd.Index]) -> pd.DataFrame:
    return pd.DataFrame(
        {name: 1000 * profits.loc[ids].mean() for name, ids in picks.items()}
    )


def break_even_table(
    profits: pd.DataFrame, trades: pd.Series, picks: dict[str, pd.Index]
) -> pd.DataFrame:
    return pd.DataFrame(
        {
            name: {
                delay: break_even_fee(profit.dropna(), trades[profit.dropna().index])
                for delay, profit in profits.loc[ids].items()
            }
            for name, ids in picks.items()
        }
    )


# leaves out picks that have no result
def only(picks: dict[str, pd.Index], results: pd.Index) -> dict[str, pd.Index]:
    return {name: ids.intersection(results) for name, ids in picks.items()}


def print_table(title: str, table: pd.DataFrame, number_format: str) -> None:
    print(title)
    print(table.to_string(float_format=number_format.format, na_rep="never"))
    print()


def save_chart(path: str, survival: pd.DataFrame, break_even: float) -> None:
    # only needed here, so the scorer runs without it
    import matplotlib.pyplot as plt

    figure, (left, right) = plt.subplots(1, 2, figsize=(11, 4.2), layout="constrained")

    for name in ("every loop", "model, best 10%"):
        left.plot(survival.index, 100 * survival[name], marker="o", label=name)

    left.set_title("Gaps still there after waiting")
    left.set_xlabel("delay (ms)")
    left.set_ylabel("% of loops")
    left.set_ylim(0, 105)
    left.legend(frameon=False)

    labels = [
        "model's best 10%\nbreaks even at",
        "coinbase's lowest",
        "kraken's lowest",
    ]
    values = [100 * break_even, 0.02, 0.05]
    bars = right.barh(labels, values, color=["tab:orange", "tab:gray", "tab:gray"])

    right.bar_label(bars, fmt="%.2g%%", padding=4)
    right.invert_yaxis()
    right.set_xlim(0, 0.06)
    right.set_title("Fee per trade (a new account pays 0.8 to 0.9%)")
    right.set_xlabel("%")

    for axis in (left, right):
        axis.spines[["top", "right"]].set_visible(False)

    figure.savefig(path, dpi=150)


def main() -> None:
    found, trades = loops.load()
    inputs = features.build(found, trades)
    split = split_by_time(found)
    picks = pick(inputs, split)

    profit = found["delayed_profit_before_fees"].dropna()
    filled = only(picks, profit.index)
    fees = fee_table(profit, inputs["trades"], filled)

    # without the loops that have a hole in the recording right after them
    profits = loops.load_delays()
    on_time = only(picks, profits.index)
    survival = survival_table(profits, on_time)
    dollars = dollars_table(profits, on_time)

    break_even = break_even_table(profits, inputs["trades"], on_time)

    print_split(split)
    print()
    print_table(
        "average dollars per $1,000 after 300 ms, if every trade cost", fees, "{:.3f}"
    )

    print_table("still above 0 before fees, by delay in ms", survival, "{:.1%}")
    print_table(
        "average dollars per $1,000 before fees, by delay in ms", dollars, "{:.3f}"
    )

    print_table(
        "fee per trade where it breaks even, by delay in ms", break_even, "{:.4%}"
    )

    if len(sys.argv) > 1:
        save_chart(sys.argv[1], survival, break_even.loc[300, "model, best 10%"])


if __name__ == "__main__":
    main()
