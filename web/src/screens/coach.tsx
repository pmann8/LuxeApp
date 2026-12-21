// Taste → the coach's one next step (CoachScreen on the phone): "How did it taste?" alone, then the verdict.
// The rules are coach.ts (a port of Coach.kt). The after-brew puck photo (puck.ts) feeds the rules as on the phone.
import { useEffect, useState } from 'preact/hooks';
import { t, num } from '../i18n';
import { M, drinkById, drinkName, codes, profileOf } from '../machine';
import { advise, read, shotScale, type CoachAdvice, type PuckIssue, type Reading, type Shot, type Taste } from '../coach';
import { afterPuck, analyse, geminiKey, shotContext, type Puck } from '../puck';
import { usePhoto } from './puck';
import { BEAN_OK_DAYS, beanDay, beans, deleteShot, get, goodKey, mineKey, recKey, scopeOf, set, settlingDone, shots, tempKey, updateShot, useStore, num0 } from '../store';
import { BackButton, Bar, Cta, FromTo, Icon, Lab, LinkAction, TasteKnob } from '../ui';
import { glyph, s1, whenLabel, type Go } from '../nav';
import { beanInfo, gemFor, gemSig, readShot, type BeanInfo, type Change, type Compare, type GemState } from '../shotreader';
import { SupportMilestonePill } from './support';

const TASTES: Taste[] = ['sour', 'balanced', 'bitter'];
const tasteLabel = (x: string) => t(`taste_${x}`);
const way = (to: number, from: number) => t(to > from ? 'coach_way_coarser' : 'coach_way_finer');
export const shotName = (s: Shot) => {
  const d = drinkById(s.drinkId);
  const r = drinkById(s.recipeId);
  return r && d ? t('log_for_recipe', drinkName(r), drinkName(d)) : d ? drinkName(d) : s.drinkId;
};

