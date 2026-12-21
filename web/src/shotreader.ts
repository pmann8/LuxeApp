// Gemini reads the shot: port of app/.../gemini/ShotPrompt.kt + ShotReader.kt and LuxeViewModel.readShot.
// The rule coach answers first and stays; Gemini agrees or offers ONE change, checked against the machine and the
// taste. Same prompt, same schema, same rules, same keys (`bean.info.<id>`, `gem.<shotId>`, `gem.<shotId>.pick`).
import { shotScale, type CoachAdvice, type Reading, type Shot, type Taste } from './coach';
import { drinkById, M, profileOf, type Profile } from './machine';
import { currentLang as lang, langEnglishName } from './i18n';
import { afterPuck, geminiKey, machineDescription, MODELS } from './puck';
import { beans, get, set, today, ping } from './store';

export type Lever = 'grind' | 'strength' | 'temp';
export interface Change { lever: Lever; to: string }
export interface Cause { label: string; warn: boolean }
export interface Compare { metric: string; value: number; low: number; high: number }
export interface Tip { text: string; community: boolean }
/** Gemini's reading; while it streams in, pieces not yet arrived are null. */
export interface ShotReading {
  agrees: boolean | null; reading: string | null; causes: Cause[]; change: Change | null;
  compare: Compare | null; tip: Tip | null; puck: string | null;
}
export interface BeanInfo { species: string | null; roast: string | null; origin: string | null; notes: string | null; sources: string[] }
export interface Current { grind: number; strengthDots: number; temp: string | null; grindMax?: number }
export type GemState = { kind: 'reading'; partial: ShotReading } | { kind: 'done'; reading: ShotReading } | { kind: 'failed'; why: string };

export const EMPTY: ShotReading = { agrees: null, reading: null, causes: [], change: null, compare: null, tip: null, puck: null };
const LEVERS: Lever[] = ['grind', 'strength', 'temp'];
const TEMPS = ['LO', 'M', 'HI'];
const TEMP_DEFAULT = 'M';
const GRIND_FINEST = M.grind.finest;
export const AI_SHOT = 'ai.shot';
export const aiShotOn = () => get(AI_SHOT) !== 'off';

/** The setting the rule coach's step moves, if it moves one. */
export function ruleChange(a: CoachAdvice): Change | null {
  switch (a.step) {
    case 'MATCH_GRIND': case 'GRIND_NUDGE': case 'CONFLICT': return a.grindTo != null ? { lever: 'grind', to: String(a.grindTo) } : null;
    case 'STRENGTH': return a.strengthTo != null ? { lever: 'strength', to: String(a.strengthTo) } : null;
    case 'TEMP': return a.tempTo ? { lever: 'temp', to: a.tempTo } : null;
    default: return null;
  }
}
export const sameChange = (a: Change | null, b: Change | null) => !!a && !!b && a.lever === b.lever && a.to === b.to;

// ----- the prompt (ShotPrompt.kt) -----
const f1 = (v: number) => v.toFixed(1);
const glyph = (n: number) => '•'.repeat(Math.max(0, n));
const lower = (s: string) => s.toLowerCase();

function stepText(a: CoachAdvice, s: Shot, tamper: boolean, clicks = 1, hasTempButton = false): string {
  const src = a.source === 'COMMUNITY' ? 'community rule of thumb' : "manual's order of levers";
  const tampHint = tamper ? 'pull the integrated tamper lever evenly, clean rim' : 'level, tamp until the tamper meets the funnel, clean rim';
  const why = lower(a.reason);
  switch (a.step) {
    case 'KEEP': return 'keep every setting (taste balanced)';
    case 'PUCK_PREP': return `change no setting; fix the puck prep first (${tampHint}) (${src})`;
    case 'REPEAT': return `change no setting yet: the flow contradicts the taste (confidence low), so repeat the same shot with careful prep (${tampHint}) and taste it neat (${src})`;
    case 'DONE_ALL': return 'every lever has been tried for this taste; no change';
    case 'MATCH_GRIND': return `grind ${s.grindUsed} -> ${a.grindTo}, matching the machine's RECOMMENDED value (${src})`;
    case 'CONFLICT': return `grind ${s.grindUsed} -> ${a.grindTo} to match RECOMMENDED, although the taste points the other way (${src})`;
    case 'GRIND_NUDGE': return `grind ${s.grindUsed} -> ${a.grindTo}, ${clicks === 1 ? 'one click' : `${clicks} clicks`} (${why}) (${src})`;
    case 'STRENGTH': return `intensity ${glyph(s.strengthDots)} -> ${glyph(a.strengthTo ?? 0)} (${why}) (${src})`;
    case 'TEMP': return `brew temperature ${hasTempButton ? 'TEMP/STRENGTH' : '_h06'} ${s.brewTemp ?? 'M'} -> ${a.tempTo} (${why}) (${src})`;
  }
}

