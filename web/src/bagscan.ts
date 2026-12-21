// What a coffee's bag says, and the label read by Gemini: the web side of BeanMeta.kt + gemini/BagScanner.kt.
// Same setting (`bean.meta.<id>`, JSON), same parser rules, same model cascade. The photo is a small data URL
// (≤ 400 px) inside the JSON; the phone keeps a file and reads a data URL from a web backup too.
import { get, set } from './store';
import { geminiKey, MODELS } from './puck';
import { currentLang, langEnglishName } from './i18n';

export type RoastLevel = 'light' | 'medium' | 'dark';
export const ROAST_LEVELS: RoastLevel[] = ['light', 'medium', 'dark'];
export interface BeanMeta { roaster?: string | null; roastLevel?: RoastLevel | null; origin?: string | null; notes?: string | null; photo?: string | null }
export interface BagScan { name: string | null; roaster: string | null; origin: string | null; roastLevel: RoastLevel | null; roastDate: string | null; notes: string | null }
export type Failure = 'key' | 'limit' | 'busy' | 'timeout' | 'unreadable' | 'error';

export const ROASTER_MAX = 40;
export const ORIGIN_MAX = 60;
export const NOTES_MAX = 140;
export const NAME_MAX = 32;
export const THUMB_PX = 400;

/** Manual: lighter roasts want more heat. light → HI, medium → M, dark → LO (_h06). */
export const roastTemp = (r: RoastLevel | null | undefined): 'LO' | 'M' | 'HI' | null =>
  r === 'light' ? 'HI' : r === 'medium' ? 'M' : r === 'dark' ? 'LO' : null;

export const metaKey = (beanId: number) => `bean.meta.${beanId}`;

const tidy = (v: unknown, max: number): string | null => {
  if (typeof v !== 'string') return null;
  const s = v.replace(/\s+/g, ' ').trim().slice(0, max).trim();
  return s ? s : null;
};

export const roastOf = (v: unknown): RoastLevel | null => {
  const s = typeof v === 'string' ? v.trim().toLowerCase() : '';
  return (ROAST_LEVELS as string[]).includes(s) ? (s as RoastLevel) : null;
};

/** Lenient read of a label's words (RoastLevel.guess): "Medium-dark" and "dunkel" are dark, "blonde" light. */
export function guessRoast(v: unknown): RoastLevel | null {
  const s = typeof v === 'string' ? v.trim().toLowerCase() : '';
  if (!s) return null;
  const exact = roastOf(s);
  if (exact) return exact;
  const any = (words: string[]) => words.some((w) => s.includes(w));
  if (any(['dark', 'scur', 'dunkel', 'tmav', 'oscur', 'escur', 'fonc', 'fort', 'espresso'])) return 'dark';
  if (any(['light', 'chiar', 'hell', 'svět', 'svet', 'clar', 'blond', 'cinnamon'])) return 'light';
  if (any(['medium', 'medi', 'mittel', 'střed', 'stred', 'moyen'])) return 'medium';
  return null;
}

/** Trimmed, capped, blanks dropped (what the editor saves). */
export function cleanMeta(m: BeanMeta): BeanMeta {
  const out: BeanMeta = {};
  const roaster = tidy(m.roaster, ROASTER_MAX), origin = tidy(m.origin, ORIGIN_MAX), notes = tidy(m.notes, NOTES_MAX);
  const roastLevel = roastOf(m.roastLevel);
  if (roaster) out.roaster = roaster;
  if (roastLevel) out.roastLevel = roastLevel;
  if (origin) out.origin = origin;
  if (notes) out.notes = notes;
  if (typeof m.photo === 'string' && m.photo.trim()) out.photo = m.photo.trim();
  return out;
}

export function parseMeta(s: string | null | undefined): BeanMeta | null {
  if (!s) return null;
  try {
    const j = JSON.parse(s);
    return j && typeof j === 'object' && !Array.isArray(j) ? cleanMeta(j) : null;
  } catch { return null; }
}

export const beanMeta = (beanId: number): BeanMeta => parseMeta(get(metaKey(beanId))) ?? {};

