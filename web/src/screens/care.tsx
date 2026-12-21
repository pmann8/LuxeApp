// Care (CareScreen on the phone): the jobs the indicator lights ask for (the manual sets no schedule except the water
// filter's two-month dial), each with its manual page, and the hidden menu with what is set on the machine.
import { t, tp, localeTag } from '../i18n';
import { M, type Profile } from '../machine';
import { get, set, tempKey, today, useStore } from '../store';
import { BackNext, FreshRing, Ghost, Icon, Lab, NumberDisc, Tag, BackButton } from '../ui';
import { roastLabel } from './beans';
import type { Go } from '../nav';

export const CARE = { FILTER: 'care.filter', CLEAN: 'care.clean', DESCALE: 'care.descale', HD: 'care.hd', h: (n: number) => `care.h0${n}` };
export type CareTopic = 'filter' | 'clean' | 'descale' | 'menu';

/** The filter's due day: two calendar months after it was fitted, like plusMonths(2) on the phone. */
function plusMonths(epochDay: number, n: number) {
  const d = new Date(epochDay * 86_400_000);
  d.setUTCMonth(d.getUTCMonth() + n);
  return Math.floor(d.getTime() / 86_400_000);
}
const num = (k: string) => { const v = get(k); return v == null || v === '' ? null : Number(v); };

/** "Done today"; a second tap the same day undoes it (the previous date is kept aside). */
function toggleToday(key: string) {
  const last = num(key);
  if (last === today()) set(key, get(`${key}.prev`) ?? '');
  else { if (last != null) set(`${key}.prev`, String(last)); set(key, String(today())); }
}

const Status = ({ label, value, warn, dim }: { label: string; value: string; warn?: boolean; dim?: boolean }) => (
  <Tag><span class="dim">{label}</span> <b class={warn ? 'amber-text' : dim ? 'dim' : ''}>{value}</b></Tag>
);

/** One job: title and its status, how to do it, then "?" for its page and a round check that marks it done today. */
function CareCard({ title, how, done, doneLabel, onDone, onHelp, status }: {
  title: string; how: string; done: boolean; doneLabel: string; onDone: () => void; onHelp: () => void; status: preact.ComponentChildren;
}) {
  return (
    <section class="glass care-card">
      <div class="care-text">
        <div class="care-title"><h2 class="h">{title}</h2>{status}</div>
        <p class="soft">{how}</p>
      </div>
      <button class="round-ic glass help" aria-label={t('care_help')} onClick={onHelp}><Icon name="Help" size={22} /></button>
      <button class={`done-check ${done ? 'on' : 'glass'}`} aria-label={doneLabel} onClick={onDone}><Icon name="Check" size={24} /></button>
    </section>
  );
}

function Logged({ k, title, how, go }: { k: string; title: string; how: string; go: () => void }) {
  const last = num(k);
  const now = today();
  return (
    <CareCard title={t(title)} how={t(how)} done={last === now} doneLabel={t('care_done_today')} onDone={() => toggleToday(k)} onHelp={go}
      status={last == null ? <Status label={t('care_st_last')} value={t('care_st_never')} dim />
        : last === now ? <Status label={t('care_st_done')} value={t('ed_today')} warn />
          : <Status label={t('care_st_done')} value={tp('ed_days_ago', now - last)} />} />
  );
}

