// Screens and the helpers they share (formatting the way the phone app does).
import { currentLang, localeTag, num, t } from './i18n';
import { M, type Drink } from './machine';
import { get } from './store';

export const CLOCK_KEY = 'app.clock'; // 'auto' | '12' | '24'

export type Route =
  | { name: 'setup' }
  | { name: 'home'; cat?: string }
  | { name: 'brew'; id: string; from?: string; step?: number }
  | { name: 'recipe'; id: string; step?: number }
  | { name: 'timer'; id: string; from?: string }
  | { name: 'coach'; shot: number; details?: boolean }
  | { name: 'log' }
  | { name: 'beans'; edit?: 'new' | 'bag' | 'edit' | 'switch'; id?: number }
  | { name: 'care'; topic?: 'filter' | 'clean' | 'descale' | 'menu' }
  | { name: 'inventory' }
  | { name: 'unlock' }
  | { name: 'mine'; id?: string; page?: number }
  | { name: 'puck'; shot?: number; id?: string }
  | { name: 'support' }
  | { name: 'guest' }
  | { name: 'import'; code: string };
export type Go = (r: Route, replace?: boolean) => void;

export const glyph = (dots: number) => '•'.repeat(Math.max(0, dots));
export const s1 = (v: number) => v.toLocaleString(currentLang(), { minimumFractionDigits: 1, maximumFractionDigits: 1 });
function clockOptions(mode?: string): Intl.DateTimeFormatOptions {
  const m = mode ?? get(CLOCK_KEY) ?? 'auto';
  if (m === '12') return { hour: 'numeric', minute: '2-digit', hourCycle: 'h12' };
  if (m === '24') return { hour: '2-digit', minute: '2-digit', hourCycle: 'h23' };
  return { hour: 'numeric', minute: '2-digit' };
}
export const hm = (ms: number, mode?: string) => new Date(ms).toLocaleTimeString(localeTag(), clockOptions(mode));
export function shelfClockParts(d: Date, loc = localeTag(), mode?: string): { time: string; period: string | null } {
  const m = mode ?? get(CLOCK_KEY) ?? 'auto';
  const opts: Intl.DateTimeFormatOptions = m === '12'
    ? { hour: 'numeric', minute: '2-digit', hourCycle: 'h12' }
    : m === '24'
      ? { hour: '2-digit', minute: '2-digit', hourCycle: 'h23' }
      : { hour: '2-digit', minute: '2-digit' };
  const parts = new Intl.DateTimeFormat(loc, opts).formatToParts(d);
  const period = parts.find((p) => p.type === 'dayPeriod')?.value?.trim() || null;
  const time = parts
    .filter((p) => p.type !== 'dayPeriod')
    .map((p) => p.value)
    .join('')
    .trim();
  return { time, period };
}
const DAY = 86_400_000;
const dayStart = (ms: number) => { const d = new Date(ms); d.setHours(0, 0, 0, 0); return d.getTime(); };
export const daysAgo = (ms: number, now = Date.now()) => Math.round((dayStart(now) - dayStart(ms)) / DAY);

/** "Today", "Yesterday", "Monday 14 December": the log's day headers. */
export function dayLabel(ms: number) {
  const n = daysAgo(ms);
  if (n === 0) return t('day_today');
  if (n === 1) return t('day_yesterday');
  return new Date(ms).toLocaleDateString(currentLang(), { weekday: 'long', day: 'numeric', month: 'long' });
}
/** "Yesterday 22:29", "Mon 14 Dec 10:29": when a shot was pulled. */
export function whenLabel(ms: number) {
  const n = daysAgo(ms);
  if (n === 0) return t('log_today', hm(ms));
  if (n === 1) return t('log_yesterday', hm(ms));
  return new Date(ms).toLocaleDateString(currentLang(), { weekday: 'short', day: 'numeric', month: 'short' }) + ' ' + hm(ms);
}

export function greeting(h = new Date().getHours()) {
  return t(h >= 5 && h < 12 ? 'greet_morning' : h >= 12 && h < 18 ? 'greet_afternoon' : 'greet_evening');
}

export const basketShort = (d: Drink) => t(M.baskets[d.basket ?? 'double'].short);
/**
 * Output in ml for [dots] strength: the manual's preset when stated (every americano strength, default espresso /
 * cold-pressed strength), else dose × the manual's water-to-grounds ratio for standard espresso drinks.
 */
export function outOf(d: Drink, dots = d.defaultStrength): number | null {
  const direct = d.outputMl?.[String(dots)];
  if (direct != null) return direct;
  if (d.kind === 'espresso' && d.outputMl && Object.keys(d.outputMl).length > 0 && d.doseG != null) {
    const ratio = M.espressoRatio?.[String(dots)];
    if (ratio != null) return d.doseG * ratio;
  }
  return null;
}
/** The strengths a drink offers: the manual's outputs per dot, else all three. */
/** Every drink cycles the machine's three intensities (SettingTag on the phone); the output is known only where the manual gives it. */
export const strengthsOf = (_d: Drink) => [1, 2, 3];
export const fmtNum = num;
