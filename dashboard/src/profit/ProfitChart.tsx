import type { PointerEvent } from "react";
import type { ProfitPoint } from "../engine";
import { dollars } from "../loopText";
import { position, rangeOf, ticks } from "./scale";

type Props = {
  points: ProfitPoint[];
  pointedAt: ProfitPoint | undefined;
  onPoint: (point: ProfitPoint | undefined) => void;
};

// goes by loops instead of time, the engine isn't always on
export function ProfitChart({ points, pointedAt, onPoint }: Props) {
  const loopCount = points.at(-1)?.everyLoop.loops ?? 0;
  const every = points.map((point) => point.everyLoop.beforeFees * 1000);
  const approved = points.map((point) => point.approved.beforeFees * 1000);
  const range = rangeOf([...every, ...approved]);

  const across = (point: ProfitPoint) =>
    (100 * point.everyLoop.loops) / loopCount;
  const down = (amount: number) => 100 * (1 - position(amount, range));

  const line = (amounts: number[]) =>
    [
      `0,${down(0)}`,
      ...points.map((point, i) => `${across(point)},${down(amounts[i]!)}`),
    ].join(" ");

  function pointAt(event: PointerEvent<HTMLDivElement>) {
    const box = event.currentTarget.getBoundingClientRect();
    const loops = (loopCount * (event.clientX - box.left)) / box.width;

    onPoint(points.find((point) => point.everyLoop.loops >= loops));
  }

  return (
    <div className="chart">
      <div
        className="plot"
        onPointerMove={pointAt}
        onPointerLeave={() => onPoint(undefined)}
      >
        {ticks(range).map((amount) => (
          <span
            key={amount}
            className="tick"
            style={{ top: `${down(amount)}%` }}
          >
            {dollars(amount)}
          </span>
        ))}

        <svg
          viewBox="0 0 100 100"
          preserveAspectRatio="none"
          role="img"
          aria-label="Profit before fees as more loops are found, for every loop and for the model's picks"
        >
          {ticks(range).map((amount) => (
            <line
              key={amount}
              className={amount === 0 ? "zero" : "grid"}
              x2="100"
              y1={down(amount)}
              y2={down(amount)}
            />
          ))}

          <polyline className="every" points={line(every)} />
          <polyline className="approved" points={line(approved)} />

          {pointedAt && (
            <line
              className="pointer"
              x1={across(pointedAt)}
              x2={across(pointedAt)}
              y2="100"
            />
          )}
        </svg>
      </div>

      <p className="axis">
        <span>First loop</span>
        <span>Loop {loopCount.toLocaleString("en-US")}</span>
      </p>
    </div>
  );
}
