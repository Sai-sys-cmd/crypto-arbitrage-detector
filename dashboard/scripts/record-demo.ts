// records what the dashboard gets, for the demo
// start the engine with scripts/dev.sh first
// usage: npm run record-demo [minutes]
import { writeFile } from "node:fs/promises";
import type { Loop, Price } from "../src/engine.ts";
import { liveEngine } from "../src/liveEngine.ts";
import type { RecordedEvent, Recording } from "../src/recordedEngine.ts";

const FILE = new URL("../demo/recording.json", import.meta.url);
const STATS_MS = 5000;

const length = Number(process.argv[2] ?? 5) * 60_000;
const engine = liveEngine("http://localhost:8080");

const [prices, loops, profit, stats] = await Promise.all([
  engine.fetchPrices(),
  engine.fetchLoops(),
  engine.fetchProfit(),
  engine.fetchStats(),
]);

const market = (price: Price) => `${price.symbol} ${price.exchange}`;
const positions = new Map(prices.map((price, i) => [market(price), i]));
const newest = loops[0]?.foundAt ?? "";

const recordedAt = new Date().toISOString();
const started = performance.now();
const events: RecordedEvent[] = [];

function add(event: Omit<RecordedEvent, "at">) {
  events.push({ at: Math.round(performance.now() - started), ...event });
}

engine.listen({
  onConnect: () => console.log(`Recording for ${length / 60_000} min...`),

  onDisconnect: () => {
    console.error("Lost the engine, nothing saved.");
    process.exit(1);
  },

  onPrices: (changed) =>
    add({ changed: changed.flatMap((p) => positions.get(market(p)) ?? []) }),

  // the first ones can already be in the list from above
  onLoop: (loop: Loop) => {
    if (loop.foundAt > newest) {
      add({ loop });
    }
  },
});

const timer = setInterval(
  () => engine.fetchStats().then((stats) => add({ stats })),
  STATS_MS,
);

await new Promise((resolve) => setTimeout(resolve, length));
clearInterval(timer);

const recording: Recording = {
  recordedAt,
  length,
  prices,
  loops,
  profit,
  stats,
  events,
};

await writeFile(FILE, JSON.stringify(recording));
console.log(`Saved ${events.filter((event) => event.loop).length} loops.`);
process.exit();
