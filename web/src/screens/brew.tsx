// Brew guide (layout F on the phone) and the recipe screen ("Si riempie": the glass fills as the steps pour).
import { StepEar } from './ears';
import { geminiKey } from '../puck';
import { useEffect, useState } from 'preact/hooks';
import { t, tp, num } from '../i18n';
import { M, drinkById, type Drink, type Profile, drinkName } from '../machine';
import { baseMilk, brewSteps, espressoBase, recipeSteps, type Step } from '../steps';
import { DrinkGlass, glassOf, type GlassSpec } from '../glass';
import { pours as myPours } from '../mine';
import { addMade, DEFAULT_GRIND, get, mineKey, num0, recKey, set, tempKey, useSetting } from '../store';
import { TEMPS } from '../coach';
import { BackNext, Dial, Ghost, Icon, Lab, LinkAction, MachineDisplay, NumberDisc, StepRail, Tag, useDock } from '../ui';
import { brewClip, brewSpot, ClipButton, ClipOverlay, GuidePhoto, type ClipRef } from '../guide';
import { basketShort, glyph, outOf, strengthsOf, type Go } from '../nav';
import { guestActive } from '../guest';

/** "**18 g**" in strings.xml → bold, as on the phone. */
export function Rich({ text }: { text: string }) {
  return <>{text.split(/\*\*(.+?)\*\*/g).map((p, i) => (i % 2 ? <b key={i}>{p}</b> : p))}</>;
}

export function Header({ title, back, onBack, children }: { title: string; back?: string; onBack?: () => void; children?: preact.ComponentChildren }) {
  return (
    <header class="scr-head">
      <div class="title-row">
        {back !== undefined ? <button class="round-ic glass" aria-label={back || t('brew_back')} onClick={onBack ?? (() => history.back())}><Icon name="Back" size={18} /></button> : null}
        <h1 class="h title">{title}</h1>
      </div>
      {children ? <div class="tags">{children}</div> : null}
    </header>
  );
}

/** Basket, dose → output, intensity ⇄, temp ⇄: the header tags of the brew guide and the timer. */
export function BrewTags({ d, cycle: cycleProp = true, grind }: { d: Drink; cycle?: boolean; grind?: number }) {
  // A guest reads the host's intensity and temperature; they do not cycle.
  const cycle = cycleProp && !guestActive();
  const [strS, setStr] = useSetting(`strength.${d.id}`, String(d.defaultStrength));
  const [temp, setTemp] = useSetting(tempKey(), 'M');
  const opts = strengthsOf(d);
  const out = outOf(d, Number(strS));
  const next = <T,>(xs: T[], v: T) => xs[(xs.indexOf(v) + 1) % xs.length];
  return (
    <>
      <Tag>{basketShort(d)}</Tag>
      {d.doseG != null || out != null ? (
        <Tag>{[d.doseG != null ? `${num(d.doseG)} g` : null, out != null ? `${num(out)} ml` : null].filter(Boolean).join(' → ')}</Tag>
      ) : null}
      {grind != null ? <Tag><span class="dim">{t('tag_grind')}</span> <b>{grind}</b></Tag> : null}
      <Tag amber cycle={cycle && opts.length > 1} onClick={cycle && opts.length > 1 ? () => setStr(String(next(opts, Number(strS)))) : undefined}>{glyph(Number(strS))}</Tag>
      {d.tempControl !== false ? <Tag cycle={cycle} onClick={cycle ? () => setTemp(next(TEMPS, temp)) : undefined}><span class="dim">{t('brew_temp_tag')}</span> <b>{temp}</b></Tag> : null}
    </>
  );
}

const SHORT = ['step_short_basket', 'step_short_grind', 'step_short_tamp', 'step_short_lock', 'step_short_select', 'step_short_brew'];