export function beanFacts(i: BeanInfo): string {
  return [i.species && `species ${i.species}`, i.roast && `roast ${i.roast}`, i.origin && `origin ${i.origin}`, i.notes && `notes ${i.notes}`].filter(Boolean).join('; ');
}

/** Everything Gemini is told about one shot. Prompt in English, answer in [l] ("en" or "it"). */
export function shotPrompt(
  shot: Shot, taste: Taste, r: Reading, advice: CoachAdvice, beanName: string | null, beanDays: number | null,
  info: BeanInfo | null, puck: string | null, puckLine: string | null, earlier: Shot[], l: string,
  machine = machineDescription(), tamper = false, profile?: Profile,
): string {
  const drink = drinkById(shot.drinkId);
  const ratio = ({ 1: 4.0, 2: 2.5, 3: 2.0 } as Record<number, number>)[shot.strengthDots];
  const outLang = langEnglishName(l);
  const grindMax = shot.grindMax ?? profile?.grindMax ?? M.grind.coarsest;
  const hasTempButton = profile?.hasTempButton ?? false;
  const isMini = profile?.isMini ?? grindMax > M.grind.coarsest;
  const clicks = profile?.grindNudgeClicks ?? (grindMax > M.grind.coarsest ? 2 : 1);
  const sampleCause = l === 'it'
    ? '"più lento dei tuoi bilanciati", "100% arabica", "puck bagnato"'
    : l === 'de'
      ? '"langsamer als deine ausgewogenen Shots", "100% Arabica", "nasser Puck"'
      : l === 'cs'
        ? '"pomalejší než tvé vyvážené shoty", "100% arabica", "mokrý puk"'
        : l === 'es'
          ? '"más lento que tus shots equilibrados", "100% arábica", "puck húmedo"'
          : l === 'pt'
            ? '"mais lento que os teus shots equilibrados", "100% arábica", "puck húmido"'
            : l === 'fr'
              ? '"plus lent que tes shots équilibrés", "100% arabica", "galette humide"'
              : '"slower than your balanced shots", "100% arabica", "wet puck"';
  const tempHow = hasTempButton ? 'hold TEMP/STRENGTH 3 s (not in the hidden menu on this model)' : 'hidden menu _h06';
  const preInfusion = isMini ? 'Each shot starts with a pre-infusion phase before the main run.'
    : 'Each shot starts with ~1.3 s of pump, a ~9 s pause (pre-infusion), then the main run.';
  const lines: string[] = [];
  lines.push(`Machine: ${machine}. Built-in grinder, grind 1 (finest) to ${grindMax} (coarsest); the machine shows a RECOMMENDED grind next to the one set. Intensity (STRENGTH) 1-3 dots sets the ratio of espresso to coffee (• 4:1 longer, •• 2.5:1, ••• 2:1 shorter); the machine doses the water itself. Brew temperature is ${tempHow}: LO, M (default), HI. ${preInfusion}`);
  lines.push(`Drink: ${drink?.id ?? shot.drinkId}` + (drink?.basket ? `, ${lower(drink.basket)} basket` : '') + (drink?.doseG != null ? `, nominal dose ${drink.doseG} g` : '')
    + (r.targetMl != null ? `, the manual's nominal output ${f1(r.targetMl)} ml (NOT a target: this machine meters its own water and real cups weigh more; never call a yield high or low against this number)` : ''));
  const facts = info ? beanFacts(info) : '';
  lines.push('Coffee: ' + (beanName ?? 'not set') + (beanDays != null ? `, ${beanDays} days since roast` : ', roast date not printed') + (facts ? ` (${facts}, from a web search)` : ''));
  lines.push(`Settings: grind ${shot.grindUsed}` + (shot.grindRec != null ? ` (machine RECOMMENDED ${shot.grindRec})` : '')
    + `, intensity ${glyph(shot.strengthDots) || shot.strengthDots}` + (ratio != null ? ` (${ratio.toFixed(1)}:1)` : '') + `, temperature ${shot.brewTemp ?? 'M'}`);
  lines.push(`Measured: total ${f1(shot.seconds)} s from START`
    + (r.mainS != null ? `, main run ${f1(r.mainS)} s` + (r.timeEstimated ? ' (estimated: total minus 10 s)' : ' (heard by the microphone)')
      : (shot.mainStartS == null && drink?.kind === 'espresso' ? ' (timed by hand and implausible: the taps missed the shot, do NOT judge the time)' : ''))
    + (shot.firstDripSeconds != null ? `, first drip at ${f1(shot.firstDripSeconds)} s` : '')
    + (r.doseG != null ? `, dose weighed in the basket ${f1(r.doseG)} g` : '')
    + (r.yieldG != null ? `, yield weighed ${f1(r.yieldG)} g` : ', yield not weighed')
    + (r.ratio != null ? `, ratio 1:${f1(r.ratio)}` + (r.doseG == null ? ' (on the nominal dose)' : '') : '')
    + (r.usualG != null ? `, this machine usually pours ${f1(r.usualG)} g for this drink and intensity (judge the yield only against this)`
      : (r.yieldG != null ? ', no usual yield yet: do not judge the yield' : '')));
  if (r.mainS != null) {
    const fb = r.flowBand;
    switch (r.bandKind) {
      case 'PERSONAL_FLOW': lines.push(`Flow ${f1(r.flowGs ?? 0)} g/s of main run. The owner's balanced neat shots of this coffee and drink flowed ${f1(fb![0])}-${f1(fb![1])} g/s (for this cup: ${f1(r.timeLow)}-${f1(r.timeHigh)} s). This machine is volumetric, so judge the flow, not raw seconds.`); break;
      case 'REFERENCE_FLOW': lines.push(`Flow ${f1(r.flowGs ?? 0)} g/s of main run. No balanced shots of this coffee yet; reference flow from published guides ${f1(fb![0])}-${f1(fb![1])} g/s (for this cup: ${f1(r.timeLow)}-${f1(r.timeHigh)} s). This machine is volumetric, so judge the flow, not raw seconds.`); break;
      case 'PERSONAL_TIME': lines.push(`Main run of the owner's balanced shots of this coffee and drink: ${f1(r.timeLow)}-${f1(r.timeHigh)} s (cup not weighed). Judge the time against this.`); break;
      case 'COMMUNITY': lines.push('No balanced shots of this coffee yet and the cup was not weighed. Community window for the main run: 25-30 s (a rough reference from other machines, not from the manual; this machine often runs shorter and tastes fine).'); break;
    }
    lines.push(`The rule evaluator's confidence that the measurements back the taste: ${lower(advice.confidence)}.`
      + (advice.confidence === 'LOW' ? ' Low: suggest a prep check or a repeat, not a setting change (agrees true).' : ''));
  } else {
    lines.push('This drink has no time target: do not judge its time.');
  }
  lines.push(`Taste reported by the owner: ${taste}` + (shot.recipeId ? ` (tasted inside a milk drink, ${shot.recipeId}: milk hides sourness).` : ', tasted neat.'));
  lines.push('Puck after brewing: ' + (puck ?? 'not photographed') + (puckLine ? ` (${puckLine})` : ''));
  const sameScaleEarlier = earlier.filter((e) => shotScale(e) === grindMax);
  if (sameScaleEarlier.length) {
    lines.push('Earlier shots of this coffee and drink, newest first: ' + sameScaleEarlier.slice(0, 3).map((e) =>
      `grind ${e.grindUsed}, intensity ${e.strengthDots} dots, temp ${e.brewTemp ?? 'M'}, ${f1(e.seconds)} s total` + (e.yieldMl != null ? `, ${f1(e.yieldMl)} g` : '') + `, taste ${e.taste ?? 'not rated'}`).join('; '));
  }
  lines.push(`The app's rule coach suggests for the next shot: ${stepText(advice, shot, tamper, clicks, hasTempButton)}.`);
  return `You help one person dial in espresso on their home machine. Read the shot below and say, in ${outLang}, why it tasted the way it did.

${lines.join('\n')}

The owner's taste is the verdict. If the taste is balanced the shot is good: agrees true, no change, and no cause marked warn because of time or yield alone.
Any change must go the way the taste asks: bitter -> coarser grind (higher number), more dots (shorter) or a lower temperature; sour -> finer grind (lower number), fewer dots or a higher temperature.

Answer with the JSON schema given:
- agrees: true if the coach's suggestion is a sensible next step; false only if a different single change is clearly better.
- reading: one or two short ${outLang} sentences (at most 140 characters) on why it tasted so, plain words, no lists.
- causes: 0 to 3 short ${outLang} labels of what drove it (e.g. ${sampleCause}); warn true when it is off.
- change: only when agrees is false: ONE setting, lever "grind" (to: 1-${grindMax}), "strength" (to: 1-3 dots) or "temp" (to: LO, M or HI). Nothing else exists on this machine.
- compare: optional, the main run against the range given above (metric "time") or the yield against the usual (metric "yield"), with value, low and high.
- tip: optional, one short ${outLang} tip that is not a setting (prep, cup, milk), with source "Gemini" or "Community".
- puck: optional, one short ${outLang} line about the puck when it matters.
Never invent measurements. Keep the ${outLang} simple and concrete.`;
}

