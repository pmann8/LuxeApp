// Port of app/src/main/java/com/luxe/companion/data/Coach.kt: same rules, same order, same thresholds.
// Keep the two in step; web/src/coach.test.ts runs the same cases as the Kotlin tests.
import { drinkById, M } from './machine';

/** Same fields as the Android app's ShotEntity (Room `shot` table), so a log can move between them. */
export interface Shot {
  id: number; atMillis: number; drinkId: string; beanId: number | null;
  grindUsed: number; grindRec: number | null; strengthDots: number; brewTemp: string | null;
  seconds: number; firstDripSeconds: number | null; yieldMl: number | null;
  taste?: string | null; notes?: string | null; recipeId?: string | null; mainStartS?: number | null; doseG?: number | null;
  grindMax?: number | null;
}

export const shotScale = (s: Shot) => s.grindMax ?? M.grind.coarsest;

export type Taste = 'sour' | 'balanced' | 'bitter';
export type Level = 'LOW' | 'OK' | 'HIGH';
export type PuckIssue = 'ok' | 'channeling' | 'uneven' | 'wet' | 'unclear';
export type BandKind = 'PERSONAL_FLOW' | 'REFERENCE_FLOW' | 'PERSONAL_TIME' | 'COMMUNITY';
export type Confidence = 'HIGH' | 'MEDIUM' | 'LOW';
export type CoachStep = 'PUCK_PREP' | 'REPEAT' | 'MATCH_GRIND' | 'CONFLICT' | 'GRIND_NUDGE' | 'STRENGTH' | 'TEMP' | 'DONE_ALL' | 'KEEP';
export type Reason = 'MACHINE_AGREES' | 'TIME_AND_TASTE' | 'PUCK_AND_TASTE' | 'BITTER_SHORTER' | 'SOUR_LONGER' | 'SOUR_TOO_MUCH' | 'OTHER_SIDE_TRIED' | 'TEMP_FOR_TASTE' | 'NONE';
export type CoachNote = 'DOSE_OFF' | 'PUCK_CHANNELING' | 'PUCK_UNEVEN' | 'PUCK_WET' | 'PUCK_WET_SOUR' | 'MIXED' | 'OVER_YIELD' | 'UNDER_YIELD' | 'STALE' | 'SETTLING' | 'TIME_ESTIMATED';
export type Range = [number, number];

export const TEMPS = ['LO', 'M', 'HI'];
export const BEAN_OK_DAYS = 90;
export const SETTLING_SHOTS = 3;

export interface Reading {
  mainS: number | null; timeEstimated: boolean; time: Level | null; yieldG: number | null; targetMl: number | null;
  usualG: number | null; yieldPct: number | null; yield: Level | null; timeBand: Range | null; doseG: number | null;
  flowGs: number | null; flowBand: Range | null; bandKind: BandKind; nominalDoseG: number | null;
  ratio: number | null; timeLow: number; timeHigh: number;
}

export interface CoachAdvice {
  step: CoachStep; puck: PuckIssue | null; source: 'MANUAL' | 'COMMUNITY'; reason: Reason; reading: Reading;
  notes: CoachNote[]; settlingDone: number | null; grindTo?: number; strengthTo?: number; tempTo?: string;
  triedGrind?: number; confidence: Confidence;
}

export const PRE_INFUSION_S = 10.0;
export const HAND_MAX_MAIN_S = 40.0;
const YIELD_TOLERANCE = 0.15;
export const USUAL_MIN_SHOTS = 3;
const USUAL_WINDOW = 8;
export const BAND_MIN_SHOTS = 2;
export const BAND_MARGIN_S = 3.0;
export const FLOW_MARGIN = 0.2;
export const REFERENCE_FLOW: Range = [1.3, 2.3];
export const DOSE_TOLERANCE_G = 0.5;

