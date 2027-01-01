import type { Engine } from "./engine";
import { liveEngine } from "./liveEngine";
import { loadRecording } from "./loadRecording";

// set up by scripts/deploy.sh
const SERVER = "https://arbgraph.canadacentral.cloudapp.azure.com";
const WAIT_MS = 3000;

// plays the recording when the server is down, so the page is never empty
export async function demoEngine(): Promise<Engine> {
  const live = liveEngine(SERVER);

  return (await isRunning(live)) ? live : loadRecording();
}

export async function isRunning(engine: Engine): Promise<boolean> {
  const tooLate = new Promise<never>((_, reject) =>
    setTimeout(() => reject(new Error("no answer")), WAIT_MS),
  );

  try {
    const stats = await Promise.race([engine.fetchStats(), tooLate]);

    return stats.booksLoaded > 0;
  } catch {
    return false;
  }
}