function stepHead(s: Shot, a: CoachAdvice) {
  switch (a.step) {
    case 'PUCK_PREP': return t('coach_prep_head');
    case 'REPEAT': return t('coach_repeat_head');
    case 'MATCH_GRIND': case 'GRIND_NUDGE': return t('coach_head_grind', a.grindTo ?? 0, way(a.grindTo ?? 0, s.grindUsed));
    case 'CONFLICT': return t('coach_conflict_head');
    case 'STRENGTH': return t('coach_head_strength', glyph(a.strengthTo ?? 0));
    case 'TEMP': return t('coach_head_temp', a.tempTo ?? '');
    case 'DONE_ALL': return t('coach_done_head');
    case 'KEEP': return t('coach_keep_head');
  }
}
function shortWhy(s: Shot, taste: Taste, a: CoachAdvice) {
  switch (a.step) {
    case 'KEEP': return t('coach_keep_body_nobean', shotName(s), s.grindUsed, glyph(s.strengthDots) || '—', s.brewTemp ?? '—');
    case 'CONFLICT': return t('coach_conflict_body', a.grindTo ?? 0, way(a.grindTo ?? 0, s.grindUsed), tasteLabel(taste).toLowerCase());
    case 'DONE_ALL': return t('coach_done_body');
    case 'REPEAT': return t('coach_repeat_short');
    case 'PUCK_PREP': return t(a.puck === 'uneven' ? 'coach_prep_why_uneven' : 'coach_prep_why_channeling');
  }
  switch (a.reason) {
    case 'MACHINE_AGREES': return t('coach_why_machine', a.grindTo ?? 0);
    case 'TIME_AND_TASTE': return t('coach_why_time_taste');
    case 'PUCK_AND_TASTE': return t('coach_why_puck_taste');
    case 'BITTER_SHORTER': return t('coach_why_bitter_shorter');
    case 'SOUR_LONGER': return t('coach_why_sour_longer');
    case 'SOUR_TOO_MUCH': return t('coach_why_sour_too_much');
    case 'OTHER_SIDE_TRIED': return t('coach_why_tried', a.triedGrind ?? 0, tasteLabel(taste === 'sour' ? 'bitter' : 'sour').toLowerCase(), s.grindUsed);
    case 'TEMP_FOR_TASTE': return t(taste === 'sour' ? 'coach_why_temp_up' : 'coach_why_temp_down');
    default: return t('coach_why_levers_done');
  }
}
function nextText(taste: Taste, a: CoachAdvice) {
  const w = tasteLabel(taste).toLowerCase();
  return ({
    PUCK_PREP: t('coach_prep_next', w), REPEAT: t('coach_repeat_next', w), MATCH_GRIND: t('coach_next_strength', w), GRIND_NUDGE: t('coach_next_strength', w),
    CONFLICT: t('coach_conflict_next', w), STRENGTH: codes(profileOf(get('machine.model') || 'es601', get('machine.region') || 'eu'), t('coach_next_temp', w)), TEMP: t('coach_next_grind', w), DONE_ALL: t('coach_done_next'), KEEP: t('coach_keep_next'),
  } as Record<string, string>)[a.step];
}
function notes(s: Shot, taste: Taste, a: CoachAdvice): string[] {
  return a.notes.map((n) => {
    switch (n) {
      case 'DOSE_OFF': return t('coach_note_dose', num(s.doseG ?? 0), num(drinkById(s.drinkId)?.doseG ?? 0));
      case 'PUCK_CHANNELING': return t('coach_note_puck_channeling');
      case 'PUCK_UNEVEN': return t('coach_note_puck_uneven');
      case 'PUCK_WET': return t('coach_note_puck_wet');
      case 'PUCK_WET_SOUR': return t('coach_note_puck_wet_sour');
      case 'MIXED': return t(taste === 'sour' ? 'coach_note_mixed_sour' : 'coach_note_mixed_bitter');
      case 'OVER_YIELD': return t('coach_note_over', num(a.reading.usualG ?? 0));
      case 'UNDER_YIELD': return a.reading.usualG != null ? t('coach_note_under_usual', num(a.reading.usualG)) : t('coach_note_under');
      case 'STALE': { const b = beans().find((x) => x.id === s.beanId); return t('coach_note_stale', (b && beanDay(b)) ?? 0, BEAN_OK_DAYS, M.beanFreshDays); }
      case 'SETTLING': return t('coach_settling', a.settlingDone ?? 0, 3);
      case 'TIME_ESTIMATED': return t('coach_note_estimated');
    }
  }).filter(Boolean);
}
/** The settings the advice changes for the next shot (grind, intensity or temperature), same keys as the phone. */
function nextSettings(a: CoachAdvice, s: Shot): [string, string][] {
  switch (a.step) {
    case 'MATCH_GRIND': case 'GRIND_NUDGE': case 'CONFLICT': return a.grindTo != null ? [[mineKey(s.drinkId, scopeOf(s.beanId), shotScale(s)), String(a.grindTo)]] : [];
    case 'STRENGTH': return a.strengthTo != null ? [[`strength.${s.drinkId}`, String(a.strengthTo)]] : [];
    case 'TEMP': return a.tempTo ? [[tempKey(scopeOf(s.beanId)), a.tempTo]] : [];
    default: return [];
  }
}
function lever(a: CoachAdvice, s: Shot): [string, string, string] | null {
  if (a.grindTo != null && ['MATCH_GRIND', 'GRIND_NUDGE', 'CONFLICT'].includes(a.step)) return [String(s.grindUsed), String(a.grindTo), t('gem_lever_grind')];
  if (a.step === 'STRENGTH' && a.strengthTo != null) return [glyph(s.strengthDots), glyph(a.strengthTo), t('gem_lever_strength')];
  if (a.step === 'TEMP' && a.tempTo) return [s.brewTemp ?? 'M', a.tempTo, t('gem_lever_temp')];
  return null;
}

// ----- Gemini's pieces (GeminiParts.kt) -----
const fromValue = (c: Change, s: Shot) => (c.lever === 'grind' ? String(s.grindUsed) : c.lever === 'strength' ? glyph(s.strengthDots) : s.brewTemp ?? 'M');
const toValue = (c: Change) => (c.lever === 'strength' ? glyph(parseInt(c.to, 10) || 0) : c.to);
const leverWord = (c: Change) => t(`gem_lever_${c.lever}`);
function changeHead(c: Change, s: Shot) {
  if (c.lever === 'grind') { const to = parseInt(c.to, 10) || s.grindUsed; return t('coach_head_grind', to, way(to, s.grindUsed)); }
  return t(c.lever === 'strength' ? 'coach_head_strength' : 'coach_head_temp', toValue(c));
}
const changeLabel = (c: Change) => (c.lever === 'grind' ? t('coach_applies_grind', parseInt(c.to, 10) || 0) : t(c.lever === 'strength' ? 'coach_applies_strength' : 'coach_applies_temp', toValue(c)));
function changeSettings(c: Change, s: Shot): [string, string][] {
  const sc = scopeOf(s.beanId);
  return c.lever === 'grind' ? [[mineKey(s.drinkId, sc, shotScale(s)), c.to]] : c.lever === 'strength' ? [[`strength.${s.drinkId}`, c.to]] : [[tempKey(sc), c.to]];
}