const isEspresso = (drinkId: string) => drinkById(drinkId)?.kind === 'espresso';
const median = (xs: number[]) => { const s = [...xs].sort((a, b) => a - b); const n = s.length; return n % 2 ? s[(n - 1) / 2] : (s[n / 2 - 1] + s[n / 2]) / 2; };

export function mainRun(s: Shot): number | null {
  if (!isEspresso(s.drinkId)) return null;
  if (s.mainStartS != null) return s.seconds - s.mainStartS;
  const m = s.seconds - PRE_INFUSION_S;
  return m > 3 && m <= HAND_MAX_MAIN_S ? m : null;
}

export function flow(s: Shot): number | null {
  if (s.yieldMl == null) return null;
  const m = mainRun(s);
  return m != null && m > 3 ? s.yieldMl / m : null;
}

export function flowBand(history: Shot[], beanId: number | null, drinkId: string, before = Infinity): Range | null {
  const fs = history
    .filter((s) => s.beanId === beanId && s.drinkId === drinkId && s.atMillis < before && s.recipeId == null && s.taste === 'balanced')
    .map(flow).filter((f): f is number => f != null);
  if (fs.length < BAND_MIN_SHOTS) return null;
  return [Math.max(0.1, Math.min(...fs) - FLOW_MARGIN), Math.max(...fs) + FLOW_MARGIN];
}

export function timeBand(history: Shot[], beanId: number | null, drinkId: string, before = Infinity): Range | null {
  const ts = history
    .filter((s) => s.beanId === beanId && s.drinkId === drinkId && s.atMillis < before && s.taste === 'balanced')
    .map(mainRun).filter((t): t is number => t != null);
  if (ts.length < BAND_MIN_SHOTS) return null;
  return [Math.max(0, Math.min(...ts) - BAND_MARGIN_S), Math.max(...ts) + BAND_MARGIN_S];
}

export function expectedSeconds(history: Shot[], beanId: number | null, drinkId: string, cupG: number | null): Range | null {
  if (!isEspresso(drinkId)) return null;
  if (cupG != null && cupG > 0) {
    const f = flowBand(history, beanId, drinkId) ?? REFERENCE_FLOW;
    return [cupG / f[1], cupG / f[0]];
  }
  return timeBand(history, beanId, drinkId);
}

export function usualYield(history: Shot[], drinkId: string, dots: number, before = Infinity): number | null {
  const ys = history
    .filter((s) => s.drinkId === drinkId && s.strengthDots === dots && s.atMillis < before && s.yieldMl != null)
    .sort((a, b) => b.atMillis - a.atMillis).slice(0, USUAL_WINDOW).map((s) => s.yieldMl!);
  return ys.length < USUAL_MIN_SHOTS ? null : median(ys);
}

export function target(s: Shot): number | null {
  const d = drinkById(s.drinkId);
  if (!d) return null;
  const out = d.outputMl?.[String(s.strengthDots)];
  if (out != null) return out;
  if (d.kind !== 'espresso' || d.doseG == null) return null;
  return d.doseG * ((M as any).espressoRatio[String(s.strengthDots)] as number);
}

