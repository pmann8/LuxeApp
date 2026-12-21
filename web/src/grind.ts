// Ports of app/src/main/java/com/luxe/companion/audio/GrindDetector.kt and BeepDetector.kt: same maths, same
// thresholds; web/src/grind.test.ts checks them against the phone's own output (parity.json).
import { RATE } from './pump';

/**
 * Hears the built-in grinder: loud, steady, broadband treble (the burrs), unlike the 50 Hz pump and unlike voices.
 * Every 100 ms: level of the sample-to-sample difference vs the room's floor, plus a tone gate (RMS frequency ≥ 2 kHz).
 */
export class GrindDetector {
  static readonly MIN_TREBLE_HZ = 2000;
  static readonly RISE_DB = 15;
  static readonly FALL_DB = 7;
  static readonly STEADY_DB = 6;
  static readonly ON_FRAMES = 6;
  static readonly OFF_FRAMES = 5;
  /** Shorter runs are not a dose being ground (a bump, a cup on the tray). */
  static readonly MIN_GRIND_S = 2;
  private static readonly HOP = RATE / 10;
  private static readonly FLOOR_FRAMES = 100;

  private prev = 0;
  private acc = 0;
  private accRaw = 0;
  private tones: number[] = [];
  private count = 0;
  private total = 0;
  private recent: number[] = [];
  private history: number[] = [];
  private floor = NaN;
  on = false;
  private streak = 0;
  /** dB over the room's floor in the last frame, for a live meter. */
  overFloor = 0;

  constructor(private onChange: (on: boolean, sample: number) => void) {}

  /** RMS frequency of a frame from its difference energy [d] and raw energy [x]: E[Δx²]/E[x²] = 2 − 2cos ω. */
  static rmsHz(d: number, x: number) {
    if (x <= 0) return 0;
    const c = Math.max(-1, Math.min(1, 1 - d / x / 2));
    return (Math.acos(c) * RATE) / (2 * Math.PI);
  }

  feed(buf: Int16Array, n = buf.length) {
    const G = GrindDetector;
    for (let i = 0; i < n; i++) {
      const x = buf[i];
      const d = x - this.prev;
      this.prev = x;
      this.acc += d * d;
      this.accRaw += x * x;
      this.total++;
      if (++this.count === G.HOP) {
        this.tones.push(G.rmsHz(this.acc, this.accRaw));
        if (this.tones.length > G.ON_FRAMES) this.tones.shift();
        this.frame(10 * Math.log10(this.acc / G.HOP + 1));
        this.acc = 0; this.accRaw = 0; this.count = 0;
      }
    }
  }

  private frame(level: number) {
    const G = GrindDetector;
    this.recent.push(level);
    if (this.recent.length > G.ON_FRAMES) this.recent.shift();
    if (!this.on) {
      this.history.push(level);
      if (this.history.length > G.FLOOR_FRAMES) this.history.shift();
      this.floor = [...this.history].sort((a, b) => a - b)[Math.floor(this.history.length / 5)];
    }
    this.overFloor = level - this.floor;
    if (this.history.length < 10) return;
    const avg = this.tones.reduce((a, b) => a + b, 0) / this.tones.length;
    const steady = this.recent.length === G.ON_FRAMES && Math.max(...this.recent) - Math.min(...this.recent) < G.STEADY_DB &&
      (this.on || (avg >= G.MIN_TREBLE_HZ && this.recent.every((v) => v - this.floor > G.RISE_DB)));
    const want = this.on ? this.overFloor > G.FALL_DB : this.overFloor > G.RISE_DB && steady;
    this.streak = want !== this.on ? this.streak + 1 : 0;
    if (this.streak >= (this.on ? G.OFF_FRAMES : 1) && (this.on || steady)) {
      this.on = want;
      this.streak = 0;
      const back = this.on ? G.ON_FRAMES : G.OFF_FRAMES;
      this.onChange(this.on, Math.max(0, this.total - back * G.HOP));
    }
  }
}

