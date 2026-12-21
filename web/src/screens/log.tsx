// Shot log (LogScreen on the phone): filter chips, day groups, one roomy row per shot; a row reopens the coach.
import { useState } from 'preact/hooks';
import { t, num } from '../i18n';
import { drinkById, type Profile } from '../machine';
import { mainRun, shotScale, type Shot } from '../coach';
import { shots, useStore } from '../store';
import { DrinkGlass, glassOf } from '../glass';
import { Chip } from '../ui';
import { dayLabel, hm, s1, type Go } from '../nav';
import { TasteChip, shotName } from './coach';

const isMilk = (s: Shot) => !!s.recipeId;

export function Log({ p, go, top }: { p: Profile; go: Go; top?: preact.ComponentChildren }) {
  useStore();
  const [f, setF] = useState<'all' | 'espresso' | 'milk'>('all');
  const all = shots().sort((a, b) => b.atMillis - a.atMillis);
  const list = all.filter((s) => f === 'all' || (f === 'milk' ? isMilk(s) : !isMilk(s) && drinkById(s.drinkId)?.kind === 'espresso'));
  const days: [string, Shot[]][] = [];
  list.forEach((s) => { const k = dayLabel(s.atMillis); const last = days[days.length - 1]; if (last?.[0] === k) last[1].push(s); else days.push([k, [s]]); });
  return (
    <main class="page log">
      <header class="log-top">
        <h1 class="h title">{t('log_title')}</h1>
        {top}
        <nav class="cats">
        <Chip label={t('log_all')} count={all.length} on={f === 'all'} onClick={() => setF('all')} />
        <Chip label={t('log_espresso')} icon="Espresso" on={f === 'espresso'} onClick={() => setF('espresso')} />
        <Chip label={t('log_milk')} icon="Milk" on={f === 'milk'} onClick={() => setF('milk')} />
        </nav>
      </header>
      {!list.length ? <p class="soft empty">{all.length ? t('log_empty_filter') : t('log_empty')}</p> : null}
      {days.map(([day, ss]) => (
        <section class="day">
          <div class="day-head"><span class="lab">{day}</span><span class="lab">{t('log_count', ss.length)}</span></div>
          {ss.map((s, i) => {
            const m = mainRun(s);
            const d = drinkById(s.recipeId) ?? drinkById(s.drinkId);
            return (
              <button class="glass log-row" style={{ animationDelay: `${i * 30}ms` }} onClick={() => go({ name: 'coach', shot: s.id })}>
                <span class="row-top">
                  {d ? <DrinkGlass spec={glassOf(d)} scale={0.7} pour={false} steam={false} /> : null}
                  <span class="row-name"><span class="h">{shotName(s)}</span><span class="caption">{hm(s.atMillis)}</span></span>
                  {s.taste ? <TasteChip taste={s.taste} /> : <span class="rate"><i />{t('log_to_rate')}</span>}
                </span>
                <span class="row-nums">
                  <span class="n"><b class={m != null && s.taste && s.taste !== 'balanced' ? 'acc' : ''}>{m != null ? s1(m) : s1(s.seconds)}<small>s</small></b><span class="caption">{m != null ? t('log_extraction_est') : t('log_total')}</span></span>
                  <span class="n"><b>{s.yieldMl != null ? <>{num(s.yieldMl)}<small>g</small></> : '—'}</b><span class="caption">{s.yieldMl != null ? t('log_in_cup') : t('log_not_weighed')}</span></span>
                  <span class="n"><b>{s.grindUsed}</b><span class="caption">{(s.grindRec != null ? t('log_grind_rec', s.grindRec) : t('log_grind_only')) + (shotScale(s) !== p.grindMax ? ` · ${t('log_grind_old_scale', shotScale(s))}` : '')}</span></span>
                </span>
              </button>
            );
          })}
        </section>
      ))}
    </main>
  );
}