/** Beside the panel's label: where Gemini stands. Nothing when it failed (Details says why). */
function GemBadge({ gem }: { gem: GemState | null }) {
  if (!gem || gem.kind === 'failed') return null;
  const reading = gem.kind === 'reading';
  const text = reading ? t('gem_reading') : t(gem.reading.agrees === false && gem.reading.change ? 'gem_differs' : 'gem_agrees');
  return <span class={`gem-badge ${reading ? 'pulse' : ''}`}><i />{text}</span>;
}

/** A value on its range: band = range, amber mark = the value. */
function CompareBar({ c }: { c: Compare }) {
  const unit = c.metric === 'yield' ? ' g' : ' s';
  const lo = Math.min(c.low, c.value) - (c.high - c.low) * 0.6;
  const hi = Math.max(c.high, c.value) + (c.high - c.low) * 0.6;
  const x = (v: number) => Math.min(1, Math.max(0, (v - lo) / (hi - lo))) * 100;
  return (
    <div class="gem-cmp">
      <div class="gem-cmp-bar"><span class="band" style={{ left: `${x(c.low)}%`, width: `${x(c.high) - x(c.low)}%` }} /><span class="mark" style={{ left: `${x(c.value)}%` }} /></div>
      <span class="caption">{t(c.metric === 'yield' ? 'gem_cmp_yield' : 'gem_cmp_time', num(c.value) + unit, num(c.low), num(c.high) + unit)}</span>
    </div>
  );
}

/** Gemini's whole reading (Details): what has arrived and a shimmer for the rest; when it failed, why and Retry. */
function GeminiPart({ gem, info, coffee, onRetry }: { gem: GemState | null; info: BeanInfo | null; coffee: string | null; onRetry: () => void }) {
  if (!gem) return null;
  if (gem.kind === 'failed') {
    return <div class="gem-failed"><i /><span>{t('gem_failed', gem.why)}</span><button class="link-action" onClick={onRetry}>{t('gem_retry')}</button></div>;
  }
  const r = gem.kind === 'done' ? gem.reading : gem.partial;
  const coffeeChip = info && coffee ? [coffee, info.species, info.roast ? t('gem_roast', info.roast) : null].filter(Boolean).join(' · ') : null;
  return (
    <div class="gem-part">
      {r.reading ? <p class="soft">{t('gem_says', r.reading)}</p> : null}
      {r.causes.length || coffeeChip ? <div class="gem-chips">{r.causes.map((c) => <span class={`gem-chip ${c.warn ? 'warn' : ''}`}>{c.label}</span>)}{coffeeChip ? <span class="gem-chip">{coffeeChip}</span> : null}</div> : null}
      {r.compare ? <CompareBar c={r.compare} /> : null}
      {r.tip ? <p class="note-card inline">{t(r.tip.community ? 'gem_tip_community' : 'gem_tip_gemini', r.tip.text)}</p> : null}
      {r.puck ? <p class="caption">{t('gem_puck', r.puck)}</p> : null}
      {gem.kind === 'reading' ? <div class="shimmer">{[96, 88, 54].slice(0, r.reading ? 1 : 3).map((w) => <i style={{ width: `${w}%` }} />)}</div> : null}
    </div>
  );
}

/** "9 g → 39 g · 1:4.3 · 23 s · grind 14 · •• M". */
function facts(s: Shot, r: Reading) {
  const cup = r.yieldG != null ? t('value_g', num(r.yieldG)) : null;
  const parts = [
    r.doseG != null && cup ? `${t('value_g', num(r.doseG))} → ${cup}` : cup ?? t('coach_tile_not_weighed'),
    r.ratio != null ? `1:${s1(r.ratio)}` : '',
    r.mainS != null ? `${r.timeEstimated ? '~' : ''}${s1(r.mainS)} s` : '',
    t('coach_facts_grind', s.grindUsed),
    [glyph(s.strengthDots), s.brewTemp ?? ''].join(' ').trim(),
  ];
  return parts.filter(Boolean).join(' · ');
}

