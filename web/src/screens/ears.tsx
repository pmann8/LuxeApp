// The grinder's and the frother's ears on guide steps (LuxeViewModel's grind/froth ears on the phone): the grind step
// moves on when a full grind, or the grinder's end beep, is heard; a froth step when the frother's three end beeps are.
// Same detectors as the phone (grind.ts), same timings. On the web the browser must allow the mic once: until it does
// the step offers "Enable microphone"; once allowed it listens by itself on the next visit.
import { useEffect, useRef, useState } from 'preact/hooks';
import { t } from '../i18n';
import { Ear, type EarState, type MicDetector } from '../ear';
import { BeepDetector, GrindDetector } from '../grind';
import { get } from '../store';
import { EarRow, Icon } from '../ui';

/** A grind and its end beep count once if they come within this many ms. */
const SAME_END_MS = 3000;
/** A run shorter than this never shows "Grinding…". */
const GRIND_SHOW_MS = 1000;
/**
 * A run shorter than this is not a dose. The phone uses GrindDetector.MIN_GRIND_S (2 s); a browser on a phone in the
 * hand hears talk and handling closer up (David's test, 2026-12-16), so the web asks for a longer run.
 */
const MIN_RUN_MS = 3000;
/** The frother's three end beeps fall within this many ms. */
const FROTH_END_WINDOW_MS = 3500;

export type EarKind = 'grind' | 'froth';
const on = (k: string) => get(k) !== 'off';
export const earWanted = (kind: EarKind) => Ear.supported() && (kind === 'grind' ? on('audio.grind') || on('audio.beep') : on('audio.beep'));

/** Listens on an open step; calls [onDone] once the grinder or the frother is heard finishing. */
function useStepEar(kind: EarKind, active: boolean, onDone: () => void) {
  const [state, setState] = useState<EarState>('off');
  const [busySince, setBusySince] = useState<number | null>(null);
  const [, tick] = useState(0);
  const ear = useRef<Ear | null>(null);
  const done = useRef(onDone);
  done.current = onDone;

  const make = () => {
    let endedAt = 0;
    let heard = false;
    let startedAt = 0;
    let show: ReturnType<typeof setTimeout> | null = null;
    const finish = () => { navigator.vibrate?.(40); done.current(); };
    if (kind === 'grind') {
      return new Ear((at) => {
        const grind = on('audio.grind') ? new GrindDetector((isOn, sample) => {
          const now = at(sample);
          if (isOn) {
            heard = true; startedAt = now;
            if (show) clearTimeout(show);
            show = setTimeout(() => { if (heard) setBusySince(startedAt); }, GRIND_SHOW_MS);
            return;
          }
          if (show) clearTimeout(show);
          if (!heard) return;
          heard = false;
          setBusySince(null);
          if (now - startedAt >= MIN_RUN_MS && now - endedAt > SAME_END_MS) { endedAt = now; finish(); }
        }) : null;
        const beep = on('audio.beep') ? new BeepDetector(() => {
          const now = performance.now();
          if (now - endedAt <= SAME_END_MS) return;
          // The machine also beeps when START GRIND is pressed: a beep ends the step only after the grinder has been
          // heard running for a full dose (David, 2026-12-16: it jumped to Tamp as grinding began).
          if (grind && (!heard || now - startedAt < MIN_RUN_MS)) return;
          endedAt = now; heard = false;
          if (show) clearTimeout(show);
          setBusySince(null);
          finish();
        }) : null;
        const d: MicDetector = {
          feed(buf, n) { grind?.feed(buf, n); beep?.feed(buf, n); },
          get overFloor() { return grind?.overFloor ?? beep?.overFloor ?? 0; },
        };
        return d;
      }, setState, 30);
    }
    const beeps: number[] = [];
    let frothing = false;
    return new Ear((at) => new BeepDetector((a) => {
      const now = at(a);
      beeps.push(now);
      while (beeps.length && now - beeps[0] > FROTH_END_WINDOW_MS) beeps.shift();
      if (beeps.length >= BeepDetector.FROTH_END_BEEPS) {
        beeps.length = 0; frothing = false; setBusySince(null); finish();
      } else if (!frothing) { frothing = true; setBusySince(now); }
    }), setState, 40);
  };

  const listen = () => {
    if (!ear.current) ear.current = make();
    void ear.current.start();
  };
  useEffect(() => {
    if (!active || !earWanted(kind)) return;
    setBusySince(null);
    let gone = false;
    void Ear.granted().then((g) => { if (g && !gone) listen(); });
    return () => { gone = true; ear.current?.stop(); ear.current = null; setBusySince(null); };
  }, [active, kind]);
  // While busy, the seconds count up.
  useEffect(() => {
    if (busySince == null) return;
    const id = setInterval(() => tick((n) => n + 1), 250);
    return () => clearInterval(id);
  }, [busySince]);
  return { state, busySince, listen, level: () => ear.current?.level() ?? 0 };
}

/**
 * The row on the open card: "Listening for the grinder" / "Grinding… 4 s" with a meter while it listens;
 * "Enable microphone" until the browser allows it; a line saying why when it is refused.
 */
export function StepEar({ kind, active, onDone }: { kind: EarKind; active: boolean; onDone: () => void }) {
  const e = useStepEar(kind, active, onDone);
  if (!active || !earWanted(kind)) return null;
  const secs = e.busySince != null ? Math.max(0, Math.floor((performance.now() - e.busySince) / 1000)) : 0;
  if (e.state === 'listening') {
    const text = e.busySince != null ? t(kind === 'grind' ? 'grind_ear_on' : 'froth_ear_on', secs) : t(kind === 'grind' ? 'grind_ear_listening' : 'froth_ear_listening');
    return <div class="step-ear"><EarRow text={text} heard={e.busySince != null} level={e.level} /></div>;
  }
  if (e.state === 'blocked') return <p class="caption step-ear">{t('web_mic_blocked')}</p>;
  if (e.state === 'unsupported') return null;
  return (
    <button class="link-action step-ear" onClick={(ev) => { ev.stopPropagation(); e.listen(); }} disabled={e.state === 'asking'}>
      <Icon name="Mic" size={18} /><span>{t('mic_enable_short')}</span>
    </button>
  );
}
