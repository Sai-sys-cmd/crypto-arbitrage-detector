import { Client } from "@stomp/stompjs";
import type { Engine, Listener } from "./engine";

// the recording script uses this too, with the address of the engine
export function liveEngine(address: string): Engine {
  async function get<T>(path: string): Promise<T> {
    const response = await fetch(new URL(path, address));

    if (!response.ok) {
      throw new Error(`${path} answered ${response.status}`);
    }

    return response.json();
  }

  function listen(listener: Listener): () => void {
    const url = new URL("/ws", address);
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

  return {
    fetchPrices: () => get("/api/prices"),
    fetchLoops: () => get("/api/loops"),
    fetchProfit: () => get("/api/profit"),
    fetchStats: () => get("/api/stats"),
    listen,
  };
}
