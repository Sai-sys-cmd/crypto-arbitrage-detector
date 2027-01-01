import { exchangeInfo } from "../exchanges";
import {
  type Dot,
  type Graph,
  type Line,
  type Market,
  lineId,
  marketDots,
} from "./buildGraph";
import { type Point, arrange, sideOf } from "./layout";

type Projected = { x: number; y: number; size: number };
type Scale = { long: number; short: number };
type LitLoop = {
  path: string[];
  color: string;
  startedAt: number;
  fadesAt: number;
};

export const SURVIVED_COLOR = "#ffc857";
export const GONE_COLOR = "#ff4f6d";

const LINE_COLOR = "#2f74ff";
const FONT = "'Archivo Variable', sans-serif";

// how fast a line goes dark again after a price update, in ms
const FLICKER = 260;

// a found loop lights up one trade at a time, stays, then fades
const TRADE_STEP = 130;
const HOLD = 700;
const FADE = 1100;

export class GraphScene {
  private readonly canvas: HTMLCanvasElement;
  private readonly context: CanvasRenderingContext2D;
  private readonly graph: Graph;
  private readonly positions: Map<string, Point>;
  private readonly neighbors = new Map<string, string[]>();
  private readonly glows = new Map<string, HTMLCanvasElement>();
  private readonly updatedAt = new Map<string, number>();
  private readonly resizeObserver: ResizeObserver;
  private readonly calm = matchMedia("(prefers-reduced-motion: reduce)");
  private loops: LitLoop[] = [];
  private held: LitLoop | undefined;
  private frame = 0;
  private width = 0;
  private height = 0;

  constructor(canvas: HTMLCanvasElement, graph: Graph) {
    this.canvas = canvas;
    this.context = canvas.getContext("2d")!;
    this.graph = graph;
    this.positions = arrange(graph);

    for (const dot of graph.dots) {
      this.neighbors.set(dot.id, tradesWith(dot.id, graph));
    }

    this.resizeObserver = new ResizeObserver(() => this.resize());
    this.resizeObserver.observe(canvas);
    this.frame = requestAnimationFrame(this.draw);
  }

  flicker(markets: Market[]): void {
    const now = performance.now();

    for (const market of markets) {
      const [base, quote] = marketDots(market);

      this.updatedAt.set(lineId(base, quote), now);
      this.updatedAt.set(base, now);
    }
  }

  lightUp(path: string[], survived: boolean): void {
    const now = performance.now();

    // drawing stops while the tab is hidden, so old ones have to go here too
    this.loops = this.loops.filter((loop) => brightness(loop, now) > 0);

    this.loops.push({
      path,
      color: survived ? SURVIVED_COLOR : GONE_COLOR,
      startedAt: now,
      fadesAt: now + path.length * TRADE_STEP + HOLD,
    });
  }

  // keeps one loop lit and hides the others until it's let go
  hold(path: string[], survived: boolean): void {
    this.held = {
      path,
      color: survived ? SURVIVED_COLOR : GONE_COLOR,
      startedAt: performance.now(),
      fadesAt: Infinity,
    };
  }

  letGo(): void {
    this.held = undefined;
  }

  stop(): void {
    cancelAnimationFrame(this.frame);
    this.resizeObserver.disconnect();
  }

  private resize(): void {
    const ratio = Math.min(window.devicePixelRatio, 2);

    this.width = this.canvas.clientWidth;
    this.height = this.canvas.clientHeight;
    this.canvas.width = this.width * ratio;
    this.canvas.height = this.height * ratio;
    this.context.setTransform(ratio, 0, 0, ratio, 0, 0);
  }

  private readonly draw = (now: number): void => {
    this.frame = requestAnimationFrame(this.draw);
    this.loops = this.loops.filter((loop) => brightness(loop, now) > 0);

    const loops = this.held ? [this.held] : this.loops;
    const projected = this.project(this.calm.matches ? 0 : now);
    const lit = litDots(loops, now);

    this.context.globalCompositeOperation = "source-over";
    this.context.clearRect(0, 0, this.width, this.height);

    // overlapping lights add up
    this.context.globalCompositeOperation = "lighter";
    this.graph.lines.forEach((line) => this.drawLine(line, projected, now));
    loops.forEach((loop) => this.drawLoop(loop, projected, now));
    this.graph.dots.forEach((dot) => this.drawDot(dot, projected, lit, now));

    this.context.globalCompositeOperation = "source-over";
    this.graph.dots.forEach((dot) => this.drawLabel(dot, projected, lit));
    this.drawExchangeNames();
  };

