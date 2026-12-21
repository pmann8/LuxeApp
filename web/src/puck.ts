// Puck check in the browser (PuckCheck.kt + the puck half of LuxeViewModel on the phone). On the web the phone in your
// hand is the camera, so there is no QR step: the photo is taken here, kept in IndexedDB, checked for exposure and
// sharpness on the device and, with the owner's own Gemini key, judged by Gemini with the phone's prompt and models.
// Rows live under `pucks` with PuckEntity's fields, so the coach reads `issue` as it does on the phone.
import { shotScale, usualYield, type Shot } from './coach';
import { drinkById, M, profileOf } from './machine';
import { currentLang as lang, langEnglishName } from './i18n';
import { beans, get, set, today } from './store';

export type Stage = 'before' | 'after';
export type Issue = 'ok' | 'channeling' | 'uneven' | 'wet' | 'unclear';
/** PuckEntity: `photo` is the IndexedDB key of the JPEG (the phone keeps a file path). */
export interface Puck {
  id: number; atMillis: number; shotId: number | null; stage: Stage; photo: string;
  verdict: string | null; checks: string | null; source: string | null; issue: Issue | null;
}
export interface Result { verdict: string; checks: string[]; source: 'device' | 'gemini'; issue?: Issue | null }

export const GEMINI_KEY = 'gemini.key';
export const geminiKey = () => get(GEMINI_KEY)?.trim() || null;

// ----- rows -----
export function pucks(): Puck[] {
  try { return JSON.parse(get('pucks') ?? '[]') as Puck[]; } catch { return []; }
}
const save = (list: Puck[]) => set('pucks', JSON.stringify(list));
export function updatePuck(id: number, patch: Partial<Puck>) {
  save(pucks().map((p) => (p.id === id ? { ...p, ...patch } : p)));
}
/** The after-brew photo of a shot, the one the coach reads. */
export const afterPuck = (shotId: number) => pucks().filter((p) => p.shotId === shotId && p.stage === 'after').sort((a, b) => b.atMillis - a.atMillis)[0] ?? null;
/** A before-brew photo taken while setting up belongs to the shot the timer saves next (within 30 min, as on the phone). */
export function linkBefore(shotId: number) {
  const since = Date.now() - 30 * 60_000;
  const list = pucks();
  const p = list.filter((x) => x.stage === 'before' && x.shotId == null && x.atMillis >= since).sort((a, b) => b.atMillis - a.atMillis)[0];
  if (p) save(list.map((x) => (x.id === p.id ? { ...x, shotId } : x)));
}

// ----- photos (IndexedDB: localStorage is too small for JPEGs) -----
function db(): Promise<IDBDatabase> {
  return new Promise((ok, fail) => {
    const r = indexedDB.open('luxe', 1);
    r.onupgradeneeded = () => r.result.createObjectStore('photos');
    r.onsuccess = () => ok(r.result);
    r.onerror = () => fail(r.error);
  });
}
async function idb<T>(mode: IDBTransactionMode, f: (s: IDBObjectStore) => IDBRequest): Promise<T> {
  const d = await db();
  return new Promise((ok, fail) => {
    const q = f(d.transaction('photos', mode).objectStore('photos'));
    q.onsuccess = () => ok(q.result as T);
    q.onerror = () => fail(q.error);
  });
}
export const photoBlob = (key: string) => idb<Blob | undefined>('readonly', (s) => s.get(key)).catch(() => undefined);

/** Shrinks a camera photo to [max] px on its long side, JPEG 0.85 (what the dock's upload page sends too). */
export async function shrink(file: Blob, max: number): Promise<Blob> {
  const img = await createImageBitmap(file);
  const k = Math.min(1, max / Math.max(img.width, img.height));
  const c = document.createElement('canvas');
  c.width = Math.round(img.width * k);
  c.height = Math.round(img.height * k);
  c.getContext('2d')!.drawImage(img, 0, 0, c.width, c.height);
  return new Promise((r) => c.toBlob((b) => r(b!), 'image/jpeg', 0.85));
}

/** Saves a new photo and its row (not analysed yet). */
export async function addPuck(file: Blob, stage: Stage, shotId: number | null): Promise<Puck> {
  const blob = await shrink(file, 1600);
  const id = pucks().reduce((m, p) => Math.max(m, p.id), 0) + 1;
  const key = `puck_${id}_${Date.now()}`;
  await idb('readwrite', (s) => s.put(blob, key));
  const p: Puck = { id, atMillis: Date.now(), shotId, stage, photo: key, verdict: null, checks: null, source: null, issue: null };
  save([...pucks(), p]);
  return p;
}

