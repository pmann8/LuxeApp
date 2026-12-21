// Shared pieces, after ui/components (Components.kt, Vetrina.kt): same names where they exist there.
import { useEffect, useRef, useState } from 'preact/hooks';
import type { ComponentChildren } from 'preact';
import { t } from './i18n';
import { createHoldRepeat } from './repeat';

/** True on the dock's landscape layout (the same media query as styles.css), live as the window turns. */
const DOCK = '(min-width: 640px) and (orientation: landscape)';
export function useDock(): boolean {
  const [on, setOn] = useState(() => matchMedia(DOCK).matches);
  useEffect(() => {
    const m = matchMedia(DOCK);
    const f = () => setOn(m.matches);
    m.addEventListener('change', f);
    return () => m.removeEventListener('change', f);
  }, []);
  return on;
}

/** Icons.* from Components.kt: 24×24 stroke paths. */
export const Icons = {
  Cup: { p: ['M5 8h11v5a5 5 0 0 1-5 5h-1a5 5 0 0 1-5-5z', 'M16 9h1.5a2.5 2.5 0 0 1 0 5H16', 'M4 21h13'], s: 1.6 },
  Bean: { p: ['M12 3c4.5 0 7 4 7 9s-2.5 9-7 9-7-4-7-9 2.5-9 7-9z', 'M9 6c3 3 0 8 5 12'], s: 1.6 },
  Log: { p: ['M8 6h12M8 12h12M8 18h12', 'M4 6h.01M4 12h.01M4 18h.01'], s: 1.6 },
  Drop: { p: ['M12 3s6 6.5 6 11a6 6 0 0 1-12 0c0-4.5 6-11 6-11z'], s: 1.6 },
  Play: { p: ['M8 5.5v13l11-6.5z'], s: 1.6, fill: true },
  Arrow: { p: ['M5 12h14M13 6l6 6-6 6'], s: 2.4 },
  Back: { p: ['M19 12H5M11 6l-6 6 6 6'], s: 2.2 },
  Espresso: { p: ['M4 8h13v5a6 6 0 0 1-6 6h-1a6 6 0 0 1-6-6z', 'M17 10h1.5a2.5 2.5 0 0 1 0 5H17'], s: 2 },
  Filter: { p: ['M5 5h14l-5 7v6l-4 2v-8z'], s: 2 },
  Milk: { p: ['M7 3h10l-1.5 18h-7z', 'M8 9h8'], s: 2 },
  Cold: { p: ['M12 3v18M4.2 7.5l15.6 9M4.2 16.5l15.6-9'], s: 2 },
  Book: { p: ['M5 4h10a3 3 0 0 1 3 3v13H8a3 3 0 0 1-3-3z', 'M5 17a3 3 0 0 1 3-3h10'], s: 2 },
  People: { p: ['M9 11a3 3 0 1 0 0-6 3 3 0 0 0 0 6z', 'M3 20a6 6 0 0 1 12 0', 'M16 5.5a3 3 0 0 1 0 5.5', 'M18 14.5a5 5 0 0 1 3 4.5'], s: 2 },
  Check: { p: ['M5 12.5l4.5 4.5L19 7.5'], s: 2.4 },
  Camera: { p: ['M4 8h3l2-3h6l2 3h3v11H4z', 'M12 16.5a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7z'], s: 2 },
  Trash: { p: ['M4 7h16', 'M9 7V4h6v3', 'M6 7l1 13h10l1-13'], s: 2 },
  Scale: { p: ['M4 9h16l-2 11H6z', 'M9 9V7a3 3 0 0 1 6 0v2'], s: 2 },
  Refresh: { p: ['M20 11a8 8 0 1 0-2.3 5.7', 'M20 5v6h-6'], s: 2 },
  Swap: { p: ['M4 8h14l-4-4', 'M20 16H6l4 4'], s: 2 },
  Chart: { p: ['M3 17l5-5 4 3 8-8', 'M15 7h5v5'], s: 2 },
  Drip: { p: ['M12 4s4 4.5 4 8a4 4 0 0 1-8 0c0-3.5 4-8 4-8z'], s: 2 },
  Plus: { p: ['M12 5v14M5 12h14'], s: 2.2 },
  Minus: { p: ['M5 12h14'], s: 2.2 },
  Close: { p: ['M6 6l12 12M18 6L6 18'], s: 2.2 },
  Dial: { p: ['M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18z', 'M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z', 'M12 3v3.5'], s: 2.2 },
  Edit: { p: ['M4 20h4L19 9l-4-4L4 16z', 'M13.5 6.5l4 4'], s: 2 },
  Clock: { p: ['M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18z', 'M12 7v5l3 2'], s: 2 },
  Mic: { p: ['M12 3a3 3 0 0 1 3 3v5a3 3 0 0 1-6 0V6a3 3 0 0 1 3-3z', 'M5.5 11a6.5 6.5 0 0 0 13 0', 'M12 17.5V21'], s: 2 },
  Thermo: { p: ['M10 4a2 2 0 0 1 4 0v10a4 4 0 1 1-4 0z', 'M12 10v6'], s: 2 },
  Help: { p: ['M9.2 9.2a2.9 2.9 0 1 1 4.3 2.5c-.9.5-1.5 1.1-1.5 2.1v.6', 'M12 17.6v.01'], s: 2.4 },
  ShoppingList: { p: ['M9 3.5h6v3H9z', 'M15 5h3v16H6V5h3', 'M9 11h.01M12 11h4M9 15h.01M12 15h4'], s: 1.9 },
  Water: { p: ['M12 3s6 7 6 11a6 6 0 0 1-12 0c0-4 6-11 6-11z'], s: 2 },
  Leaf: { p: ['M5 19c0-9 6-14 15-14 0 9-5 15-14 15', 'M5 19l7-7'], s: 2 },
  Lock: { p: ['M6 11h12v9H6z', 'M8.5 11V8a3.5 3.5 0 0 1 7 0v3'], s: 2 },
  Share: { p: ['M12 15V4', 'M8 8l4-4 4 4', 'M5 13v7h14v-7'], s: 2 },
};
export type IconName = keyof typeof Icons;