// ----- the rules on an answer (ShotReader.kt) -----
const str = (v: unknown) => (typeof v === 'string' && v.trim() ? v.trim() : null);

/** The pieces of a (possibly partial) answer object. */
export function pieces(j: Record<string, any>): ShotReading {
  const causes = Array.isArray(j.causes) ? j.causes.filter((c: any) => c && typeof c === 'object').map((c: any) => ({ label: String(c.label ?? '').trim(), warn: !!c.warn })) : [];
  const lv = String(j.change?.lever ?? '').trim().toLowerCase() as Lever;
  const change = j.change && typeof j.change === 'object' && LEVERS.includes(lv) ? { lever: lv, to: String(j.change.to ?? '') } : null;
  let compare: Compare | null = null;
  if (j.compare && typeof j.compare === 'object') {
    const v = Number(j.compare.value), lo = Number(j.compare.low), hi = Number(j.compare.high);
    if (j.compare.value != null && j.compare.low != null && j.compare.high != null && [v, lo, hi].every(Number.isFinite) && hi > lo) compare = { metric: String(j.compare.metric ?? ''), value: v, low: lo, high: hi };
  }
  const tt = j.tip && typeof j.tip === 'object' ? str(j.tip.text) : null;
  return {
    agrees: typeof j.agrees === 'boolean' ? j.agrees : null,
    reading: str(j.reading), causes, change, compare,
    tip: tt ? { text: tt, community: j.tip.source === 'Community' } : null,
    puck: str(j.puck),
  };
}

