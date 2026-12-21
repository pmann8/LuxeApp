// Guest / Airbnb mode (Guest.kt on the phone): the host picks the drinks guests see, the host's grind, intensity and
// temperature stay read-only, and a 4-digit PIN gets the host back out. Same `setting` keys as the phone.
// The countertop QR menu carries the host's setup to any phone as `…/Luxe/#guest=<payload>`, base64url of a small JSON
// in the phone's format; opening it starts an in-memory sandbox (store.ts) so the visitor's own Luxe is never touched.
import { M, drinkById, profileOf, type Profile } from './machine';
import { LANGS, currentLang, setSessionLang, type Lang } from './i18n';
import { activeBean, get, mineKey, recKey, scopeOf, tempKey, setSandbox } from './store';

export const GUEST_ON = 'guest.on';
export const GUEST_PIN = 'guest.pin';
export const GUEST_DRINKS = 'guest.drinks';
export const GUEST_NOTE = 'guest.note';
export const DEFAULT_PIN = '0000';
export const URL_BASE = 'https://davidmarinangeli.github.io/Luxe/';
export const NOTE_MAX = 140;
/** Back to the guest home after this long without a touch. */
export const IDLE_MS = 120_000;
const VERSION = 1;
const MAX_PAYLOAD = 4000;
const ID = /^[a-z0-9_]{1,40}$/;
const TEMPS = ['LO', 'M', 'HI'];

export const STARTERS = ['espresso_single', 'espresso_double', 'americano_single', 'americano_double', 'recipe_cappuccino', 'recipe_latte', 'cr_spanish_latte'];

export interface GuestConfig {
  model: string; region: string; lang: string; bean: string | null;
  /** Grind per espresso drink the allowed drinks brew. */
  grind: Record<string, number>; strength: Record<string, number>;
  temp: string | null; drinks: string[]; note: string;
}

export const validPin = (pin: string | null | undefined): pin is string => !!pin && /^\d{4}$/.test(pin);
export const checkPin = (stored: string | null | undefined, entered: string) => validPin(entered) && entered === (validPin(stored) ? stored : DEFAULT_PIN);

export const defaultDrinks = (p: Profile) => STARTERS.filter((id) => p.drinks.includes(id));
/** The host's picks this machine makes, in order, without duplicates; the starters when none is set or none is left. */
export function allowedDrinks(csv: string | null | undefined, p: Profile): string[] {
  const picked = [...new Set((csv ?? '').split(',').map((x) => x.trim()).filter(Boolean))].filter((id) => p.drinks.includes(id));
  return picked.length ? picked : defaultDrinks(p);
}
export function toggleDrink(csv: string | null | undefined, p: Profile, id: string) {
  const now = allowedDrinks(csv, p);
  return (now.includes(id) ? now.filter((x) => x !== id) : [...now, id]).join(',');
}

// ----- base64url of UTF-8 (the phone uses java.util.Base64's URL encoder without padding) -----
export function b64url(text: string) {
  const bytes = new TextEncoder().encode(text);
  let s = '';
  for (let i = 0; i < bytes.length; i += 0x8000) s += String.fromCharCode(...bytes.subarray(i, i + 0x8000));
  return btoa(s).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}
export function unb64url(text: string) {
  const b = text.replace(/-/g, '+').replace(/_/g, '/');
  const bin = atob(b + '='.repeat((4 - (b.length % 4)) % 4));
  return new TextDecoder('utf-8', { fatal: true }).decode(Uint8Array.from(bin, (c) => c.charCodeAt(0)));
}

export function encodeGuest(c: GuestConfig) {
  const j: Record<string, unknown> = { v: VERSION, m: c.model, r: c.region, l: c.lang };
  if (c.bean) j.b = c.bean;
  if (Object.keys(c.grind).length) j.g = c.grind;
  if (Object.keys(c.strength).length) j.s = c.strength;
  if (c.temp) j.t = c.temp;
  j.d = c.drinks;
  if (c.note.trim()) j.n = c.note.trim();
  return b64url(JSON.stringify(j));
}

