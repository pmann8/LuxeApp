// What the phone keeps, under the same keys as the Android app's `setting` table and `shot` rows.
import { useEffect, useState } from 'preact/hooks';
import type { Shot } from './coach';
import { drinkById, type Drink, type Profile } from './machine';

// A guest who opens a host's countertop QR (#guest=…) gets a sandbox: every read and write stays in memory, so the
// visitor's own Luxe in this browser is never touched (guest.ts).
let sandbox: Map<string, string> | null = null;
/** Guest mode, on this device or from a host's link: the host's grind, intensity and temperature are read-only. */
export const lockedKey = (k: string) => /^(grind|strength|temp|good|recipe\.single)\./.test(k);
const locked = (k: string) => lockedKey(k) && (sandbox != null || localStorage.getItem('guest.on') === 'on');
export const get = (k: string) => (sandbox ? sandbox.get(k) ?? null : localStorage.getItem(k));
export const set = (k: string, v: string) => {
  if (locked(k)) return;
  if (sandbox) sandbox.set(k, v); else localStorage.setItem(k, v);
  emit();
};
export const del = (k: string) => { if (sandbox) sandbox.delete(k); else localStorage.removeItem(k); emit(); };
/** Starts (with the keys it holds) or ends (null) the in-memory sandbox. */
export function setSandbox(seed: Record<string, string> | null) { sandbox = seed ? new Map(Object.entries(seed)) : null; emit(); }
export const sandboxed = () => sandbox != null;
/** Every key in the store now (the sandbox's, or this browser's). */
export function storeKeys(): string[] {
  if (sandbox) return [...sandbox.keys()];
  const out: string[] = [];
  for (let i = 0; i < localStorage.length; i++) out.push(localStorage.key(i)!);
  return out;
}

const subs = new Set<() => void>();
const emit = () => subs.forEach((f) => f());
/** Re-render store readers after a change kept outside localStorage (e.g. a Gemini reading in progress). */
export const ping = () => emit();
/** Re-render on any change to the store (settings or shots). */
export function useStore() {
  const [, tick] = useState(0);
  useEffect(() => { const f = () => tick((n) => n + 1); subs.add(f); return () => { subs.delete(f); }; }, []);
}

export function useSetting(k: string, fallback: string): [string, (v: string) => void] {
  useStore();
  return [get(k) ?? fallback, (n: string) => set(k, n)];
}

// ----- Coffee beans (BeanEntity + BrewPrefs): grind and _h06 belong to the coffee in the hopper -----
/** One coffee: `roastEpochDay` is days since 1970-01-01, -1 when the bag gives no roast date. */
export interface Bean { id: number; name: string; roastEpochDay: number; active: boolean }
export const ROAST_UNKNOWN = -1;
/** David's window (BrewPrefs.BEAN_OK_DAYS): beans count as good up to 90 days from roast; the manual says 20. */
export const BEAN_OK_DAYS = 90;
export const SETTLING_SHOTS = 3;
export function beans(): Bean[] {
  try { return JSON.parse(get('beans') ?? '[]') as Bean[]; } catch { return []; }
}
const saveBeans = (list: Bean[]) => set('beans', JSON.stringify(list));
export const activeBean = () => beans().find((b) => b.active) ?? null;
/** The settings scope: the active coffee's id, "none" before the first coffee (as on the phone). */
export const scopeOf = (beanId: number | null | undefined) => (beanId == null ? 'none' : String(beanId));
export const scope = () => scopeOf(activeBean()?.id);
const scaleSuffix = (scale = 25) => (scale === 25 ? '' : `@${scale}`);
export const mineKey = (drink: string, sc = scope(), scale = 25) => `grind.mine.${sc}.${drink}${scaleSuffix(scale)}`;
export const recKey = (drink: string, sc = scope(), scale = 25) => `grind.rec.${sc}.${drink}${scaleSuffix(scale)}`;
export const tempKey = (sc = scope()) => `temp.${sc}`;
export const bagKey = (sc: string) => `bag.${sc}`;
export const goodKey = (drink: string, sc: string, scale = 25) => `good.${sc}.${drink}${scaleSuffix(scale)}`;
export const today = () => Math.floor((Date.now() - new Date().getTimezoneOffset() * 60_000) / 86_400_000);
/** Days since roast, null when the bag gives no date. */
export const beanDay = (b: Bean) => (b.roastEpochDay < 0 ? null : Math.max(0, today() - b.roastEpochDay));