function Measure({ r, calm }: { r: Reading; calm: boolean }) {
  const off = !calm && r.time != null && r.time !== 'OK';
  const fl = r.flowGs, band = r.flowBand, m = r.mainS;
  let body: preact.ComponentChildren;
  if (fl != null && band) {
    const mine = r.bandKind === 'PERSONAL_FLOW';
    const k = calm ? 'coach_m_flow_calm' : r.time === 'LOW' ? (mine ? 'coach_m_flow_fast' : 'coach_m_flow_fast_ref') : r.time === 'HIGH' ? (mine ? 'coach_m_flow_slow' : 'coach_m_flow_slow_ref') : (mine ? 'coach_m_flow_ok' : 'coach_m_flow_ok_ref');
    body = <>
      <Bar v={fl} off={off} low={band[0]} high={band[1]} from={1} to={3} />
      <div class="axis"><span>{t('coach_axis_slow')}</span><span>{t('coach_axis_fast')}</span></div>
      <p class="measure-text">{t(k, s1(fl), s1(band[0]), s1(band[1]))}</p>
    </>;
  } else if (m != null) {
    const where = r.timeBand
      ? t(r.time === 'LOW' ? 'coach_time_low_mine' : r.time === 'HIGH' ? 'coach_time_high_mine' : 'coach_time_ok_mine', s1(r.timeLow), s1(r.timeHigh))
      : t(r.time === 'LOW' ? 'coach_time_low' : r.time === 'HIGH' ? 'coach_time_high' : 'coach_time_ok');
    body = <>
      <Bar v={m} off={off} low={r.timeLow} high={r.timeHigh} from={10} to={40} />
      <p class="measure-text">{t(r.timeEstimated ? 'coach_time_est' : 'coach_time', s1(m), where)}</p>
    </>;
  } else body = <p class="measure-text soft">{t('coach_m_none')}</p>;
  return <section class="glass card measure"><Lab>{t(fl != null ? 'coach_eyebrow_flow' : 'coach_eyebrow_time')}</Lab>{body}</section>;
}

export function TasteChip({ taste }: { taste: string }) {
  return <span class={`taste-chip ${taste}`}><i />{tasteLabel(taste)}</span>;
}