export function Icon({ name, size = 22, color = 'currentColor' }: { name: IconName; size?: number; color?: string }) {
  const ic = Icons[name] as { p: string[]; s: number; fill?: boolean };
  return (
    <svg width={size} height={size} viewBox="0 0 24 24" fill={ic.fill ? color : 'none'} stroke={ic.fill ? 'none' : color} stroke-width={ic.s} stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
      {ic.p.map((d) => <path d={d} />)}
    </svg>
  );
}

/**
 * The one main action of a screen: "Anello liquido" (dark core, liquid-metal rim turning every few seconds, silver
 * halo). Still for 8 s on screen, then it turns, like CTA_STILL_MS on the phone.
 */
export function Cta({ label, onClick, wide, disabled, icon }: { label: string; onClick?: () => void; wide?: boolean; disabled?: boolean; icon?: IconName }) {
  const [turning, setTurning] = useState(false);
  useEffect(() => { const id = setTimeout(() => setTurning(true), 8000); return () => clearTimeout(id); }, []);
  return (
    <button class={`cta-ring ${wide ? 'wide' : ''} ${turning ? 'turning' : ''}`} onClick={onClick} disabled={disabled}>
      <span class="core">{icon ? <Icon name={icon} size={18} /> : null}<span class="fit">{label}</span></span>
    </button>
  );
}

export function Ghost({ label, onClick, icon, disabled, wide }: { label: string; onClick?: () => void; icon?: IconName; disabled?: boolean; wide?: boolean }) {
  return (
    <button class={`ghost-btn glass ${wide ? 'wide' : ''}`} onClick={onClick} disabled={disabled}>
      {icon ? <Icon name={icon} size={18} /> : null}<span>{label}</span>
    </button>
  );
}

export function LinkAction({ label, onClick, back }: { label: string; onClick: () => void; back?: boolean }) {
  return <button class={`link-action ${back ? 'back' : ''}`} onClick={onClick}>{back ? <Icon name="Back" size={16} /> : null}<span>{label}</span></button>;
}

