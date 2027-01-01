const CODE = "https://github.com/Sai-sys-cmd/crypto-arbitrage-detector";

// so nobody thinks the recording is live
export function DemoNote({ recordedAt }: { recordedAt?: string }) {
  return (
    <p className="demo-note">
      {recordedAt
        ? `This is a recording of real prices from ${day(recordedAt)}, playing on repeat.`
        : "These are live prices."}{" "}
      <a href={CODE}>See the code and results</a>
    </p>
  );
}

function day(time: string): string {
  return new Date(time).toLocaleDateString("en-US", {
    dateStyle: "long",
    timeZone: "America/Toronto",
  });
}