// ----- on-device checks: is the photo usable at all -----
/** Mean luminance (0..255) and variance of the Laplacian (sharpness) on a small grey copy, as PuckCheck.stats. */
async function stats(blob: Blob): Promise<[number, number] | null> {
  let img: ImageBitmap;
  try { img = await createImageBitmap(blob); } catch { return null; }
  // The phone decodes with a power-of-two sample size until the long side is under 640 (at least 320).
  let sample = 1;
  while (Math.max(img.width, img.height) / (sample * 2) >= 320) sample *= 2;
  const w = Math.max(1, Math.floor(img.width / sample)), h = Math.max(1, Math.floor(img.height / sample));
  const c = document.createElement('canvas');
  c.width = w; c.height = h;
  const x = c.getContext('2d', { willReadFrequently: true })!;
  x.drawImage(img, 0, 0, w, h);
  const px = x.getImageData(0, 0, w, h).data;
  const g = new Float64Array(w * h);
  let mean = 0;
  for (let i = 0; i < g.length; i++) { g[i] = 0.299 * px[i * 4] + 0.587 * px[i * 4 + 1] + 0.114 * px[i * 4 + 2]; mean += g[i]; }
  mean /= g.length;
  let sum = 0, sum2 = 0, n = 0;
  for (let y = 1; y < h - 1; y++) for (let xx = 1; xx < w - 1; xx++) {
    const i = y * w + xx;
    const lap = g[i - 1] + g[i + 1] + g[i - w] + g[i + w] - 4 * g[i];
    sum += lap; sum2 += lap * lap; n++;
  }
  const m = sum / Math.max(1, n);
  return [mean, sum2 / Math.max(1, n) - m * m];
}

export async function basic(blob: Blob): Promise<Result> {
  const it = lang() === 'it';
  const s = await stats(blob);
  if (!s) return { verdict: it ? 'Foto non leggibile' : 'Unreadable photo', checks: [it ? "!Il file ricevuto non è un'immagine valida" : '!The uploaded file is not a valid image'], source: 'device' };
  const [mean, sharp] = s;
  const checks = [
    mean < 45 ? (it ? '!Foto troppo scura: accendi una luce' : '!Photo too dark: add light')
      : mean > 215 ? (it ? '!Foto troppo chiara o con riflessi' : '!Photo too bright or washed out')
        : (it ? '+Esposizione buona' : '+Good exposure'),
    sharp < 60 ? (it ? '!Foto mossa o sfocata: riprova più fermo' : '!Blurry photo: hold steadier and retry') : (it ? '+Foto nitida' : '+Sharp focus'),
  ];
  const ok = checks.every((c) => c.startsWith('+'));
  return { verdict: ok ? (it ? 'Foto ricevuta' : 'Photo received') : (it ? 'Rifai la foto' : 'Retake photo'), checks, source: 'device' };
}

// ----- Gemini -----
/** Free-tier models with image input, tried in order, each with a time limit (PuckCheck.MODELS). */
export const MODELS: [string, number][] = [['gemini-3.1-flash-lite', 25_000], ['gemini-3.5-flash', 45_000], ['gemini-flash-latest', 45_000]];

function prompt(stage: Stage, context: string, l: string) {
  const outLang = langEnglishName(l);
  return `You are an espresso specialist. Inspect this portafilter photo (Ninja Luxe Café machine).
Stage: ${stage === 'before' ? 'BEFORE brewing, ground and tamped coffee bed' : 'AFTER brewing, spent espresso puck'}.
Context: ${context}
Judge only what is visible. Criteria ${stage === 'before'
    ? 'before: flat level surface, even tamp, clean basket rim with no loose grounds, no clumps or cracks.'
    : 'after: compact intact puck, no channeling pinholes or craters, no cracks, even colour, no standing water (some water on top of a quad/Luxe basket is normal per manual).'}
If the context describes the shot, connect what you see to the numbers (e.g. muddy/wet puck + slow shot: grind too fine; holes/cracks + fast shot: channeling) and use one check for the main takeaway. Never invent facts not visible.
If the photo does not show a portafilter, say so.
Classify the puck in "issue" using a single word:
- "ok": ${stage === 'before' ? 'flat surface, even tamp, clean rim' : 'compact intact puck, no holes or cracks, even colour'};
- "channeling": holes, pinholes, cracks or gaps pulled away from the basket wall;
- "uneven": tilted or unlevel tamp, grounds piled on one side, loose coffee on the rim;
- "wet": muddy puck or standing water on top${stage === 'after' ? ' (some water on a quad/Luxe basket is normal: do not use wet for that)' : ''};
- "unclear": photo does not allow judgement.
Reply in JSON only, with all user-facing text in ${outLang}: {"verdict": "2-4 word title in ${outLang}, max 28 chars", "issue": "ok|channeling|uneven|wet|unclear", "checks": [{"ok": true|false, "text": "short ${outLang} phrase, max 6 words, use clock position if helpful"}]} with 3-5 checks.`;
}

