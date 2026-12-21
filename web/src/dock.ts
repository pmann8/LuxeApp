// Web Dock Mode: low-power idle clock controller + Screen Wake Lock.
// Zero polling loops: uses a single timeout reset on user interaction, pauses while the tab is hidden or the shot
// timer is active, and releases Wake Lock immediately when backgrounded so battery impact stays minimal.

export const DOCK_SHELF = 'dock.shelf'; // 'off' | 'on' (defaults 'off' on web; Android defaults 'on')
export const DOCK_SHELF_MIN = 'dock.shelf_min'; // '5' | '10' | '30'
export const DOCK_KEEP_ON = 'dock.keep_on'; // 'off' | 'on'

export const SHELF_MINUTES = [5, 10, 30] as const;

export function shelfTimeoutMs(raw: string | null | undefined): number {
  const n = Number.parseInt(raw ?? '', 10);
  const mins = Number.isFinite(n) ? Math.min(120, Math.max(1, n)) : 10;
  return mins * 60_000;
}

/** OLED burn-in drift within ±14 × ±9 px, matching Android ShelfScreen.kt (one step per minute). */
export function shelfShift(minute: number): { dx: number; dy: number } {
  const m = Math.max(0, Math.floor(minute));
  return { dx: ((m * 7919) % 29) - 14, dy: ((m * 104729) % 19) - 9 };
}

/** Milliseconds until the start of the next wall-clock minute (+50 ms margin). */
export function msToNextMinute(now = Date.now()): number {
  return 60_000 - (now % 60_000) + 50;
}

export interface EventTargetLike {
  addEventListener(type: string, fn: () => void, opts?: { capture?: boolean; passive?: boolean }): void;
  removeEventListener(type: string, fn: () => void, opts?: { capture?: boolean }): void;
}

export interface DocLike extends EventTargetLike {
  readonly hidden: boolean;
}

const ACTIVITY_EVENTS = ['pointerdown', 'keydown', 'touchstart', 'wheel'] as const;

/**
 * Fires `onIdle` once after `timeoutMs` with no user interaction while enabled, visible, and not suppressed.
 * Uses a single setTimeout (no periodic polling).
 */
export function createIdleController(opts: {
  timeoutMs: number;
  onIdle: () => void;
  win?: EventTargetLike | null;
  doc?: DocLike | null;
}) {
  const win = opts.win === undefined ? (typeof window !== 'undefined' ? window : null) : opts.win;
  const doc = opts.doc === undefined ? (typeof document !== 'undefined' ? document : null) : opts.doc;
  let timer: ReturnType<typeof setTimeout> | null = null;
  let enabled = false;
  let suppressed = false;
  let timeoutMs = opts.timeoutMs;
  let listening = false;

  const clear = () => { if (timer != null) { clearTimeout(timer); timer = null; } };

  const arm = () => {
    clear();
    if (!enabled || suppressed || doc?.hidden) return;
    timer = setTimeout(() => {
      timer = null;
      if (enabled && !suppressed && !doc?.hidden) opts.onIdle();
    }, timeoutMs);
  };

  const onVis = () => { if (doc?.hidden) clear(); else arm(); };

  const bind = () => {
    if (listening) return;
    listening = true;
    for (const ev of ACTIVITY_EVENTS) win?.addEventListener(ev, arm, { capture: true, passive: true });
    doc?.addEventListener('visibilitychange', onVis, { capture: true, passive: true });
  };

  const unbind = () => {
    if (!listening) return;
    listening = false;
    for (const ev of ACTIVITY_EVENTS) win?.removeEventListener(ev, arm, { capture: true });
    doc?.removeEventListener('visibilitychange', onVis, { capture: true });
  };

  return {
    configure(next: { enabled: boolean; suppressed: boolean; timeoutMs: number }) {
      enabled = next.enabled;
      suppressed = next.suppressed;
      timeoutMs = next.timeoutMs;
      if (enabled) { bind(); arm(); }
      else { clear(); unbind(); }
    },
    poke: arm,
    dispose() { enabled = false; clear(); unbind(); },
  };
}

export interface WakeSentinelLike {
  released?: boolean;
  release(): Promise<void>;
  addEventListener?(type: string, fn: () => void): void;
}

export interface WakeLockApiLike {
  request(type: 'screen'): Promise<WakeSentinelLike>;
}

/**
 * Manages the Screen Wake Lock API (`navigator.wakeLock`): acquires when enabled and foregrounded,
 * releases on disable/background, and silently handles Low Power Mode or unsupported browsers.
 */
export function createWakeLock(
  api: WakeLockApiLike | null | undefined = typeof navigator !== 'undefined' ? (navigator as any).wakeLock : null,
  doc: DocLike | null = typeof document !== 'undefined' ? document : null,
) {
  let want = false;
  let sentinel: WakeSentinelLike | null = null;
  let listening = false;
  let reqId = 0;

  const release = () => {
    reqId++;
    const s = sentinel;
    sentinel = null;
    if (s) void s.release().catch(() => {});
  };

  const acquire = () => {
    if (!want || !api || doc?.hidden || sentinel) return;
    const id = ++reqId;
    void api.request('screen').then((s) => {
      if (id !== reqId || !want || doc?.hidden) { void s.release().catch(() => {}); return; }
      sentinel = s;
      s.addEventListener?.('release', () => { if (sentinel === s) sentinel = null; });
    }).catch(() => { /* Low Power Mode or permission policy: degrade quietly */ });
  };

  const onVis = () => {
    if (doc?.hidden) release();
    else acquire();
  };

  return {
    supported: Boolean(api?.request),
    setEnabled(on: boolean) {
      want = on;
      if (on && api) {
        if (!listening) { listening = true; doc?.addEventListener('visibilitychange', onVis, { passive: true }); }
        acquire();
      } else {
        if (listening) { listening = false; doc?.removeEventListener('visibilitychange', onVis); }
        release();
      }
    },
    isHeld: () => sentinel != null,
    dispose() {
      want = false;
      if (listening) { listening = false; doc?.removeEventListener('visibilitychange', onVis); }
      release();
    },
  };
}
