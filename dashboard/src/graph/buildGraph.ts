export type Dot = { id: string; currency: string; exchange: string };
export type Line = { id: string; from: string; to: string; isTrade: boolean };
export type Graph = { dots: Dot[]; lines: Line[] };

export type Market = { exchange: string; symbol: string };

// one dot per currency on each exchange, one line per market,
// and one between the two dots of the same currency
export function buildGraph(markets: Market[]): Graph {
  const dots = new Map<string, Dot>();
  const lines: Line[] = [];

  for (const { exchange, symbol } of markets) {
    const [from, to] = marketDots({ exchange, symbol });

    for (const id of [from, to]) {
      dots.set(id, { id, currency: currencyOf(id), exchange });
    }

    lines.push({ id: lineId(from, to), from, to, isTrade: true });
  }

  const all = [...dots.values()];

  for (const [i, dot] of all.entries()) {
    for (const other of all.slice(i + 1)) {
      if (dot.currency === other.currency) {
        const id = lineId(dot.id, other.id);
        lines.push({ id, from: dot.id, to: other.id, isTrade: false });
      }
    }
  }

  return { dots: all, lines };
}

export function marketDots({ exchange, symbol }: Market): [string, string] {
  const [base, quote] = symbol.split("/");

  return [`${base}@${exchange}`, `${quote}@${exchange}`];
}

// the same in both directions
export function lineId(a: string, b: string): string {
  return a < b ? `${a} ${b}` : `${b} ${a}`;
}

export function currencyOf(dotId: string): string {
  return dotId.split("@")[0] ?? dotId;
}

export function exchangeOf(dotId: string): string {
  return dotId.split("@")[1] ?? "";
}