/** The config in a payload, or null when it is not one. Nonsense values are dropped, never trusted. */
export function decodeGuest(payload: string | null | undefined): GuestConfig | null {
  if (!payload || !payload.trim() || payload.length > MAX_PAYLOAD) return null;
  try {
    const j = JSON.parse(unb64url(payload.trim()));
    if (!j || typeof j !== 'object' || Array.isArray(j) || j.v !== VERSION) return null;
    if (typeof j.m !== 'string' || !/^[a-z0-9]{2,8}$/.test(j.m)) return null;
    const ints = (o: unknown, lo: number, hi: number) => Object.fromEntries(
      Object.entries(o && typeof o === 'object' && !Array.isArray(o) ? o as Record<string, unknown> : {})
        .filter(([k, v]) => ID.test(k) && typeof v === 'number' && Number.isInteger(v) && v >= lo && v <= hi)) as Record<string, number>;
    const str = (v: unknown) => (typeof v === 'string' ? v.trim() : '');
    return {
      model: j.m,
      region: j.r === 'us' ? 'us' : 'eu',
      lang: (LANGS as string[]).includes(j.l) ? j.l : 'en',
      bean: str(j.b).slice(0, 60) || null,
      grind: ints(j.g, 1, 60),
      strength: ints(j.s, 1, 3),
      temp: TEMPS.includes(j.t) ? j.t : null,
      drinks: [...new Set<string>((Array.isArray(j.d) ? j.d as unknown[] : []).filter((x): x is string => typeof x === 'string' && ID.test(x)))].slice(0, 40),
      note: str(j.n).slice(0, NOTE_MAX * 2),
    };
  } catch { return null; }
}

export const guestUrl = (c: GuestConfig) => `${URL_BASE}#guest=${encodeGuest(c)}`;

/** The espresso a drink brews (itself for the brew guide's drinks), or null. */
function espressoOf(id: string) {
  const d = drinkById(id);
  if (!d) return null;
  if (['espresso', 'americano', 'cold_pressed'].includes(d.kind)) return d.id;
  const base = d.recipe?.base ?? d.community?.base;
  const b = drinkById(base);
  return b && ['espresso', 'americano', 'cold_pressed'].includes(b.kind) ? b.id : null;
}

/** The host's setup now (GuestTab on the phone). */
export function hostConfig(model: string, region: string, lang: string = currentLang()): GuestConfig {
  const p = profileOf(model, region);
  const drinks = allowedDrinks(get(GUEST_DRINKS), p);
  const bean = activeBean();
  const sc = scopeOf(bean?.id);
  const espressos = [...new Set(drinks.map(espressoOf).filter((x): x is string => !!x))];
  const grind: Record<string, number> = {};
  const strength: Record<string, number> = {};
  for (const id of espressos) {
    const g = get(mineKey(id, sc, p.grindMax)) ?? get(recKey(id, sc, p.grindMax));
    if (g != null && Number.isInteger(Number(g))) grind[id] = Number(g);
    const s = Number(get(`strength.${id}`));
    if (s >= 1 && s <= 3) strength[id] = s;
  }
  return {
    model, region, lang, bean: bean?.name ?? null, grind, strength, temp: get(tempKey(sc)),
    drinks, note: (get(GUEST_NOTE) ?? '').slice(0, NOTE_MAX),
  };
}

/** The keys a host's link puts in the sandbox: the machine, one coffee with the host's settings, guest mode on. */
export function sandboxSeed(c: GuestConfig, theme: string | null): Record<string, string> {
  const p = profileOf(c.model, c.region);
  const seed: Record<string, string> = {
    'machine.model': M.models.some((m) => m.id === c.model) ? c.model : 'es601', 'machine.region': c.region,
    [GUEST_ON]: 'on', [GUEST_DRINKS]: c.drinks.join(','), [GUEST_NOTE]: c.note,
    beans: JSON.stringify(c.bean ? [{ id: 1, name: c.bean, roastEpochDay: -1, active: true }] : []),
  };
  const sc = c.bean ? '1' : 'none';
  for (const [id, g] of Object.entries(c.grind)) seed[mineKey(id, sc, p.grindMax)] = String(g);
  for (const [id, s] of Object.entries(c.strength)) seed[`strength.${id}`] = String(s);
  if (c.temp) seed[tempKey(sc)] = c.temp;
  if (theme) seed.theme = theme;
  return seed;
}

// ----- the session a host's link starts -----
let visiting: GuestConfig | null = null;
/** The host's config while this page shows a host's menu from its link, else null. */
export const visitingHost = () => visiting;

/** Called before the first render: `#guest=…` starts the sandbox, in the host's language unless the visitor chose one. */
export function bootGuestFromHash(hash = location.hash): boolean {
  const m = /^#guest=([A-Za-z0-9_-]+)/.exec(hash);
  if (!m) return false;
  const c = decodeGuest(m[1]);
  if (!c) return false;
  visiting = c;
  setSandbox(sandboxSeed(c, localStorage.getItem('theme')));
  if (!localStorage.getItem('app.lang')) setSessionLang(c.lang as Lang);
  return true;
}
export function leaveVisit() {
  visiting = null;
  setSandbox(null);
}

/** Guest mode: from a host's link, or switched on on this device. */
export const guestActive = () => visiting != null || get(GUEST_ON) === 'on';
