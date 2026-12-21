// Home "Counter" (MainScreen on the phone): greeting, your usual five, Explore; a category opens as a chip bar + tiles.
import { InstallChip } from './install';
import { t, num } from '../i18n';
import { M, drinksIn, hasBrewGuide, type Drink, type Profile, drinkName } from '../machine';
import { baseMilk } from '../steps';
import { DrinkGlass, glassOf } from '../glass';
import { get, picks, useStore, type Pick } from '../store';
import { Fragment, type ComponentChildren } from 'preact';
import { useEffect, useRef, useState } from 'preact/hooks';
import { BackButton, Chip, Ghost, Icon, Lab, useDock, type IconName } from '../ui';
import { have, menuDrinks, missing, unlockLine, unlocks } from '../pantry';
import { basketShort, daysAgo, glyph, greeting, hm, outOf, type Go } from '../nav';
import { BeanChip } from './beans';

/** "9 g → 22.5 ml", "108 ml · •••", "double · 150 ml milk": reflects saved strength & output ml. */
export function Spec({ d }: { d: Drink }) {
  const str = Number(get(`strength.${d.id}`) ?? d.defaultStrength);
  const out = outOf(d, str);
  const showDots = str !== d.defaultStrength && (d.kind === 'espresso' || d.kind === 'americano');
  const dots = showDots ? <> · <em>{glyph(str)}</em></> : null;
  if (d.doseG && out) return <>{num(d.doseG)} g → <em>{num(out)} ml</em>{dots}</>;
  if (out) return <><em>{num(out)} ml</em>{d.kind === 'americano' ? ` · ${basketShort(d).toLowerCase()}` : ''}{dots}</>;
  if (d.doseG && showDots) return <>{num(d.doseG)} g{dots}</>;
  const milk = baseMilk(d);
  const base = d.recipe?.base ?? d.community?.base;
  const word = base?.includes('single') ? t('basket_single_short').toLowerCase() : base?.includes('double') ? t('basket_double_short').toLowerCase() : '';
  if (milk) return <>{word ? `${word} · ` : ''}<em>{t('rc_chip_milk', milk)}</em></>;
  if (d.community?.tag) return <>{t(d.community.tag)}</>;
  if (d.froth) return <>{t(M.froths[d.froth])}</>;
  return <>{basketShort(d)}</>;
}

export function DrinkTile({ d, onClick, meta, eyebrow, i = 0, hero, scale }: { d: Drink; onClick: () => void; meta?: string; eyebrow?: string; i?: number; hero?: boolean; scale?: number }) {
  return (
    <button class={`glass tile ${hero ? 'hero' : ''}`} style={{ animationDelay: `${i * 40}ms` }} onClick={onClick}>
      {eyebrow ? <span class="lab tile-eyebrow">{eyebrow}</span> : null}
      <span class="tile-glass"><DrinkGlass spec={glassOf(d)} scale={scale ?? (hero ? 1.25 : 1)} /></span>
      <span class="tile-text">
        <span class="h name">{drinkName(d)}</span>
        <span class="spec"><Spec d={d} /></span>
        {meta ? <span class="caption meta">{meta}</span> : null}
      </span>
    </button>
  );
}

function usualMeta(p: Pick) {
  if (p.suggested || p.last == null) return t('usual_try');
  const n = daysAgo(p.last);
  return n === 0 ? t('usual_meta_today', p.count, hm(p.last)) : n === 1 ? t('usual_meta_yesterday', p.count) : t('usual_meta_days', p.count, n);
}

/** Explore row: the machine's own drinks by kind, then the Menu of composed drinks (recipes + community). */
const EXPLORE: [string, IconName][] = [['espresso', 'Espresso'], ['cold', 'Cold'], ['coffee', 'Filter'], ['milk', 'Milk']];

export function openDrink(d: Drink, go: Go) {
  go(hasBrewGuide(d) ? { name: 'brew', id: d.id } : { name: 'recipe', id: d.id });
}

