import type { Loop } from "./engine";
import { exchangeInfo } from "./exchanges";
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

// the same loop can't be found twice in the same millisecond
export function loopKey(loop: Loop): string {
  return `${Date.parse(loop.foundAt)} ${loop.path.join(" ")}`;
}

// like "USD to ETH on Kraken, then ETH to USD on Coinbase"
export function stepsOf(loop: Loop): string {
  return tradesIn(loop.path)
    .map(
      ({ from, to, exchange }) =>
        `${from} to ${to} on ${exchangeInfo(exchange).name}`,
    )
    .join(", then ");
}

export function timeOf(loop: Loop): string {
  return new Date(loop.foundAt).toLocaleTimeString("en-GB");
}

// what a profit of 0.002 means if you trade $1,000
export function dollarsPerThousand(profit: number): string {
  return dollars(profit * 1000);
}

export function dollars(amount: number): string {
  const size = Math.abs(amount);
  const sign = amount < 0 ? "-" : "";

  if (size > 0 && size < 0.01) {
    return `${sign}<$0.01`;
  }

  const decimals = size < 1000 ? 2 : 0;

  const digits = size.toLocaleString("en-US", {
    minimumFractionDigits: decimals,
    maximumFractionDigits: decimals,
  });

  return `${sign}$${digits}`;
}

export function percent(share: number): string {
  return `${Math.round(share * 100)}%`;
}
