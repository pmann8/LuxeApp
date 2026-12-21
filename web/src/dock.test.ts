import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { createIdleController, createWakeLock, msToNextMinute, shelfShift, shelfTimeoutMs, type DocLike, type EventTargetLike, type WakeLockApiLike, type WakeSentinelLike } from './dock';

function fakeTarget(): EventTargetLike & { fire(type: string): void; count(): number } {
  const map = new Map<string, Set<() => void>>();
  return {
    addEventListener(type, fn) {
      let s = map.get(type);
      if (!s) { s = new Set(); map.set(type, s); }
      s.add(fn);
    },
    removeEventListener(type, fn) { map.get(type)?.delete(fn); },
    fire(type) { for (const fn of [...(map.get(type) ?? [])]) fn(); },
    count() { let n = 0; for (const s of map.values()) n += s.size; return n; },
  };
}

function fakeDoc(hidden = false): DocLike & { hidden: boolean; fire(type: string): void; count(): number } {
  const base = fakeTarget();
  return { ...base, hidden };
}

describe('dock helpers', () => {
  it('parses and clamps shelf timeout minutes', () => {
    expect(shelfTimeoutMs(null)).toBe(10 * 60_000);
    expect(shelfTimeoutMs('5')).toBe(5 * 60_000);
    expect(shelfTimeoutMs('30')).toBe(30 * 60_000);
    expect(shelfTimeoutMs('0')).toBe(60_000);
    expect(shelfTimeoutMs('999')).toBe(120 * 60_000);
  });

  it('keeps OLED burn-in drift inside ±14 × ±9 px', () => {
    for (let m = 0; m < 120; m++) {
      const { dx, dy } = shelfShift(m);
      expect(dx).toBeGreaterThanOrEqual(-14);
      expect(dx).toBeLessThanOrEqual(14);
      expect(dy).toBeGreaterThanOrEqual(-9);
      expect(dy).toBeLessThanOrEqual(9);
    }
  });

  it('computes exact delay to the next minute boundary', () => {
    expect(msToNextMinute(60_000)).toBe(60_050);
    expect(msToNextMinute(60_000 + 45_000)).toBe(15_050);
  });
});

describe('createIdleController', () => {
  beforeEach(() => { vi.useFakeTimers(); });
  afterEach(() => { vi.useRealTimers(); });

  it('fires onIdle after timeout and resets on user interaction', () => {
    const win = fakeTarget(), doc = fakeDoc(false);
    let fired = 0;
    const idle = createIdleController({ timeoutMs: 5 * 60_000, onIdle: () => fired++, win, doc });
    idle.configure({ enabled: true, suppressed: false, timeoutMs: 5 * 60_000 });

    vi.advanceTimersByTime(4 * 60_000);
    win.fire('pointerdown'); // resets the 5 min window
    vi.advanceTimersByTime(4 * 60_000);
    expect(fired).toBe(0);

    vi.advanceTimersByTime(60_000);
    expect(fired).toBe(1);
    idle.dispose();
    expect(win.count()).toBe(0);
    expect(doc.count()).toBe(0);
  });

  it('does not fire while suppressed (e.g. shot timer active) or when tab is hidden', () => {
    const win = fakeTarget(), doc = fakeDoc(false);
    let fired = 0;
    const idle = createIdleController({ timeoutMs: 60_000, onIdle: () => fired++, win, doc });
    idle.configure({ enabled: true, suppressed: true, timeoutMs: 60_000 });
    vi.advanceTimersByTime(120_000);
    expect(fired).toBe(0);

    idle.configure({ enabled: true, suppressed: false, timeoutMs: 60_000 });
    doc.hidden = true;
    doc.fire('visibilitychange');
    vi.advanceTimersByTime(120_000);
    expect(fired).toBe(0);

    doc.hidden = false;
    doc.fire('visibilitychange');
    vi.advanceTimersByTime(60_000);
    expect(fired).toBe(1);
    idle.dispose();
  });
});

describe('createWakeLock', () => {
  it('acquires, releases on background, and re-acquires on foreground', async () => {
    const doc = fakeDoc(false);
    let requests = 0, releases = 0;
    const api: WakeLockApiLike = {
      async request() {
        requests++;
        const s: WakeSentinelLike = { async release() { releases++; } };
        return s;
      },
    };
    const wl = createWakeLock(api, doc);
    expect(wl.supported).toBe(true);

    wl.setEnabled(true);
    await Promise.resolve();
    expect(requests).toBe(1);
    expect(wl.isHeld()).toBe(true);

    doc.hidden = true;
    doc.fire('visibilitychange');
    expect(releases).toBe(1);
    expect(wl.isHeld()).toBe(false);

    doc.hidden = false;
    doc.fire('visibilitychange');
    await Promise.resolve();
    expect(requests).toBe(2);
    expect(wl.isHeld()).toBe(true);

    wl.dispose();
    expect(releases).toBe(2);
    expect(doc.count()).toBe(0);
  });

  it('degrades quietly when unsupported or rejected (Low Power Mode)', async () => {
    const doc = fakeDoc(false);
    const wlNone = createWakeLock(null, doc);
    expect(wlNone.supported).toBe(false);
    wlNone.setEnabled(true);
    expect(wlNone.isHeld()).toBe(false);

    const apiFail: WakeLockApiLike = { async request() { throw new Error('Low power'); } };
    const wlFail = createWakeLock(apiFail, doc);
    wlFail.setEnabled(true);
    await Promise.resolve();
    expect(wlFail.isHeld()).toBe(false);
    wlFail.dispose();
  });
});
