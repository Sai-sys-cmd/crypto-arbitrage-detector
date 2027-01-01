import { useEffect, useRef, useState } from "react";
import { DemoNote } from "./DemoNote";
import { EngineStats } from "./EngineStats";
import { LoopList } from "./LoopList";
import type { Engine, Loop, Price, ProfitPoint, Stats } from "./engine";
import { GraphScene } from "./graph/GraphScene";
import { buildGraph } from "./graph/buildGraph";
import { loopKey } from "./loopText";
import { ProfitSummary } from "./profit/ProfitSummary";

const LOOPS_SHOWN = 50;
const STATS_REFRESH_MS = 5000;

// a whole day of points is a lot to download
const PROFIT_REFRESH_MS = 15000;

type Props = {
  engine: Engine;
  isDemo: boolean;
};

export function App({ engine, isDemo }: Props) {
  const canvas = useRef<HTMLCanvasElement>(null);
  const scene = useRef<GraphScene>(null);
  const [isConnected, setConnected] = useState(true);
  const [markets, setMarkets] = useState<Price[]>([]);
  const [loops, setLoops] = useState<Loop[]>([]);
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
    if (loop) {
      scene.current?.hold(loop.path, loop.survived);
    } else {
      scene.current?.letGo();
    }
  }

  return (
    <main>
      <div className="graph">
        <canvas
          ref={canvas}
          role="img"
          aria-label="Graph of every currency on Kraken and Coinbase and the trades between them"
        />

        <header>
          <h1>Crypto arbitrage detector</h1>
          <p>
            Every dot is a currency on an exchange, every line is a trade. When
            trading in a circle would end with more money than it started, that
            circle lights up.
          </p>
        </header>

        {isDemo && <DemoNote recordedAt={engine.recordedAt} />}

        {isConnected ? (
          stats && <EngineStats stats={stats} />
        ) : (
          <p className="stats" role="status">
            Can't reach the engine. Trying again every 3 seconds.
          </p>
        )}
      </div>

      <div className="panel">
        <ProfitSummary points={profit} />
        <LoopList loops={loops} onPoint={showOnGraph} />
      </div>
    </main>
  );
}

// it can already be in the list if it was found while the list was loading
function addLoop(loops: Loop[], loop: Loop): Loop[] {
  const others = loops.filter((other) => loopKey(other) !== loopKey(loop));

  return [loop, ...others].slice(0, LOOPS_SHOWN);
}
