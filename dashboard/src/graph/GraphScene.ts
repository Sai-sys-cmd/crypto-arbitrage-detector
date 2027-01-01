import { exchangeInfo } from "../exchanges";
import {
  type Dot,
  type Graph,
  type Line,
  type Market,
  lineId,
  marketDots,
} from "./buildGraph";
import {
  MAX_X,
  MAX_Y,
  type Point,
  type Swung,
  arrange,
  sideOf,
  swing,
} from "./layout";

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

// how long a price update takes to travel along its line
const TRAVEL = 550;

// a found loop lights up one trade at a time, stays, then fades
const TRADE_STEP = 130;
const HOLD = 700;
const FADE = 1100;

// space for the exchange names, the dots never get there
const NAME_ROOM = 48;

// space for the currency names of the dots furthest out
const LABEL_ROOM = 52;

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

  private project(time: number): Map<string, Swung> {
    const isWide = this.isWide();
    const scale = this.scale();
    const projected = new Map<string, Swung>();

    for (const [i, dot] of this.graph.dots.entries()) {
      const { x, y, size } = swing(this.positions.get(dot.id)!, i, time);
      const across = x * scale.long;
      const down = y * scale.short;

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

  // the names are above the dots on a wide screen, and above and below on a phone
  private middle(): number {
    return this.height / 2 + (this.isWide() ? NAME_ROOM / 2 - 8 : 0);
  }

  // as big as fits
  private scale(): Scale {
    const width = this.width / 2 - LABEL_ROOM;
    const height = this.height / 2 - NAME_ROOM;

    const long = this.isWide() ? width : height;
    const short = this.isWide() ? height + 12 : width;
    const longScale = Math.max(0, long) / MAX_X;

    return {
      long: longScale,
      short: Math.min(1.5 * longScale, Math.max(0, short) / MAX_Y),
    };
  }

  private drawLine(
    line: Line,
    projected: Map<string, Swung>,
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

    this.drawSpark(line, from, to, now);
  }

  // runs from the currency whose price changed to the other one
  private drawSpark(line: Line, from: Swung, to: Swung, now: number): void {
    const done = (now - (this.updatedAt.get(line.id) ?? -TRAVEL)) / TRAVEL;

    if (done >= 1 || this.calm.matches) {
      return;
    }

    const x = from.x + (to.x - from.x) * done;
    const y = from.y + (to.y - from.y) * done;

    this.drawGlow("#a9caff", x, y, 8, 1 - done ** 3);
  }

  private drawLoop(
    loop: LitLoop,
    projected: Map<string, Swung>,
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
    projected: Map<string, Swung>,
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
    projected: Map<string, Swung>,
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

    const textX = x + (isLeft ? -1 : 1) * (radius + 5);

    // a black edge, so you can read it on top of a line
    this.context.strokeStyle = "#000000";
    this.context.lineWidth = 4;
    this.context.lineJoin = "round";
    this.context.strokeText(dot.currency, textX, y);
    this.context.fillText(dot.currency, textX, y);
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

    this.context.font = `600 16px ${FONT}`;
    this.context.textAlign = "center";
    this.context.globalAlpha = 1;

    for (const exchange of exchanges) {
      const { name, color } = exchangeInfo(exchange);
      const side = sideOf(exchange, this.graph);
      const isBelow = !this.isWide() && side > 0;

      const x = this.isWide()
        ? this.width / 2 + side * (MAX_X / 2) * this.scale().long
        : this.width / 2;

      this.context.fillStyle = color;
      this.context.fillText(name, x, isBelow ? this.height - 20 : 22);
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