/** The change in the app's own terms, or null when this machine has no such setting or it changes nothing. */
export function valid(c: Change, cur: Current): Change | null {
  const to = c.to.trim();
  switch (c.lever) {
    case 'grind': {
      const max = cur.grindMax ?? M.grind.coarsest;
      const n = /^-?\d+$/.test(to) ? parseInt(to, 10) : NaN;
      return Number.isInteger(n) && n >= GRIND_FINEST && n <= max && n !== cur.grind ? { lever: 'grind', to: String(n) } : null;
    }
    case 'strength': {
      const dots = [...to].filter((ch) => ch === '•').length;
      const n = /^-?\d+$/.test(to) ? parseInt(to, 10) : dots > 0 ? dots : NaN;
      return n >= 1 && n <= 3 && n !== cur.strengthDots ? { lever: 'strength', to: String(n) } : null;
    }
    case 'temp': {
      const u = to.toUpperCase();
      const t = ['LO', 'L', 'LOW', 'BASSA'].includes(u) ? 'LO' : ['M', 'MEDIUM', 'MEDIA'].includes(u) ? 'M' : ['HI', 'H', 'HIGH', 'ALTA'].includes(u) ? 'HI' : null;
      return t && t !== (cur.temp ?? TEMP_DEFAULT) ? { lever: 'temp', to: t } : null;
    }
  }
}

