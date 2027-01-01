import { expect, test } from "vitest";
import { position, rangeOf, ticks } from "./scale";

test("the range always includes 0", () => {
  expect(rangeOf([3, 8])).toEqual({ low: 0, high: 8 });
  expect(rangeOf([-3, -8])).toEqual({ low: -8, high: 0 });
});

test("a flat line at 0 still gets a range", () => {
  expect(rangeOf([0, 0])).toEqual({ low: 0, high: 1 });
  expect(rangeOf([])).toEqual({ low: 0, high: 1 });
});

test("places a value between the ends", () => {
  expect(position(0, { low: -10, high: 30 })).toBe(0.25);
});

test("labels the axis with round numbers", () => {
  expect(ticks({ low: 0, high: 27 })).toEqual([0, 10, 20]);
  expect(ticks({ low: -8, high: 4 })).toEqual([-5, 0]);
  expect(ticks({ low: 0, high: 6000 })).toEqual([0, 2000, 4000, 6000]);
});