  // slowly turns the whole thing left and right, with every dot floating a bit
  private project(time: number): Map<string, Projected> {
    const turn = 0.2 * Math.sin(time / 7000);
    const tilt = 0.1 * Math.sin(time / 9500);

    const isWide = this.isWide();
    const scale = this.scale();
    const projected = new Map<string, Projected>();

    for (const [i, dot] of this.graph.dots.entries()) {
      const point = this.positions.get(dot.id)!;
      const x = point.x + 0.025 * Math.sin(time / 2300 + i * 1.7);
      const y = point.y + 0.025 * Math.sin(time / 2900 + i * 2.3);

      const turnedX = x * Math.cos(turn) + point.z * Math.sin(turn);
      const turnedZ = point.z * Math.cos(turn) - x * Math.sin(turn);
      const tiltedY = y * Math.cos(tilt) - turnedZ * Math.sin(tilt);
      const depth = turnedZ * Math.cos(tilt) + y * Math.sin(tilt);

      const size = 6 / (6 - depth);
      const across = turnedX * size * scale.long;
      const down = tiltedY * size * scale.short;

      projected.set(dot.id, {
        x: this.width / 2 + (isWide ? across : down),
        y: this.middle() + (isWide ? down : across),
        size,
      });
    }

    return projected;
  }

  // side by side on a wide screen, on top of each other on a phone
  private isWide(): boolean {
    return this.width >= this.height;
  }

  // a bit lower on a wide screen, the title is at the top
  private middle(): number {
    return this.height * (this.isWide() ? 0.54 : 0.5);
  }

  // as big as fits, the dots furthest out swing to 2.3 and need room for a name
  private scale(): Scale {
    const long = Math.max(this.width, this.height);
    const short = Math.min(this.width, this.height);
    const longScale = Math.max(0, long / 2 - 55) / 2.3;

    return {
      long: longScale,
      short: Math.min(1.35 * longScale, short / 3.3),
    };
  }

  private drawLine(
    line: Line,
    projected: Map<string, Projected>,
    now: number,
  ): void {
    const from = projected.get(line.from)!;
    const to = projected.get(line.to)!;
    const flash = this.flash(line.id, now);
    const resting = line.isTrade ? 0.34 : 0.17;

    this.stroke(from, to, LINE_COLOR, resting * from.size, 1);

    if (flash > 0.02) {
      this.stroke(from, to, LINE_COLOR, 0.35 * flash, 5);
      this.stroke(from, to, "#a9caff", 0.75 * flash, 1.2);
    }
  }

  private drawLoop(
    loop: LitLoop,
    projected: Map<string, Projected>,
    now: number,
  ): void {
    const alpha = brightness(loop, now);

    for (const [i, id] of loop.path.slice(1).entries()) {
      const from = projected.get(loop.path[i]!);
      const to = projected.get(id);
      const done = (now - loop.startedAt) / TRADE_STEP - i;

      if (!from || !to || done <= 0) {
        continue;
      }

      const reached = Math.min(done, 1);
      const tip = {
        x: from.x + (to.x - from.x) * reached,
        y: from.y + (to.y - from.y) * reached,
      };

      this.stroke(from, tip, loop.color, 0.12 * alpha, 14);
      this.stroke(from, tip, loop.color, 0.35 * alpha, 6);
      this.stroke(from, tip, loop.color, alpha, 2);
    }
  }

  private drawDot(
    dot: Dot,
    projected: Map<string, Projected>,
    lit: Map<string, LitLoop>,
    now: number,
  ): void {
    const { x, y, size } = projected.get(dot.id)!;
    const loop = lit.get(dot.id);
    const flash = this.flash(dot.id, now);
    const radius = this.radius(dot.id) * size;

    this.drawGlow(
      exchangeInfo(dot.exchange).color,
      x,
      y,
      radius * (5 + 2 * flash),
      0.55 + 0.35 * flash,
    );

    if (loop) {
      this.drawGlow(loop.color, x, y, radius * 9, brightness(loop, now));
    }

    this.context.globalAlpha = 0.85;
    this.context.fillStyle = "#ffffff";
    this.context.beginPath();
    this.context.arc(x, y, radius * 0.55, 0, 2 * Math.PI);
    this.context.fill();
  }