/** Why the last Gemini call failed, null after a success. */
export let lastError: string | null = null;
const ISSUES: Issue[] = ['ok', 'channeling', 'uneven', 'wet', 'unclear'];

async function b64(blob: Blob): Promise<string> {
  const buf = new Uint8Array(await blob.arrayBuffer());
  let s = '';
  for (let i = 0; i < buf.length; i += 0x8000) s += String.fromCharCode(...buf.subarray(i, i + 0x8000));
  return btoa(s);
}

/** One request: a Result, or the HTTP status (0 = timed out or unreachable). */
async function call(model: string, body: string, key: string, timeout: number, it: boolean): Promise<Result | number> {
  const ac = new AbortController();
  const timer = setTimeout(() => ac.abort(), timeout);
  try {
    const r = await fetch(`https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent`, {
      method: 'POST', headers: { 'Content-Type': 'application/json', 'x-goog-api-key': key }, body, signal: ac.signal,
    });
    if (r.status !== 200) return r.status;
    const text = (await r.json()).candidates[0].content.parts[0].text as string;
    const j = JSON.parse(text);
    const checks = (j.checks ?? []).map((c: { ok?: boolean; text?: string }) => (c.ok ? '+' : '!') + (c.text ?? ''));
    const issue = String(j.issue ?? '').toLowerCase().trim() as Issue;
    return { verdict: j.verdict || (it ? 'Verdetto' : 'Verdict'), checks, source: 'gemini', issue: ISSUES.includes(issue) ? issue : null };
  } catch {
    return 0;
  } finally {
    clearTimeout(timer);
  }
}

/** Gemini's verdict, or null on any failure ([lastError] says why). Two rounds over the models, 3 s apart. */
export async function gemini(blob: Blob, stage: Stage, context: string, key: string): Promise<Result | null> {
  const l = lang();
  const it = l === 'it';
  const body = JSON.stringify({
    contents: [{ parts: [{ text: prompt(stage, context, l) }, { inline_data: { mime_type: 'image/jpeg', data: await b64(blob) } }] }],
    // Low thinking: a short visual check does not need long reasoning (it cut 80 s to 3 s on the phone).
    generationConfig: { response_mime_type: 'application/json', temperature: 0.2, thinkingConfig: { thinkingLevel: 'low' } },
  });
  let error = it ? 'nessuna risposta' : 'no response';
  for (let attempt = 0; attempt < 2; attempt++) {
    if (attempt > 0) await new Promise((r) => setTimeout(r, 3000));
    for (const [model, timeout] of MODELS) {
      const res = await call(model, body, key, timeout, it);
      if (typeof res !== 'number') { lastError = null; return res; }
      error = res === 0 ? (it ? 'nessuna risposta in tempo' : 'timed out')
        : [400, 401, 403].includes(res) ? (it ? `chiave Gemini non valida (${res})` : `invalid Gemini key (${res})`)
          : res === 429 ? (it ? 'limite gratuito raggiunto, riprova più tardi' : 'rate limit reached, try again later')
            : res === 503 ? (it ? 'Gemini occupato, riprova tra poco' : 'Gemini busy, try again shortly')
              : (it ? `errore Gemini ${res}` : `Gemini error ${res}`);
      if ([400, 401, 403].includes(res)) { lastError = error; return null; }
    }
  }
  lastError = error;
  return null;
}

