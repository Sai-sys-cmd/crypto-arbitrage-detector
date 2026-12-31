type Exchange = { name: string; color: string };

const EXCHANGES: Record<string, Exchange> = {
  kraken: { name: "Kraken", color: "#9b7bff" },
  coinbase: { name: "Coinbase", color: "#3f9dff" },
};

export function exchangeInfo(id: string): Exchange {
  return EXCHANGES[id] ?? { name: id, color: "#ffffff" };
}