  private drawLabel(
    dot: Dot,
    projected: Map<string, Projected>,
    lit: Map<string, LitLoop>,
  ): void {
    const { x, y, size } = projected.get(dot.id)!;
    const radius = this.radius(dot.id) * size;
    const isLit = lit.has(dot.id);
    const isLeft = this.hasLabelOnTheLeft(dot.id);

    this.context.font = `${isLit ? 700 : 500} ${10 + radius * 0.5}px ${FONT}`;
    this.context.textAlign = isLeft ? "right" : "left";
    this.context.textBaseline = "middle";
    this.context.globalAlpha = isLit ? 1 : 0.62 * size;
    this.context.fillStyle = isLit ? "#ffffff" : "#c4d3f2";
    this.context.fillText(
      dot.currency,
      x + (isLeft ? -1 : 1) * (radius + 5),
      y,
    );
  }

  // on the side its lines don't go to, so they don't cross the name
  private hasLabelOnTheLeft(id: string): boolean {
    const axis = this.isWide() ? "x" : "y";
    const neighbors = this.neighbors.get(id)!;

    const middle =
      neighbors.reduce((sum, n) => sum + this.positions.get(n)![axis], 0) /
      neighbors.length;

    return this.positions.get(id)![axis] < middle;
  }

  private drawExchangeNames(): void {
    const exchanges = new Set(this.graph.dots.map((dot) => dot.exchange));
    const scale = this.scale();
    const fontSize = Math.max(18, scale.long * 0.115);

    this.context.font = `650 ${fontSize}px ${FONT}`;
    this.context.globalAlpha = 1;

    for (const exchange of exchanges) {
      const { name, color } = exchangeInfo(exchange);
      const side = sideOf(exchange, this.graph);

      this.context.fillStyle = color;

      if (this.isWide()) {
        const x = this.width / 2 + side * 0.6 * scale.long;

        this.context.textAlign = "center";
        this.context.fillText(name, x, this.middle() + 1.28 * scale.short);
      } else {
        this.context.textAlign = "left";
        this.context.fillText(name, 0, this.middle() + side * 2 * scale.long);
      }
    }
  }

  private stroke(
    from: { x: number; y: number },
    to: { x: number; y: number },
    color: string,
    alpha: number,
    width: number,
  ): void {
    this.context.globalAlpha = alpha;
    this.context.strokeStyle = color;
    this.context.lineWidth = width;
    this.context.lineCap = "round";
    this.context.beginPath();
    this.context.moveTo(from.x, from.y);
    this.context.lineTo(to.x, to.y);
    this.context.stroke();
  }

  private drawGlow(
    color: string,
    x: number,
    y: number,
    radius: number,
    alpha: number,
  ): void {
    this.context.globalAlpha = alpha;
    this.context.drawImage(
      this.glow(color),
      x - radius,
      y - radius,
      2 * radius,
      2 * radius,
    );
  }

  // drawn once per color and reused, making gradients every frame is slow
  private glow(color: string): HTMLCanvasElement {
    const existing = this.glows.get(color);

    if (existing) {
      return existing;
    }

    const glow = document.createElement("canvas");
    glow.width = 128;
    glow.height = 128;

    const context = glow.getContext("2d")!;
    const gradient = context.createRadialGradient(64, 64, 0, 64, 64, 64);
    gradient.addColorStop(0, color);
    gradient.addColorStop(0.2, `${color}99`);
    gradient.addColorStop(0.5, `${color}26`);
    gradient.addColorStop(1, `${color}00`);

    context.fillStyle = gradient;
    context.fillRect(0, 0, 128, 128);
    this.glows.set(color, glow);

    return glow;
  }

  // 1 right after an update, then quickly back to 0
  private flash(id: string, now: number): number {
    const updatedAt = this.updatedAt.get(id);

    return updatedAt === undefined ? 0 : Math.exp((updatedAt - now) / FLICKER);
  }

  // dots with more lines are bigger
  private radius(id: string): number {
    return 2.4 + 1.5 * Math.sqrt(this.neighbors.get(id)!.length);
  }
}

function tradesWith(id: string, graph: Graph): string[] {
  return graph.lines
    .filter((line) => line.isTrade && (line.from === id || line.to === id))
    .map((line) => (line.from === id ? line.to : line.from));
}

function litDots(loops: LitLoop[], now: number): Map<string, LitLoop> {
  const lit = new Map<string, LitLoop>();

  for (const loop of loops) {
    for (const [i, id] of loop.path.entries()) {
      if (now - loop.startedAt >= i * TRADE_STEP) {
        lit.set(id, loop);
      }
    }
  }

  return lit;
}

function brightness(loop: LitLoop, now: number): number {
  return Math.max(0, Math.min(1, 1 - (now - loop.fadesAt) / FADE));
}