export function Care({ p, topic, go }: { p: Profile; topic?: CareTopic; go: Go }) {
  useStore();
  if (topic) return <CareHelp p={p} topic={topic} go={go} />;
  const now = today();
  const fitted = num(CARE.FILTER);
  const due = fitted != null ? plusMonths(fitted, 2) : null;
  const late = due != null && now > due;
  const hd = num(CARE.HD);
  const cycle = (key: string, opts: string[], def: string) => { const cur = get(key) ?? def; set(key, opts[(opts.indexOf(cur) + 1) % opts.length]); };
  const help = (x: CareTopic) => go({ name: 'care', topic: x });
  type Row = [number, string, string, (() => void) | null];
  const frothTemp = () => cycle(CARE.h(7), ['LO', 'M', 'HI'], 'M');
  const hardness = () => set(CARE.HD, String(((hd ?? -1) + 1) % 6));
  const hdLabel = hd != null ? `hd ${hd}` : '—';
  const rows: Row[] = [
    [1, 'h01', get(CARE.h(1)) ?? 'ON', () => cycle(CARE.h(1), ['ON', 'OFF'], 'ON')],
    [2, 'h02', get(CARE.h(2)) ?? 'OFF', () => cycle(CARE.h(2), ['OFF', 'ON'], 'OFF')],
    [3, 'h03', get(CARE.h(3)) ?? 'ON', () => cycle(CARE.h(3), ['ON', 'OFF'], 'ON')],
    [4, 'h04', 'NO', null],
    [5, 'h05', 'NO', null],
    // Mini menu (ES301UK / ES350UK guides): _h06 froth temperature, _h07 hardness, _h08 froth volume (Mini Plus).
    // Brew temperature is the TEMP/STRENGTH button there. Froth temperature keeps its full-size key.
    ...(p.isMini ? [
      [6, 'h07', get(CARE.h(7)) ?? 'M', frothTemp],
      [7, 'h08', hdLabel, hardness],
      ...(p.frothMode === 'auto' ? [[8, 'h_froth_volume', get(CARE.h(8)) ?? 'OFF', () => cycle(CARE.h(8), ['OFF', 'ON'], 'OFF')] as Row] : []),
    ] as Row[] : [
      [6, 'h06', get(tempKey()) ?? 'M', null],
      [7, 'h07', get(CARE.h(7)) ?? 'M', frothTemp],
      [8, 'h08', hdLabel, hardness],
    ] as Row[]),
  ];
  return (
    <main class="page care">
      <div class="care-body">
        <div class="care-jobs">
          <header class="care-head">
            <h1 class="h title">{t('care_title')}</h1>
            <p class="caption">{t('care_lights')}</p>
            <Ghost icon="Dial" label={t('nav_settings')} onClick={() => go({ name: 'setup' })} />
          </header>
          {/* Neither Mini guide lists a water filter, so the Minis get no filter card (VERIFY). */}
          {p.isMini ? null : <CareCard title={t('care_filter')}
            how={fitted == null ? t('care_filter_none') : late ? t('care_filter_late', roastLabel(fitted)) : t('care_filter_on', roastLabel(fitted))}
            done={fitted === now} doneLabel={t('care_replaced_today')} onDone={() => toggleToday(CARE.FILTER)} onHelp={() => help('filter')}
            status={fitted != null && due != null ? (
              <span class="row tight"><FreshRing fraction={(now - fitted) / (due - fitted)} size={22} stale={late} />
                <Status label={t(late ? 'care_st_expired' : 'care_st_change')} value={roastLabel(due)} warn={late} /></span>
            ) : <Status label={t('care_st_fitted')} value="—" dim />} />}
          <Logged k={CARE.CLEAN} title="care_clean" how="care_clean_how" go={() => help('clean')} />
          <Logged k={CARE.DESCALE} title="care_descale" how={p.isMini ? 'care_descale_how_mini' : 'care_descale_how'} go={() => help('descale')} />
        </div>
        <section class="glass card hidden-menu">
          <div class="card-head"><Lab>{t('care_menu')}</Lab>
            <button class="round-ic glass help" aria-label={t('care_help')} onClick={() => help('menu')}><Icon name="Help" size={20} /></button></div>
          <p class="caption soft">{t(p.code === 'ES301' ? 'care_menu_hint_es301' : p.isMini ? 'care_menu_hint_plus' : 'care_menu_hint')}</p>
          <div class="menu-rows">
            {rows.map(([n, label, value, on]) => (
              <button class={`menu-row ${on ? '' : 'fixed'}`} onClick={on ?? undefined} disabled={!on}>
                <span class="code">_h0{n}</span><span class="name">{t(label)}</span><b class="h">{value}</b>
              </button>
            ))}
          </div>
        </section>
      </div>
    </main>
  );
}

/** A job's page: the manual's steps, numbered; the main action marks the job done today (or closes the menu page). */
function CareHelp({ p, topic, go }: { p: Profile; topic: CareTopic; go: Go }) {
  const due = new Date(plusMonths(today(), 2) * 86_400_000).toLocaleDateString(localeTag(), { day: 'numeric', month: 'long', year: 'numeric', timeZone: 'UTC' });
  const menuSteps = [
    ...(p.code === 'ES301' ? [t('care_menu_1_es301'), t('care_menu_2_mini', 7)]
      : p.isMini ? [t('care_menu_1_plus'), t('care_menu_2_mini', 8)]
        : [t('care_menu_1'), t('care_menu_2')]),
    t('care_menu_3'), t('care_menu_4'),
    ...(p.hasTempButton ? [t('care_h06_button_hint')] : []),
    ...(p.isMini && p.frothMode === 'auto' ? [t('care_froth_temp_tip')] : []),
  ];
  const [title, steps]: [string, string[]] =
    topic === 'filter' ? [t('care_filter'), [t('ob_filter_1'), t('ob_filter_2'), t('ob_filter_3'), t('ob_date_1', due), t('ob_date_2')]]
      : topic === 'clean' ? [t('care_clean'), [1, 2, 3, 4].map((i) => t(`care_clean_${i}`))]
        : topic === 'descale' ? [t('care_descale'), (p.isMini ? ['care_descale_1', 'care_descale_2_mini', 'care_descale_3_mini'] : [1, 2, 3, 4, 5].map((i) => `care_descale_${i}`)).map((k) => t(k))]
          : [t('care_menu'), menuSteps];
  const key = topic === 'filter' ? CARE.FILTER : topic === 'clean' ? CARE.CLEAN : topic === 'descale' ? CARE.DESCALE : null;
  const doneToday = key != null && num(key) === today();
  const label = key == null || doneToday ? t('care_help_ok') : topic === 'filter' ? t('care_replaced_today') : t('care_done_today');
  const close = () => go({ name: 'care' }, true);
  const code = p.code;
  return (
    <main class="page care-help">
      <div class="care-help-body">
        <section class="glass card help-steps">
          <Lab>{t('care_help_from', code)}</Lab>
          <div class="title-row"><BackButton onClick={close} /><h1 class="h title">{title}</h1></div>
          <div class="steps-scroll">
            {steps.map((s, i) => <div class="machine-step big"><NumberDisc n={i + 1} /><span>{s}</span></div>)}
          </div>
          <BackNext next={label} backLabel={t('brew_back')}
            onNext={() => { if (key != null && !doneToday) toggleToday(key); close(); }} />
        </section>
        {/* Community layer, beside the manual's steps and labelled: the manual has no error codes. */}
        {topic === 'clean' ? <aside class="care-tip"><p class="note-card">{t('care_clean_tip')}</p></aside> : null}
      </div>
    </main>
  );
}
