import recordingUrl from "../demo/recording.json?url";
import type { Engine } from "./engine";
import { recordedEngine } from "./recordedEngine";

export async function loadRecording(): Promise<Engine> {
  const response = await fetch(recordingUrl);

  return recordedEngine(await response.json());
}