export function Home({ p, cat, go, top }: { p: Profile; cat?: string; go: Go; top: preact.ComponentChildren }) {
  useStore();
  const h = have();
  const menu = menuDrinks(p).filter((d) => missing(d, h).length === 0);
  if (!cat) {
    const usual = picks(p);
    return (
      <main class="page home">
        <header class="top">
          <h1 class="h title">{greeting()}</h1>
          <BeanChip go={go} />
          {top}
        </header>
        <InstallChip where="bar" />
        <Lab>{t('usual_head')}</Lab>
        <div class="usual">
          {usual.map((u, i) => <DrinkTile d={u.drink} i={i} hero={i === 0} meta={usualMeta(u)} onClick={() => openDrink(u.drink, go)} />)}
        </div>
        <Lab>{t('explore')}</Lab>
        <div class="explore">
          {EXPLORE.filter(([c]) => drinksIn(c, p).length).map(([c, ic]) => (
            <button class="glass explore-chip" onClick={() => go({ name: 'home', cat: c })}><Icon name={ic} size={20} /><span>{t(M.categories[c])}</span></button>
          ))}
          <button class="glass explore-chip" onClick={() => go({ name: 'home', cat: 'menu' })}><Icon name="Book" size={20} /><span>{t('menu_count_chip', menu.length)}</span></button>
        </div>
      </main>
    );
  }
  // Back to Home sits apart from the chips, top left like every other screen (David: it was lost among them).
  const chips = (
    <div class="cat-head">
    <BackButton label={t('usual')} onClick={() => go({ name: 'home' }, true)} />
    <nav class="cats">
      {EXPLORE.filter(([c]) => drinksIn(c, p).length).map(([c, ic]) => (
        <Chip label={t(M.categories[c])} icon={ic} on={cat === c} onClick={() => go({ name: 'home', cat: c }, true)} />
      ))}
      <Chip label={t('menu_home')} icon="Book" count={menu.length} on={cat === 'menu'} onClick={() => go({ name: 'home', cat: 'menu' }, true)} />
    </nav>
    </div>
  );
  if (cat === 'menu') return <Menu p={p} go={go} chips={chips} />;
  const list = drinksIn(cat, p);
  return (
    <main class="page home-cat">
      {chips}
      <Columns groups={[{ key: cat, items: list }]} go={go} />
    </main>
  );
}

type Group = { key: string; label?: string; items: Drink[] };

/**
 * Tiles in columns of two that scroll sideways on the dock (3.4 columns in view, both edges fade while there is more),
 * a two-wide grid on a portrait phone. Each group starts a new column, so a kind chip can jump to it.
 */
export function Columns({ groups, go, lead, tail, eyebrow, onKind, jump }: {
  groups: Group[]; go: Go; lead?: ComponentChildren; tail?: ComponentChildren; eyebrow?: (d: Drink) => string;
  onKind?: (k: string) => void; jump?: { key: string; n: number };
}) {
  const ref = useRef<HTMLDivElement>(null);
  const dock = useDock();
  const [edges, setEdges] = useState({ back: false, more: false });
  const [h, setH] = useState(0);
  const all = groups.flatMap((g) => g.items);
  // One scale for every glass of the row, from the tallest (fitOneLine / scale in MenuPanel on the phone).
  const tallest = Math.max(1, ...all.map((d) => glassOf(d).h));
  const stage = (h - 12) / 2 - 26 - 41 - 12;
  const scale = dock && h ? Math.min(1.25, Math.max(.25, (stage - 6) / (tallest * 1.25))) : 1;
  // Scrolling fires many events a frame: measure once per frame, and re-render only when an edge or the kind changes
  // (it re-rendered every tile on every event, which made the Menu stutter on phones).
  const frame = useRef(0);
  const lastKind = useRef<string | null>(null);
  const sync = () => {
    if (frame.current) return;
    frame.current = requestAnimationFrame(() => { frame.current = 0; measure(); });
  };
  const measure = () => {
    const el = ref.current;
    if (!el) return;
    const back = el.scrollLeft > 2, more = el.scrollLeft + el.clientWidth < el.scrollWidth - 2;
    setEdges((e) => (e.back === back && e.more === more ? e : { back, more }));
    if (!onKind) return;
    const marks = [...el.querySelectorAll<HTMLElement>(dock ? '.hcol[data-kind]' : '.hsec[data-kind]')];
    if (dock) {
      const left = el.getBoundingClientRect().left;
      const first = marks.find((m) => m.getBoundingClientRect().right > left + 24) ?? marks[0];
      const before = marks.filter((m) => m.getBoundingClientRect().left <= (first?.getBoundingClientRect().left ?? 0) + 1);
      const k = (before[before.length - 1] ?? first)?.dataset.kind;
      if (k && k !== lastKind.current) { lastKind.current = k; onKind(k); }
    } else {
      const top = marks.filter((m) => m.getBoundingClientRect().top < 140);
      const k = (top[top.length - 1] ?? marks[0])?.dataset.kind;
      if (k && k !== lastKind.current) { lastKind.current = k; onKind(k); }
    }
  };
  useEffect(() => {
    const el = ref.current;
    if (!el) return;
    const ro = new ResizeObserver(() => { setH(el.clientHeight); sync(); });
    ro.observe(el);
    const onWin = () => sync();
    addEventListener('scroll', onWin, { passive: true });
    return () => { ro.disconnect(); removeEventListener('scroll', onWin); cancelAnimationFrame(frame.current); frame.current = 0; };
  }, [dock]);
  useEffect(() => {
    if (!jump) return;
    const el = ref.current?.querySelector<HTMLElement>(`${dock ? '.hcol' : '.hsec'}[data-kind="${jump.key}"]`);
    el?.scrollIntoView({ behavior: 'smooth', inline: 'start', block: 'start' });
  }, [jump?.n]);
  let i = 0;
  return (
    <div ref={ref} class={`hrow ${edges.back ? 'back' : ''} ${edges.more ? 'more' : ''}`} onScroll={sync}>
      {lead}
      {groups.map((g) => {
        const cols: Drink[][] = [];
        for (let k = 0; k < g.items.length; k += 2) cols.push(g.items.slice(k, k + 2));
        return (
          <Fragment key={g.key}>
            {g.label ? <div class="hsec lab" data-kind={g.key}>{g.label}</div> : null}
            {cols.map((col, ci) => (
              <div class="hcol" data-kind={ci === 0 ? g.key : undefined}>
                {col.map((d) => <DrinkTile d={d} i={i++} scale={scale} eyebrow={eyebrow?.(d)} onClick={() => openDrink(d, go)} />)}
                {col.length === 1 ? <span class="hspacer" /> : null}
              </div>
            ))}
          </Fragment>
        );
      })}
      {tail}
    </div>
  );
}

