import { afterEach, beforeEach, expect, test, vi } from "vitest";
import { isRunning } from "./demoEngine";
import type { Engine, Stats } from "./engine";

beforeEach(() => void vi.useFakeTimers());
afterEach(() => void vi.useRealTimers());

test("uses the server when it has prices", async () => {
  expect(await isRunning(engineWith(async () => stats(60)))).toBe(true);
});

test("doesn't use it before the first prices are in", async () => {
  expect(await isRunning(engineWith(async () => stats(0)))).toBe(false);
});

test("doesn't use it when it's down", async () => {
  const down = engineWith(() => Promise.reject(new TypeError("fetch failed")));

  expect(await isRunning(down)).toBe(false);
});

test("stops waiting for an answer after 3 seconds", async () => {
  const answer = isRunning(engineWith(() => new Promise(() => {})));
  await vi.advanceTimersByTimeAsync(3000);

  expect(await answer).toBe(false);
});

function engineWith(fetchStats: () => Promise<Stats>): Engine {
  return { fetchStats } as Engine;
}

function stats(booksLoaded: number): Stats {
  return {
    loops: 0,
    updatesPerSecond: 0,
    latencyP50Ms: 0,
    latencyP99Ms: 0,
    booksLoaded,
    books: 60,
  };
}
