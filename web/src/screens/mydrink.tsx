// Write down a drink the way you like it (MyDrinkScreen on the phone). A new drink walks the layers one screen each
// (coffee → milk → in the glass → on top → name); a saved one opens on its summary, where each layer is a row that
// opens its screen. Left on every layer screen: the glass, with the layer being edited lit.
import { useEffect, useRef, useState } from 'preact/hooks';
import { t, num } from '../i18n';
import { M, drinkById, drinkName, type Drink, type Profile } from '../machine';
import { DrinkGlass, myGlass } from '../glass';
import { EXTRAS, cap, deleteMine, extra, extraText, findMine, fromShareCode, hasMilk, layers, newId, saveMine, shareUrl, toDrink, why, type Extra, type MyDrink } from '../mine';
import { QrSvg } from './guest';
import { baseMilk, espressoBase, recipeSteps } from '../steps';
import { BackNext, Cta, Ghost, Icon, Lab, LinkAction, RoundButton, useDock } from '../ui';
import type { Go } from '../nav';

const PAGES = ['my_step_coffee', 'my_step_milk', 'my_step_glass', 'my_step_top', 'my_step_name'];
const KINDS: [string | null, string][] = [[null, 'my_coffee_none'], ['espresso_', 'my_coffee_espresso'], ['americano_', 'my_coffee_americano'], ['cold_pressed_', 'my_coffee_cold_pressed']];
const SIZES: [string, string][] = [['single', 'basket_single_short'], ['double', 'basket_double_short'], ['quad', 'basket_luxe_short']];

export function MyDrinkEditor({ p, id, page: startPage, go }: { p: Profile; id?: string; page?: number; go: Go }) {
  const existing = findMine(id);
  const firstBase = M.myBases.find((b) => p.drinks.includes(b)) ?? 'espresso_double';
  const [d, setD] = useState<MyDrink>(() => existing ?? { id: newId(), name: '', base: p.drinks.includes('espresso_double') ? 'espresso_double' : firstBase, milk: 0, froth: null, ice: false, plant: false, cup: [], top: [] });
  // -1 = the summary (saved drinks only).
  const [page, setPage] = useState(startPage ?? (existing ? -1 : 0));
  const saved = !!existing;
  const save = () => { const c = saveMine(d); go({ name: 'recipe', id: c.id }, true); };
  const close = () => (saved && page >= 0 ? setPage(-1) : history.back());

  if (page < 0) {
    return <Summary d={d} onPage={setPage} onCancel={() => history.back()} onSave={save}
      onDelete={saved ? () => { deleteMine(d.id); go({ name: 'home', cat: 'menu' }, true); } : undefined} shareable={saved} />;
  }
  const last = page === PAGES.length - 1;
  const w = why(d);
  return (
    <main class="page mine">
      <header class="mine-head">
        <LinkAction label={`✕  ${t('my_close')}`} onClick={close} />
        <nav class="mine-pills">
          {PAGES.map((k, i) => (
            <button class={`pill ${i === page ? 'on' : ''}`} onClick={() => setPage(i)}>{i < page ? `✓ ${t(k)}` : `${i + 1} · ${t(k)}`}</button>
          ))}
        </nav>
      </header>
      <div class="mine-body">
        <GlassPanel d={d} page={page} />
        <section class="mine-content">
          <div class="mine-layer">
            {page === 0 ? <CoffeePage d={d} p={p} set={setD} /> : null}
            {page === 1 ? <MilkPage d={d} p={p} set={setD} /> : null}
            {page === 2 ? <ExtrasPage d={d} top={false} set={setD} /> : null}
            {page === 3 ? <ExtrasPage d={d} top set={setD} /> : null}
            {page === 4 ? <NamePage d={d} set={setD} /> : null}
          </div>
          {last ? (
            <div class="mine-actions">
              <LinkAction back label={t('my_back')} onClick={() => setPage(page - 1)} />
              {w ? <span class="mine-why">{t(w)}</span> : <span class="grow" />}
              <Cta label={t('my_save')} disabled={!!w} onClick={save} />
            </div>
          ) : (
            <BackNext backLabel={t('my_back')} next={t('my_next', t(PAGES[page + 1]).toLowerCase())}
              onBack={page > 0 || saved ? () => setPage(page - 1) : undefined} onNext={() => setPage(page + 1)} />
          )}
        </section>
      </div>
    </main>
  );
}

/* ---------------------------------------------------------------- summary */

