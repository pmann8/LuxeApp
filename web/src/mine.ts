// The owner's own drinks (MyDrinks.kt): built from parts the machine knows (an optional coffee, an optional milk frothed
// in one of the machine's styles or poured cold, ice, what goes in the glass first and a last touch). Steps and glass
// are generated from the parts. Stored like the phone: one JSON row per drink under `mydrink.<id>`, same fields, so a
// backup moves between the two.
import { t, tp } from './i18n';
import { M, registerDrinks, type Drink } from './machine';
import { del, get, set, storeKeys } from './store';
import { URL_BASE, b64url, unb64url } from './guest';

export interface Extra { k: string; t: number; x: string }
export interface MyDrink {
  id: string; name: string;
  /** A machine drink id, or null: no coffee. */
  base: string | null;
  /** Milk in ml; 0 is none. */
  milk: number;
  /** Lower-case froth id (steamed, thin…); null with milk = poured cold. */
  froth: string | null;
  ice: boolean; plant: boolean;
  cup: Extra[]; top: Extra[];
}
export type ExtraKind = { k: string; name: string; tsp: number; inCup: boolean; onTop: boolean };
export const EXTRAS = (M as unknown as { extras: ExtraKind[] }).extras;
export const extraKind = (k: string) => EXTRAS.find((e) => e.k === k)!;
export const extra = (k: string): Extra => ({ k, t: extraKind(k).tsp, x: '' });

export type MyStep = 'CUP' | 'COLD_MILK_FIRST' | 'BASKET' | 'BREW' | 'JUG' | 'FROTH' | 'POUR' | 'COLD_MILK' | 'FINISH';
export type MyLayer = 'CUP' | 'COFFEE' | 'MILK' | 'FOAM';

const PREFIX = 'mydrink.';
export const ID_PREFIX = 'my_';
export const newId = () => ID_PREFIX + Date.now().toString(36);
export const hasMilk = (m: MyDrink) => m.milk > 0;

export function encode(m: MyDrink) {
  const ex = (l: Extra[]) => l.map((e) => ({ k: e.k, t: e.t, x: e.x }));
  return JSON.stringify({
    name: m.name, ...(m.base ? { base: m.base } : {}), milk: m.milk, ...(m.froth ? { froth: m.froth.toUpperCase() } : {}),
    ice: m.ice, plant: m.plant, cupx: ex(m.cup), topx: ex(m.top),
  });
}

export function decode(id: string, json: string): MyDrink | null {
  try {
    const o = JSON.parse(json);
    if (!o.name || !String(o.name).trim()) return null;
    // The first slice kept free text in "cup" / "finish": it loads as one "other".
    const ex = (a: unknown, legacy: unknown): Extra[] => Array.isArray(a)
      ? a.filter((e) => EXTRAS.some((k) => k.k === e?.k)).map((e) => ({ k: e.k, t: e.t ?? extraKind(e.k).tsp, x: e.x ?? '' }))
      : typeof legacy === 'string' && legacy.trim() ? [{ k: 'OTHER', t: 0, x: legacy.trim() }] : [];
    return {
      id, name: o.name, base: o.base || null, milk: o.milk ?? 0, froth: o.froth ? String(o.froth).toLowerCase() : null,
      ice: !!o.ice, plant: !!o.plant, cup: ex(o.cupx, o.cup), top: ex(o.topx, o.finish),
    };
  } catch { return null; }
}

/** The owner's drinks, newest first. */
export function myDrinks(): MyDrink[] {
  const out: MyDrink[] = [];
  for (const k of storeKeys()) {
    if (!k.startsWith(PREFIX)) continue;
    const m = decode(k.slice(PREFIX.length), get(k)!);
    if (m) out.push(m);
  }
  return out.sort((a, b) => (a.id < b.id ? 1 : -1));
}
export const findMine = (id?: string | null) => (id ? (get(PREFIX + id) ? decode(id, get(PREFIX + id)!) : null) : null);
export function saveMine(m: MyDrink) {
  const c = clean(m);
  set(PREFIX + c.id, encode(c));
  return c;
}
export const deleteMine = (id: string) => del(PREFIX + id);

/** As saved: trimmed words, and no "other" left without any (MyDrinks.clean on the phone). */
export function clean(m: MyDrink): MyDrink {
  const tidy = (l: Extra[]) => l.map((e) => ({ ...e, x: e.x.trim() })).filter((e) => e.k !== 'OTHER' || e.x);
  return { ...m, name: m.name.trim(), cup: tidy(m.cup), top: tidy(m.top) };
}

/*
 * Share link (MyDrinks.shareCode on the phone): URL_BASE#drink=<payload>, the payload being base64url (no padding) of the
 * stored JSON with "v":1 first. Opening it shows a preview with "Add to my drinks"; nothing is saved before that.
 */
