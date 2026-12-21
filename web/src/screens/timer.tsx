// Shot timer (TimerScreen on the phone): phases on the left, the steel ring in the middle, yield and the way to the
// taste on the right. With the microphone allowed it listens for the pump like the dock (ear.ts): the first pulse
// starts it, the run after the pre-infusion pause is the extraction, and the end of that run stops it. Without the
// mic, Start is a tap, so it takes the place of "Start manually" as the Cta.
import { geminiKey } from '../puck';
import { useEffect, useMemo, useRef, useState } from 'preact/hooks';
import { t, num } from '../i18n';
import { drinkById, M, type Drink, type Profile, drinkName } from '../machine';
import { PRE_INFUSION_S, expectedSeconds, timeBand, usualYield, target, type Shot } from '../coach';
import { activeBean, addMade, addShot, get, mineKey, num0, recKey, shots, tempKey, updateShot, DEFAULT_GRIND } from '../store';
import { Cta, EarRow, Ghost, Icon, Lab } from '../ui';
import { Ear, type EarState } from '../ear';
import { MAIN_MIN_MS, pumpRun } from '../pump';
import { linkBefore } from '../puck';
import { s1, type Go } from '../nav';
import { BrewTags, Header } from './brew';
import { guestActive } from '../guest';

const RING_S = 40; // the ring's full turn, as RING_SECONDS on the phone
type Phase = 'ready' | 'running' | 'done';

/** Half-second rounding of the window edges, as the phone writes them. */
const half = (v: number) => num(Math.round(v * 2) / 2);

/**
 * ShotRing: steel bezel, dark well, 12 dp track with the time band, a face with a tick every second (longer every 5),
 * second labels (band edges in amber), the progress arc (half amber before the first drop, full after) with a glowing
 * head, the first-drop marker, and a breathing ring until the shot is done.
 */
function Ring({ phase, s, drip, band, estimate, hint, main, heard, listening }: { phase: Phase; s: number; drip: number | null; band: [number, number] | null; estimate: boolean; hint: string; main: number | null; heard: boolean; listening: boolean }) {
  const r = 150, rr = r - 19, fr = r - 25, w = 12;
  const C = 2 * Math.PI * rr;
  const frac = (v: number) => Math.max(0, Math.min(1, v / RING_S));
  const at = (sec: number, rad: number) => { const a = (frac(sec) * 360 - 90) * Math.PI / 180; return [rad * Math.cos(a), rad * Math.sin(a)]; };
  const arc = (a: number, b: number) => ({ 'stroke-dasharray': `${C * Math.max(0, frac(b) - frac(a))} ${C}`, 'stroke-dashoffset': -C * frac(a) });
  const [lo, hi] = band ?? [0, 0];
  const labels = phase === 'ready' ? [] : band
    ? [...[0, 10, 20, 30].filter((v) => Math.abs(v - lo) >= 4 && Math.abs(v - hi) >= 4), Math.round(lo), Math.round(hi)]
    : [0, 10, 20, 30];
  // Once the ear has heard the main run, the ring is about the extraction (ringSeconds on the phone), first drop included.
  const rs = main != null ? Math.max(0, s - main) : s;
  const dr = drip != null ? drip - (main ?? 0) : null;
  const shown = main != null ? rs : estimate ? s - PRE_INFUSION_S : s;
  const head = at(rs, rr);
  const dripAt = dr != null && dr > 0 ? at(dr, rr) : null;
  return (
    <div class="tring">
      <svg viewBox={`${-r} ${-r} ${2 * r} ${2 * r}`} class="tring-svg" aria-hidden="true">
        <defs>
          <radialGradient id="tr-face" cx="50%" cy="28%" r="88%"><stop offset="0" class="face-a" /><stop offset=".72" class="face-b" /><stop offset="1" class="face-b" /></radialGradient>
        </defs>
        <circle r={r - 9} class="tr-well" />
        <circle r={rr} class="tr-track" stroke-width={w} />
        {band ? <circle r={rr} class="tr-band" stroke-width={w} transform="rotate(-90)" {...arc(lo, hi)} /> : null}
        <circle r={fr} fill="url(#tr-face)" />
        <circle r={fr - 1} class="tr-face-edge" />
        {Array.from({ length: RING_S }, (_, v) => (
          <line class={v % 5 ? 'tr-tick' : 'tr-tick major'} x1={0} x2={0} y1={-fr + 4} y2={-fr + 4 + (v % 5 ? 3 : 7)} transform={`rotate(${(v / RING_S) * 360})`} />
        ))}
        {labels.map((v) => { const [x, y] = at(v, fr - 25); return <text x={x} y={y} class={band && (v === Math.round(lo) || v === Math.round(hi)) ? 'tr-lab edge' : 'tr-lab'}>{v}</text>; })}
        {rs > 0 ? (
          dripAt == null ? <circle r={rr} class="tr-arc pre" stroke-width={w} transform="rotate(-90)" {...arc(0, rs)} />
            : <>
              <circle r={rr} class="tr-arc pre flat" stroke-width={w} transform="rotate(-90)" {...arc(0, dr!)} />
              <circle r={rr} class="tr-arc" stroke-width={w} transform="rotate(-90)" {...arc(dr!, rs)} />
            </>
        ) : null}
        {phase === 'running' && rs > 0 ? <><circle cx={head[0]} cy={head[1]} r={13} class="tr-head-glow" /><circle cx={head[0]} cy={head[1]} r={7} class="tr-head" /></> : null}
        {dripAt ? (
          <g class="tr-drip" transform={`translate(${dripAt[0]} ${dripAt[1]})`}>
            <circle r={9} class="bg" /><circle r={9} class="rim" />
            <circle cy={1.2} r={3} class="dot" /><line y1={-4.8} y2={0.6} class="stem" />
          </g>
        ) : null}
        {phase !== 'done' ? <circle r={fr - 1} class="tr-breathe" /> : null}
      </svg>
      <div class="tring-face">
        {phase === 'ready' ? (
          <>
            <Lab>{t('timer_now_machine')}</Lab>
            <span class="h press">{t('timer_press').split('\n').map((l) => <span>{l}</span>)}</span>
            <span class="caption sub">{listening ? t('timer_press_sub') : t('web_press_sub')}</span>
          </>
        ) : (
          <>
            <Lab>{t(main != null ? 'seconds_main' : estimate ? 'seconds_est' : heard && phase === 'running' ? 'seconds_pre' : 'seconds')}</Lab>
            <span class="h huge">{s1(shown)}</span>
            {phase === 'done' && main != null ? null : <span class="caption sub">{estimate ? t('timer_total_est') : hint}</span>}
          </>
        )}
      </div>
    </div>
  );
}