/** Snackbar (Snackbar on the phone): a glass bar at the top of a screen saying why something is off and what to do. */
export function Snackbar({ children }: { children: preact.ComponentChildren }) {
  return <div class="snack glass" role="status"><span class="bang">!</span>{children}</div>;
}

/** Grey "← Back" + the Cta filling the rest of the row (BackNext on the phone). */
export function BackNext({ next, onBack, onNext, backLabel }: { next: string; onBack?: () => void; onNext: () => void; backLabel: string }) {
  return (
    <div class="backnext">
      {onBack ? <LinkAction label={backLabel} back onClick={onBack} /> : null}
      <Cta label={next} onClick={onNext} wide />
    </div>
  );
}

export function Tag({ children, onClick, amber, cycle }: { children: ComponentChildren; onClick?: () => void; amber?: boolean; cycle?: boolean }) {
  const Tagn = onClick ? 'button' : 'span';
  return <Tagn class={`tag ${amber ? 'amber' : ''}`} onClick={onClick}>{children}{cycle ? <span class="cyc"><Icon name="Swap" size={14} /></span> : null}</Tagn>;
}

export function Chip({ label, icon, on, onClick, count }: { label: string; icon?: IconName; on?: boolean; onClick: () => void; count?: number }) {
  return (
    <button class={`chip ${on ? 'on' : ''}`} onClick={onClick}>
      {icon ? <span class="chip-ic"><Icon name={icon} size={16} /></span> : null}
      {count != null ? <span class="count">{count}</span> : null}<span>{label}</span>
    </button>
  );
}

export const NumberDisc = ({ n, open }: { n: number | string; open?: boolean }) => <span class={`disc ${open ? 'open' : ''}`}>{n}</span>;

export function Lab({ children }: { children: ComponentChildren }) { return <div class="lab">{children}</div>; }

/** The rail of the phone, as a bottom bar on a portrait screen. */
export function TabBar({ tab, onTab, labels }: { tab: string; onTab: (t: string) => void; labels: Record<string, string> }) {
  const items = ([['drinks', 'Cup'], ['beans', 'Bean'], ['log', 'Log'], ['care', 'Drop']] as [string, IconName][]).filter(([k]) => k in labels);
  return (
    <nav class="tabbar glass">
      {items.map(([k, ic]) => (
        <button class={`tab ${tab === k ? 'on' : ''}`} onClick={() => onTab(k)} aria-label={labels[k]}>
          <Icon name={ic} size={24} /><span>{labels[k]}</span>
        </button>
      ))}
    </nav>
  );
}

/** StepColumn of the brew guide, laid flat: one bar per step, the open one amber and breathing, its short name under it. */
export function StepRail({ short, current, onPick }: { short: string[]; current: number; onPick: (i: number) => void }) {
  return (
    <div class="steprail">
      {short.map((s, i) => (
        <button class={`sr ${i < current ? 'done' : ''} ${i === current ? 'on' : ''}`} onClick={() => onPick(i)}>
          <i /><span>{s}</span>
        </button>
      ))}
    </div>
  );
}

/** The machine's grind display: "current · yours" lit, "recommended" dimmed; tap a value to set it with the crown. */
export function MachineDisplay({ mine, rec, labels, editRec, onPick }: { mine: number; rec: number | null; labels: { size: string; cur: string; rec: string }; editRec?: boolean; onPick?: (rec: boolean) => void }) {
  return (
    <div class="lcd">
      <div class="lcd-size">{labels.size}</div>
      <div class="lcd-row">
        <button class={`lcd-cell on ${!editRec ? 'sel' : ''}`} onClick={() => onPick?.(false)}><span class="seg7"><LcdDigits text={String(mine).padStart(2, ' ')} height={44} /></span><span class="cap">{labels.cur}</span></button>
        <button class={`lcd-cell ${editRec ? 'sel' : ''}`} onClick={() => onPick?.(true)}><span class="seg7"><LcdDigits text={rec == null ? '--' : String(rec).padStart(2, ' ')} height={44} dim /></span><span class="cap">{labels.rec}</span></button>
      </div>
    </div>
  );
}

