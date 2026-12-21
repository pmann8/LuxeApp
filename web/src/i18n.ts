import en from './gen/strings.en.json';
import it from './gen/strings.it.json';
import de from './gen/strings.de.json';
import cs from './gen/strings.cs.json';
import es from './gen/strings.es.json';
import pt from './gen/strings.pt.json';
import fr from './gen/strings.fr.json';
import { WEB_STRINGS } from './web-strings';

export type Lang = 'en' | 'it' | 'de' | 'cs' | 'es' | 'pt' | 'fr';
export const LANGS: Lang[] = ['en', 'it', 'de', 'cs', 'es', 'pt', 'fr'];
const tables: Record<Lang, Record<string, string>> = {
  en: { ...en, ...WEB_STRINGS.en },
  it: { ...it, ...WEB_STRINGS.it },
  de: { ...de, ...WEB_STRINGS.de },
  cs: { ...cs, ...WEB_STRINGS.cs },
  es: { ...es, ...WEB_STRINGS.es },
  pt: { ...pt, ...WEB_STRINGS.pt },
  fr: { ...fr, ...WEB_STRINGS.fr },
};

const LOCALES: Record<Lang, string> = {
  en: 'en-GB', it: 'it-IT', de: 'de-DE', cs: 'cs-CZ', es: 'es-ES', pt: 'pt-PT', fr: 'fr-FR',
};
const NAMES: Record<Lang, string> = {
  en: 'English', it: 'Italian', de: 'German', cs: 'Czech', es: 'Spanish', pt: 'Portuguese', fr: 'French',
};

export function parseLang(code: string | null | undefined): Lang | null {
  const c = (code ?? '').toLowerCase();
  if (c === 'en' || c === 'it' || c === 'de' || c === 'cs' || c === 'es' || c === 'pt' || c === 'fr') return c;
  if (c.startsWith('it')) return 'it';
  if (c.startsWith('de')) return 'de';
  if (c.startsWith('cs') || c.startsWith('cz')) return 'cs';
  if (c.startsWith('es')) return 'es';
  if (c.startsWith('pt')) return 'pt';
  if (c.startsWith('fr')) return 'fr';
  if (c.startsWith('en')) return 'en';
  return null;
}

export function detectLang(): Lang {
  return parseLang(localStorage.getItem('app.lang')) ?? parseLang(navigator.language) ?? 'en';
}

let lang: Lang = detectLang();
export const currentLang = () => lang;
export const localeTag = (l: Lang = lang) => LOCALES[l];
export const langEnglishName = (l: string = lang) => NAMES[(parseLang(l) ?? 'en')];

/** The language for this page only (a host's menu opened from its QR): not saved over the visitor's own choice. */
export function setSessionLang(l: Lang) {
  lang = l;
  if (typeof document !== 'undefined') document.documentElement.lang = l;
}

export function setLang(l: Lang) {
  lang = l;
  localStorage.setItem('app.lang', l);
  if (typeof document !== 'undefined') document.documentElement.lang = l;
}

/** Android-style formatting: %1$s, %1$d, %2$s… and %% (the same strings.xml as the phone app). */
export function t(key: string, ...args: (string | number)[]): string {
  const raw = tables[lang][key] ?? tables.en[key] ?? key;
  let i = 0;
  return raw
    .replace(/%(\d+)\$[sd]|%[sd]/g, (m, n) => String(args[n ? Number(n) - 1 : i++] ?? m))
    .replace(/%%/g, '%');
}

/** 9 → "9", 22.5 → "22.5" (or "22,5" in European locales). */
export function num(n: number): string {
  return n.toLocaleString(localeTag(), { maximumFractionDigits: 1 });
}

/** Plurals from strings.xml (`one` / Czech `few` 2–4 / French 0–1 `one` / `other`). */
export function tp(key: string, n: number, ...args: (string | number)[]): string {
  const q = n === 1 || (lang === 'fr' && n === 0)
    ? 'one'
    : lang === 'cs' && n >= 2 && n <= 4
      ? 'few'
      : 'other';
  const k = `${key}#${q}`;
  const fallback = `${key}#other`;
  return t(tables[lang][k] != null ? k : fallback, ...(args.length ? args : [n]));
}