export function Coach({ id, startDetails, go }: { id: number; startDetails?: boolean; go: Go }) {
  useStore();
  const all = shots();
  const shot = all.find((s) => s.id === id);
  const [pick, setPick] = useState<Taste | null>((shot?.taste as Taste) ?? null);
  const [evaluated, setEvaluated] = useState(!!shot?.taste);
  const [armed, setArmed] = useState<Taste | null>(null);
  const [details, setDetails] = useState(!!startDetails);
  const [delArmed, setDelArmed] = useState(false);
  const [useGem, setUseGem] = useState(() => localStorage.getItem(`gem.${id}.pick`) === 'gemini');
  const [sigNow, setSigNow] = useState<string | null>(null);
  useEffect(() => {
    if (!armed) return;
    const h = setTimeout(() => { setEvaluated(true); setArmed(null); }, 800);
    return () => clearTimeout(h);
  }, [armed]);
  if (!shot) return <main class="page"><p class="soft">{t('log_empty')}</p></main>;
  const earlier = all.filter((s) => s.beanId === shot.beanId && s.drinkId === shot.drinkId && s.atMillis < shot.atMillis).sort((a, b) => b.atMillis - a.atMillis);
  const newest = !all.some((s) => s.beanId === shot.beanId && s.drinkId === shot.drinkId && s.atMillis > shot.atMillis);
  const scale = shotScale(shot);
  const recNow = newest ? num0(recKey(shot.drinkId, scopeOf(shot.beanId), scale)) : null;
  const d = drinkById(shot.drinkId);
  const bean = beans().find((b) => b.id === shot.beanId) ?? null;
  const settling = bean ? settlingDone(bean, (id) => drinkById(id)?.kind === 'espresso') : null;
  const puck = afterPuck(shot.id);
  const issue = (puck?.issue ?? null) as PuckIssue | null;
  const advice = pick ? advise(shot, pick, earlier, settling, bean ? beanDay(bean) : null, d?.kind, recNow, all, issue, scale, scale > M.grind.coarsest ? 2 : 1) : null;
  const reading = read(shot, all);
  const just = Date.now() - shot.atMillis < 10 * 60_000;
  const label = t('coach_when', shotName(shot), just ? t('coach_just_now') : whenLabel(shot.atMillis));
  // Gemini reads the shot once the evaluation is on screen; the coach's step stays, Gemini agrees or offers its own.
  const sig = pick && advice ? gemSig(shot, pick, advice) : null;
  useEffect(() => { if (evaluated && pick && advice) void readShot(shot, pick, advice, all); }, [evaluated, sig]);
  if (sig !== sigNow) { setSigNow(sig); if (sigNow != null) setUseGem(false); }
  const gem = sig ? gemFor(shot.id, sig) : null;
  const gemDone = gem?.kind === 'done' ? gem.reading : null;
  const differs = gemDone?.agrees === false && !!gemDone.change;
  const chosen = differs && useGem ? gemDone!.change : null;
  const retry = () => { if (pick && advice) void readShot(shot, pick, advice, all, true); };

  if (!evaluated) {
    const sub = [label, reading.mainS != null ? `${s1(reading.mainS)} s` : '', reading.yieldG != null ? t('value_g', num(reading.yieldG)) : ''].filter(Boolean).join(' · ');
    return (
      <main class="page ask">
        <p class="soft center ask-label">{sub}</p>
        <h1 class="h display center">{t('coach_ask_short')}</h1>
        <div class="tastes">
          {TASTES.map((x) => (
            <button class={`glass taste-card ${pick === x ? 'on' : ''} ${armed && armed !== x ? 'dim' : ''}`} onClick={() => { if (!armed) { setPick(x); setArmed(x); } }}>
              <TasteKnob taste={x} />
              <span class="h head">{tasteLabel(x)}</span>
              <span class="caption">{t(`coach_feel_${x}`)}</span>
            </button>
          ))}
        </div>
      </main>
    );
  }

  const next = newest && advice ? (chosen ? changeSettings(chosen, shot) : nextSettings(advice, shot)) : [];
  const save = () => {
    if (pick) updateShot(shot.id, { taste: pick });
    next.forEach(([k, v]) => set(k, v));
    if (differs) set(`gem.${shot.id}.pick`, useGem ? 'gemini' : 'manual');
    // Balanced: this coffee's known-good settings for the drink, and its grind becomes "my grind" (rate() on the phone).
    if (pick === 'balanced') {
      const sc = scopeOf(shot.beanId);
      set(goodKey(shot.drinkId, sc, scale), `${shot.grindUsed}|${shot.strengthDots}|${shot.brewTemp ?? ''}`);
      set(mineKey(shot.drinkId, sc, scale), String(shot.grindUsed));
    }
    go({ name: 'log' }, true);
  };
  const lv: [string, string, string] | null = chosen ? [fromValue(chosen, shot), toValue(chosen), leverWord(chosen)] : advice ? lever(advice, shot) : null;
  const gemLine = gemDone && gemDone.agrees !== false ? gemDone.reading : null;
  const items = advice?.step === 'PUCK_PREP' ? ['coach_prep_1', 'coach_prep_2', 'coach_prep_3'] : advice?.step === 'REPEAT' ? ['coach_repeat_1', 'coach_repeat_2', 'coach_repeat_3'] : null;

  if (details && advice && pick) {
    const r = reading;
    return (
      <main class="page coach">
        <div class="coach-body">
          <section class="coach-left">
            <div class="row coach-top"><BackButton label={t('coach_back')} onClick={() => setDetails(false)} /><span class="soft label">{label}</span></div>
            <ShotTiles shot={shot} r={r} pick={pick} />
            <PuckTile p={puck} onRetry={(p) => analyse(p, shotContext(p.stage, shot, all))} onAdd={() => go({ name: 'puck', shot: shot.id })} />
            <button class={`link-action del ${delArmed ? 'armed' : ''}`} onClick={() => { if (delArmed) { deleteShot(shot.id); go({ name: 'log' }, true); } else setDelArmed(true); }}>
              <Icon name="Trash" size={16} /><span>{t(delArmed ? 'coach_delete_confirm' : 'coach_delete')}</span>
            </button>
          </section>
          <section class="glass coach-right details">
            <Lab>{t(advice.source === 'COMMUNITY' ? 'coach_src_community' : 'coach_src_manual')}</Lab>
            <p class="soft">{readingSentence(pick, r, issue)}</p>
            {notes(shot, pick, advice).map((n) => <p class="note-card"><span class="bang">!</span>{n}</p>)}
            <p class="caption">{nextText(pick, advice)}</p>
            {gem ? <><Lab>{t('gem_section')}</Lab><GeminiPart gem={gem} info={beanInfo(shot.beanId)} coffee={bean?.name ?? null} onRetry={retry} /></> : null}
          </section>
        </div>
      </main>
    );
  }

  return (
    <main class="page coach">
      <div class="coach-body">
        <section class="coach-left">
          <div class="row coach-top"><BackButton /><span class="soft label">{label}</span>{pick ? <TasteChip taste={pick} /> : null}<LinkAction label={t('coach_change')} onClick={() => setEvaluated(false)} /></div>
          <Measure r={reading} calm={pick === 'balanced'} />
          {pick ? <ShotTiles shot={shot} r={reading} pick={pick} wide /> : <p class="caption facts">{facts(shot, reading)}</p>}
          {pick ? <PuckTile p={puck} onRetry={(p) => analyse(p, shotContext(p.stage, shot, all))} onAdd={() => go({ name: 'puck', shot: shot.id })} /> : null}
        </section>
        <section class="glass coach-right rise">
          <div class="row gem-head"><Lab>{t('coach_next')}</Lab><GemBadge gem={gem} /></div>
          <div class="scroll">
          {advice && pick ? (
            <>
              <h2 class="h verdict">{chosen ? changeHead(chosen, shot) : stepHead(shot, advice)}</h2>
              {lv ? <FromTo from={lv[0]} to={lv[1]} word={lv[2]} /> : null}
              {items && !chosen ? <div class="opts">{items.map((k, i) => <div class="opt"><b>{i + 1}</b><span>{t(k)}</span></div>)}</div> : null}
              {differs ? (
                <div class="gem-other">
                  <span>{useGem ? t('gem_chosen') : t('gem_would', leverWord(gemDone!.change!), fromValue(gemDone!.change!, shot), toValue(gemDone!.change!))}</span>
                  <button class="link-action" onClick={() => setUseGem(!useGem)}>{t(useGem ? 'gem_use_coach' : 'gem_use')}</button>
                </div>
              ) : null}
              <p class="soft why">{gemLine ? t('gem_says', gemLine) : shortWhy(shot, pick, advice)}</p>
              {next.length ? <p class="caption">{t('coach_applies', drinkName(drinkById(shot.drinkId)!).toLowerCase(), chosen ? changeLabel(chosen) : advice.step === 'STRENGTH' ? t('coach_applies_strength', glyph(advice.strengthTo ?? 0)) : advice.step === 'TEMP' ? t('coach_applies_temp', advice.tempTo ?? '') : t('coach_applies_grind', advice.grindTo ?? 0))}</p> : null}
              {pick === 'balanced' ? (
                <SupportMilestonePill balancedCount={all.filter((x) => x.id !== shot.id && x.taste === 'balanced').length + 1} go={go} />
              ) : null}
            </>
          ) : <p class="soft">{t('coach_pick')}</p>}
          </div>
          <div class="backnext">
            <LinkAction label={t('coach_details')} onClick={() => setDetails(true)} />
            <Cta wide label={t(next.length ? 'coach_save_apply' : 'coach_save')} onClick={save} />
          </div>
        </section>
      </div>
    </main>
  );
}