const activate = (list: Bean[], id: number) => list.map((b) => ({ ...b, active: b.id === id }));
/** A new coffee becomes the one in use. The first one is the coffee already dialled in: it takes over the grind set before. */
export function addBean(name: string, roastEpochDay: number, temp: string, drinkIds: string[], scale = 25): number {
  const list = beans();
  const id = list.reduce((m, b) => Math.max(m, b.id), 0) + 1;
  const sc = String(id);
  set(tempKey(sc), temp);
  if (list.length) set(bagKey(sc), String(Date.now()));
  else drinkIds.forEach((d) => {
    const m = get(mineKey(d, 'none', scale)), r = get(recKey(d, 'none', scale));
    if (m != null) set(mineKey(d, sc, scale), m);
    if (r != null) set(recKey(d, sc, scale), r);
  });
  saveBeans(activate([...list, { id, name: name.trim(), roastEpochDay, active: false }], id));
  return id;
}
/** Same coffee, fresh bag: new roast date, the settling count starts again. */
export function newBag(b: Bean, roastEpochDay: number) {
  set(bagKey(String(b.id)), String(Date.now()));
  saveBeans(activate(beans().map((x) => (x.id === b.id ? { ...x, roastEpochDay } : x)), b.id));
}
export function editBean(b: Bean, name: string, roastEpochDay: number) {
  saveBeans(beans().map((x) => (x.id === b.id ? { ...x, name: name.trim(), roastEpochDay } : x)));
}
/** Back to a coffee already in the list (hopper emptied and refilled). */
export function switchTo(b: Bean) {
  set(bagKey(String(b.id)), String(Date.now()));
  saveBeans(activate(beans(), b.id));
}
export function deleteBean(b: Bean) {
  del(`bean.meta.${b.id}`);
  saveBeans(beans().filter((x) => x.id !== b.id));
}
/** Espresso shots since the current bag went in; null without a bag date (the first coffee needs no settling). */
export function settlingDone(b: Bean, isEspresso: (drinkId: string) => boolean): number | null {
  const since = Number(get(bagKey(String(b.id))));
  if (!since) return null;
  return shots().filter((s) => s.beanId === b.id && s.atMillis >= since && isEspresso(s.drinkId)).length;
}

export const DEFAULT_GRIND = 13;
export const num0 = (k: string) => { const v = get(k); return v == null ? null : Number(v); };

export function shots(): Shot[] {
  try { return JSON.parse(get('shots') ?? '[]') as Shot[]; } catch { return []; }
}
function saveShots(list: Shot[]) { set('shots', JSON.stringify(list)); }
export function addShot(s: Omit<Shot, 'id'>): Shot {
  const list = shots();
  const shot = { ...s, id: list.reduce((m, x) => Math.max(m, x.id), 0) + 1 } as Shot;
  saveShots([...list, shot]);
  return shot;
}
export function updateShot(id: number, patch: Partial<Shot>) { saveShots(shots().map((s) => (s.id === id ? { ...s, ...patch } : s))); }
export function deleteShot(id: number) { saveShots(shots().filter((s) => s.id !== id)); }

// ----- Usual (data/Usual.kt): the five drinks made most in the last 30 days, starters fill the gaps -----
const DAY = 86_400_000;
export const MADE_KEY = 'made';
export interface Pick { drink: Drink; count: number; last: number | null; suggested: boolean }
const parseMade = (raw: string | null) => (raw ?? '').split(';').map((e) => { const at = e.lastIndexOf('@'); return at > 0 ? [e.slice(0, at), Number(e.slice(at + 1))] as [string, number] : null; }).filter(Boolean) as [string, number][];
export function addMade(id: string, now = Date.now()) {
  const keep = parseMade(get(MADE_KEY)).filter(([, at]) => now - at <= 30 * DAY);
  set(MADE_KEY, [...keep, [id, now]].map(([i, a]) => `${i}@${a}`).join(';'));
}
export function picks(p: Profile, now = Date.now()): Pick[] {
  const since = now - 30 * DAY;
  const recent = shots().filter((s) => s.atMillis >= since);
  const events: [string, number][] = [
    ...recent.map((s) => [s.recipeId ?? s.drinkId, s.atMillis] as [string, number]),
    ...parseMade(get(MADE_KEY)).filter(([id, at]) => at >= since && !recent.some((s) => s.recipeId === id && at >= s.atMillis && at - s.atMillis <= 3_600_000)),
  ];
  const by = new Map<string, number[]>();
  events.forEach(([id, at]) => by.set(id, [...(by.get(id) ?? []), at]));
  const ranked = [...by.entries()]
    .map(([id, ts]): Pick => ({ drink: drinkById(id)!, count: ts.length, last: Math.max(...ts), suggested: false }))
    .filter((x) => x.drink && p.drinks.includes(x.drink.id))
    .sort((a, b) => b.count - a.count || (b.last ?? 0) - (a.last ?? 0))
    .slice(0, 5);
  const taken = new Set(ranked.map((x) => x.drink.id));
  const starters = [p.singleBasket ? 'espresso_single' : 'espresso_double', 'espresso_double', 'recipe_cappuccino',
    p.singleBasket ? 'americano_single' : 'americano_double', 'recipe_latte', 'cold_pressed_double', 'froth_thick'];
  for (const id of starters) {
    if (ranked.length >= 5) break;
    if (taken.has(id) || !p.drinks.includes(id)) continue;
    taken.add(id);
    ranked.push({ drink: drinkById(id)!, count: 0, last: null as number | null, suggested: true });
  }
  return ranked;
}

// ----- Backup: every key this app keeps, as one JSON file (the browser may clear storage; there is no account) -----
export function backupJson(): string {
  const data: Record<string, string> = {};
  for (let i = 0; i < localStorage.length; i++) { const k = localStorage.key(i)!; data[k] = localStorage.getItem(k)!; }
  return JSON.stringify({ app: 'luxe-web', version: 1, at: new Date().toISOString(), data }, null, 1);
}
/** Restores a backup; returns the number of shots in it, or null when the file is not a Luxe backup. */
export function restoreJson(text: string): number | null {
  try {
    const b = JSON.parse(text);
    if (b?.app !== 'luxe-web' || typeof b.data !== 'object') return null;
    for (const [k, v] of Object.entries(b.data)) if (typeof v === 'string') localStorage.setItem(k, v);
    emit();
    return shots().length;
  } catch { return null; }
}