export const SHARE_VERSION = 1;
export const shareCode = (m: MyDrink) => b64url(`{"v":${SHARE_VERSION},` + encode(clean(m)).slice(1));
export const shareUrl = (m: MyDrink) => `${URL_BASE}#drink=${shareCode(m)}`;

/** The drink in a share payload under a fresh id, or null: broken, newer, or something the editor could not have made. */
export function fromShareCode(code: string, id: string = newId()): MyDrink | null {
  const p = code.trim();
  if (!p || p.length > 3000 || !/^[A-Za-z0-9_-]+$/.test(p)) return null;
  let o: Record<string, unknown>;
  let json: string;
  try { json = unb64url(p); o = JSON.parse(json); } catch { return null; }
  if (!o || typeof o !== 'object' || o.v !== SHARE_VERSION) return null;
  if (o.base != null && o.base !== '' && !M.myBases.includes(String(o.base))) return null;
  if (o.froth != null && o.froth !== '' && !Object.keys(M.froths).includes(String(o.froth).toLowerCase())) return null;
  const milk = o.milk ?? 0;
  if (typeof milk !== 'number' || !Number.isInteger(milk) || milk < 0 || milk > 500) return null;
  for (const k of ['cupx', 'topx']) {
    const a = o[k];
    if (a == null) continue;
    if (!Array.isArray(a) || a.length > 8) return null;
    for (const e of a) {
      if (!e || typeof e !== 'object' || !EXTRAS.some((x) => x.k === e.k)) return null;
      const tt = e.t ?? 0;
      if (typeof tt !== 'number' || tt < 0 || tt > 12 || String(e.x ?? '').length > 80) return null;
    }
  }
  const d = decode(id, json);
  if (!d) return null;
  const c = clean(d);
  return c.name.length > 60 || why(c) ? null : c;
}

/** A drink link in the address (#drink=…), read once at start. */
export const drinkInHash = (hash: string) => /^#drink=([A-Za-z0-9_-]+)/.exec(hash)?.[1] ?? null;

/** Iced with cold milk: milk and ice go in first and the coffee floats on top, like an iced latte. */
const milkFirst = (m: MyDrink) => m.ice && hasMilk(m) && m.froth == null;

export function steps(m: MyDrink): MyStep[] {
  const s: MyStep[] = [];
  if (m.cup.length || m.ice) s.push('CUP');
  if (milkFirst(m)) s.push('COLD_MILK_FIRST');
  if (m.base) s.push('BASKET', 'BREW');
  if (hasMilk(m) && m.froth) s.push('JUG', 'FROTH', 'POUR');
  else if (hasMilk(m) && !milkFirst(m)) s.push('COLD_MILK');
  if (m.top.length) s.push('FINISH');
  return s;
}

export function layers(m: MyDrink): MyLayer[] {
  const l: MyLayer[] = [];
  if (m.cup.length) l.push('CUP');
  if (milkFirst(m)) { l.push('MILK'); if (m.base) l.push('COFFEE'); }
  else {
    if (m.base) l.push('COFFEE');
    if (hasMilk(m)) l.push('MILK');
    if (hasMilk(m) && m.froth) l.push('FOAM');
  }
  return l;
}

/** The step that pours each layer. */
export function pours(m: MyDrink): number[] {
  const st = steps(m);
  const at = (...k: MyStep[]) => k.map((x) => st.indexOf(x)).find((i) => i >= 0) ?? st.length - 1;
  return layers(m).map((l) => (l === 'CUP' ? at('CUP') : l === 'COFFEE' ? at('BREW') : l === 'MILK' ? at('COLD_MILK_FIRST', 'POUR', 'COLD_MILK') : at('POUR')));
}

/** Why it can't be saved yet (a key), or null. */
export const why = (m: MyDrink) => (!m.base && !hasMilk(m) ? 'my_why_parts' : !m.name.trim() ? 'my_name_to_save' : null);

/** "2 tsp caramel sauce", "cinnamon", or the owner's own words; lower case, it sits inside a sentence. */
export function extraText(e: Extra) {
  const k = extraKind(e.k);
  if (e.k === 'OTHER') return e.x.trim();
  return k.tsp > 0 && e.t > 0 ? tp('my_x_tsp', e.t, e.t, t(k.name)) : t(k.name);
}
export const cap = (s: string) => s.charAt(0).toUpperCase() + s.slice(1);

export function toDrink(m: MyDrink): Drink {
  return {
    id: m.id, name: 'my_drink', label: m.name.trim(), category: 'mine', kind: 'recipe', defaultStrength: 2, tempControl: true,
    froth: hasMilk(m) ? m.froth ?? undefined : undefined,
    community: { base: m.base ?? undefined, milkMl: m.milk || undefined, source: 'my_source' },
    menuKind: 'mine', source: 'mine', needs: [], mine: m,
  };
}

registerDrinks(() => myDrinks().map(toDrink));
