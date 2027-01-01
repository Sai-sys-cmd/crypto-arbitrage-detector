import { expect, test } from "vitest";
import { buildGraph } from "./buildGraph";
import { MAX_X, MAX_Y, arrange, swing } from "./layout";

// the same pairs as the engine
const pairs = [
  ..."BTC ETH SOL ZEC XRP USDT HYPE TAO LTC DOGE LINK VVV NEAR SUI UNI ADA XLM STRK PUMP ENA ALGO"
    .split(" ")
    .map((coin) => `${coin}/USD`),
  ..."USDC BTC ETH USDT SOL".split(" ").map((coin) => `${coin}/EUR`),
  ..."USDC BTC USDT".split(" ").map((coin) => `${coin}/GBP`),
  "BTC/USDT",
];

const graph = buildGraph(
  ["kraken", "coinbase"].flatMap((exchange) =>
    pairs.map((symbol) => ({ exchange, symbol })),
  ),
);

test("has 50 dots and 85 lines", () => {
  expect(graph.dots).toHaveLength(50);
  expect(graph.lines).toHaveLength(85);
});

test("mirrors the two exchanges, kraken on the left", () => {
  const positions = arrange(graph);

  for (const { currency } of graph.dots) {
    const kraken = positions.get(`${currency}@kraken`)!;
    const coinbase = positions.get(`${currency}@coinbase`)!;

    expect(kraken.x).toBeLessThan(0);
    expect(kraken).toEqual({ ...coinbase, x: -coinbase.x });
  }
});

test("puts every dot somewhere on the screen, not on top of each other", () => {
  const points = [...arrange(graph).values()];

  for (const [i, a] of points.entries()) {
    expect(Math.abs(a.x)).toBeLessThanOrEqual(2.31);
    expect(Math.abs(a.y)).toBeLessThanOrEqual(1.01);

    for (const b of points.slice(i + 1)) {
      expect(Math.hypot(a.x - b.x, a.y - b.y)).toBeGreaterThan(0.2);
    }
  }
});

test("never swings into the exchange names", () => {
  const points = [...arrange(graph).values()];
  let widest = 0;
  let highest = 0;

  // ten minutes of turning
  for (let time = 0; time < 600_000; time += 100) {
    for (const [i, point] of points.entries()) {
      const { x, y } = swing(point, i, time);

      widest = Math.max(widest, Math.abs(x));
      highest = Math.max(highest, Math.abs(y));
    }
  }

  expect(widest).toBeLessThanOrEqual(MAX_X);
  expect(highest).toBeLessThanOrEqual(MAX_Y);
});

test("looks the same every time", () => {
  expect(arrange(graph)).toEqual(arrange(graph));
});