export function read(s: Shot, history: Shot[] = []): Reading {
  const main = mainRun(s);
  const fl = flow(s);
  const personalFlow = fl != null ? flowBand(history, s.beanId, s.drinkId, s.atMillis) : null;
  const fBand = fl != null ? personalFlow ?? REFERENCE_FLOW : null;
  let kind: BandKind;
  let band: Range | null;
  if (fl != null && fBand != null && s.yieldMl != null) {
    kind = personalFlow ? 'PERSONAL_FLOW' : 'REFERENCE_FLOW';
    band = [s.yieldMl / fBand[1], s.yieldMl / fBand[0]];
  } else {
    band = main != null ? timeBand(history, s.beanId, s.drinkId, s.atMillis) : null;
    kind = band ? 'PERSONAL_TIME' : 'COMMUNITY';
  }
  const lo = band?.[0] ?? M.community.shotMinS;
  const hi = band?.[1] ?? M.community.shotMaxS;
  const time: Level | null = main == null ? null : main < lo ? 'LOW' : main > hi ? 'HIGH' : 'OK';
  const t = target(s);
  const usual = usualYield(history, s.drinkId, s.strengthDots, s.atMillis);
  const ref = usual ?? t;
  const pct = ref != null && s.yieldMl != null ? (s.yieldMl - ref) / ref : null;
  const y: Level | null = pct == null ? null : pct > YIELD_TOLERANCE ? (usual != null ? 'HIGH' : null) : pct < -YIELD_TOLERANCE ? 'LOW' : 'OK';
  const nominal = drinkById(s.drinkId)?.doseG ?? null;
  const dose = s.doseG ?? null;
  const ratioDose = dose ?? nominal;
  return {
    mainS: main, timeEstimated: main != null && s.mainStartS == null, time, yieldG: s.yieldMl, targetMl: t, usualG: usual,
    yieldPct: pct, yield: y, timeBand: band, doseG: dose, flowGs: fl, flowBand: fBand, bandKind: kind, nominalDoseG: nominal,
    ratio: s.yieldMl != null && ratioDose ? s.yieldMl / ratioDose : null, timeLow: lo, timeHigh: hi,
  };
}

/**
 * @param earlier shots of the same bean and drink pulled before [shot], newest first.
 * @param recNow the machine's RECOMMENDED as last entered, for the newest shot only.
 */