export function Brew({ d, p, from, step = 0, go }: { d: Drink; p: Profile; from?: string; step?: number; go: Go }) {
  const scale = p.grindMax;
  const rec = num0(recKey(d.id, undefined, scale));
  const [mineS, setMine] = useSetting(mineKey(d.id, undefined, scale), String(rec ?? p.grindDefault));
  const [strS, setStr] = useSetting(`strength.${d.id}`, String(d.defaultStrength));
  const mine = Math.max(M.grind.finest, Math.min(scale, Number(mineS)));
  const skip = from ? 1 : 0; // a recipe's own first step already fitted the basket
  const steps = brewSteps(d, Number(strS), mine, rec, p).slice(skip);
  const short = SHORT.slice(skip).map((k) => t(k, mine));
  const [open, setOpen] = useState(step);
  const [editRec, setEditRec] = useState(false);
  // The open step lives in the history entry too, so coming back from the puck check (or any screen) reopens it.
  useEffect(() => { if (history.state?.name === 'brew') history.replaceState({ ...history.state, step: open }, ''); }, [open]);
  const [over, setOver] = useState<{ clip?: ClipRef; photo?: ReturnType<typeof brewSpot> } | null>(null);
  const fromD = drinkById(from);
  const s = steps[open];
  const last = open === steps.length - 1;
  const model = get('machine.model') || 'es601';
  const stepNo = open + 1 + skip;
  const spot = brewSpot(model, stepNo);
  const clip = brewClip(model, stepNo);
  const dial = (v: number) => {
    const c = Math.max(M.grind.finest, Math.min(scale, v));
    if (editRec) set(recKey(d.id, undefined, scale), String(c)); else setMine(String(c));
  };
  const dialVal = editRec ? rec ?? mine : mine;
  const dock = useDock();
  const hint = editRec ? t('hint_rec_editing') : rec == null ? t('hint_rec_unknown') : rec === mine ? t('hint_same')
    : mine > rec ? tp('hint_coarser_than', mine - rec) : tp('hint_finer_than', rec - mine);
  const dialArea = (
    <div class="dial-area">
      <Dial value={dialVal} min={M.grind.finest} max={scale} onChange={dial} sub={editRec ? t('dial_rec') : t('dial_mine')}
        rec={rec} mine={mine} accent={editRec} />
      {scale > M.grind.coarsest ? (
        <div class="dial-step-row">
          <button class="dial-step-btn" disabled={dialVal <= M.grind.finest} onClick={() => dial(dialVal - 1)} aria-label="−">−</button>
          <Lab>{t('dial_label')}</Lab>
          <button class="dial-step-btn" disabled={dialVal >= scale} onClick={() => dial(dialVal + 1)} aria-label="+">+</button>
        </div>
      ) : <Lab>{t('dial_label')}</Lab>}
      <p class="caption center">{hint}</p>
    </div>
  );
  return (
    <main class="page brew">
      <Header title={drinkName(d)} back={fromD ? drinkName(fromD) : ''}><BrewTags d={d} /></Header>
      <div class={`brew-body ${s.grind && dock ? 'grind' : ''}`}>
        <StepRail short={short} current={open} onPick={(i) => { setOpen(i); setEditRec(false); }} />
        <section class={`glass step-card ${s.grind ? 'grind' : ''} ${spot && !s.grind ? 'photo' : ''}`} key={open}>
          {/* Ninja's photo of this machine takes the clip's place in the card; the grind step opens it from "?". */}
          {spot && !s.grind ? <GuidePhoto spot={spot} url={spot.url} /> : null}
          {clip || (s.grind && spot) ? <ClipButton onClick={() => setOver(clip ? { clip } : { photo: spot })} /> : null}
          <div class="step-head"><NumberDisc n={open + 1 + skip} open /><h2 class="h step-title">{s.title}</h2></div>
          {s.grind ? (
            <>
              <MachineDisplay mine={mine} rec={rec} editRec={editRec} onPick={setEditRec}
                labels={{ size: t('brew_lcd_size'), cur: t('brew_lcd_current'), rec: t('brew_lcd_rec') }} />
              {dock ? <div class="grow" /> : dialArea}
            </>
          ) : <p class="detail"><Rich text={s.detail} /></p>}
          {/* Strength selector directly on the brew step so shot size (ml) is clear and one tap away. */}
          {last && !guestActive() && (d.kind === 'espresso' || d.kind === 'americano') ? (
            <div class="str-picker glass" role="radiogroup" aria-label={t('strength')}>
              {strengthsOf(d).map((dots) => {
                const ml = outOf(d, dots);
                const on = Number(strS) === dots;
                return (
                  <button type="button" class={`str-opt ${on ? 'on' : ''}`} role="radio" aria-checked={on} onClick={() => setStr(String(dots))}>
                    <span class="dots">{glyph(dots)}</span>
                    {ml != null ? <span class="ml">{num(ml)} ml</span> : null}
                  </button>
                );
              })}
            </div>
          ) : null}
          {/* The grinder's ear: a full grind (or its end beep) heard moves on to tamping, as on the phone. */}
          {s.grind ? <StepEar kind="grind" active={!last} onDone={() => setOpen((o) => (steps[o]?.grind ? o + 1 : o))} /> : null}
          {/* After tamping is when the before-brew puck photo makes sense. */}
          {s.tamp && geminiKey() && !guestActive() ? <button class="link-action extra" onClick={() => go({ name: 'puck', id: d.id })}><Icon name="Camera" size={18} /><span>{t('step_puck_photo')}</span></button> : null}
          <BackNext backLabel={t('brew_back')} onBack={open > 0 ? () => setOpen(open - 1) : undefined}
            next={last ? t('start_timer') : t('brew_next')}
            onNext={() => (last ? go({ name: 'timer', id: d.id, from }) : setOpen(open + 1))} />
        </section>
        {/* The grind crown sits beside the card on the dock, as on the phone app; inside it on a phone. */}
        {s.grind && dock ? dialArea : null}
      </div>
      {over?.clip ? <ClipOverlay clip={over.clip} onClose={() => setOver(null)} /> : null}
      {over?.photo ? <div class="clip-over" onClick={() => setOver(null)}><div class="clip-box photo"><GuidePhoto spot={over.photo} url={over.photo.url} /></div></div> : null}
    </main>
  );
}

