import { useState } from "react";
import type { ProfitPoint, Total } from "../engine";
import { dollars, percent } from "../loopText";
import { ProfitChart } from "./ProfitChart";

export function ProfitSummary({ points }: { points: ProfitPoint[] }) {
  const [pointedAt, setPointedAt] = useState<ProfitPoint>();
  const shown = pointedAt ?? points.at(-1);

  return (
    <section>
      <h2>If you put $1,000 into each loop</h2>

      {shown ? (
        <>
          <p className="note">
            Added up over the last 24 hours. The chart is before fees.
          </p>

          <ProfitChart
            points={points}
            pointedAt={pointedAt}
            onPoint={setPointedAt}
          />

          <table className="totals">
            <thead>
              <tr>
                <th scope="col">
                  <span className="hidden">Which loops</span>
                </th>
                <th scope="col">Loops</th>
                <th scope="col">Lasted 300&nbsp;ms</th>
                <th scope="col">Before fees</th>
                <th scope="col">After fees</th>
              </tr>
            </thead>

            <tbody>
              <TotalRow name="Every loop" id="every" total={shown.everyLoop} />
              <TotalRow
                name="Model's picks"
                id="approved"
                total={shown.approved}
              />
            </tbody>
          </table>
        </>
      ) : (
        <p className="note">
          No loops with a score yet. If this stays empty, check that the model
          is running.
        </p>
      )}
    </section>
  );
}

type TotalRowProps = { name: string; id: string; total: Total };

function TotalRow({ name, id, total }: TotalRowProps) {
  return (
    <tr className={id}>
      <th scope="row">{name}</th>
      <td>{total.loops.toLocaleString("en-US")}</td>
      <td>{total.loops > 0 ? percent(total.survived / total.loops) : "-"}</td>
      <td>{dollars(total.beforeFees * 1000)}</td>
      <td>{dollars(total.afterFees * 1000)}</td>
    </tr>
  );
}
