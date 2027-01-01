import { afterEach, beforeEach, expect, test, vi } from "vitest";
import type { Listener, Loop, ProfitPoint } from "./engine";
import { type Recording, addToProfit, recordedEngine } from "./recordedEngine";

beforeEach(() => void vi.useFakeTimers());

afterEach(() => {
  vi.restoreAllMocks();
  vi.useRealTimers();
});

const loop: Loop = {
  path: ["USD@kraken", "BTC@kraken", "BTC@coinbase", "USD@coinbase"],
  foundAt: "2027-01-01T09:11:13.270060Z",
  profitBeforeFees: 0.002,
  profitAfterFees: -0.015,
  survived: true,
  delayedProfitBeforeFees: 0.001,
  delayedProfitAfterFees: -0.016,
  score: 0.8,
  approved: true,
};

const stats = {
  loops: 1,
  updatesPerSecond: 1500,
  latencyP50Ms: 24,
  latencyP99Ms: 40,
  booksLoaded: 2,
  books: 2,
};

const recording: Recording = {
  recordedAt: "2027-01-01T09:11:00Z",
  length: 1000,
  prices: [
    { exchange: "kraken", symbol: "BTC/USD", bid: 1, ask: 2 },
    { exchange: "coinbase", symbol: "BTC/USD", bid: 1, ask: 2 },
  ],
  loops: [],
  profit: [],
  stats,
  events: [
    { at: 200, changed: [1] },
    { at: 500, loop },
    { at: 600, stats: { ...stats, loops: 2 } },
  ],
};

function listener() {
  return {
    onConnect: vi.fn<Listener["onConnect"]>(),
    onDisconnect: vi.fn<Listener["onDisconnect"]>(),
    onPrices: vi.fn<Listener["onPrices"]>(),
    onLoop: vi.fn<Listener["onLoop"]>(),
  };
}

test("plays everything at the time it happened", async () => {
  const engine = recordedEngine(recording);
  const page = listener();
  engine.listen(page);

  expect(page.onConnect).toHaveBeenCalledOnce();

  vi.advanceTimersByTime(250);
  expect(page.onPrices).toHaveBeenCalledExactlyOnceWith([recording.prices[1]]);
  expect(page.onLoop).not.toHaveBeenCalled();

  vi.advanceTimersByTime(400);
  expect(page.onLoop).toHaveBeenCalledExactlyOnceWith(loop);
  expect((await engine.fetchStats()).loops).toBe(2);
  expect((await engine.fetchProfit()).at(-1)?.everyLoop.loops).toBe(1);
});

test("starts again from the beginning", async () => {
  const engine = recordedEngine(recording);
  const page = listener();
  engine.listen(page);

  vi.advanceTimersByTime(1050);
  expect(page.onConnect).toHaveBeenCalledTimes(2);
  expect(await engine.fetchProfit()).toEqual([]);

  vi.advanceTimersByTime(600);
  expect(page.onLoop).toHaveBeenCalledTimes(2);
});

test("doesn't catch up all at once after the tab was hidden", () => {
  const page = listener();
  recordedEngine(recording).listen(page);

  // the clock moves on but the browser didn't run the timer
  const now = performance.now();
  vi.spyOn(performance, "now").mockReturnValue(now + 900);
  vi.advanceTimersByTime(50);

  expect(page.onLoop).not.toHaveBeenCalled();
});

test("stops when the page is done listening", () => {
  const page = listener();
  const stop = recordedEngine(recording).listen(page);

  stop();
  vi.advanceTimersByTime(5000);

  expect(page.onLoop).not.toHaveBeenCalled();
});

test("adds a loop to the same minute or starts a new one", () => {
  const first = addToProfit([], loop);
  const second = addToProfit(first, { ...loop, approved: false });

  const third = addToProfit(second, {
    ...loop,
    foundAt: "2027-01-01T09:12:00.5Z",
    survived: false,
    delayedProfitBeforeFees: -0.003,
  });

  expect(second).toHaveLength(1);
  expect(second[0]?.everyLoop.loops).toBe(2);
  expect(second[0]?.approved.loops).toBe(1);

  expect(third.map((point) => point.minute)).toEqual([
    "2027-01-01T09:11:00Z",
    "2027-01-01T09:12:00Z",
  ]);

  expect(third[1]?.everyLoop).toMatchObject({ loops: 3, survived: 2 });
  expect(third[1]?.everyLoop.beforeFees).toBeCloseTo(-0.001);
});

test("leaves out loops without a score", () => {
  const points: ProfitPoint[] = [];

  expect(addToProfit(points, { ...loop, approved: null })).toBe(points);
});