function Summary({ d, onPage, onDelete, onCancel, onSave, shareable }: { d: MyDrink; onPage: (i: number) => void; onDelete?: () => void; onCancel: () => void; onSave: () => void; shareable?: boolean }) {
  const [ask, setAsk] = useState(false);
  const [sharing, setSharing] = useState(false);
  const w = why(d);
  const row = (dot: string | null, page: number, value: string) => (
    <button class="glass sum-row" onClick={() => onPage(page)}>
      <i class="dot" style={dot ? { background: dot } : undefined} />
      <span class="lab">{t(PAGES[page])}</span>
      <b class="h">{value}</b>
      <span class="chev">›</span>
    </button>
  );
  return (
    <main class="page mine summary">
      <div class="mine-body">
        <GlassPanel d={d} page={null} />
        <section class="mine-content">
          <div class="sum-rows">
            {row(null, 4, d.name || '—')}
            {row('#3E2416', 0, coffeeLine(d))}
            {row('#E6D8C2', 1, milkLine(d))}
            {row('#9A6638', 2, glassLine(d))}
            {row('var(--acc)', 3, topLine(d))}
          </div>
          <div class="mine-actions">
            {onDelete ? <button class={`link-action del ${ask ? 'armed' : ''}`} onClick={() => (ask ? onDelete() : setAsk(true))}><Icon name="Trash" size={16} /><span>{t(ask ? 'my_delete_sure' : 'my_delete')}</span></button> : null}
            {shareable && !w ? <button class="link-action" onClick={() => setSharing(true)}><Icon name="Share" size={16} /><span>{t('my_share')}</span></button> : null}
            <span class="grow" />
            {w ? <span class="mine-why">{t(w)}</span> : <LinkAction label={t('my_cancel')} onClick={onCancel} />}
            <Cta label={t('my_save')} disabled={!!w} onClick={onSave} />
          </div>
        </section>
      </div>
      {sharing ? <ShareDrink d={d} onClose={() => setSharing(false)} /> : null}
    </main>
  );
}

/* ---------------------------------------------------------------- sharing */

/** The drink as a QR and a link (#drink=…), like ShareDrinkSheet on the phone: copy it, or hand it to the system share. */
export function ShareDrink({ d, onClose }: { d: MyDrink; onClose: () => void }) {
  const url = shareUrl(d);
  const [copied, setCopied] = useState(false);
  const copy = async () => {
    try { await navigator.clipboard.writeText(url); setCopied(true); } catch { prompt('', url); }
  };
  const canShare = typeof navigator !== 'undefined' && 'share' in navigator;
  return (
    <div class="pin-over" onClick={onClose}>
      <div class="glass card menu-card share-card" onClick={(e) => e.stopPropagation()}>
        <div class="menu-card-qr"><QrSvg text={url} size={200} /></div>
        <div class="menu-card-text">
          <Lab>{t('my_share')}</Lab>
          <h2 class="h title">{t('my_share_title', d.name.trim())}</h2>
          <p class="soft">{t('my_share_body')}</p>
          <div class="row">
            <Ghost icon="Share" label={copied ? t('web_guest_copied') : t('web_guest_copy')} onClick={() => void copy()} />
            {canShare ? <Ghost label={t('my_share_link')} onClick={() => void navigator.share({ title: d.name.trim(), url }).catch(() => {})} /> : null}
            <Ghost label={t('my_close')} onClick={onClose} />
          </div>
        </div>
      </div>
    </div>
  );
}

/**
 * A drink someone shared (#drink=…): the glass, its parts and steps, and "Add to my drinks". Nothing is saved before
 * that tap; a broken or newer link says so.
 */
