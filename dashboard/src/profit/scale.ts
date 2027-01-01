export type Range = { low: number; high: number };

// always includes 0, so you can see if a line is above or below it
export function rangeOf(values: number[]): Range {
  const low = Math.min(0, ...values);
  const high = Math.max(0, ...values);

  return low === high ? { low: 0, high: 1 } : { low, high };
}

// 0 is the start of the range, 1 is the end
export function position(value: number, range: Range): number {
  return (value - range.low) / (range.high - range.low);
}

// 2 to 4 round numbers to label the axis with
export function ticks(range: Range): number[] {
  const rough = (range.high - range.low) / 3;
  const power = 10 ** Math.floor(Math.log10(rough));
  const step = power * ([1, 2, 5].find((n) => n * power >= rough) ?? 10);

  const first = Math.ceil(range.low / step);
  const last = Math.floor(range.high / step);

  return Array.from({ length: last - first + 1 }, (_, i) => (first + i) * step);
}
