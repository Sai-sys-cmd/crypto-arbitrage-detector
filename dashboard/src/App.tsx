import { useEffect, useRef, useState } from "react";
import { type Loop, type Price, fetchPrices, listen } from "./engine";
import { exchangeInfo } from "./exchanges";
import { GraphScene } from "./graph/GraphScene";
import { buildGraph } from "./graph/buildGraph";
import { dollarsPerThousand, tradesIn } from "./loopText";

export function App() {
  const canvas = useRef<HTMLCanvasElement>(null);
  const scene = useRef<GraphScene>(null);
  const [markets, setMarkets] = useState<Price[]>([]);
  const [isConnected, setConnected] = useState(true);
  const [latest, setLatest] = useState<Loop>();

  useEffect(
    () =>
      listen({
        onConnect: () => {
          setConnected(true);
          fetchPrices().then(setMarkets, console.error);
        },
        onDisconnect: () => setConnected(false),
        onPrices: (prices) => scene.current?.flicker(prices),
        onLoop: (loop) => {
          scene.current?.lightUp(loop.path, loop.survived);
          setLatest(loop);
        },
      }),
    [],
  );

  // skips react for the drawing, it changes 60 times a second
  useEffect(() => {
    if (!canvas.current || markets.length === 0) {
      return;
    }

    const newScene = new GraphScene(canvas.current, buildGraph(markets));
    scene.current = newScene;

    return () => newScene.stop();
  }, [markets]);

  return (
    <main>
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

      {isConnected ? (
        <LatestLoop loop={latest} />
      ) : (
        <p className="caption" role="status">
          Can't reach the engine. Trying again every 3 seconds.
        </p>
      )}
    </main>
  );
}

function LatestLoop({ loop }: { loop: Loop | undefined }) {
  if (!loop) {
    return <p className="caption">Waiting for the first loop.</p>;
  }

  return (
    <div className="caption">
      <ol>
        {tradesIn(loop.path).map((trade) => (
          <li key={`${trade.exchange} ${trade.from} ${trade.to}`}>
            {trade.from} to {trade.to}{" "}
            <span style={{ color: exchangeInfo(trade.exchange).color }}>
              {exchangeInfo(trade.exchange).name}
            </span>
          </li>
        ))}
      </ol>

      <p className={loop.survived ? "survived" : "gone"}>
        {dollarsPerThousand(loop.profitBeforeFees)} on $1,000 before fees,{" "}
        {loop.survived ? "still there" : "gone"} after 300 ms
      </p>
    </div>
  );
}