export function saveMeta(beanId: number, m: BeanMeta) {
  const c = cleanMeta(m);
  if (!Object.keys(c).length && get(metaKey(beanId)) == null) return;
  set(metaKey(beanId), JSON.stringify(c));
}

/** The web's photo: only a data URL can be shown here (a phone file name from a backup cannot). */
export const photoSrc = (m: BeanMeta): string | null => (m.photo?.startsWith('data:image/') ? m.photo : null);

const isoDay = (d: Date) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;

/** The model's JSON answer, checked like BagScan.parse: broken or empty = null, odd fields dropped one by one. */
export function parseScan(text: string | null | undefined, today: Date = new Date()): BagScan | null {
  if (!text) return null;
  const raw = text.trim().replace(/^```json/, '').replace(/^```/, '').replace(/```$/, '').trim();
  let j: any;
  try { j = JSON.parse(raw); } catch { return null; }
  if (!j || typeof j !== 'object' || Array.isArray(j)) return null;
  const str = (k: string, max: number) => {
    const v = tidy(j[k], max);
    return v && v.toLowerCase() !== 'null' && v !== '-' ? v : null;
  };
  let roastDate: string | null = null;
  const d = str('roastDate', 10);
  if (d && /^\d{4}-\d{2}-\d{2}$/.test(d)) {
    const [y, m, day] = d.split('-').map(Number);
    const dt = new Date(y, m - 1, day);
    const t = new Date(today.getFullYear(), today.getMonth(), today.getDate());
    const twoYears = new Date(t.getFullYear() - 2, t.getMonth(), t.getDate());
    const real = dt.getFullYear() === y && dt.getMonth() === m - 1 && dt.getDate() === day;
    if (real && dt <= t && dt >= twoYears) roastDate = d;
  }
  const r: BagScan = {
    name: str('name', NAME_MAX), roaster: str('roaster', ROASTER_MAX), origin: str('origin', ORIGIN_MAX),
    roastLevel: guessRoast(str('roastLevel', 20)), roastDate, notes: str('notes', NOTES_MAX),
  };
  return Object.values(r).some((v) => v != null) ? r : null;
}

export function scanPrompt(l: string, today: Date = new Date()): string {
  const out = langEnglishName(l);
  return `You read the label of a bag of coffee beans in this photo. Today is ${isoDay(today)}.
Fill the JSON fields only from what is printed on the bag; use null for anything not printed. Never guess.
- name: the coffee's product name as printed (not the roaster), at most 32 characters.
- roaster: the roaster or brand.
- origin: countries or regions, or "blend" in ${out} when it is a blend without origins.
- roastLevel: "light", "medium" or "dark" only if the bag states it (words, a scale or "espresso roast" = dark); else null.
- roastDate: the ROAST date as YYYY-MM-DD, only if printed as a roast date ("roasted on", "tostato il", "geröstet am"…). A best-before / expiry date is NOT a roast date: null.
- notes: the tasting notes printed on the bag, comma separated, at most 6 short items, in ${out}.
If the photo shows no coffee bag, return every field as null.`;
}

const FIELDS = ['name', 'roaster', 'origin', 'roastLevel', 'roastDate', 'notes'];
export function scanSchema() {
  const s = (description: string) => ({ type: 'string', nullable: true, description });
  return {
    type: 'object',
    properties: {
      name: s('product name'), roaster: s('roaster or brand'), origin: s('origin'),
      roastLevel: { type: 'string', nullable: true, enum: ROAST_LEVELS },
      roastDate: s('YYYY-MM-DD or null'), notes: s('tasting notes'),
    },
    required: FIELDS,
    propertyOrdering: FIELDS,
  };
}

export function scanBody(jpegB64: string, l: string, today: Date = new Date()): string {
  return JSON.stringify({
    contents: [{ parts: [{ text: scanPrompt(l, today) }, { inline_data: { mime_type: 'image/jpeg', data: jpegB64 } }] }],
    generationConfig: { response_mime_type: 'application/json', response_schema: scanSchema(), temperature: 0.1, thinkingConfig: { thinkingLevel: 'low' } },
  });
}

/** The non-thought text of the first candidate. */
export function textOf(resp: any): string {
  const parts: any[] = resp?.candidates?.[0]?.content?.parts ?? [];
  return parts.filter((p) => !p.thought).map((p) => p.text ?? '').join('');
}

async function b64(blob: Blob): Promise<string> {
  const buf = new Uint8Array(await blob.arrayBuffer());
  let s = '';
  for (let i = 0; i < buf.length; i += 0x8000) s += String.fromCharCode(...buf.subarray(i, i + 0x8000));
  return btoa(s);
}

/** The photo drawn smaller as a JPEG blob (long edge ≤ max). */
export async function shrinkTo(file: Blob, max: number, quality = 0.85): Promise<Blob> {
  const img = await createImageBitmap(file);
  const k = Math.min(1, max / Math.max(img.width, img.height));
  const c = document.createElement('canvas');
  c.width = Math.round(img.width * k);
  c.height = Math.round(img.height * k);
  c.getContext('2d')!.drawImage(img, 0, 0, c.width, c.height);
  return new Promise((r) => c.toBlob((b) => r(b!), 'image/jpeg', quality));
}

export const toDataUrl = async (blob: Blob) => `data:image/jpeg;base64,${await b64(blob)}`;

export interface ScanOutcome { scan: BagScan | null; failure: Failure | null }

type Fetch = typeof fetch;

/** Reads the label (1600 px photo) through the model cascade; two rounds, 3 s apart, as on the phone. */
export async function scanBag(photo: Blob, key: string, l: string = currentLang(), today: Date = new Date(), f: Fetch = fetch, pause = 3000): Promise<ScanOutcome> {
  const body = scanBody(await b64(photo), l, today);
  let failure: Failure = 'timeout';
  for (let round = 0; round < 2; round++) {
    if (round) await new Promise((r) => setTimeout(r, pause));
    for (const [model, timeout] of MODELS) {
      const ac = new AbortController();
      const timer = setTimeout(() => ac.abort(), timeout);
      let res: string | number;
      try {
        const r = await f(`https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent`, {
          method: 'POST', headers: { 'Content-Type': 'application/json', 'x-goog-api-key': key }, body, signal: ac.signal,
        });
        res = r.status === 200 ? textOf(await r.json()) : r.status;
      } catch { res = 0; } finally { clearTimeout(timer); }
      if (typeof res === 'string') {
        const scan = parseScan(res, today);
        return { scan, failure: scan ? null : 'unreadable' };
      }
      if (res === 400 || res === 401 || res === 403) return { scan: null, failure: 'key' };
      failure = res === 0 ? 'timeout' : res === 429 ? 'limit' : res === 503 ? 'busy' : 'error';
    }
  }
  return { scan: null, failure };
}

export interface BagPhoto { thumb: string; scan: BagScan | null; failure: Failure | null; noKey: boolean }

/**
 * A bag photo picked in the editor: always kept as the thumbnail; with a Gemini key the label is read too.
 * Offline-first: no key = the thumbnail and a hint, no request.
 */
export async function readBag(file: Blob, key: string | null = geminiKey(), scan: typeof scanBag = scanBag, shrink: typeof shrinkTo = shrinkTo): Promise<BagPhoto> {
  const thumb = await toDataUrl(await shrink(file, THUMB_PX, 0.8));
  if (!key) return { thumb, scan: null, failure: null, noKey: true };
  const big = await shrink(file, 1600);
  const out = await scan(big, key).catch((): ScanOutcome => ({ scan: null, failure: 'error' }));
  return { thumb, scan: out.scan, failure: out.failure, noKey: false };
}

/** Status line under "Scan the bag" (same keys as the phone). */
export function scanStatusKey(p: { busy?: boolean; thumb?: string | null; scan?: BagScan | null; failure?: Failure | null; noKey?: boolean } | null): string | null {
  if (!p) return null;
  if (p.busy) return p.noKey || !p.thumb ? 'scan_saving' : 'scan_reading';
  if (p.noKey && p.thumb) return 'scan_no_key';
  switch (p.failure) {
    case 'key': return 'scan_fail_key';
    case 'limit': return 'scan_fail_limit';
    case 'busy': return 'scan_fail_busy';
    case 'unreadable': return 'scan_fail_unreadable';
    case 'timeout': case 'error': return 'scan_fail_other';
    default: return p.scan ? 'scan_done' : null;
  }
}
