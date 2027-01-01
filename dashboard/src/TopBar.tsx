import type { ProfitPoint, Stats } from "./engine";

const CODE = "https://github.com/Sai-sys-cmd/crypto-arbitrage-detector";

type Props = {
  isConnected: boolean;
  recordedAt: string | undefined;
  stats: Stats | undefined;
  today: ProfitPoint | undefined;
};

export function TopBar({ isConnected, recordedAt, stats, today }: Props) {
  const isLive = isConnected && !recordedAt && stats !== undefined;

  return (
    <header>
      <h1>Crypto arbitrage detector</h1>

      <p className={isLive ? "status live" : "status"} role="status">
        {statusText(isConnected, recordedAt, stats)}
      </p>

      <dl>
        <Stat name="Loops found in 24 hours" value={today?.everyLoop.loops} />
        <Stat
          name="Market updates per second"
          value={stats?.updatesPerSecond}
        />
        <Stat
          name="Time to spot a loop"
          value={stats?.latencyP50Ms}
          unit=" ms"
        />
        <Stat name="Markets watched" value={stats?.booksLoaded} />
      </dl>

      <a href={CODE}>GitHub</a>
    </header>
  );
}

type StatProps = { name: string; value: number | undefined; unit?: string };

function Stat({ name, value, unit = "" }: StatProps) {
  return (
    <div>
      <dt>{name}</dt>
      <dd>
        {value === undefined
          ? "-"
          : `${Math.round(value).toLocaleString("en-US")}${unit}`}
      </dd>
    </div>
  );
}

// says it when it's a recording, so nobody thinks that one is live
function statusText(
  isConnected: boolean,
  recordedAt: string | undefined,
  stats: Stats | undefined,
): string {
  if (recordedAt) {
    return `Recorded ${day(recordedAt)}`;
  }

  if (!isConnected) {
    return "Can't reach the engine, trying again";
  }

  return stats ? "Live" : "Connecting";
}

function day(time: string): string {
  return new Date(time).toLocaleDateString("en-US", {
    dateStyle: "medium",
    timeZone: "America/Toronto",
  });
}
