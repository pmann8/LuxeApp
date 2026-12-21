import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { createHoldRepeat, type RepeatHost } from './repeat';

function fakeHost(): RepeatHost & { fire(type: string): void; count(type?: string): number } {
  const map = new Map<string, Set<() => void>>();
  return {
    addEventListener(type, fn) {
      let set = map.get(type);
      if (!set) { set = new Set(); map.set(type, set); }
      set.add(fn);
    },
    removeEventListener(type, fn) { map.get(type)?.delete(fn); },
    fire(type) { for (const fn of [...(map.get(type) ?? [])]) fn(); },
    count(type) {
      if (type) return map.get(type)?.size ?? 0;
      let n = 0;
      for (const s of map.values()) n += s.size;
      return n;
    },
  };
}

describe('createHoldRepeat', () => {
  beforeEach(() => { vi.useFakeTimers(); });
  afterEach(() => { vi.useRealTimers(); });

  it('fires once on a short tap without repeating', () => {
    const win = fakeHost(), doc = fakeHost();
    let n = 0;
    const rep = createHoldRepeat(() => n++, win, doc);

    rep.start();
    vi.advanceTimersByTime(100);
    rep.stop();
    rep.click(1);

    expect(n).toBe(1);
    vi.advanceTimersByTime(2000);
    expect(n).toBe(1);
    expect(win.count()).toBe(0);
    expect(doc.count()).toBe(0);
  });

  it('accelerates while held and suppresses the trailing synthetic click', () => {
    const win = fakeHost(), doc = fakeHost();
    let n = 0;
    const rep = createHoldRepeat(() => n++, win, doc);

    rep.start();
    vi.advanceTimersByTime(420); // 1st repeat
    expect(n).toBe(1);
    vi.advanceTimersByTime(315); // 2nd repeat (420 * 0.75)
    expect(n).toBe(2);

    rep.stop();
    rep.click(1); // synthetic click after hold release
    expect(n).toBe(2);

    vi.advanceTimersByTime(2000);
    expect(n).toBe(2);
  });

  it('never leaks a runaway timer when start() fires twice before stop()', () => {
    const win = fakeHost(), doc = fakeHost();
    let n = 0;
    const rep = createHoldRepeat(() => n++, win, doc);

    rep.start();
    vi.advanceTimersByTime(200);
    rep.start(); // second pointerdown without pointerup
    vi.advanceTimersByTime(420);
    expect(n).toBe(1); // first timer was cancelled

    rep.stop();
    vi.advanceTimersByTime(5000);
    expect(n).toBe(1);
  });

  it('stops on window touchend/pointerup/blur or document visibilitychange even if button misses pointerup', () => {
    for (const ev of ['touchend', 'touchcancel', 'pointerup', 'pointercancel', 'blur'] as const) {
      const win = fakeHost(), doc = fakeHost();
      let n = 0;
      const rep = createHoldRepeat(() => n++, win, doc);
      rep.start();
      vi.advanceTimersByTime(420);
      expect(n).toBe(1);
      win.fire(ev);
      expect(rep.isActive()).toBe(false);
      vi.advanceTimersByTime(5000);
      expect(n).toBe(1);
      expect(win.count()).toBe(0);
      expect(doc.count()).toBe(0);
    }

    const win = fakeHost(), doc = fakeHost();
    let n = 0;
    const rep = createHoldRepeat(() => n++, win, doc);
    rep.start();
    vi.advanceTimersByTime(420);
    doc.fire('visibilitychange');
    expect(rep.isActive()).toBe(false);
    vi.advanceTimersByTime(5000);
    expect(n).toBe(1);
  });

  it('uses the latest step callback set via setStep() across renders', () => {
    const win = fakeHost(), doc = fakeHost();
    let val = 100;
    const rep = createHoldRepeat(() => { val -= 10; }, win, doc);
    rep.start();
    vi.advanceTimersByTime(420);
    expect(val).toBe(90);

    // Simulate re-render passing a fresh closure capturing the updated value.
    const captured = val;
    rep.setStep(() => { val = captured - 10; });
    vi.advanceTimersByTime(315);
    expect(val).toBe(80);
    rep.stop();
  });

  it('still allows keyboard clicks (detail 0) after a cancelled hold', () => {
    const win = fakeHost(), doc = fakeHost();
    let n = 0;
    const rep = createHoldRepeat(() => n++, win, doc);
    rep.start();
    vi.advanceTimersByTime(420);
    win.fire('touchcancel'); // hold cancelled with no trailing click
    rep.click(0); // keyboard Enter/Space
    expect(n).toBe(2);
  });

  it('stops cleanly if the step callback itself calls stop()', () => {
    const win = fakeHost(), doc = fakeHost();
    let n = 0;
    const rep = createHoldRepeat(() => { n++; rep.stop(); }, win, doc);
    rep.start();
    vi.advanceTimersByTime(5000);
    expect(n).toBe(1);
    expect(rep.isActive()).toBe(false);
  });
});