export function ImportDrink({ p, code, go }: { p: Profile; code: string; go: Go }) {
  const [d] = useState(() => fromShareCode(code));
  const home = () => go({ name: 'home' }, true);
  if (!d) {
    return (
      <main class="page mine summary">
        <section class="glass card import-bad">
          <Lab>{t('my_import_eyebrow')}</Lab>
          <p class="h head">{t('my_import_bad')}</p>
          <div class="mine-actions"><span class="grow" /><Cta label={t('my_import_home')} onClick={home} /></div>
        </section>
      </main>
    );
  }
  const dr = toDrink(d);
  const steps = recipeSteps(dr, espressoBase(dr), baseMilk(dr), null, 'M', p);
  const base = d.base ? drinkById(d.base) : undefined;
  const missing = d.base && !p.drinks.includes(d.base) ? t('my_import_unsupported', base ? drinkName(base) : d.base) : null;
  const add = () => { const c = saveMine({ ...d, id: newId() }); go({ name: 'recipe', id: c.id }, true); };
  return (
    <main class="page mine summary import">
      <div class="mine-body">
        <GlassPanel d={d} page={null} eyebrow={t('my_import_eyebrow')} />
        <section class="mine-content">
          <p class="soft">{t('my_import_body')}</p>
          <div class="sum-rows">
            {[['#3E2416', 0, coffeeLine(d)], ['#E6D8C2', 1, milkLine(d)], ['#9A6638', 2, glassLine(d)], ['var(--acc)', 3, topLine(d)]].map(([dot, page, value]) => (
              <div class="glass sum-row static"><i class="dot" style={{ background: dot as string }} /><span class="lab">{t(PAGES[page as number])}</span><b class="h">{value}</b></div>
            ))}
          </div>
          <Lab>{t('my_import_steps')}</Lab>
          <ol class="import-steps">{steps.map((s) => <li><b>{s.title}</b><span class="caption">{s.detail}</span></li>)}</ol>
          <div class="mine-actions">
            <LinkAction label={t('my_import_home')} onClick={home} />
            <span class="grow" />
            {missing ? <span class="mine-why">{missing}</span> : null}
            <Cta label={t('my_import_add')} disabled={!!missing} onClick={add} />
          </div>
        </section>
      </div>
    </main>
  );
}

/** The glass as it will look, the layer of [page] lit, and a line on that layer underneath. */
function GlassPanel({ d, page, eyebrow }: { d: MyDrink; page: number | null; eyebrow?: string }) {
  const dock = useDock();
  const ref = useRef<HTMLDivElement>(null);
  const [box, setBox] = useState({ w: 160, h: 200 });
  useEffect(() => {
    const el = ref.current;
    if (!el) return;
    const ro = new ResizeObserver(() => setBox({ w: el.clientWidth, h: el.clientHeight }));
    ro.observe(el);
    return () => ro.disconnect();
  }, []);
  const any = d.base || hasMilk(d) || d.cup.length;
  const spec = myGlass(d);
  const ls = layers(d);
  const lit = page === 0 ? ls.indexOf('COFFEE') : page === 1 ? ls.indexOf('MILK') : page === 2 ? ls.indexOf('CUP') : -1;
  const outerW = spec.vessel === 'cup' || spec.vessel === 'mug' ? spec.w * 1.26 : spec.w;
  const k = Math.max(.4, Math.min((box.h - 20) / (spec.h + 35), (box.w - 20) / outerW, (dock ? 200 : 150) / outerW));
  const line = page == null ? null : page === 0 ? coffeeLine(d) : page === 1 ? milkLine(d) + (hasMilk(d) && d.ice && !d.froth ? '\n' + t('my_cold_first') : '')
    : page === 2 ? glassLine(d) : page === 3 ? topLine(d) : [coffeeLine(d), milkLine(d)].join(' · ');
  return (
    <aside class={`glass mine-glass ${page == null ? 'sum' : ''}`}>
      {page == null ? <><span class="lab amber">{eyebrow ?? t('my_eyebrow_edit')}</span><h1 class="h title">{d.name || t('my_name_placeholder')}</h1></> : null}
      <div class="mine-stage" ref={ref}>
        {any ? <DrinkGlass key={JSON.stringify(spec)} spec={spec} scale={k} fills={spec.layers.map(() => 1)} glowAt={lit} pour={false} />
          : <span class="caption">{t('my_glass_empty')}</span>}
      </div>
      {line != null ? <p class="caption mine-line">{line}</p> : null}
    </aside>
  );
}

/* ---------------------------------------------------------------- the layers */

function Choice({ label, sub, on, onClick, small }: { label: string; sub?: string | null; on: boolean; onClick: () => void; small?: boolean }) {
  return (
    <button class={`choice ${on ? 'on' : 'glass'} ${small ? 'small' : ''}`} onClick={onClick}>
      <b class="h">{label}</b>{sub ? <span class="caption">{sub}</span> : null}
    </button>
  );
}

