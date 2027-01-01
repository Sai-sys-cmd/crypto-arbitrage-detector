export type Price = {
  exchange: string;
  symbol: string;
  bid: number | null;
  ask: number | null;
};

// profits are fractions, 0.002 means $1000 turns into $1002
export type Loop = {
  path: string[];
  foundAt: string;
  profitBeforeFees: number;
  profitAfterFees: number;
  survived: boolean;
  delayedProfitBeforeFees: number | null;
  delayedProfitAfterFees: number | null;
  score: number | null;
  approved: boolean | null;
};

// added up over every loop so far, not per loop
export type Total = {
  loops: number;
  survived: number;
  beforeFees: number;
  afterFees: number;
};

export type ProfitPoint = {
  minute: string;
  everyLoop: Total;
  approved: Total;
};

export type Stats = {
  loops: number;
  updatesPerSecond: number;
  latencyP50Ms: number;
  latencyP99Ms: number;
  booksLoaded: number;
  books: number;
};

export type Listener = {
  onConnect: () => void;
  onDisconnect: () => void;
  onPrices: (prices: Price[]) => void;
  onLoop: (loop: Loop) => void;
};

// the real one or a recording of it
export type Engine = {
  recordedAt?: string;
  fetchPrices: () => Promise<Price[]>;
  fetchLoops: () => Promise<Loop[]>;
  fetchProfit: () => Promise<ProfitPoint[]>;
  fetchStats: () => Promise<Stats>;

  // keeps going until the returned function is called
  listen: (listener: Listener) => () => void;
};
