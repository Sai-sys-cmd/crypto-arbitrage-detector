import { useEffect, useRef, useState } from "react";
import { LoopList } from "./LoopList";
import { ScoreChart } from "./ScoreChart";
import { TopBar } from "./TopBar";
import type { Engine, Loop, Price, ProfitPoint, Stats } from "./engine";
import { GraphScene } from "./graph/GraphScene";
import { buildGraph } from "./graph/buildGraph";
import { loopKey, stepsOf } from "./loopText";
import { ProfitSummary } from "./profit/ProfitSummary";

const LOOPS_SHOWN = 50;
const STATS_REFRESH_MS = 5000;

// a whole day of points is a lot to download
const PROFIT_REFRESH_MS = 15000;

export function App({ engine }: { engine: Engine }) {
  const canvas = useRef<HTMLCanvasElement>(null);
  const scene = useRef<GraphScene>(null);
  const [isConnected, setConnected] = useState(true);
  const [markets, setMarkets] = useState<Price[]>([]);
  const [loops, setLoops] = useState<Loop[]>([]);
  const [pointedAt, setPointedAt] = useState<Loop>();
  const [profit, setProfit] = useState<ProfitPoint[]>([]);
  const [stats, setStats] = useState<Stats>();

  useEffect(
    () =>
      engine.listen({
        onConnect: () => {
          setConnected(true);
          engine.fetchPrices().then(setMarkets, console.error);
          engine.fetchLoops().then(setLoops, console.error);
        },
        onDisconnect: () => setConnected(false),
        onPrices: (prices) => scene.current?.flicker(prices),
        onLoop: (loop) => {
          scene.current?.lightUp(loop.path, loop.survived);
          setLoops((old) => addLoop(old, loop));
        },
      }),
    [engine],
  );

  useEffect(() => {
    if (!isConnected) {
      return;
    }

    const refreshStats = () =>
      engine.fetchStats().then(setStats, console.error);

    const refreshProfit = () =>
      engine.fetchProfit().then(setProfit, console.error);

    refreshStats();
    refreshProfit();

    const statsTimer = setInterval(refreshStats, STATS_REFRESH_MS);
    const profitTimer = setInterval(refreshProfit, PROFIT_REFRESH_MS);

    return () => {
      clearInterval(statsTimer);
      clearInterval(profitTimer);
    };
  }, [engine, isConnected]);

  // skips react for the drawing, it changes 60 times a second
  useEffect(() => {
    if (!canvas.current || markets.length === 0) {
      return;
    }

    const newScene = new GraphScene(canvas.current, buildGraph(markets));
    scene.current = newScene;

    return () => newScene.stop();
  }, [markets]);

  function showOnGraph(loop: Loop | undefined) {
    setPointedAt(loop);

    if (loop) {
      scene.current?.hold(loop.path, loop.survived);
    } else {
      scene.current?.letGo();
    }
  }

  return (
    <main>
      <TopBar
        isConnected={isConnected}
        recordedAt={engine.recordedAt}
        stats={stats}
        today={profit.at(-1)}
      />

      <section className="graph">
        <canvas
          ref={canvas}
          role="img"
          aria-label="Graph of every currency on Kraken and Coinbase and the trades between them"
        />

        <p className="caption">
          {pointedAt
            ? stepsOf(pointedAt)
            : "Each dot is a currency on an exchange, each line is a trade. A loop lights up when it ends with more money than it started with. Gold means the profit was still there 300 ms later, red means it was gone."}
        </p>
      </section>

      <LoopList loops={loops} onPoint={showOnGraph} />
      <ProfitSummary points={profit} />
      <ScoreChart />
    </main>
  );
}

// it can already be in the list if it was found while the list was loading
function addLoop(loops: Loop[], loop: Loop): Loop[] {
  const others = loops.filter((other) => loopKey(other) !== loopKey(loop));

  return [loop, ...others].slice(0, LOOPS_SHOWN);
}
