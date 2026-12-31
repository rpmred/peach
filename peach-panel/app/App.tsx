import { detectGlicHost } from "../glic-bridge";

export function App() {
  const connection = detectGlicHost();

  return (
    <main style={{ fontFamily: "system-ui, sans-serif", padding: "16px" }}>
      <h1 style={{ fontSize: "16px", margin: "0 0 8px" }}>Peach Panel</h1>
      <p style={{ fontSize: "13px", margin: 0 }}>
        {connection.connected
          ? "Connected to Chromium Glic host."
          : "Waiting for Chromium Glic host (--glic-guest-url)."}
      </p>
    </main>
  );
}