// ----- what Gemini is told -----
export function machineDescription() {
  const model = get('machine.model') || 'es601';
  const region = get('machine.region') || 'eu';
  const p = profileOf(model, region);
  const name = M.models.find((m) => m.id === model)?.promptName ?? 'Premier ES601';
  return `Ninja Luxe Café ${name}${region === 'eu' ? ' (EU/UK, 50 Hz)' : ' (US/CA, 60 Hz)'}`
    + (p.isMini ? ', 60-step grinder, no quad basket, brew temperature on the TEMP/STRENGTH button; its manual calls a 28–38 s shot optimum' : '')
    + (p.frothMode === 'manual' ? ', manual steam wand with a STEAM/BREW valve' : '')
    + (p.integratedTamper ? ', integrated lever tamper' : '')
    + (p.drinks.some((d) => d.startsWith('ristretto_') || d.startsWith('lungo_')) ? ', supports ristretto and lungo' : '');
}
const f1 = (v: number) => v.toFixed(1);
function beanAge(id: number | null | undefined) {
  const b = beans().find((x) => x.id === id);
  return b ? `coffee ${b.name}` + (b.roastEpochDay >= 0 ? `, ${today() - b.roastEpochDay} days since roast` : '') : null;
}

/** A photo of a saved shot: its settings and, for an after photo, how it went (shotContext on the phone). */
export function shotContext(stage: Stage, shot: Shot, history: Shot[]) {
  const d = drinkById(shot.drinkId);
  const target = d?.outputMl?.[String(shot.strengthDots)] ?? null;
  const scale = shotScale(shot);
  const parts = [
    `machine ${machineDescription()}`,
    d?.basket ? `${d.basket.toLowerCase()} basket` : null,
    d?.doseG != null ? `nominal dose ${d.doseG} g` : null,
    `grind ${shot.grindUsed}` + (shot.grindRec != null ? ` (machine RECOMMENDED ${shot.grindRec}, scale 1 fine – ${scale} coarse)` : ''),
    `strength ${shot.strengthDots} dots`,
    shot.brewTemp ? `temp ${shot.brewTemp}` : null,
    beanAge(shot.beanId),
  ];
  if (stage === 'after') {
    let s = `shot: ${f1(shot.seconds)} s from START (machine runs ~10 s pre-infusion with pause)`;
    if (shot.firstDripSeconds != null) s += `, first drip at ${f1(shot.firstDripSeconds)} s`;
    if (shot.yieldMl != null) {
      const usual = usualYield(history, shot.drinkId, shot.strengthDots, shot.atMillis);
      s += `, weighed yield ${shot.yieldMl} g` + (usual != null
        ? ` (this machine usually pours ${usual} g; the manual's nominal ${target ?? '-'} ml is not a target, so a yield near the usual is normal)`
        : ` (the manual's nominal ${target ?? '-'} ml is not a target: this machine pours more; do not judge the yield against it)`);
    }
    if (shot.doseG != null) s += `, dose weighed ${shot.doseG} g`;
    if (shot.taste) s += `, taste ${shot.taste}`;
    parts.push(s);
  }
  return parts.filter(Boolean).join(', ');
}

/** A photo not tied to a shot yet: the brew being set up (puckContext on the phone). */
export function setupContext(drinkId: string | null, grind: number | null, rec: number | null, dots: number, temp: string | null, beanId: number | null) {
  const d = drinkById(drinkId);
  if (!d) return 'not set';
  const scale = profileOf(get('machine.model') || 'es601', get('machine.region') || 'eu').grindMax;
  return [
    `machine ${machineDescription()}`,
    d.basket ? `${d.basket.toLowerCase()} basket` : null,
    d.doseG != null ? `dose ${d.doseG} g` : null,
    grind != null ? `grind ${grind}` + (rec != null ? ` (machine RECOMMENDED ${rec}, scale 1 fine – ${scale} coarse)` : '') : null,
    `strength ${dots} dots`,
    temp ? `temp ${temp}` : null,
    beanAge(beanId),
  ].filter(Boolean).join(', ');
}

/** Runs the checks (and Gemini, with a key) on a photo and saves them on its row (analyse() on the phone). */
export async function analyse(p: Puck, context: string): Promise<Puck | null> {
  const blob = await photoBlob(p.photo);
  if (!blob) return null;
  const it = lang() === 'it';
  const b = await basic(blob);
  const key = geminiKey();
  const usable = b.checks.every((c) => c.startsWith('+'));
  let r: Result = b;
  if (key && usable) {
    r = (await gemini(blob, p.stage, context, key))
      ?? { ...b, checks: [...b.checks, it ? `!Verdetto Gemini non disponibile: ${lastError ?? 'errore'}` : `!Gemini verdict unavailable: ${lastError ?? 'error'}`] };
  }
  const done: Partial<Puck> = { verdict: r.verdict, checks: r.checks.join('\n'), source: r.source, issue: r.issue ?? null };
  updatePuck(p.id, done);
  return { ...p, ...done };
}

/** Machine facts the coach's prompt and the screens read; re-exported for one import. */
export { M };
