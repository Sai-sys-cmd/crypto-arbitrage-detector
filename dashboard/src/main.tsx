import "@fontsource-variable/archivo/wdth.css";
import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { App } from "./App";
import { liveEngine } from "./liveEngine";
import "./styles.css";

// npm run build:demo makes the version for the demo site
const engine =
  import.meta.env.MODE === "demo"
    ? await (await import("./demoEngine")).demoEngine()
    : liveEngine(window.location.origin);

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <App engine={engine} />
  </StrictMode>,
);