/** Whether [c] moves the way [taste] needs: bitter wants coarser, shorter (more dots) or cooler; sour the opposite. */
export function towardTaste(c: Change, cur: Current, taste: Taste): boolean {
  let up: boolean;
  if (c.lever === 'temp') up = TEMPS.indexOf(TEMPS.includes(c.to) ? c.to : TEMP_DEFAULT) > TEMPS.indexOf(cur.temp && TEMPS.includes(cur.temp) ? cur.temp : TEMP_DEFAULT);
  else {
    const n = /^-?\d+$/.test(c.to) ? parseInt(c.to, 10) : NaN;
    if (Number.isNaN(n)) return false;
    up = n > (c.lever === 'grind' ? cur.grind : cur.strengthDots);
  }
  if (taste === 'bitter') return c.lever === 'temp' ? !up : up;
  if (taste === 'sour') return c.lever === 'temp' ? up : !up;
  return false;
}

/**
 * A reading is required; agreeing drops any change; disagreeing needs one valid change that goes the taste's way
 * (and the coach's own change is agreement). A balanced shot is never changed. Null when the answer breaks them.
 */
export function check(r: ShotReading, cur: Current, rule: Change | null, taste: Taste | null = null): ShotReading | null {
  if (r.agrees == null || !r.reading || !r.reading.trim()) return null;
  const base = { ...r, reading: r.reading.trim().slice(0, 240), causes: r.causes.filter((c) => c.label.trim()).slice(0, 3) };
  if (r.agrees) return { ...base, change: null };
  if (taste === 'balanced') return null;
  const v = r.change ? valid(r.change, cur) : null;
  const ch = v && (taste == null || towardTaste(v, cur, taste)) ? v : null;
  if (!ch) return null;
  if (sameChange(rule, ch)) return { ...base, agrees: true, change: null };
  return { ...base, change: ch };
}

/** The pieces complete so far in a JSON object still arriving; null before the first one. */
export function partial(text: string): ShotReading | null {
  const start = text.indexOf('{');
  if (start < 0) return null;
  let depth = 0, inStr = false, esc = false, lastEnd = -1;
  const parse = (s: string) => { try { return pieces(JSON.parse(s)); } catch { return null; } };
  for (let i = start; i < text.length; i++) {
    const ch = text[i];
    if (inStr) {
      if (esc) esc = false; else if (ch === '\\') esc = true; else if (ch === '"') inStr = false;
      continue;
    }
    if (ch === '"') inStr = true;
    else if (ch === '{' || ch === '[') depth++;
    else if (ch === '}' || ch === ']') { depth--; if (depth === 0) return parse(text.slice(start, i + 1)); }
    else if (ch === ',' && depth === 1) lastEnd = i;
  }
  return lastEnd < 0 ? null : parse(text.slice(start, lastEnd) + '}');
}

/** Same shape as the phone's ShotReading.toJson, so a backup moves between them. */
export function readingToJson(r: ShotReading): string {
  const o: Record<string, unknown> = {};
  if (r.agrees != null) o.agrees = r.agrees;
  if (r.reading != null) o.reading = r.reading;
  o.causes = r.causes.map((c) => ({ label: c.label, warn: c.warn }));
  if (r.change) o.change = { lever: r.change.lever, to: r.change.to };
  if (r.compare) o.compare = { ...r.compare };
  if (r.tip) o.tip = { text: r.tip.text, source: r.tip.community ? 'Community' : 'Gemini' };
  if (r.puck != null) o.puck = r.puck;
  return JSON.stringify(o);
}
export function readingFromJson(s: string | null | undefined): ShotReading | null {
  if (!s) return null;
  try { return pieces(JSON.parse(s)); } catch { return null; }
}