/**
 * The grind crown (GrindDial): steel bezel, a face with one tick per click (the machine's RECOMMENDED in amber, 1 and
 * every 5th longer), a ridged steel knob with its pointer that follows the finger and springs to the click, and a cap
 * with the value. Drag around it like the machine's side dial; one haptic tick per click where the phone allows.
 */
export function Dial({ value, min, max, onChange, sub, rec, mine, accent }: {
  value: number; min: number; max: number; onChange: (v: number) => void; sub: string;
  /** The machine's RECOMMENDED (amber tick) and "my grind" (marked while the crown sets the machine value). */
  rec?: number | null; mine?: number; accent?: boolean;
}) {
  const ref = useRef<HTMLDivElement>(null);
  const step = 270 / Math.max(1, max - min);
  const dragDeg = Math.max(step, 9);
  const ang = (v: number) => -135 + (v - min) * step;
  const drag = useRef<{ last: number; turned: number; from: number } | null>(null);
  const [free, setFree] = useState<number | null>(null); // the knob's angle under the finger
  const angleAt = (e: PointerEvent) => {
    const r = ref.current!.getBoundingClientRect();
    return (Math.atan2(e.clientX - (r.left + r.width / 2), -(e.clientY - (r.top + r.height / 2))) * 180) / Math.PI;
  };
  const onDown = (e: PointerEvent) => {
    (e.currentTarget as Element).setPointerCapture(e.pointerId);
    drag.current = { last: angleAt(e), turned: 0, from: value };
    setFree(ang(value));
  };
  const onMove = (e: PointerEvent) => {
    const g = drag.current;
    if (!g) return;
    const a = angleAt(e);
    let d = a - g.last;
    if (d > 180) d -= 360; if (d < -180) d += 360;
    g.last = a;
    g.turned += d;
    const raw = Math.max(min, Math.min(max, g.from + g.turned / dragDeg));
    setFree(ang(raw));
    const v = Math.round(raw);
    if (v !== value) { onChange(v); navigator.vibrate?.(6); }
  };
  const end = () => { drag.current = null; setFree(null); };
  const c = 107, top = c - 17;
  const dense = max - min > 25;
  return (
    <div class={`dial-wrap ${free != null ? 'turning' : ''}`} ref={ref} onPointerDown={onDown as any} onPointerMove={onMove as any} onPointerUp={end} onPointerCancel={end}>
      <svg viewBox="0 0 214 214" class="dial-face" aria-hidden="true">
        <defs><radialGradient id="dl-face" cx="50%" cy="28%" r="88%"><stop offset="0" class="face-a" /><stop offset=".72" class="face-b" /><stop offset="1" class="face-b" /></radialGradient></defs>
        <circle cx={c} cy={c} r={c - 10} fill="url(#dl-face)" />
        <circle cx={c} cy={c} r={c - 11} class="tr-face-edge" />
        {Array.from({ length: max - min + 1 }, (_, i) => i + min).map((v) => {
          const isRec = v === rec, isMine = !!accent && v === mine;
          const major = dense ? (v === 1 || v % 10 === 0) : (v === 1 || v % 5 === 0);
          const mid = dense && !major && v % 5 === 0;
          const h = isRec || isMine ? 14 : major ? 9 : mid ? 6.5 : dense ? 4 : 5;
          return <line x1={c} x2={c} y1={c - top} y2={c - top + h} transform={`rotate(${ang(v)} ${c} ${c})`}
            class={`dl-tick ${isRec ? 'rec' : isMine ? 'mine' : major ? 'major' : mid ? 'mid' : dense ? 'dim' : ''}`} />;
        })}
      </svg>
      <div class="dial-knob steel" style={{ transform: `rotate(${free ?? ang(value)}deg)` }}><i class="mark" /></div>
      <div class="dial-cap"><span class="h dial-n">{value}</span><span class={`dial-sub ${accent ? 'acc' : ''}`}>{sub}</span></div>
    </div>
  );
}