/** The shot in four tiles (extraction, cup, grind, strength · temp): on the evaluation's left and in Details. */
function ShotTiles({ shot, r, pick, wide }: { shot: Shot; r: Reading; pick: Taste; wide?: boolean }) {
  return (
    <div class={`tiles ${wide ? 'wide' : ''}`}>
      <div class="glass tile-s"><Lab>{t('coach_tile_time')}</Lab><span class={`h tv ${r.time && r.time !== 'OK' && pick !== 'balanced' ? 'off' : ''}`}>{r.mainS != null ? `${s1(r.mainS)} s` : '—'}</span><span class="caption">{t('coach_tile_total')} {s1(shot.seconds)} s</span></div>
      <div class="glass tile-s"><Lab>{t('coach_tile_yield')}</Lab><span class="h tv">{r.yieldG != null ? t('value_g', num(r.yieldG)) : '—'}</span><span class="caption">{r.ratio != null ? t('coach_tile_ratio', s1(r.ratio)) : r.usualG != null ? t('coach_tile_usual', num(r.usualG)) : r.targetMl != null ? t('coach_tile_preset', num(r.targetMl)) : t('coach_tile_not_weighed')}</span></div>
      <div class="glass tile-s"><Lab>{t('coach_tile_grind')}</Lab><span class="h tv">{shot.grindUsed}</span><span class="caption">{shot.grindRec != null ? t('coach_tile_rec', shot.grindRec) : ' '}</span></div>
      <div class="glass tile-s"><Lab>{t('coach_tile_strength')}</Lab><span class="h tv">{glyph(shot.strengthDots)} · {shot.brewTemp ?? '—'}</span><span class="caption">{t(`coach_ratio_${shot.strengthDots}`)}</span></div>
    </div>
  );
}

