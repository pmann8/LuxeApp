// The web's grinder and beep ears against the phone's: the same synthetic audio (same generator as
// WebParityExport.synthNoise) must give the same edges and beeps as GrindDetector.kt and BeepDetector.kt did.
import { describe, expect, it } from 'vitest';
import parity from './gen/parity.json';
import { BeepDetector, GrindDetector } from './grind';
import { RATE } from './pump';

type Spec = {
  name: string; seconds: number; noise: number; voice: number; seed: number; hiss: number[][]; tones: number[][];
  grind: { on: boolean; sample: number }[]; beep: number[][];
};

const next = (seed: bigint) => (seed * 1103515245n + 12345n) & 0x7fffffffn;

function synth(s: Spec): Int16Array {
  const n = Math.trunc(s.seconds * RATE);
  const out = new Int16Array(n);
  let seed = BigInt(s.seed);
  for (let i = 0; i < n; i++) {
    seed = next(seed);
    const r = (Number(seed) / 0x7fffffff) * 2 - 1;
    seed = next(seed);
    const r2 = (Number(seed) / 0x7fffffff) * 2 - 1;
    const t = i / RATE;
    let v = r * s.noise + s.voice * Math.sin(2 * Math.PI * 220 * t) * (0.5 + 0.5 * Math.sin(2 * Math.PI * 3 * t));
    for (const [a, b, amp] of s.hiss) if (t >= a && t < b) v += amp * r2;
    for (const [a, b, amp] of s.tones) if (t >= a && t < b) v += amp * Math.sin(2 * Math.PI * 4065 * t);
    out[i] = Math.round(Math.max(-32768, Math.min(32767, v)));
  }
  return out;
}

describe('grinder and beep ears parity with the phone', () => {
  for (const s of (parity as unknown as { ears: Spec[] }).ears) {
    it(s.name, () => {
      const audio = synth(s);
      const grind: { on: boolean; sample: number }[] = [];
      const beep: number[][] = [];
      const g = new GrindDetector((on, sample) => grind.push({ on, sample }));
      const b = new BeepDetector((a, e) => beep.push([a, e]));
      for (let i = 0; i < audio.length; i += 1600) {
        const chunk = audio.subarray(i, Math.min(audio.length, i + 1600));
        g.feed(chunk); b.feed(chunk);
      }
      expect(grind).toEqual(s.grind);
      expect(beep).toEqual(s.beep);
    });
  }
});
