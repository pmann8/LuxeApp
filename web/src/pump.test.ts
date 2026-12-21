// The web's pump ear against the phone's: the same synthetic audio (same generator as WebParityExport.synth)
// must switch on and off at the same samples as PumpDetector.kt did.
import { describe, expect, it } from 'vitest';
import parity from './gen/parity.json';
import { PumpDetector, RATE, pumpRun } from './pump';

type Spec = { name: string; hz: number; seconds: number; noise: number; voice?: number; seed: number; bursts: number[][]; expect: { on: boolean; sample: number }[] };

function synth(s: Spec): Int16Array {
  const n = Math.trunc(s.seconds * RATE);
  const out = new Int16Array(n);
  let seed = BigInt(s.seed);
  const voice = s.voice ?? 0;
  for (let i = 0; i < n; i++) {
    seed = (seed * 1103515245n + 12345n) & 0x7fffffffn;
    const r = (Number(seed) / 0x7fffffff) * 2 - 1;
    const t = i / RATE;
    let v = r * s.noise + voice * Math.sin(2 * Math.PI * 220 * t) * (0.5 + 0.5 * Math.sin(2 * Math.PI * 3 * t));
    for (const [a, b, amp] of s.bursts) if (t >= a && t < b) v += amp * (Math.sin(2 * Math.PI * s.hz * t) + 0.3 * Math.sin(2 * Math.PI * 2 * s.hz * t));
    out[i] = Math.round(Math.max(-32768, Math.min(32767, v)));
  }
  return out;
}

describe('pump ear parity with the phone', () => {
  for (const s of (parity as unknown as { pump: Spec[] }).pump) {
    it(s.name, () => {
      const audio = synth(s);
      const got: { on: boolean; sample: number }[] = [];
      const det = new PumpDetector(s.hz, (on, sample) => got.push({ on, sample }));
      for (let i = 0; i < audio.length; i += 1600) det.feed(audio.subarray(i, Math.min(audio.length, i + 1600)));
      expect(got).toEqual(s.expect);
    });
  }
});

describe('pump runs, as pumpRun() on the phone', () => {
  it('espresso: pulse then main, a missed pulse still ends', () => {
    expect(pumpRun(1300, 0, false, false)).toBe('pulse');
    expect(pumpRun(20000, 1, false, false)).toBe('main');
    expect(pumpRun(20000, 0, false, false)).toBe('main');
  });
  it('americano: the water first does not end the shot', () => {
    expect(pumpRun(40000, 0, true, false)).toBe('water');
    expect(pumpRun(1300, 0, true, true)).toBe('pulse');
    expect(pumpRun(20000, 1, true, true)).toBe('main');
    expect(pumpRun(20000, 0, true, true)).toBe('main');
    expect(pumpRun(20000, 1, true, false)).toBe('main');
  });
});