function readingSentence(taste: Taste, r: Reading, puck: PuckIssue | null) {
  const parts: string[] = [];
  if (r.mainS != null) {
    const band = r.timeBand;
    const ref = r.bandKind === 'REFERENCE_FLOW';
    const lvl = r.time === 'LOW' ? 'low' : r.time === 'HIGH' ? 'high' : 'ok';
    const where = band ? t(`coach_time_${lvl}_${ref ? 'ref' : 'mine'}`, s1(band[0]), s1(band[1])) + (r.flowGs != null ? ' · ' + t('coach_flow', s1(r.flowGs)) : '') : t(`coach_time_${lvl}`);
    parts.push(t(r.timeEstimated ? 'coach_time_est' : 'coach_time', s1(r.mainS), where));
  }
  if (r.yieldG != null) {
    const y = r.yieldG;
    parts.push(r.usualG != null && r.yield === 'OK' ? t('coach_yield_usual_ok', num(y)) : r.usualG != null ? t('coach_yield_vs_usual', num(y), num(r.usualG))
      : r.targetMl != null && r.yield === 'LOW' ? t('coach_yield_vs', num(y), num(r.targetMl)) : t('coach_yield_plain', num(y)));
  }
  if (puck && puck !== 'unclear') parts.push(t(`coach_sentence_puck_${puck}`));
  const head = tasteLabel(taste);
  return parts.length ? `${head}: ${parts.join(', ')}.` : `${head}.`;
}

/**
 * The after-brew puck (PuckTile on the phone): the photo in a steel ring, its class (amber when off), Gemini's first
 * warning, and "Re-analyse" when a photo has no class yet. Without a photo it offers to take one.
 */
function PuckTile({ p, onRetry, onAdd }: { p: Puck | null; onRetry: (p: Puck) => Promise<unknown>; onAdd: () => void }) {
  const [busy, setBusy] = useState(false);
  const url = usePhoto(p?.photo);
  const issue = p?.issue ?? null;
  const off = issue === 'channeling' || issue === 'uneven' || issue === 'wet';
  const noKey = !p && geminiKey() == null;
  const title = noKey ? t('web_pk_needs_key_short') : !p ? t('coach_chip_no_puck')
    : busy || p.verdict == null ? t('coach_chip_puck_busy')
      : issue ? t('coach_chip_puck', t(`coach_puck_${issue}`))
        : p.verdict.trim().toLowerCase().startsWith('puck') ? p.verdict.trim() : t('coach_chip_puck', p.verdict);
  const warning = busy ? null : p?.checks?.split('\n').find((l) => l.startsWith('!'))?.slice(1).trim() ?? null;
  const canRetry = !busy && p != null && p.issue == null && p.verdict != null;
  return (
    <div class={`glass puck-tile ${off ? 'off' : ''}`} onClick={!p && !noKey ? onAdd : undefined} role={!p && !noKey ? 'button' : undefined}>
      <span class="steel pt-ring"><span class="pt-photo">{url ? <img src={url} alt="" /> : !p ? <Icon name="Camera" size={18} /> : null}</span></span>
      <span class="pt-words"><b class={!p ? 'mute' : ''}>{title}</b>{warning ? <span class="caption">{warning}</span> : null}</span>
      {canRetry ? <button class="link-action" onClick={() => { setBusy(true); void onRetry(p!).finally(() => setBusy(false)); }}>{t('coach_puck_retry')}</button> : null}
    </div>
  );
}