/** Which step pours each layer of the recipe's glass: the phone's RecipeScreen.pourMap, carried in machine.json. */
const pourSteps = (d: Drink, spec: GlassSpec, n: number) => d.mine ? myPours(d.mine).map((x) => Math.min(n - 1, Math.max(0, x)))
  : spec.layers.map((_, i) => Math.min(n - 1, d.pours?.[i] ?? n - 1));
const SHOWCASE_MS = 5000;

export function Recipe({ d, p, start, go }: { d: Drink; p: Profile; start: number; go: Go }) {
  const dbl = espressoBase(d);
  const canSingle = dbl?.id === 'espresso_double' && p.singleBasket && !d.mine;
  const [single, setSingle] = useSetting(`recipe.single.${d.id}`, 'no');
  const isSingle = single === 'yes' && !!canSingle;
  const base = isSingle ? drinkById('espresso_single') : dbl;
  const m0 = baseMilk(d);
  const milk = m0 != null && isSingle ? Math.round(m0 / 2) : m0;
  const grind = base ? num0(mineKey(base.id, undefined, p.grindMax)) ?? num0(recKey(base.id, undefined, p.grindMax)) : null;
  const steps: Step[] = recipeSteps(d, base, milk, grind, get(tempKey()) ?? 'M', p);
  // -1: back from the brew guide's timer: open the step after the espresso, no showcase.
  const back = start < 0;
  const [open, setOpen] = useState(back ? Math.min(steps.length - 1, steps.findIndex((s) => s.guide) + 1) : start);
  const [showcase, setShowcase] = useState(!back && start === 0);
  useEffect(() => { if (history.state?.name === 'recipe' && open > 0) history.replaceState({ ...history.state, step: open }, ''); }, [open]);
  const [left, setLeft] = useState(SHOWCASE_MS / 1000);
  useEffect(() => {
    if (!showcase) return;
    const t0 = performance.now();
    const id = setInterval(() => {
      const el = performance.now() - t0;
      setLeft(Math.max(1, Math.ceil((SHOWCASE_MS - el) / 1000)));
      if (el >= SHOWCASE_MS) setShowcase(false);
    }, 200);
    return () => clearInterval(id);
  }, [showcase]);
  const spec = glassOf(d);
  const pours = pourSteps(d, spec, steps.length);
  const fills = showcase ? spec.layers.map(() => 1) : pours.map((st) => (open > st ? 1 : 0));
  const glowAt = showcase ? -1 : pours.findIndex((st) => st === open);
  const source = d.recipe ? t('rc_source_card') : d.community?.source ? t(d.community.source) : t('rc_source_community');
  const go2 = (i: number) => { setShowcase(false); setOpen(i); };
  const last = open === steps.length - 1;
  return (
    <main class="page recipe">
      <div class="recipe-body">
        <section class="glass recipe-stage" onClick={() => setShowcase(false)}>
          <Lab>{source}</Lab>
          <div class="title-row">
            <button class="round-ic glass" aria-label={t('rc_back')} onClick={(e) => { e.stopPropagation(); history.back(); }}><Icon name="Back" size={18} /></button>
            <h1 class="h title">{drinkName(d)}</h1>
            {d.mine ? <LinkAction label={t('my_edit')} onClick={() => go({ name: 'mine', id: d.id })} /> : null}
          </div>
          {showcase ? <div class="showcase"><i class="ring-left" style={{ '--d': `${SHOWCASE_MS}ms` } as any} /><span class="caption">{t('rc_showcase', left)}</span></div> : null}
          <div class="stage-glass"><DrinkGlass spec={spec} scale={2.6} fills={fills} glowAt={glowAt} pour={false} /></div>
        </section>
        <section class="recipe-steps">
          {canSingle ? (
            <div class="segmented">
              <button class={!isSingle ? 'on' : ''} onClick={() => setSingle('no')}>{t('rc_double')}</button>
              <button class={isSingle ? 'on' : ''} onClick={() => setSingle('yes')}>{t('rc_single')}</button>
            </div>
          ) : null}
          <ol class="rsteps">
            {steps.map((st, i) => i === open ? (
              <li class="glass step-card open" key={i}>
                <div class="step-head"><NumberDisc n={i + 1} open /><h2 class="h step-title">{st.title}</h2></div>
                <p class="detail"><Rich text={st.detail} /></p>
                {st.froth ? <StepEar kind="froth" active onDone={() => setOpen((o) => (o === i && !last ? o + 1 : o))} /> : null}
                {st.guide && base ? <Ghost icon="Play" label={t('rc_guide')} onClick={() => go({ name: 'brew', id: base.id, from: d.id })} /> : null}
                <BackNext backLabel={t('rc_back')} onBack={i > 0 ? () => go2(i - 1) : undefined}
                  next={last ? t('rc_done') : t('rc_next')} onNext={() => { if (last) { addMade(d.id); go({ name: 'home' }, true); } else go2(i + 1); }} />
              </li>
            ) : (
              <li class={`rstep ${i < open ? 'done' : ''}`} onClick={() => go2(i)}><NumberDisc n={i < open ? '✓' : i + 1} /><span>{st.title}</span></li>
            ))}
          </ol>
        </section>
      </div>
    </main>
  );
}