// ----- the coffee (lookup with Google Search, once per bean) -----
function lookupPrompt(name: string, l: string) {
  if (l === 'it') {
    return `Cerca con Google il caffè in grani «${name}». Rispondi in italiano con
esattamente quattro righe, senza altro testo:
species: <per esempio "100% arabica", "80% arabica, 20% robusta", oppure "unknown">
roast: <chiara, media, medio-scura, scura, oppure "unknown">
origin: <paesi o "miscela", breve, oppure "unknown">
notes: <aromi dichiarati dal produttore, al massimo sei parole, oppure "unknown">
Scrivi solo ciò che trovi nelle fonti; se il prodotto non si trova, scrivi "unknown" ovunque.`;
  }
  const outLang = langEnglishName(l);
  return `Search Google for the whole-bean coffee "${name}". Reply in ${outLang} with
exactly four lines and no extra text:
species: <e.g. "100% arabica", "80% arabica, 20% robusta", or "unknown">
roast: <light, medium, medium-dark, dark, or "unknown">
origin: <countries or "blend", short, or "unknown">
notes: <roaster tasting notes, max 6 words, or "unknown">
Only state what appears in sources; if not found, write "unknown" everywhere.`;
}

const textOf = (cand: any): string => (cand?.content?.parts ?? []).filter((p: any) => !p.thought).map((p: any) => p.text ?? '').join('');

export function parseLookup(j: any): BeanInfo | null {
  const cand = j.candidates[0];
  const fields: Record<string, string> = {};
  for (const l of textOf(cand).split('\n')) {
    const i = l.indexOf(':');
    if (i < 0) continue;
    const k = l.slice(0, i).trim().replace(/^[*\- ]+/, '').toLowerCase();
    fields[k] = l.slice(i + 1).trim().replace(/^[* ]+|[* ]+$/g, '');
  }
  const f = (...keys: string[]) => {
    const v = keys.map((k) => fields[k]).find((x) => x != null);
    if (v == null) return null;
    const lv = v.toLowerCase();
    return !v || lv.startsWith('sconosciut') || lv.startsWith('unknown') ? null : v;
  };
  const chunks: any[] = cand.groundingMetadata?.groundingChunks ?? [];
  const sources = [...new Set(chunks.map((c) => c.web && (c.web.title || c.web.uri)).filter(Boolean) as string[])].slice(0, 3);
  const info = { species: f('species', 'specie'), roast: f('roast', 'tostatura'), origin: f('origin', 'origine'), notes: f('notes', 'note'), sources };
  return info.species || info.roast || info.origin ? info : null;
}
export function beanInfo(id: number | null | undefined): BeanInfo | null {
  if (id == null) return null;
  try { const j = JSON.parse(get(`bean.info.${id}`) ?? ''); return { species: j.species ?? null, roast: j.roast ?? null, origin: j.origin ?? null, notes: j.notes ?? null, sources: j.sources ?? [] }; } catch { return null; }
}

// ----- HTTP -----
const URL_OF = (model: string, method: string) => `https://generativelanguage.googleapis.com/v1beta/models/${model}:${method}`;

/** One request: the response body, or the HTTP status (0 = timed out or unreachable). */
async function post(model: string, method: string, body: string, key: string, timeout: number): Promise<string | number> {
  const ac = new AbortController();
  const h = setTimeout(() => ac.abort(), timeout);
  try {
    const r = await fetch(URL_OF(model, method), { method: 'POST', headers: { 'Content-Type': 'application/json', 'x-goog-api-key': key }, body, signal: ac.signal });
    return r.status === 200 ? await r.text() : r.status;
  } catch { return 0; } finally { clearTimeout(h); }
}

/** A streamed request (server-sent events): [onText] gets all the text so far after each chunk. */
async function stream(model: string, body: string, key: string, timeout: number, onText: (s: string) => void): Promise<string | number> {
  const ac = new AbortController();
  const h = setTimeout(() => ac.abort(), timeout);
  try {
    const r = await fetch(URL_OF(model, 'streamGenerateContent?alt=sse'), { method: 'POST', headers: { 'Content-Type': 'application/json', 'x-goog-api-key': key }, body, signal: ac.signal });
    if (r.status !== 200 || !r.body) return r.status;
    const reader = r.body.getReader();
    const dec = new TextDecoder();
    let buf = '', all = '';
    for (;;) {
      const { done, value } = await reader.read();
      if (value) buf += dec.decode(value, { stream: true });
      let nl: number;
      while ((nl = buf.indexOf('\n')) >= 0) {
        const line = buf.slice(0, nl).trim();
        buf = buf.slice(nl + 1);
        if (!line.startsWith('data:')) continue;
        try {
          const t = textOf(JSON.parse(line.slice(5).trim()).candidates?.[0]);
          if (t) { all += t; onText(all); }
        } catch { /* a line that is not JSON */ }
      }
      if (done) break;
    }
    return all;
  } catch { return 0; } finally { clearTimeout(h); }
}