/** A value on its scale, the band it is judged against, the value as a dot (amber when off): Bar in CoachScreen. */
export function Bar({ v, off, low, high, from, to }: { v: number; off: boolean; low: number; high: number; from: number; to: number }) {
  const x = (d: number) => `${Math.max(0, Math.min(1, (d - from) / (to - from))) * 100}%`;
  return (
    <div class="bar">
      <i class="track" />
      <i class="band" style={{ left: x(low), width: `calc(${x(high)} - ${x(low)})` }} />
      <i class={`dot ${off ? 'off' : ''}`} style={{ left: x(v) }} />
    </div>
  );
}

/** The one lever: what it reads now, dimmed, → what to set, ringed. */
export function FromTo({ from, to, word }: { from: string; to: string; word: string }) {
  return (
    <div class="fromto">
      <span class="h from">{from}</span>
      <Icon name="Arrow" size={24} color="var(--acc)" />
      <span class="metal-ring steel"><span class="h">{to}</span></span>
      <span class="word">{word}</span>
    </div>
  );
}

/** Steel knob with the taste's wave: sour jagged, balanced round, bitter a heavy dip. */
export function TasteKnob({ taste }: { taste: string }) {
  const d = taste === 'sour' ? 'M6 15 L9 9 L12 14 L15 8 L18 13' : taste === 'balanced' ? 'M5 13 C8 6 10 6 12 12 S16 18 19 11' : 'M5 10 C9 10 10 16 13 16 S17 12 19 12';
  return (
    <span class="knob steel"><span class="knob-core"><svg width="44" height="44" viewBox="3 3 18 18"><path d={d} fill="none" stroke="var(--ink)" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" /></svg></span></span>
  );
}

/** Segments lit per digit: a (top), b (top right), c, d (bottom), e, f (top left), g (middle). */
const SEGMENTS: Record<string, string> = { '0': 'abcdef', '1': 'bc', '2': 'abdeg', '3': 'abcdg', '4': 'bcfg', '5': 'acdfg', '6': 'acdefg', '7': 'abc', '8': 'abcdefg', '9': 'abcdfg', '-': 'g', ' ': '' };

/** Digits the way the machine's display draws them (LcdDigits in Vetrina.kt): bevelled segments, ghosts of the unlit ones. */
export function LcdDigits({ text, height, lit = '#E3ECF7', dim }: { text: string; height: number; lit?: string; dim?: boolean }) {
  const h = height, w = h * .56, gap = h * .16, t = h * .13, s = t * .22, ht = t / 2, half = h / 2;
  const seg = (x0: number, k: string) => {
    if (k === 'a' || k === 'g' || k === 'd') {
      const y = k === 'a' ? ht : k === 'g' ? half : h - ht;
      const l = x0 + ht + s, r = x0 + w - ht - s;
      return `M${l} ${y}L${l + ht} ${y - ht}L${r - ht} ${y - ht}L${r} ${y}L${r - ht} ${y + ht}L${l + ht} ${y + ht}Z`;
    }
    const x = k === 'b' || k === 'c' ? x0 + w - ht : x0 + ht;
    const [top, bot] = k === 'b' || k === 'f' ? [ht + s, half - s] : [half + s, h - ht - s];
    return `M${x} ${top}L${x + ht} ${top + ht}L${x + ht} ${bot - ht}L${x} ${bot}L${x - ht} ${bot - ht}L${x - ht} ${top + ht}Z`;
  };
  const W = w * text.length + gap * Math.max(0, text.length - 1);
  const color = dim ? 'rgba(227,236,247,.38)' : lit;
  return (
    <svg width={W} height={h} viewBox={`0 0 ${W} ${h}`} aria-label={text.trim()}>
      {[...text].map((ch, i) => {
        const x0 = i * (w + gap);
        const on = SEGMENTS[ch] ?? '';
        return [...'abcdefg'].map((k) => on.includes(k)
          ? <path d={seg(x0, k)} fill={color} stroke={dim ? 'none' : color} stroke-opacity={.22} stroke-width={t * .9} stroke-linejoin="round" />
          : <path d={seg(x0, k)} fill="rgba(255,255,255,.045)" />);
      })}
    </svg>
  );
}

