import { Client } from "@stomp/stompjs";

export type Price = {
  exchange: string;
  symbol: string;
  bid: number | null;
  ask: number | null;
};

// profits are fractions, 0.002 means $1000 turns into $1002
export type Loop = {
  path: string[];
  foundAt: string;
  profitBeforeFees: number;
  profitAfterFees: number;
  survived: boolean;
  delayedProfitBeforeFees: number | null;
  delayedProfitAfterFees: number | null;
  score: number | null;
  approved: boolean | null;
};

// added up over every loop so far, not per loop
export type Total = {
  loops: number;
  survived: number;
  beforeFees: number;
  afterFees: number;
};

export type ProfitPoint = {
  minute: string;
  everyLoop: Total;
  approved: Total;
};

export type Stats = {
  loops: number;
  updatesPerSecond: number;
  latencyP50Ms: number;
  latencyP99Ms: number;
  booksLoaded: number;
  books: number;
};

type Listener = {
  onConnect: () => void;
  onDisconnect: () => void;
  onPrices: (prices: Price[]) => void;
  onLoop: (loop: Loop) => void;
};

export const fetchPrices = () => get<Price[]>("/api/prices");
export const fetchLoops = () => get<Loop[]>("/api/loops");
export const fetchProfit = () => get<ProfitPoint[]>("/api/profit");
export const fetchStats = () => get<Stats>("/api/stats");

async function get<T>(path: string): Promise<T> {
  const response = await fetch(path);

  if (!response.ok) {
    throw new Error(`${path} answered ${response.status}`);
  }

  return response.json();
}

// keeps trying to reconnect until the returned function is called
export function listen(listener: Listener): () => void {
  const url = new URL("/ws", window.location.href);
  url.protocol = url.protocol === "https:" ? "wss:" : "ws:";

  const client = new Client({
    brokerURL: url.href,
    reconnectDelay: 3000,

    onConnect: () => {
      client.subscribe("/topic/prices", (message) =>
        listener.onPrices(JSON.parse(message.body)),
      );

      client.subscribe("/topic/loops", (message) =>
        listener.onLoop(JSON.parse(message.body)),
      );

      listener.onConnect();
    },

    onWebSocketClose: listener.onDisconnect,
  });

  client.activate();

  return () => void client.deactivate();
}
