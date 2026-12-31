import { currencyOf, exchangeOf } from "./graph/buildGraph";

export type Trade = { from: string; to: string; exchange: string };

// moving to the other exchange isn't a trade, we already hold coins on both
export function tradesIn(path: string[]): Trade[] {
  const trades: Trade[] = [];

  for (const [i, to] of path.entries()) {
    const from = path[i - 1];

    if (from && exchangeOf(from) === exchangeOf(to)) {
      trades.push({
        from: currencyOf(from),
        to: currencyOf(to),
        exchange: exchangeOf(to),
      });
    }
  }

  return trades;
}

// what a profit of 0.002 means if you trade $1,000
export function dollarsPerThousand(profit: number): string {
  const dollars = Math.abs(profit * 1000);
  const sign = profit < 0 ? "-" : "";

  if (dollars > 0 && dollars < 0.01) {
    return `${sign}<$0.01`;
  }

  return `${sign}$${dollars.toFixed(2)}`;
}
