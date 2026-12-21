import { describe, expect, it } from 'vitest';
import { drinkById } from './machine';
import { outOf, shelfClockParts } from './nav';

describe('strength output ml & clock format', () => {
  it('returns the manual volume for every americano strength', () => {
    const dbl = drinkById('americano_double')!;
    expect(outOf(dbl, 1)).toBe(216);
    expect(outOf(dbl, 2)).toBe(135);
    expect(outOf(dbl, 3)).toBe(108);

    const sgl = drinkById('americano_single')!;
    expect(outOf(sgl, 1)).toBe(122);
    expect(outOf(sgl, 2)).toBe(68);
    expect(outOf(sgl, 3)).toBe(36);
  });

  it('computes espresso volumes from manual ratios when strength changes', () => {
    const dbl = drinkById('espresso_double')!;
    expect(outOf(dbl, 1)).toBe(72);
    expect(outOf(dbl, 2)).toBe(45);
    expect(outOf(dbl, 3)).toBe(36);

    const sgl = drinkById('espresso_single')!;
    expect(outOf(sgl, 1)).toBe(36);
    expect(outOf(sgl, 2)).toBe(22.5);
    expect(outOf(sgl, 3)).toBe(18);
  });

  it('keeps ristretto and lungo volumes null', () => {
    expect(outOf(drinkById('ristretto_double')!, 2)).toBeNull();
    expect(outOf(drinkById('lungo_double')!, 1)).toBeNull();
  });

  it('formats standby clock in 24h and 12h AM/PM modes', () => {
    const pm = new Date(2026, 11, 21, 14, 5, 0);
    const am = new Date(2026, 11, 21, 2, 5, 0);
    expect(shelfClockParts(pm, 'en-US', '24')).toEqual({ time: '14:05', period: null });
    expect(shelfClockParts(pm, 'en-US', '12')).toEqual({ time: '2:05', period: 'PM' });
    expect(shelfClockParts(am, 'en-US', '12')).toEqual({ time: '2:05', period: 'AM' });
  });
});
