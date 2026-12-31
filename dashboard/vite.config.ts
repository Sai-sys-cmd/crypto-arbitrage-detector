import react from "@vitejs/plugin-react";
import { defineConfig } from "vite";

// the engine runs on its own port
const engine = "http://localhost:8080";

export default defineConfig({
  plugins: [react()],
  server: {
    proxy: {
      "/api": engine,
      "/ws": { target: engine, ws: true },
    },
  },
});