/** Freshness ring (FreshRing): the share of the accepted window already used, amber on the track (roast colour when stale). */
export function FreshRing({ fraction, size = 32, stale }: { fraction: number; size?: number; stale?: boolean }) {
  const w = size * 0.14, r = size / 2 - w / 2, c = 2 * Math.PI * r;
  const f = Math.max(0, Math.min(1, fraction));
  return (
    <svg class="fresh-ring" width={size} height={size} viewBox={`0 0 ${size} ${size}`} aria-hidden="true">
      <circle cx={size / 2} cy={size / 2} r={r} fill="none" stroke="var(--track)" stroke-width={w} />
      {f > 0 ? <circle cx={size / 2} cy={size / 2} r={r} fill="none" stroke={stale ? 'var(--bitter)' : 'var(--fill)'} stroke-width={w} stroke-linecap="round"
        stroke-dasharray={`${c * f} ${c}`} transform={`rotate(-90 ${size / 2} ${size / 2})`} /> : null}
    </svg>
  );
}

/** Segmented choice (Segmented): pills in a track, the picked one filled. */
export function Segmented({ items, at, onPick, fill }: { items: string[]; at: number; onPick: (i: number) => void; fill?: boolean }) {
  return (
    <div class={`segmented ${fill ? 'fill' : ''}`}>
      {items.map((x, i) => <button class={i === at ? 'on' : ''} onClick={() => onPick(i)}>{x}</button>)}
    </div>
  );
}

/** Round steel button with a sign (RoundButton); [repeat] keeps stepping while held, like the roast date's −/+. */
export function RoundButton({ label, sign, onClick, repeat }: { label: string; sign: string; onClick: () => void; repeat?: boolean }) {
  const rep = useRef<ReturnType<typeof createHoldRepeat> | null>(null);
  if (!rep.current) rep.current = createHoldRepeat(onClick);
  rep.current.setStep(onClick);
  useEffect(() => () => rep.current?.stop(), []);
  const stop = () => rep.current?.stop();
  const start = (e: PointerEvent) => {
    if (!repeat) return;
    if (e.pointerType === 'mouse' && e.button !== 0) return;
    rep.current?.start();
  };
  const click = (e: MouseEvent) => {
    if (!repeat) { onClick(); return; }
    rep.current?.click(e.detail);
  };
  const menu = (e: Event) => { if (repeat) { e.preventDefault(); stop(); } };
  return (
    <button type="button" class="rb glass" aria-label={label}
      onClick={click} onPointerDown={start} onPointerUp={stop} onPointerLeave={stop} onPointerCancel={stop}
      onTouchEnd={stop} onTouchCancel={stop} onBlur={stop} onContextMenu={menu}>
      {sign}
    </button>
  );
}

/**
 * EarRow (Vetrina.kt): what the microphone is listening for, a dot that pulses until it hears it (then amber words),
 * and a live level meter read every 100 ms.
 */
export function EarRow({ text, heard, level }: { text: string; heard: boolean; level: () => number }) {
  const [v, setV] = useState(0);
  useEffect(() => {
    const id = setInterval(() => setV(level()), 100);
    return () => clearInterval(id);
  }, [level]);
  return (
    <div class={`ear-row ${heard ? 'heard' : ''}`} role="status">
      <span class="ear-dot" aria-hidden="true" />
      <span class="ear-text">{text}</span>
      <span class="ear-meter" aria-hidden="true"><i style={{ width: `${Math.round(v * 100)}%` }} /></span>
    </div>
  );
}

/** The one way back from a sub-screen: a round glass button with an arrow, top left (as in the guides' header). */
export function BackButton({ onClick, label }: { onClick?: () => void; label?: string }) {
  return <button class="round-ic glass back-btn" aria-label={label ?? t('rc_back')} onClick={(e) => { e.stopPropagation(); (onClick ?? (() => history.back()))(); }}><Icon name="Back" size={18} /></button>;
}
