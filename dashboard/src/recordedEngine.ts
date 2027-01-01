import type { Engine, Loop, Price, ProfitPoint, Stats, Total } from "./engine";

// what the page would have got from the engine, times are in ms from the start
export type Recording = {
  recordedAt: string;
  length: number;
  prices: Price[];
  loops: Loop[];
  profit: ProfitPoint[];
  stats: Stats;
  events: RecordedEvent[];
};

// changed has the positions in prices, the graph only needs to know which ones
export type RecordedEvent = {
  at: number;
  changed?: number[];
  loop?: Loop;
  stats?: Stats;
};

const STEP_MS = 50;

// plays it over and over
export function recordedEngine(recording: Recording): Engine {
  let profit = recording.profit;
  let stats = recording.stats;

  return {
    recordedAt: recording.recordedAt,
    fetchPrices: async () => recording.prices,
    fetchLoops: async () => recording.loops,
    fetchProfit: async () => profit,
    fetchStats: async () => stats,

    listen: (listener) => {
      let time = 0;
      let next = 0;
      let lastStep = performance.now();

      function restart() {
        time = 0;
        next = 0;
        profit = recording.profit;
        stats = recording.stats;
        listener.onConnect();
      }

      function play(event: RecordedEvent) {
        if (event.changed) {
          listener.onPrices(
            event.changed.flatMap((i) => recording.prices[i] ?? []),
          );
        }

        if (event.loop) {
          profit = addToProfit(profit, event.loop);
          listener.onLoop(event.loop);
        }

        stats = event.stats ?? stats;
      }

      function step() {
        const now = performance.now();

        // browsers slow this down in hidden tabs, so it can't catch up all at once
        time += Math.min(now - lastStep, 4 * STEP_MS);
        lastStep = now;

        if (time >= recording.length) {
          restart();
        }

        let event = recording.events[next];

        while (event && event.at <= time) {
          play(event);
          next++;
          event = recording.events[next];
        }
      }

      restart();
      const timer = setInterval(step, STEP_MS);

      return () => clearInterval(timer);
    },
  };
}

// the same way the engine adds them up, loops without a score don't count
export function addToProfit(points: ProfitPoint[], loop: Loop): ProfitPoint[] {
  if (loop.approved === null) {
    return points;
  }

  const last = points.at(-1);
  const minute = `${loop.foundAt.slice(0, 16)}:00Z`;

  const point = {
    minute,
    everyLoop: addLoop(last?.everyLoop, loop),
    approved: loop.approved
      ? addLoop(last?.approved, loop)
      : (last?.approved ?? NOTHING),
  };

  return [...(last?.minute === minute ? points.slice(0, -1) : points), point];
}

const NOTHING: Total = { loops: 0, survived: 0, beforeFees: 0, afterFees: 0 };

function addLoop(total: Total = NOTHING, loop: Loop): Total {
  return {
    loops: total.loops + 1,
    survived: total.survived + (loop.survived ? 1 : 0),
    beforeFees: total.beforeFees + (loop.delayedProfitBeforeFees ?? 0),
    afterFees: total.afterFees + (loop.delayedProfitAfterFees ?? 0),
  };
}
