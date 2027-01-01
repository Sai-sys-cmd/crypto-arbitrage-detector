import type { Stats } from "./engine";

export function EngineStats({ stats }: { stats: Stats }) {
  return (
    <ul className="stats">
      <li>
        <b>{stats.updatesPerSecond.toLocaleString("en-US")}</b> price updates a
        second
      </li>

      {stats.loops > 0 && (
        <li>
          <b>{Math.round(stats.latencyP50Ms)} ms</b> to spot a loop, 99% within{" "}
          <b>{Math.round(stats.latencyP99Ms)} ms</b>
        </li>
      )}

      <li>
        <b>
          {stats.booksLoaded} of {stats.books}
        </b>{" "}
        order books loaded
      </li>
    </ul>
  );
}
