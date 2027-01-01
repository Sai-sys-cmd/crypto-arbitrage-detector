import { expect, test } from "vitest";
import type { Loop } from "./engine";
import { dollars, dollarsPerThousand, stepsOf, tradesIn } from "./loopText";

test("lists the trades and skips moving between exchanges", () => {
  const path = [
    "USD@kraken",
    "BTC@kraken",
    "BTC@coinbase",
    "USD@coinbase",
    "USD@kraken",
  ];

  expect(tradesIn(path)).toEqual([
    { from: "USD", to: "BTC", exchange: "kraken" },
    { from: "BTC", to: "USD", exchange: "coinbase" },
  ]);
});

test("explains a loop in words", () => {
  const path = ["USD@kraken", "ETH@kraken", "ETH@coinbase", "USD@coinbase"];

  expect(stepsOf({ path } as Loop)).toBe(
    "USD to ETH on Kraken, then ETH to USD on Coinbase",
  );
});

test("shows a profit as dollars on $1,000", () => {
  expect(dollarsPerThousand(0.00207)).toBe("$2.07");
  expect(dollarsPerThousand(-0.0268)).toBe("-$26.80");
  expect(dollarsPerThousand(0)).toBe("$0.00");
});

test("doesn't round a tiny gap down to nothing", () => {
  expect(dollarsPerThousand(0.000001)).toBe("<$0.01");
  expect(dollarsPerThousand(-0.000001)).toBe("-<$0.01");
});

test("leaves out the cents on big amounts", () => {
  expect(dollars(-8066.49)).toBe("-$8,066");
  expect(dollars(999.5)).toBe("$999.50");
});