function CoffeePage({ d, p, set }: { d: MyDrink; p: Profile; set: (m: MyDrink) => void }) {
  const bases = M.myBases.map((b) => drinkById(b)!).filter((b) => b && p.drinks.includes(b.id));
  const kind = KINDS.find(([px]) => px && d.base?.startsWith(px))?.[0] ?? null;
  const kinds = KINDS.filter(([px]) => px == null || bases.some((b) => b.id.startsWith(px)));
  return (
    <>
      <Lab>{t('my_q_coffee')}</Lab>
      <div class="choices tall">
        {kinds.map(([px, res]) => (
          <Choice label={t(res)} sub={px == null ? t('my_coffee_none_sub') : null} on={px === kind} onClick={() => {
            // Keep the size when switching kind, where that kind has it.
            const size = d.base?.split('_').pop();
            set({ ...d, base: px == null ? null : (bases.find((b) => b.id === px + size) ?? bases.find((b) => b.id.startsWith(px))!).id });
          }} />
        ))}
      </div>
      {kind ? (
        <>
          <Lab>{t('my_q_size')}</Lab>
          <div class="choices">
            {SIZES.map(([size, res]) => {
              const b = bases.find((x) => x.id === kind + size);
              return b ? <Choice label={t(res)} sub={baseSpec(b)} on={d.base === b.id} onClick={() => set({ ...d, base: b.id })} /> : null;
            })}
          </div>
        </>
      ) : null}
    </>
  );
}

function MilkPage({ d, p, set }: { d: MyDrink; p: Profile; set: (m: MyDrink) => void }) {
  const frothMax = p.jugMaxMl;
  const milkMax = d.froth == null ? 400 : frothMax;
  const clamp = (v: number, a: number, b: number) => Math.max(a, Math.min(b, v));
  return (
    <>
      <Lab>{t('my_q_milk')}</Lab>
      <div class="choices milk">
        <Choice small label={t('my_none')} on={!hasMilk(d)} onClick={() => set({ ...d, milk: 0, froth: null })} />
        <Choice small label={t('my_milk_cold_short')} on={hasMilk(d) && d.froth == null} onClick={() => set({ ...d, milk: hasMilk(d) ? d.milk : 150, froth: null })} />
        {p.frothChoices.map((f) => (
          <Choice small label={cap(t(M.froths[f]))} on={hasMilk(d) && d.froth === f} onClick={() => set({ ...d, milk: clamp(hasMilk(d) ? d.milk : 120, 20, frothMax), froth: f })} />
        ))}
      </div>
      {hasMilk(d) ? (
        <>
          <div class="milk-amount">
            <RoundButton sign="−" label={t('my_less_milk')} repeat onClick={() => set({ ...d, milk: Math.max(20, d.milk - 10) })} />
            <div class="milk-mid">
              <b class="h big">{t('value_ml', String(d.milk))}</b>
              {d.froth ? <JugBar ml={d.milk} min={p.jugMinMl} max={frothMax} /> : <span class="caption">{t('my_milk_cold_note')}</span>}
            </div>
            <RoundButton sign="+" label={t('my_more_milk')} repeat onClick={() => set({ ...d, milk: Math.min(milkMax, d.milk + 10) })} />
          </div>
          {p.frothMode === 'auto' ? (
            <div class="row milk-type">
              <Lab>{t('my_q_milk_type')}</Lab>
              <button class={`pill ${!d.plant ? 'on' : ''}`} onClick={() => set({ ...d, plant: false })}>{t('my_dairy')}</button>
              <button class={`pill ${d.plant ? 'on' : ''}`} onClick={() => set({ ...d, plant: true })}>{t('my_plant')}</button>
            </div>
          ) : null}
        </>
      ) : null}
    </>
  );
}

/** Where the amount sits between the jug's MIN and MAX lines. */
function JugBar({ ml, min, max }: { ml: number; min: number; max: number }) {
  const top = max + 40;
  const pc = (v: number) => `${Math.max(0, Math.min(1, v / top)) * 100}%`;
  return (
    <div class="jugbar">
      <i class="track" /><i class="fillbar" style={{ width: pc(ml) }} />
      {[[min, 'my_jug_min'], [max, 'my_jug_max']].map(([v, k]) => (
        <span class="mark" style={{ left: pc(v as number) }}><i /><em>{t(k as string, v as number)}</em></span>
      ))}
    </div>
  );
}

