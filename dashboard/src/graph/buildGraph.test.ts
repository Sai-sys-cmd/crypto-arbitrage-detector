import { expect, test } from "vitest";
import { type Market, buildGraph, lineId, marketDots } from "./buildGraph";

const markets: Market[] = ["kraken", "coinbase"].flatMap((exchange) =>
  ["BTC/USD", "ETH/USD", "BTC/EUR"].map((symbol) => ({ exchange, symbol })),
);

test("makes one dot per currency on each exchange", () => {
  const { dots } = buildGraph(markets);

  expect(dots.map((dot) => dot.id).sort()).toEqual([
    "BTC@coinbase",
    "BTC@kraken",
    "ETH@coinbase",
    "ETH@kraken",
    "EUR@coinbase",
    "EUR@kraken",
    "USD@coinbase",
    "USD@kraken",
  ]);
});

test("draws a line for every market and between the same currencies", () => {
  const { lines } = buildGraph(markets);

  expect(lines.filter((line) => line.isTrade)).toHaveLength(6);

  expect(
    lines
      .filter((line) => !line.isTrade)
      .map((line) => line.id)
      .sort(),
  ).toEqual([
    "BTC@coinbase BTC@kraken",
    "ETH@coinbase ETH@kraken",
    "EUR@coinbase EUR@kraken",
    "USD@coinbase USD@kraken",
  ]);
});

test("finds the same line in both directions", () => {
  const [btc, usd] = marketDots({ exchange: "kraken", symbol: "BTC/USD" });
  const ids = buildGraph(markets).lines.map((line) => line.id);

  expect(lineId(btc, usd)).toBe(lineId(usd, btc));
  expect(ids).toContain(lineId(usd, btc));
});
