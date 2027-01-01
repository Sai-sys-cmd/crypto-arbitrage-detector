import { useState } from "react";
import type { Loop } from "./engine";
import { exchangeInfo } from "./exchanges";
import { dollarsPerThousand, loopKey, percent, tradesIn } from "./loopText";

type Props = {
  loops: Loop[];
  onPoint: (loop: Loop | undefined) => void;
};

export function LoopList({ loops, onPoint }: Props) {
  // new loops come in too fast to read, so it stops while you point at it
  const [paused, setPaused] = useState<Loop[]>();
  const [pointedAt, setPointedAt] = useState<Loop>();

  function point(loop: Loop | undefined) {
    setPointedAt(loop);
    onPoint(loop);
  }

  function resume() {
    setPaused(undefined);
    point(undefined);
  }

  return (
    <section className="loops">
      <h2>Newest loops</h2>

      <p className="note">
        {pointedAt
          ? `Paused. With fees, this one turns $1,000 into ${dollarsPerThousand(1 + pointedAt.profitAfterFees)}.`
          : "On $1,000, before fees. Point at one to see it on the graph."}
      </p>

      <div
        className="scroll"
        onPointerEnter={() => setPaused(loops)}
        onPointerLeave={resume}
      >
        <table>
          <thead>
            <tr>
              <th scope="col">Loop</th>
              <th scope="col">Gap</th>
              <th scope="col">Chance to last</th>
              <th scope="col">After 300&nbsp;ms</th>
            </tr>
          </thead>

          <tbody>
            {(paused ?? loops).map((loop) => (
              <tr key={loopKey(loop)} onPointerEnter={() => point(loop)}>
                <td>
                  <Path path={loop.path} />
                </td>
                <td>{dollarsPerThousand(loop.profitBeforeFees)}</td>
                <td className={loop.approved ? "picked" : "skipped"}>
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

        {loops.length === 0 && <p className="note">Waiting for the first.</p>}
      </div>
    </section>
  );
}

// the line between two currencies has the color of the exchange it's traded on
function Path({ path }: { path: string[] }) {
  const trades = tradesIn(path);

  return (
    <span className="path">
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