/** In the glass (syrups, sauces, ice) or on top: tiles to pick any of; a picked measured one shows its teaspoons. */
function ExtrasPage({ d, top, set }: { d: MyDrink; top: boolean; set: (m: MyDrink) => void }) {
  const list = top ? d.top : d.cup;
  const put = (l: Extra[]) => set(top ? { ...d, top: l } : { ...d, cup: l });
  const kinds = EXTRAS.filter((k) => k.k !== 'OTHER' && (top ? k.onTop : k.inCup));
  const other = list.find((e) => e.k === 'OTHER');
  return (
    <>
      <Lab>{t(top ? 'my_q_top' : 'my_q_glass')}</Lab>
      <div class="extras">
        {top ? <Choice label={t('my_x_nothing')} on={list.length === 0} onClick={() => put([])} /> : null}
        {kinds.map((k) => {
          const e = list.find((x) => x.k === k.k);
          const name = cap(t(k.name));
          const toggle = () => put(e ? list.filter((x) => x !== e) : [...list, extra(k.k)]);
          if (!e || k.tsp === 0) return <Choice label={name} on={!!e} onClick={toggle} />;
          return (
            <div class="choice on measured">
              <button class="h" onClick={toggle}>{name}</button>
              <div class="tsp">
                <RoundButton sign="−" label={t('my_less_x', name)} onClick={() => put(list.map((x) => (x.k === k.k ? { ...x, t: Math.max(1, x.t - 1) } : x)))} />
                <b class="h">{t(e.t === 1 ? 'my_tsp#one' : 'my_tsp#other', e.t)}</b>
                <RoundButton sign="+" label={t('my_more_x', name)} onClick={() => put(list.map((x) => (x.k === k.k ? { ...x, t: Math.min(12, x.t + 1) } : x)))} />
              </div>
            </div>
          );
        })}
        {!top ? <Choice label={t('my_x_ice')} sub={t('my_x_ice_sub')} on={d.ice} onClick={() => set({ ...d, ice: !d.ice })} /> : null}
        {other ? (
          <div class="choice on other">
            <div class="other-head"><span class="lab amber">{t('my_other_title')}</span><button aria-label={t('my_cancel')} onClick={() => put(list.filter((x) => x !== other))}>✕</button></div>
            <textarea autoFocus={!other.x} maxLength={40} placeholder={t('my_other_hint')} value={other.x}
              onInput={(ev) => put(list.map((x) => (x.k === 'OTHER' ? { ...x, x: (ev.target as HTMLTextAreaElement).value } : x)))} />
          </div>
        ) : <Choice label={`+ ${t('my_other_title')}`} sub={t('my_other_hint')} on={false} onClick={() => put([...list, extra('OTHER')])} />}
      </div>
    </>
  );
}

function NamePage({ d, set }: { d: MyDrink; set: (m: MyDrink) => void }) {
  const input = useRef<HTMLInputElement>(null);
  useEffect(() => { if (!d.name) input.current?.focus(); }, []);
  return (
    <>
      <Lab>{t('my_q_name')}</Lab>
      <input ref={input} class="name-input big" value={d.name} maxLength={32} placeholder={t('my_name_hint')} autocapitalize="sentences"
        onInput={(e) => set({ ...d, name: (e.target as HTMLInputElement).value })} onKeyDown={(e) => { if (e.key === 'Enter') (e.target as HTMLInputElement).blur(); }} />
    </>
  );
}

/* ---------------------------------------------------------------- lines */

const coffeeLine = (d: MyDrink) => { const b = drinkById(d.base); return b ? drinkName(b) : t('my_coffee_none'); };
const milkLine = (d: MyDrink) => !hasMilk(d) ? t('my_milk_none') : [
  cap(d.froth ? t(M.froths[d.froth]) : t('my_milk_cold')), t('value_ml', String(d.milk)).replace(' ', ' '), d.plant ? t('my_plant').toLowerCase() : null,
].filter(Boolean).join(' · ');
const glassLine = (d: MyDrink) => cap([...d.cup.map(extraText).filter(Boolean), ...(d.ice ? [t('my_x_ice').toLowerCase()] : [])].join(' · ')) || t('my_x_nothing');
const topLine = (d: MyDrink) => cap(d.top.map(extraText).filter(Boolean).join(' · ')) || t('my_x_nothing');

/** "18 g → 45 ml" for an espresso, "216 ml" for an americano. */
function baseSpec(b: Drink) {
  const out = b.outputMl?.[String(b.defaultStrength)] ?? Object.values(b.outputMl ?? {})[0];
  if (b.kind === 'americano' && out != null) return t('value_ml', num(out));
  if (b.doseG && out != null) return `${t('value_g', num(b.doseG))} → ${t('value_ml', num(out))}`;
  return '';
}
