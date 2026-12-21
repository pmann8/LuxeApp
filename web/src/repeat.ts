// Hold-to-repeat controller for stepper buttons (RoundButton). On iOS Safari a long press can drop element-level
// pointerup (callout, finger drift, re-render); cancelling before every start and listening on window (capture) for
// pointer/touch release, blur and visibility changes ensures the loop always stops when the finger lifts.

export interface RepeatHost {
  addEventListener(type: string, fn: () => void, opts?: { capture?: boolean; passive?: boolean }): void;
  removeEventListener(type: string, fn: () => void, opts?: { capture?: boolean }): void;
}

const WIN_EVENTS = ['pointerup', 'pointercancel', 'touchend', 'touchcancel', 'blur'] as const;

export function createHoldRepeat(
  step: () => void,
  win: RepeatHost | null = typeof window !== 'undefined' ? window : null,
  doc: RepeatHost | null = typeof document !== 'undefined' ? document : null,
) {
  let timer: ReturnType<typeof setTimeout> | null = null;
  let active = false;
  let held = false;
  let listening = false;
  let onStep = step;

  const unbind = () => {
    if (!listening) return;
    listening = false;
    for (const ev of WIN_EVENTS) win?.removeEventListener(ev, stop, { capture: true });
    doc?.removeEventListener('visibilitychange', stop, { capture: true });
  };

  const stop = () => {
    active = false;
    if (timer != null) { clearTimeout(timer); timer = null; }
    unbind();
  };

  const start = () => {
    stop();
    active = true;
    held = false;
    listening = true;
    for (const ev of WIN_EVENTS) win?.addEventListener(ev, stop, { capture: true, passive: true });
    doc?.addEventListener('visibilitychange', stop, { capture: true, passive: true });
    let delay = 420;
    const tick = () => {
      timer = null;
      if (!active) return;
      held = true;
      onStep();
      if (!active) return;
      delay = Math.max(60, delay * 0.75);
      timer = setTimeout(tick, delay);
    };
    timer = setTimeout(tick, delay);
  };

  /** Runs a tap click; suppresses the synthetic click after a hold release (never a keyboard click with detail 0). */
  const click = (detail?: number) => {
    stop();
    if (held && detail !== 0) { held = false; return; }
    held = false;
    onStep();
  };

  return {
    start,
    stop,
    click,
    setStep(fn: () => void) { onStep = fn; },
    isActive: () => active,
  };
}
