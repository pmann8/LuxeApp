// The web's coach against the phone's: gen/parity.json holds what Coach.kt answered for generated cases
// (WebParityExport on the Android side). Same inputs here, same answers expected.
import { describe, expect, it } from 'vitest';
import parity from './gen/parity.json';
import { advise, expectedSeconds, type Shot, type Taste, type PuckIssue } from './coach';

type Case = {
  case: number; shot: Shot; taste: Taste; earlier: Shot[]; history: Shot[]; settlingDone: number | null; beanDay: number | null;
  kind: string | null; recNow: number | null; puck: PuckIssue | null; expect: Record<string, any>;
};
const near = (a: unknown, b: unknown): boolean => {
  if (typeof b === 'number' && typeof a === 'number') return Math.abs(a - b) < 1e-9;
  if (Array.isArray(b) && Array.isArray(a)) return a.length === b.length && b.every((x, i) => near(a[i], x));
  return a === b;
};

describe('coach parity with the phone', () => {
  for (const c of (parity as unknown as { coach: Case[] }).coach) {
    it(`case ${c.case}: ${c.taste} → ${c.expect.step}`, () => {
      const a = advise(c.shot, c.taste, c.earlier, c.settlingDone, c.beanDay, c.kind ?? undefined, c.recNow, c.history, c.puck);
      const e = c.expect;
      expect({ step: a.step, reason: a.reason, source: a.source, notes: a.notes, confidence: a.confidence })
        .toEqual({ step: e.step, reason: e.reason, source: e.source, notes: e.notes, confidence: e.confidence });
      expect([a.puck ?? null, a.settlingDone ?? null, a.grindTo ?? null, a.strengthTo ?? null, a.tempTo ?? null, a.triedGrind ?? null])
        .toEqual([e.puck, e.settlingDone, e.grindTo, e.strengthTo, e.tempTo, e.triedGrind]);
      for (const [k, v] of Object.entries(e.reading as Record<string, unknown>)) {
        const got = (a.reading as unknown as Record<string, unknown>)[k] ?? null;
        expect(near(got, v), `reading.${k}: web ${JSON.stringify(got)} vs phone ${JSON.stringify(v)}`).toBe(true);
      }
      const hist = c.history.filter((s) => s.id !== c.shot.id);
      const exp = expectedSeconds(hist, c.shot.beanId, c.shot.drinkId, c.shot.yieldMl);
      expect(near(exp, e.expectedSeconds), `expectedSeconds: web ${JSON.stringify(exp)} vs phone ${JSON.stringify(e.expectedSeconds)}`).toBe(true);
    });
  }
});

describe('coach 60-step Mini grind scale', () => {
  const mk = (overrides: Partial<Shot> = {}): Shot => ({
    id: 1, atMillis: 10_000, drinkId: 'espresso_double', beanId: 1,
    grindUsed: 18, grindRec: 18, strengthDots: 2, brewTemp: 'M',
    seconds: 46, firstDripSeconds: 12, yieldMl: null, mainStartS: 10, grindMax: 60,
    ...overrides,
  });

  it('nudges by 2 clicks and clamps at 60', () => {
    const a1 = advise(mk({ grindUsed: 18, grindRec: 18 }), 'bitter', [], null, 10, 'espresso', null, [], null, 60, 2);
    expect(a1.step).toBe('GRIND_NUDGE');
    expect(a1.grindTo).toBe(20);

    const a2 = advise(mk({ grindUsed: 59, grindRec: 59 }), 'bitter', [], null, 10, 'espresso', null, [], null, 60, 2);
    expect(a2.step).toBe('GRIND_NUDGE');
    expect(a2.grindTo).toBe(60);
  });

  it('ignores 25-scale history when checking nudgeTried on 60-scale', () => {
    const old25 = mk({ id: 1, atMillis: 5_000, grindUsed: 20, grindRec: 20, taste: 'sour', grindMax: null });
    const cur60 = mk({ id: 2, atMillis: 10_000, grindUsed: 18, grindRec: 18, grindMax: 60 });
    const a = advise(cur60, 'bitter', [old25], null, 10, 'espresso', null, [old25, cur60], null, 60, 2);
    expect(a.step).toBe('GRIND_NUDGE');
    expect(a.grindTo).toBe(20);
  });
});