/** Quick check of a key (Settings): null when it works, else why not. */
export async function testKey(key: string): Promise<string | null> {
  const it = lang() === 'it';
  const body = JSON.stringify({ contents: [{ parts: [{ text: 'Reply OK' }] }], generationConfig: { maxOutputTokens: 4 } });
  for (const [model] of MODELS) {
    const res = await post(model, 'generateContent', body, key, 15_000);
    if (typeof res === 'string') return null;
    if ([400, 401, 403].includes(res)) return it ? `Chiave non valida (HTTP ${res})` : `Invalid API key (HTTP ${res})`;
    if (res === 429) return it ? 'Limite gratuito raggiunto (HTTP 429)' : 'Rate limit reached (HTTP 429)';
  }
  return it ? 'Gemini non raggiungibile' : 'Cannot reach Gemini';
}

export async function lookup(name: string, key: string, l: string): Promise<BeanInfo | null> {
  const body = JSON.stringify({
    contents: [{ parts: [{ text: lookupPrompt(name, l) }] }],
    tools: [{ google_search: {} }],
    generationConfig: { temperature: 0.1, thinkingConfig: { thinkingLevel: 'low' } },
  });
  for (const [model, timeout] of MODELS) {
    const res = await post(model, 'generateContent', body, key, timeout);
    if (typeof res !== 'string') { if ([400, 401, 403].includes(res)) return null; continue; }
    try { return parseLookup(JSON.parse(res)); } catch { return null; }
  }
  return null;
}

const SCHEMA = {
  type: 'OBJECT', properties: {
    agrees: { type: 'BOOLEAN' },
    reading: { type: 'STRING' },
    causes: { type: 'ARRAY', items: { type: 'OBJECT', properties: { label: { type: 'STRING' }, warn: { type: 'BOOLEAN' } }, required: ['label', 'warn'] } },
    change: { type: 'OBJECT', nullable: true, properties: { lever: { type: 'STRING', enum: ['grind', 'strength', 'temp'] }, to: { type: 'STRING' } }, required: ['lever', 'to'] },
    compare: { type: 'OBJECT', nullable: true, properties: { metric: { type: 'STRING', enum: ['time', 'yield'] }, value: { type: 'NUMBER' }, low: { type: 'NUMBER' }, high: { type: 'NUMBER' } }, required: ['metric', 'value', 'low', 'high'] },
    tip: { type: 'OBJECT', nullable: true, properties: { text: { type: 'STRING' }, source: { type: 'STRING', enum: ['Gemini', 'Community'] } }, required: ['text', 'source'] },
    puck: { type: 'STRING', nullable: true },
  },
  required: ['agrees', 'reading', 'causes'],
  propertyOrdering: ['agrees', 'reading', 'causes', 'change', 'compare', 'tip', 'puck'],
};

/** Why the last reading failed, null after a success. */
export let lastError: string | null = null;

/** Streams the reading of [prompt], calling [onPartial] as pieces close; the checked reading, or null. */
export async function readPrompt(prompt: string, cur: Current, rule: Change | null, key: string, taste: Taste | null, onPartial: (r: ShotReading) => void): Promise<ShotReading | null> {
  const it = lang() === 'it';
  const body = JSON.stringify({
    contents: [{ parts: [{ text: prompt }] }],
    generationConfig: { responseMimeType: 'application/json', responseSchema: SCHEMA, temperature: 0.3, thinkingConfig: { thinkingLevel: 'low' } },
  });
  let error = it ? 'nessuna risposta' : 'no response';
  for (const [model, timeout] of MODELS) {
    let shown = '';
    const out = await stream(model, body, key, timeout, (text) => {
      const p = partial(text);
      if (!p) return;
      const sig = JSON.stringify(p);
      if (sig !== shown) { shown = sig; onPartial(p); }
    });
    if (typeof out === 'string') {
      let r: ShotReading | null = null;
      try { r = check(pieces(JSON.parse(out)), cur, rule, taste); } catch { r = null; }
      if (r) { lastError = null; return r; }
      error = it ? 'risposta non valida' : 'invalid response';
      continue;
    }
    error = out === 0 ? (it ? 'nessuna risposta in tempo' : 'timed out')
      : [400, 401, 403].includes(out) ? (it ? `chiave Gemini non valida (${out})` : `invalid Gemini key (${out})`)
        : out === 429 ? (it ? 'limite gratuito raggiunto, riprova più tardi' : 'rate limit reached, try again later')
          : out === 503 ? (it ? 'Gemini occupato, riprova tra poco' : 'Gemini busy, try again shortly')
            : (it ? `errore Gemini ${out}` : `Gemini error ${out}`);
    if ([400, 401, 403].includes(out)) break;
  }
  lastError = error;
  return null;
}

