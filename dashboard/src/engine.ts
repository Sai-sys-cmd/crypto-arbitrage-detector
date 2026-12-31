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

type Listener = {
  onConnect: () => void;
  onDisconnect: () => void;
  onPrices: (prices: Price[]) => void;
  onLoop: (loop: Loop) => void;
};

export async function fetchPrices(): Promise<Price[]> {
  const response = await fetch("/api/prices");

  if (!response.ok) {
    throw new Error(`/api/prices answered ${response.status}`);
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