/**
 * The Menu (MenuPanel on the phone): composed drinks grouped by kind, never by source; small kind chips jump to a group
 * and follow the scroll. Drinks missing an ingredient are hidden; the last card says what would bring some back.
 */
function Menu({ p, go, chips }: { p: Profile; go: Go; chips: ComponentChildren }) {
  useStore();
  const all = menuDrinks(p);
  const h = have();
  const shown = all.filter((d) => missing(d, h).length === 0);
  const u = unlocks(all, h);
  const groups = Object.keys(M.menuKinds)
    .map((k) => ({ key: k, label: t(M.menuKinds[k]), items: shown.filter((d) => d.menuKind === k) }))
    .filter((g) => g.items.length);
  const [current, setCurrent] = useState(groups[0]?.key);
  const [jump, setJump] = useState<{ key: string; n: number }>();
  // A drink of your own starts here ("Mine" moved into the Menu, 2026-12-15).
  const newTile = (
    <button class="glass new-tile" onClick={() => go({ name: 'mine' })}>
      <span class="plus"><Icon name="Plus" size={30} /></span>
      <b class="h">{t('my_new')}</b>
      <span class="caption">{t('my_new_sub')}</span>
    </button>
  );
  // My inventory and "One item away" are one subject (David, 2026-12-16): one card, first in the row, with both ways in.
  const pantry = (empty: boolean) => (
    <div class={`glass pantry-card ${empty ? 'empty' : ''}`}>
      <span class="pantry-head"><span class="lab amber">{t('menu_inventory')}</span><span class="caption">{t('inv_count', h.size)}</span></span>
      <span class="pantry-line">{empty ? t('menu_empty') : u.length ? <><span class="caption">{t('unlock_title')}</span> {unlockLine(u)}</> : t('unlock_none')}</span>
      <div class="pantry-actions">
        <Ghost icon="ShoppingList" label={t('inv_edit')} onClick={() => go({ name: 'inventory' })} />
        {u.length ? <button class="link-action" onClick={() => go({ name: 'unlock' })}><span>{t('menu_unlock')}</span><Icon name="Arrow" size={16} /></button> : null}
      </div>
    </div>
  );
  return (
    <main class="page home-cat menu">
      {chips}
      <div class="kinds">
        <div class="kind-chips">
          {groups.map((g) => (
            <button class={`kind-chip ${g.key === current ? 'on' : ''}`} onClick={() => { setCurrent(g.key); setJump({ key: g.key, n: (jump?.n ?? 0) + 1 }); }}>
              <span>{g.label}</span><b>{g.items.length}</b>
            </button>
          ))}
        </div>
      </div>
      {shown.length ? (
        <Columns groups={groups} go={go} eyebrow={(d) => t(M.sources[d.source ?? 'community'])} onKind={setCurrent} jump={jump}
          lead={<>{pantry(false)}{newTile}</>} />
      ) : <div class="hrow">{pantry(true)}{newTile}</div>}
    </main>
  );
}