// ----- the coach's side (LuxeViewModel.readShot / gemSig / gemFor) -----
const reads = new Map<string, GemState>();
const model = () => get('machine.model') || 'es601';

/** What a reading depends on: the shot, taste, coach step, machine and language (same string as the phone's). */
export function gemSig(s: Shot, taste: Taste, a: CoachAdvice) {
  const rc = ruleChange(a);
  return `${s.id}|${taste}|${a.step}|${rc ? rc.lever + rc.to : 'null'}|${a.puck ?? 'null'}|${lang()}|${model()}|${s.strengthDots}|${s.doseG ?? 'null'}|v2`;
}

/** This session's reading for [sig], else the one kept for the shot, else null (not asked yet). */
export function gemFor(shotId: number, sig: string): GemState | null {
  const live = reads.get(sig);
  if (live) return live;
  try {
    const kept = JSON.parse(get(`gem.${shotId}`) ?? '');
    if (kept.sig !== sig) return null;
    const r = readingFromJson(kept.reading);
    return r ? { kind: 'done', reading: r } : null;
  } catch { return null; }
}
const put = (sig: string, g: GemState) => { reads.set(sig, g); ping(); };

/** Asks Gemini about a shot the coach has just read; without a key or on failure the coach stays as it is. */
export async function readShot(shot: Shot, taste: Taste, a: CoachAdvice, history: Shot[], force = false) {
  if (!aiShotOn()) return;
  const sig = gemSig(shot, taste, a);
  if (!force && gemFor(shot.id, sig) != null) return;
  const l = lang();
  const key = geminiKey();
  if (!key) { put(sig, { kind: 'failed', why: l === 'it' ? 'nessuna chiave Gemini' : 'no Gemini API key' }); return; }
  put(sig, { kind: 'reading', partial: EMPTY });
  const bean = beans().find((b) => b.id === shot.beanId) ?? null;
  let info = bean ? beanInfo(bean.id) : null;
  if (bean && !info) {
    info = await lookup(bean.name, key, l);
    if (info) set(`bean.info.${bean.id}`, JSON.stringify(info));
  }
  const after = afterPuck(shot.id);
  const earlier = history.filter((e) => e.beanId === shot.beanId && e.drinkId === shot.drinkId && e.atMillis < shot.atMillis).sort((x, y) => y.atMillis - x.atMillis);
  const p = profileOf(model(), get('machine.region') || 'eu');
  const prompt = shotPrompt(
    shot, taste, a.reading, a, bean?.name ?? null, bean && bean.roastEpochDay >= 0 ? today() - bean.roastEpochDay : null,
    info, a.puck, after?.checks?.split('\n').find((x) => x.startsWith('!'))?.slice(1) ?? null, earlier, l, machineDescription(), p.integratedTamper, p,
  );
  const cur: Current = { grind: shot.grindUsed, strengthDots: shot.strengthDots, temp: shot.brewTemp, grindMax: shot.grindMax ?? p.grindMax };
  const r = await readPrompt(prompt, cur, ruleChange(a), key, taste, (part) => { if (reads.get(sig)?.kind === 'reading') put(sig, { kind: 'reading', partial: part }); });
  if (r) {
    put(sig, { kind: 'done', reading: r });
    set(`gem.${shot.id}`, JSON.stringify({ sig, reading: readingToJson(r) }));
  } else {
    put(sig, { kind: 'failed', why: lastError ?? (l === 'it' ? 'errore' : 'error') });
  }
}
