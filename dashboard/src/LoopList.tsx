import { useState } from "react";
import type { Loop } from "./engine";
import { exchangeInfo } from "./exchanges";
import {
  dollarsPerThousand,
  loopKey,
  percent,
  timeOf,
  tradesIn,
} from "./loopText";

type Props = {
  loops: Loop[];
  onPoint: (loop: Loop | undefined) => void;
};

export function LoopList({ loops, onPoint }: Props) {
  // new loops come in too fast to read, so it stops while you point at it
  const [paused, setPaused] = useState<Loop[]>();

  function resume() {
    setPaused(undefined);
    onPoint(undefined);
  }

  return (
    <section className="loops">
      <div className="title">
        <h2>Latest loops</h2>
        <p>{paused ? "Paused" : "Profit on $1,000, before fees"}</p>
      </div>

      <div
        className="scroll"
        onPointerEnter={() => setPaused(loops)}
        onPointerLeave={resume}
      >
        <table>
          <thead>
            <tr>
              <th scope="col">Time</th>
              <th scope="col">Loop</th>
              <th scope="col">Profit</th>
              <th scope="col">
                Chance
                <br />
                it lasts
              </th>
              <th scope="col">
                300 ms
                <br />
                later
              </th>
            </tr>
          </thead>

          <tbody>
            {(paused ?? loops).map((loop) => (
              <tr key={loopKey(loop)} onPointerEnter={() => onPoint(loop)}>
                <td className="time">{timeOf(loop)}</td>
                <td>
                  <Path path={loop.path} />
                </td>
                <td>{dollarsPerThousand(loop.profitBeforeFees)}</td>
                <td className={loop.approved ? undefined : "skipped"}>
                  {loop.score === null ? "-" : percent(loop.score)}
                </td>
                <td className={loop.survived ? "survived" : "gone"}>
                  {loop.delayedProfitBeforeFees === null
                    ? "gone"
                    : dollarsPerThousand(loop.delayedProfitBeforeFees)}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
  );
}

// the line between two currencies has the color of the exchange it's traded on
function Path({ path }: { path: string[] }) {
  const trades = tradesIn(path);

  return (
    <span>
      {trades[0]?.from}

      {trades.map((trade, i) => (
        <span key={i} className="step">
          <span
            className="trade"
            style={{ background: exchangeInfo(trade.exchange).color }}
          >
            <span className="hidden">
              {" "}
              on {exchangeInfo(trade.exchange).name} to{" "}
            </span>
          </span>
          {trade.to}
        </span>
      ))}
    </span>
  );
}