export function advise(
  shot: Shot, taste: Taste, earlier: Shot[], settlingDone: number | null, beanDay: number | null,
  kind: string | undefined, recNow: number | null = null, history: Shot[] = earlier, puck: PuckIssue | null = null,
  grindMax = shotScale(shot), clicks = grindMax > M.grind.coarsest ? 2 : 1,
): CoachAdvice {
  const r = read(shot, history);
  const sour = taste === 'sour';
  const badPrep = puck === 'channeling' || puck === 'uneven';
  const prepFirst = taste !== 'balanced' && badPrep;
  const finer = sour;
  const nudge = Math.max(M.grind.finest, Math.min(grindMax, shot.grindUsed + (finer ? -clicks : clicks)));
  const opposite: Taste = sour ? 'bitter' : 'sour';
  const sameScaleEarlier = earlier.filter((s) => shotScale(s) === grindMax);
  const nudgeTried = sameScaleEarlier.some((s) => s.grindUsed === nudge && s.taste === opposite);
  const wetFine = puck === 'wet' && drinkById(shot.drinkId)?.basket !== 'luxe';
  const wetNudge = wetFine && taste === 'bitter' && !nudgeTried && nudge !== shot.grindUsed;
  const nominalDose = drinkById(shot.drinkId)?.doseG;
  const personal = r.bandKind === 'PERSONAL_FLOW' || r.bandKind === 'PERSONAL_TIME';
  const confidence: Confidence =
    taste === 'balanced' ? 'HIGH'
      : r.time == null || r.time === 'OK' ? 'MEDIUM'
        : (sour && r.time === 'LOW') || (!sour && r.time === 'HIGH') ? (personal ? 'HIGH' : 'MEDIUM')
          : shot.recipeId != null && !personal ? 'MEDIUM'
            : 'LOW';
  const notes: CoachNote[] = [];
  if (shot.doseG != null && nominalDose != null && Math.abs(shot.doseG - nominalDose) > DOSE_TOLERANCE_G) notes.push('DOSE_OFF');
  if (!prepFirst && puck === 'channeling') notes.push('PUCK_CHANNELING');
  if (!prepFirst && puck === 'uneven') notes.push('PUCK_UNEVEN');
  if (wetFine && sour) notes.push('PUCK_WET_SOUR');
  else if (wetFine && !wetNudge) notes.push('PUCK_WET');
  const mixed = taste !== 'balanced' && ((sour && r.time === 'HIGH') || (!sour && r.time === 'LOW'));
  if (mixed && confidence !== 'LOW' && puck !== 'ok' && !badPrep) notes.push('MIXED');
  if (r.yield === 'HIGH') notes.push('OVER_YIELD');
  if (r.yield === 'LOW') notes.push('UNDER_YIELD');
  if (beanDay != null && beanDay > BEAN_OK_DAYS) notes.push('STALE');
  if (settlingDone != null && settlingDone < SETTLING_SHOTS) notes.push('SETTLING');
  if (r.timeEstimated) notes.push('TIME_ESTIMATED');

  const advice = (step: CoachStep, source: 'MANUAL' | 'COMMUNITY', reason: Reason, extra: Partial<CoachAdvice> = {}): CoachAdvice =>
    ({ step, puck, source, reason, reading: r, notes, settlingDone, confidence, ...extra });

  if (taste === 'balanced') return advice('KEEP', 'MANUAL', 'NONE');
  if (prepFirst) return advice('PUCK_PREP', 'COMMUNITY', 'NONE');

  const wantedWay = (to: number) => (finer ? to < shot.grindUsed : to > shot.grindUsed);
  const rec = recNow ?? shot.grindRec;
  if (rec != null && rec !== shot.grindUsed) {
    return wantedWay(rec) ? advice('MATCH_GRIND', 'MANUAL', 'MACHINE_AGREES', { grindTo: rec }) : advice('CONFLICT', 'MANUAL', 'NONE', { grindTo: rec });
  }

  const repeatedAlready = earlier[0]?.taste === taste;
  if (confidence === 'LOW' && !repeatedAlready && !wetNudge) return advice('REPEAT', 'COMMUNITY', 'NONE');

  const timeAgrees = (finer && r.time === 'LOW') || (!finer && r.time === 'HIGH');
  const noFiner = wetFine && finer;
  if (wetNudge) return advice('GRIND_NUDGE', 'COMMUNITY', 'PUCK_AND_TASTE', { grindTo: nudge });
  if (timeAgrees && !noFiner && !nudgeTried && nudge !== shot.grindUsed) return advice('GRIND_NUDGE', 'COMMUNITY', 'TIME_AND_TASTE', { grindTo: nudge });
  const triedNote = nudgeTried ? nudge : undefined;

  const sameProblem: Shot[] = [];
  for (const s of earlier) { if (s.taste === taste) sameProblem.push(s); else break; }
  const triedStrength = sameProblem.some((s) => s.strengthDots !== shot.strengthDots);
  const triedTemp = sameProblem.some((s) => s.brewTemp !== shot.brewTemp);
  if (!triedStrength && kind !== 'americano') {
    const to = shot.strengthDots + (sour ? -1 : 1);
    const tooMuch = sour && r.yield === 'HIGH';
    if (to >= 1 && to <= 3 && !tooMuch) {
      return advice('STRENGTH', 'MANUAL', triedNote != null ? 'OTHER_SIDE_TRIED' : sour ? 'SOUR_LONGER' : 'BITTER_SHORTER', { strengthTo: to, triedGrind: triedNote });
    }
  }

  const tp = shot.brewTemp != null ? Math.max(0, TEMPS.indexOf(shot.brewTemp)) : -1;
  if (!triedTemp && tp >= 0 && kind !== 'cold_pressed') {
    const to = TEMPS[tp + (sour ? 1 : -1)];
    if (to) {
      const why: Reason = triedNote != null ? 'OTHER_SIDE_TRIED' : sour && r.yield === 'HIGH' ? 'SOUR_TOO_MUCH' : 'TEMP_FOR_TASTE';
      return advice('TEMP', 'MANUAL', why, { tempTo: to, triedGrind: triedNote });
    }
  }

  if (!noFiner && !nudgeTried && nudge !== shot.grindUsed) return advice('GRIND_NUDGE', 'COMMUNITY', 'NONE', { grindTo: nudge });
  return advice('DONE_ALL', 'MANUAL', 'NONE');
}
