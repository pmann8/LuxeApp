import { describe, expect, it } from 'vitest';
import { fitWidth } from './fit';

describe('fitWidth', () => {
  it('widens a notched iPhone on its side for the right inset only (rail straddles any left notch)', () => {
    expect(fitWidth(375, 812, 44, 21)).toBe(890); // iPhone 11 Pro / 12 mini: height-clamped
    expect(fitWidth(393, 852, 59, 21)).toBe(892); // iPhone 15: height-clamped
    expect(fitWidth(420, 912, 62, 21)).toBeNull(); // iPhone Air: already holds 829 + right inset at 1:1
  });
  it('clamps by height too, like the phone app', () => {
    expect(fitWidth(360, 800, 0, 0)).toBe(867); // a 20:9 Android phone: 360 px is short of 390
    expect(fitWidth(375, 667, 0, 0)).toBe(829); // iPhone SE: width is the limit
  });
  it('leaves screens that already hold the design alone', () => {
    expect(fitWidth(430, 1000, 0, 0)).toBeNull();
    expect(fitWidth(768, 1024, 0, 0)).toBeNull(); // tablet
  });
});