/** Steel button with a drop, next to Stop: tap when the first drop reaches the cup (DripButton). */
function DripButton({ marked, onClick }: { marked: boolean; onClick: () => void }) {
  return (
    <button class={`drip-btn steel ${marked ? 'marked' : ''}`} onClick={onClick} disabled={marked} aria-label={t('mark_drip')}>
      <span>{marked ? <Icon name="Check" size={18} /> : <Icon name="Drop" size={20} />}</span>
    </button>
  );
}

export function Timer({ d, p, from, go, mainsHz }: { d: Drink; p: Profile; from?: string; go: Go; mainsHz: number }) {
  const [startAt, setStartAt] = useState<number | null>(null);
  const [dripAt, setDripAt] = useState<number | null>(null);
  const [stopAt, setStopAt] = useState<number | null>(null);
  const [shot, setShot] = useState<Shot | null>(null);
  const [mainStartS, setMainStartS] = useState<number | null>(null);
  const [heard, setHeard] = useState(false);
  // An americano heard from its start whose espresso has not begun: the pump pours the water first.
  const [water, setWater] = useState(false);
  const [pumpOn, setPumpOn] = useState(false);
  const [ear, setEarState] = useState<EarState>('off');
  const [, tick] = useState(0);
  // The pump's state machine runs on refs: its events come from the audio thread, outside a render.
  const live = useRef({ startAt: null as number | null, stopped: false, runAt: 0, pulses: 0, main: null as number | null, pumpOn: false, waterDone: false, water: false });
  const stopRef = useRef<(at: number) => void>(() => {});
  const earRef = useRef<Ear | null>(null);
  const hasKey = geminiKey() != null;
  const micOn = get('audio.pump') !== 'off' && Ear.supported();
  const begin = (at: number) => {
    Object.assign(live.current, { startAt: at, stopped: false, runAt: 0, pulses: 0, main: null, waterDone: false, water: false });
    setStartAt(at); setWater(false);
  };
  const americano = d.kind === 'americano';
  const onPump = (on: boolean, at: number) => {
    const L = live.current;
    L.pumpOn = on; setPumpOn(on);
    if (on) {
      if (L.startAt == null) {
        begin(at); setHeard(true);
        L.water = americano; setWater(americano);
      }
      if (L.startAt != null && !L.stopped && L.waterDone && L.water) {
        // The water is in; the espresso starts now and is timed like any shot.
        L.startAt = at; setStartAt(at); setDripAt(null);
        L.water = false; setWater(false);
      }
      if (L.startAt != null && !L.stopped) {
        L.runAt = Math.max(at, L.startAt);
        // The run after the pre-infusion pause is the main extraction.
        if (L.pulses > 0 && L.main == null) { L.main = (L.runAt - L.startAt) / 1000; setMainStartS(L.main); }
      }
      return;
    }
    if (L.startAt == null || L.stopped || L.runAt === 0) return;
    const run = pumpRun(at - L.runAt, L.pulses, americano, L.waterDone);
    if (run === 'main') {
      if (L.main == null) { L.main = (L.runAt - L.startAt) / 1000; setMainStartS(L.main); }
      stopRef.current(at);
    } else if (run === 'water') { L.waterDone = true; L.runAt = 0; }
    else { L.pulses++; L.runAt = 0; }
  };
  const listen = () => {
    if (!earRef.current) earRef.current = Ear.pump(mainsHz, (on, at) => onPump(on, at), setEarState);
    void earRef.current.start();
  };
  // Listen at once where the browser already allows the mic; else "Enable microphone" asks with a tap.
  useEffect(() => {
    if (micOn) void Ear.granted().then((g) => { if (g) listen(); });
    return () => earRef.current?.stop();
  }, []);
  const listening = ear === 'listening';
  useEffect(() => {
    if (startAt == null || stopAt != null) return;
    const id = setInterval(() => tick((n) => n + 1), 100);
    return () => clearInterval(id);
  }, [startAt, stopAt]);
  const phase: Phase = startAt == null ? 'ready' : stopAt == null ? 'running' : 'done';
  const s = startAt == null ? 0 : ((stopAt ?? performance.now()) - startAt) / 1000;
  const drip = startAt != null && dripAt != null ? (dripAt - startAt) / 1000 : null;
  const timed = d.kind === 'espresso'; // the time window is about espresso shots only
  const dots = Number(get(`strength.${d.id}`) ?? d.defaultStrength);
  const scale = p.grindMax;
  const grind = num0(mineKey(d.id, undefined, scale)) ?? num0(recKey(d.id, undefined, scale)) ?? p.grindDefault;
  const history = useMemo(() => shots(), [shot?.id]);
  const beanId = activeBean()?.id ?? null;
  const usual = usualYield(history, d.id, dots);
  const expected = timed ? expectedSeconds(history, beanId, d.id, usual) : null;
  const mine = timed ? timeBand(history, beanId, d.id) : null;
  const band: [number, number] = expected ?? mine ?? [M.community.shotMinS, M.community.shotMaxS];
  // Timed by hand: the extraction is the total less the machine's pre-infusion, as the coach reads it.
  const estimate = phase === 'done' && timed && mainStartS == null && s - PRE_INFUSION_S > 3;
  const main = mainStartS != null ? Math.max(0, s - mainStartS) : estimate ? s - PRE_INFUSION_S : null;
  const pre = mainStartS ?? (estimate ? PRE_INFUSION_S : null);
  const fromD = drinkById(from);
  const earLevel = useMemo(() => () => earRef.current?.level() ?? 0, []);

  const stop = (at = performance.now()) => {
    const L = live.current;
    if (L.startAt == null || L.stopped) return;
    L.stopped = true;
    // Stopped by hand during a long pump run: that run was the main extraction.
    if (L.main == null && !L.water && L.pumpOn && L.runAt > 0 && at - L.runAt >= MAIN_MIN_MS) { L.main = (L.runAt - L.startAt) / 1000; setMainStartS(L.main); }
    setStopAt(at);
    const startAt = L.startAt;
    const sec = (at - startAt) / 1000;
    const drip = dripAt != null ? (dripAt - startAt) / 1000 : null;
    const saved = addShot({
      atMillis: Date.now(), drinkId: d.id, beanId, grindUsed: grind, grindRec: num0(recKey(d.id, undefined, scale)),
      strengthDots: dots, brewTemp: d.tempControl === false ? null : get(tempKey()) ?? 'M',
      seconds: Math.round(sec * 10) / 10, firstDripSeconds: drip != null ? Math.round(drip * 10) / 10 : null,
      yieldMl: null, taste: null, recipeId: from ?? null, mainStartS: L.main != null ? Math.round(L.main * 10) / 10 : null, doseG: null,
      grindMax: scale,
    });
    if (from) addMade(from);
    linkBefore(saved.id);
    setShot(saved);
  };
  stopRef.current = stop;
  const reset = () => {
    Object.assign(live.current, { startAt: null, stopped: false, runAt: 0, pulses: 0, main: null, waterDone: false, water: false });
    setWater(false); setStartAt(null); setDripAt(null); setStopAt(null); setShot(null); setMainStartS(null); setHeard(false);
  };

  const windowLine = !timed ? t('no_time_target')
    : expected && usual != null ? t('timer_window_expected', num(usual), half(band[0]), half(band[1]))
      : mine ? t('timer_window_mine', half(band[0]), half(band[1])) : t('timer_window', band[0], band[1]);
  const verdict = main == null ? '' : main < band[0] ? t('timer_window_under') : main > band[1] ? t('timer_window_over') : t('timer_window_in');
  const hint = phase === 'running'
    ? water ? t('timer_water') : heard && mainStartS == null ? t('timer_pre') : heard || pumpOn ? t('timer_main') : dripAt == null && timed ? t('timer_wait_drip') : t('timer_wait_stop')
    : heard ? t('timer_heard_stop') : t('timer_stopped');
  const row = (label: string, v: string | null, accent = false) => <div class="phase"><span>{label}</span><b class={accent ? 'acc' : ''}>{v ?? '—'}</b></div>;
  const done = phase === 'done';
  // A guest goes back to the host's menu after the shot: no coach, which would change the host's settings.
  const guest = guestActive();
  const next = fromD
    ? { label: t('timer_back_recipe', drinkName(fromD)), go: () => go({ name: 'recipe', id: fromD.id, step: -1 }, true) }
    : guest ? { label: t('guest_done'), go: () => go({ name: 'guest' }, true) }
      : { label: t('rate_taste'), go: () => go({ name: 'coach', shot: shot!.id }, true) };

  return (
    <main class="page timer">
      <Header title={drinkName(d)} back=""><BrewTags d={d} cycle={false} grind={d.kind === 'espresso' || d.kind === 'americano' || d.kind === 'cold_pressed' ? grind : undefined} /></Header>
      <div class={`timer-body ${phase}`}>
        <div class="timer-left">
          <section class="glass card phases">
            <Lab>{t('phases')}</Lab>
            {row(t('phase_pre'), pre != null ? `${s1(pre)} s` : null)}
            {row(t('phase_main'), main != null ? `${s1(main)} s` : null, main != null)}
            {row(t('phase_drip'), drip != null ? `${s1(drip)} s` : null)}
            {row(t('phase_total'), phase === 'ready' ? null : `${s1(s)} s`)}
          </section>
          <div class="timer-hands">
            {phase === 'ready' ? listening
              ? <Ghost wide icon="Play" label={t('timer_manual_start')} onClick={() => begin(performance.now())} />
              : <Cta wide icon="Play" label={t('timer_start')} onClick={() => begin(performance.now())} /> : null}
            {phase === 'running' ? <><DripButton marked={dripAt != null} onClick={() => setDripAt(performance.now())} /><Cta wide label={t('timer_stop')} onClick={() => stop()} /></> : null}
            {done ? <Ghost wide icon="Refresh" label={t('timer_new')} onClick={reset} /> : null}
          </div>
        </div>
        <div class="timer-ring">
          <Ring phase={phase} s={s} drip={drip} band={timed ? band : null} estimate={estimate} hint={hint} main={mainStartS} heard={heard && !water} listening={listening} />
          {!done && listening ? (
            <div class="under-ring"><EarRow text={t(pumpOn ? 'pump_on' : 'step_brew_listening')} heard={pumpOn} level={earLevel} /></div>
          ) : !done && micOn && ear !== 'unsupported' ? (
            <div class="under-ring">
              {ear === 'blocked' ? <p class="caption center window">{t('web_mic_blocked')}</p>
                : <Ghost icon="Mic" label={t('mic_enable_short')} onClick={listen} disabled={ear === 'asking'} />}
            </div>
          ) : (
            <p class="caption center window">{timed ? <i class="swatch" /> : null}{windowLine}{done && verdict ? <> · <b>{verdict}</b></> : null}</p>
          )}
        </div>
        <div class="timer-right">
          {phase === 'ready'
            ? <section class="glass card ready"><Lab>{t('timer_now')}</Lab><p>{listening ? t('timer_ready_note') : t('web_ready_note')}</p></section>
            : <YieldCard shot={shot} usual={usual} preset={target({ drinkId: d.id, strengthDots: dots } as Shot)} onShot={setShot} />}
          {!done ? <span class="dim-reason">{t('timer_after_shot')}</span> : null}
          {/* Without a Gemini key the puck check only judges light and focus: dimmed, with the way to add one. */}
          {!fromD && !guest ? <div class={`timer-puck ${done && hasKey ? 'on' : ''}`}><Ghost wide icon="Camera" label={t('check_puck')} onClick={done && hasKey ? () => go({ name: 'puck', shot: shot!.id }) : undefined} disabled={!done || !hasKey} /></div> : null}
          {!fromD && !hasKey && !guest ? <button class="pk-need" onClick={() => go({ name: 'setup' })}>{t('web_pk_needs_key_short')}</button> : null}
          <div class={`timer-next ${done ? 'on' : ''}`}>
            <Cta wide label={next.label} onClick={done ? next.go : undefined} disabled={!done} />
          </div>
        </div>
      </div>
    </main>
  );
}

