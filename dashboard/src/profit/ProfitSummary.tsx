import { useState } from "react";
import type { ProfitPoint } from "../engine";
import { dollars } from "../loopText";
import { ProfitChart } from "./ProfitChart";

export function ProfitSummary({ points }: { points: ProfitPoint[] }) {
  const [pointedAt, setPointedAt] = useState<ProfitPoint>();
  const shown = pointedAt ?? points.at(-1);

  return (
    <section className="profit">
      <div className="title">
        <h2>Simulated profit, last 24 hours</h2>
        <p>Before fees</p>
      </div>

      {shown && (
        <dl>
          <div className="approved">
            <dt>Only loops the model picked</dt>
            <dd>{dollars(shown.approved.beforeFees * 1000)}</dd>
          </div>
          <div className="every">
            <dt>Every loop</dt>
            <dd>{dollars(shown.everyLoop.beforeFees * 1000)}</dd>
          </div>
        </dl>
      )}

      {shown ? (
        <ProfitChart
          points={points}
          pointedAt={pointedAt}
          onPoint={setPointedAt}
        />
      ) : (
        <p className="empty">
          No loops with a score yet. If this stays empty, check that the model
          is running.
        </p>
      )}

      <p className="caption">
        What $1,000 in each loop would make before fees. No real money is
        traded, and normal fees are bigger than these profits.
      </p>
    </section>
  );
}