/** Power of one frequency over the samples added since the last reset. */
class Goertzel {
  private k: number;
  private s1 = 0;
  private s2 = 0;
  private n = 0;
  constructor(hz: number, rate: number) { this.k = 2 * Math.cos((2 * Math.PI * hz) / rate); }
  add(x: number) { const s = x + this.k * this.s1 - this.s2; this.s2 = this.s1; this.s1 = s; this.n++; }
  power() { return this.n === 0 ? 0 : (this.s1 * this.s1 + this.s2 * this.s2 - this.k * this.s1 * this.s2) / this.n; }
  reset() { this.s1 = 0; this.s2 = 0; this.n = 0; }
}

/**
 * Hears the machine's beep: a pure tone at 4065 Hz, 35–45 dB over 3900/4250 Hz, ~0.5 s. The grinder ends its dose
 * with one beep; the frother ends with three, 1 s apart.
 */
export class BeepDetector {
  static readonly TONE_HZ = 4065;
  static readonly SIDE_HZ = 165;
  static readonly HOP_MS = 40;
  static readonly RATIO_DB = 20;
  static readonly RISE_DB = 15;
  static readonly ON_FRAMES = 3;
  static readonly OFF_FRAMES = 2;
  private static readonly FLOOR_FRAMES = 100;
  static readonly MIN_BEEP_S = 0.2;
  static readonly MAX_BEEP_S = 1.5;
  /** The frother's end: three beeps, about a second apart. */
  static readonly FROTH_END_BEEPS = 3;

  private tone: Goertzel;
  private low: Goertzel;
  private high: Goertzel;
  private hop: number;
  private count = 0;
  private total = 0;
  private history: number[] = [];
  private floor = NaN;
  private beeping = false;
  private streak = 0;
  private start = 0;
  overFloor = 0;
  beeps = 0;

  constructor(private onBeep: (startSample: number, endSample: number) => void, private rate = RATE) {
    const B = BeepDetector;
    this.tone = new Goertzel(B.TONE_HZ, rate);
    this.low = new Goertzel(B.TONE_HZ - B.SIDE_HZ, rate);
    this.high = new Goertzel(B.TONE_HZ + B.SIDE_HZ, rate);
    this.hop = Math.trunc((rate * B.HOP_MS) / 1000);
  }

  feed(buf: Int16Array, n = buf.length) {
    for (let i = 0; i < n; i++) {
      const x = buf[i];
      this.tone.add(x); this.low.add(x); this.high.add(x);
      this.total++;
      if (++this.count === this.hop) { this.frame(); this.count = 0; }
    }
  }

  private frame() {
    const B = BeepDetector;
    const t = 10 * Math.log10(this.tone.power() + 1);
    const side = 10 * Math.log10(Math.max(this.low.power(), this.high.power()) + 1);
    this.tone.reset(); this.low.reset(); this.high.reset();
    if (!this.beeping) {
      this.history.push(t);
      if (this.history.length > B.FLOOR_FRAMES) this.history.shift();
      this.floor = [...this.history].sort((a, b) => a - b)[Math.floor(this.history.length / 5)];
    }
    this.overFloor = Number.isNaN(this.floor) ? 0 : t - this.floor;
    const isTone = t - side > B.RATIO_DB && (Number.isNaN(this.floor) || t - this.floor > B.RISE_DB);
    this.streak = isTone !== this.beeping ? this.streak + 1 : 0;
    if (!this.beeping && this.streak >= B.ON_FRAMES) {
      this.beeping = true;
      this.streak = 0;
      this.start = this.total - B.ON_FRAMES * this.hop;
    } else if (this.beeping && this.streak >= B.OFF_FRAMES) {
      this.beeping = false;
      this.streak = 0;
      const end = this.total - B.OFF_FRAMES * this.hop;
      const s = (end - this.start) / this.rate;
      if (s >= B.MIN_BEEP_S && s <= B.MAX_BEEP_S) {
        this.beeps++;
        this.onBeep(this.start, end);
      }
    }
  }
}