/**
 * Yield · optional (YieldCard): the machine pours a preset volume, so weighing is a check of what the cup really got,
 * in grams, against the usual cup once there are a few weighed shots, else the preset. The dose turns it into a ratio.
 */
function YieldCard({ shot, usual, preset, onShot }: { shot: Shot | null; usual: number | null; preset: number | null; onShot: (s: Shot) => void }) {
  const [open, setOpen] = useState(false);
  const [g, setG] = useState(Math.round((usual ?? preset ?? 30) * 2) / 2);
  const [dose, setDose] = useState<number | null>(null);
  // Whatever is on the card is what the shot keeps, once it is saved.
  useEffect(() => {
    if (!shot || !open) return;
    if (shot.yieldMl === g && (shot.doseG ?? null) === dose) return;
    updateShot(shot.id, { yieldMl: g, doseG: dose });
    onShot({ ...shot, yieldMl: g, doseG: dose });
  }, [shot?.id, open, g, dose]);
  const ref = usual ?? preset;
  const diff = ref != null ? g - ref : null;
  const signed = diff != null ? (diff > 0 ? '+' : '−') + num(Math.abs(diff)) : '';
  const text = ref == null || diff == null ? t('yield_no_target')
    : usual != null && Math.abs(diff) < 0.01 ? t('yield_on_usual', num(usual))
      : usual != null ? t('yield_diff_usual', signed, num(usual))
        : Math.abs(diff) < 0.01 ? t('yield_on_target', num(ref)) : t('yield_diff', signed, num(ref));
  const stepper = (v: string, unit: string, less: string, more: string, k: number, set: (k: number) => void, big = true) => (
    <div class="stepper">
      <button class="rb glass" aria-label={less} onClick={() => set(-k)}>−</button>
      <span class={`h ${big ? 'big' : 'mid'}`}>{v}<small> {unit}</small></span>
      <button class="rb glass" aria-label={more} onClick={() => set(k)}>+</button>
    </div>
  );
  return (
    <section class="glass card yield">
      <Lab>{t('yield_label')}</Lab>
      {!open ? (
        <>
          <div class="yield-words">
            <p class="soft">{preset == null ? t('yield_no_target') : usual != null ? t('yield_explain_usual', num(preset), num(usual)) : t('yield_explain', num(preset))}</p>
            <p class="caption">{t('yield_how')}</p>
          </div>
          <Ghost wide icon="Scale" label={t('yield_measured')} onClick={() => setOpen(true)} />
        </>
      ) : (
        <div class="yield-open">
          {stepper(s1(g), t('g'), t('yield_less'), t('yield_more'), 0.5, (k) => setG((v) => Math.max(1, v + k)))}
          {dose != null ? (
            <>
              {stepper(num(dose), t('g'), t('dose_less'), t('dose_more'), 0.1, (k) => setDose((v) => Math.max(1, Math.round(((v ?? 0) + k) * 10) / 10)), false)}
              <p class="caption center">{t('dose_ratio', num(dose), num(g), dose > 0 ? (g / dose).toFixed(1) : '—')}</p>
            </>
          ) : (
            <>
              <p class="caption center">{text}</p>
              <button class="link-action" onClick={() => setDose(M.drinks.find((x) => x.id === shot?.drinkId)?.doseG ?? 9)}>{t('dose_add')}</button>
            </>
          )}
        </div>
      )}
    </section>
  );
}
