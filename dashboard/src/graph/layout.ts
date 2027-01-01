import type { Graph } from "./buildGraph";

export type Point = { x: number; y: number; z: number };
export type Swung = { x: number; y: number; size: number };
type FlatPoint = { x: number; y: number };

const STEPS = 500;
const GOLDEN_ANGLE = Math.PI * (3 - Math.sqrt(5));

// how far the middle of each exchange is from the middle of the screen
const EXCHANGE_OFFSET = 1.3;

// how far out a dot can get while the graph turns
export const MAX_X = 2.6;
export const MAX_Y = 1.16;

// both exchanges get the same shape, mirrored
export function arrange(graph: Graph): Map<string, Point> {
  const shape = arrangeCurrencies(graph);
  const positions = new Map<string, Point>();

  for (const dot of graph.dots) {
    const { x, y, z } = shape.get(dot.currency)!;
    const side = sideOf(dot.exchange, graph);

    positions.set(dot.id, { x: side * (EXCHANGE_OFFSET + x), y, z });
  }

  return positions;
}

// -1 is left, 1 is right
export function sideOf(exchange: string, graph: Graph): number {
  const last = graph.dots
    .map((dot) => dot.exchange)
    .sort()
    .at(-1);

  return exchange === last ? -1 : 1;
}

// slowly turns the whole thing left and right, with every dot floating a bit
export function swing(point: Point, i: number, time: number): Swung {
  const turn = 0.2 * Math.sin(time / 7000);
  const tilt = 0.1 * Math.sin(time / 9500);

  const x = point.x + 0.025 * Math.sin(time / 2300 + i * 1.7);
  const y = point.y + 0.025 * Math.sin(time / 2900 + i * 2.3);

  const turnedX = x * Math.cos(turn) + point.z * Math.sin(turn);
  const turnedZ = point.z * Math.cos(turn) - x * Math.sin(turn);
  const tiltedY = y * Math.cos(tilt) - turnedZ * Math.sin(tilt);
  const depth = turnedZ * Math.cos(tilt) + y * Math.sin(tilt);
  const size = 6 / (6 - depth);

  return { x: turnedX * size, y: tiltedY * size, size };
}

// every dot pushes the others away and every line pulls like a spring
function arrangeCurrencies(graph: Graph): Map<string, Point> {
  const currencies = [...new Set(graph.dots.map((dot) => dot.currency))];
  const springs = findSprings(currencies, graph);
  const points = currencies.map((_, i) => startingPoint(i, currencies.length));

  for (let step = 0; step < STEPS; step++) {
    const speed = 0.05 * (1 - step / STEPS);
    const moves = points.map((_, i) => forceOn(i, points, springs));

    for (const [i, point] of points.entries()) {
      point.x += clamp(moves[i]!.x) * speed;
      point.y += clamp(moves[i]!.y) * speed;
    }
  }

  const size = Math.max(...points.map((p) => Math.hypot(p.x, p.y)));

  // the depth doesn't mean anything, it's there so things move apart when it turns
  return new Map(
    currencies.map((currency, i) => {
      const { x, y } = points[i]!;
      const z = 0.45 * Math.sin(i * GOLDEN_ANGLE);

      return [currency, { x: x / size, y: y / size, z }];
    }),
  );
}

function forceOn(
  i: number,
  points: FlatPoint[],
  springs: Set<string>,
): FlatPoint {
  const point = points[i]!;
  const force = { x: -0.6 * point.x, y: -0.6 * point.y };

  for (const [j, other] of points.entries()) {
    if (i === j) {
      continue;
    }

    const dx = point.x - other.x;
    const dy = point.y - other.y;
    const distance = Math.hypot(dx, dy) + 0.01;
    const push = 0.05 / distance ** 2;
    const pull = springs.has(`${i} ${j}`) ? 0.5 * (distance - 0.7) : 0;

    force.x += (dx / distance) * (push - pull);
    force.y += (dy / distance) * (push - pull);
  }

  return force;
}

function findSprings(currencies: string[], graph: Graph): Set<string> {
  const springs = new Set<string>();
  const byId = new Map(graph.dots.map((dot) => [dot.id, dot.currency]));

  for (const line of graph.lines.filter((l) => l.isTrade)) {
    const from = currencies.indexOf(byId.get(line.from)!);
    const to = currencies.indexOf(byId.get(line.to)!);

    springs.add(`${from} ${to}`).add(`${to} ${from}`);
  }

  return springs;
}

// a spiral like sunflower seeds, no randomness so it looks the same every time
function startingPoint(i: number, count: number): FlatPoint {
  const radius = Math.sqrt((i + 0.5) / count);

  return {
    x: radius * Math.cos(i * GOLDEN_ANGLE),
    y: radius * Math.sin(i * GOLDEN_ANGLE),
  };
}

function clamp(force: number): number {
  return Math.max(-5, Math.min(5, force));
}
