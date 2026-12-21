// SVG port of Vetrina.kt's DrinkGlass / StagedGlass and glassOf / recipeGlass: same vessels, sizes and layers.
import { drinkById, type Drink } from './machine';
import { hasMilk, layers as myLayers, type MyDrink } from './mine';

const L = {
  coffee: '#3E2416', crema: '#C98A4B', americano: '#6A4129', filter: '#4A3220', coldBrew: '#2E1E14', milk: '#E6D8C2',
  foam: '#F7F2EA', matcha: '#8DB36B', ice: 'rgba(185,198,206,.55)', water: 'rgba(185,211,224,.55)', cocoa: '#5A3424',
  syrup: '#9A6638', tea: '#8A4E24', chai: '#B07A4C', condensed: '#EBDDBF', gelato: '#F3E9D2',
  pistachio: '#A8B86A', lavender: '#B7A2CC', pumpkin: '#E0A86A',
};
type Vessel = 'cup' | 'mug' | 'tall' | 'tumbler';
export interface Layer { f: number; color: string; ice?: boolean; label?: string }
export type Topping = 'cream' | 'drizzle' | 'cocoa' | 'cinnamon' | 'shavings' | 'nuts';
export interface GlassSpec { vessel: Vessel; w: number; h: number; layers: Layer[]; hot: boolean; toppings?: Topping[] }
const g = (vessel: Vessel, w: number, h: number, layers: Layer[], hot = true): GlassSpec => ({ vessel, w, h, layers, hot });
const l = (f: number, color: string, ice = false, label?: string): Layer => ({ f, color, ice, label });
const top = (spec: GlassSpec, ...toppings: Topping[]): GlassSpec => ({ ...spec, toppings });

function recipeGlass(id: string): GlassSpec {
  switch (id) {
    case 'recipe_cappuccino': return g('cup', 64, 50, [l(.30, L.coffee), l(.26, L.milk), l(.30, L.foam)]);
    case 'recipe_latte': return g('tall', 46, 74, [l(.18, L.coffee), l(.60, L.milk), l(.10, L.foam)]);
    case 'recipe_cafe_au_lait': return g('mug', 52, 60, [l(.42, L.filter), l(.40, L.milk)]);
    case 'recipe_cold_brew_foam': return g('tumbler', 48, 70, [l(.56, L.coldBrew, true), l(.26, L.foam)], false);
    case 'recipe_hot_cocoa': return g('mug', 52, 60, [l(.58, L.cocoa), l(.22, L.foam)]);
    case 'cr_matcha_cloud': return g('tumbler', 48, 70, [l(.52, L.ice, true), l(.30, L.matcha)], false);
    case 'cr_matcha_hot': return g('mug', 52, 60, [l(.68, L.matcha), l(.12, L.foam)]);
    case 'cr_matcha_iced': return g('tumbler', 48, 70, [l(.16, L.matcha), l(.48, L.milk, true), l(.16, L.foam)], false);
    case 'cr_brown_sugar': return g('tumbler', 48, 70, [l(.10, L.syrup), l(.46, L.milk, true), l(.24, L.coffee)], false);
    case 'cr_sweet_cream': return g('tumbler', 48, 70, [l(.56, L.coldBrew, true), l(.26, L.foam)], false);
    case 'cr_cortado': return g('tumbler', 46, 46, [l(.40, L.coffee), l(.30, L.milk), l(.10, L.foam)]);
    case 'cr_marocchino': return g('tumbler', 44, 48, [l(.08, L.cocoa), l(.34, L.coffee), l(.20, L.milk), l(.18, L.foam)]);
    case 'cr_mocha': return g('mug', 52, 60, [l(.16, L.cocoa, false, 'rc_l_chocolate'), l(.20, L.coffee), l(.36, L.milk), l(.10, L.foam)]);
    case 'cr_honey_cinnamon': return g('tall', 46, 72, [l(.08, L.syrup, false, 'rc_l_honey'), l(.18, L.coffee), l(.50, L.milk), l(.10, L.foam)]);
    case 'cr_caramel_macchiato': return g('tall', 46, 74, [l(.08, L.syrup, false, 'rc_l_vanilla'), l(.46, L.milk), l(.14, L.coffee), l(.12, L.foam)]);
    case 'cr_affogato': return g('cup', 62, 46, [l(.42, L.gelato, false, 'rc_l_gelato'), l(.28, L.coffee)]);
    case 'cr_shakerato': return g('tumbler', 46, 58, [l(.50, L.coffee), l(.20, L.crema, false, 'rc_l_foam')], false);
    case 'cr_freddo_cappuccino': return g('tumbler', 48, 70, [l(.42, L.coffee, true), l(.34, L.foam)], false);
    case 'cr_spanish_latte': return g('tumbler', 48, 70, [l(.10, L.condensed, false, 'rc_l_condensed'), l(.22, L.coffee), l(.46, L.milk, true)], false);
    case 'cr_oatmeal_cookie': return g('tumbler', 48, 70, [l(.08, L.syrup, false, 'rc_l_vanilla'), l(.22, L.coffee, true), l(.50, L.milk, false, 'rc_l_oat')], false);
    case 'cr_espresso_tonic': return g('tumbler', 48, 70, [l(.54, L.water, true, 'rc_l_tonic'), l(.24, L.coffee)], false);
    case 'cr_dirty_chai': return g('tumbler', 48, 70, [l(.22, L.chai, false, 'rc_l_chai'), l(.38, L.milk, true), l(.18, L.coffee)], false);
    case 'cr_london_fog': return g('mug', 52, 60, [l(.40, L.tea, false, 'rc_l_tea'), l(.28, L.milk), l(.12, L.foam)]);
    case 'cr_ice_cubes': return g('tumbler', 48, 62, [l(.66, L.coffee, true)], false);
    case 'cr_cookie_butter': return g('tall', 46, 74, [l(.10, L.syrup, false, 'rc_l_cookie_butter'), l(.18, L.coffee), l(.48, L.milk), l(.12, L.foam)]);
    case 'cr_white_mocha': return g('tall', 46, 74, [l(.12, L.condensed, false, 'rc_l_white_choc'), l(.18, L.coffee), l(.46, L.milk), l(.12, L.foam)]);
    case 'cr_pistachio_latte': return top(g('tumbler', 48, 70, [l(.12, L.pistachio, false, 'rc_l_pistachio'), l(.20, L.coffee), l(.46, L.milk, true)], false), 'nuts');
    case 'cr_dirty_matcha': return g('tumbler', 48, 70, [l(.18, L.matcha), l(.40, L.milk, true), l(.20, L.coffee)], false);
    case 'cr_proffee': return g('tumbler', 48, 70, [l(.54, L.milk, true, 'rc_l_protein'), l(.24, L.coffee)], false);
    case 'cr_espresso_martini': return g('tumbler', 46, 58, [l(.56, L.coffee), l(.20, L.crema, false, 'rc_l_foam')], false);
    case 'cr_maple_latte': return g('tall', 46, 72, [l(.08, L.syrup, false, 'rc_l_maple'), l(.18, L.coffee), l(.50, L.milk), l(.10, L.foam)]);
    case 'cr_cheesecake_foam': return g('tumbler', 48, 72, [l(.08, L.syrup, false, 'rc_l_vanilla'), l(.38, L.milk, true, 'rc_l_oat'), l(.16, L.coffee), l(.24, L.gelato, false, 'rc_l_cheesecake')], false);
    case 'cr_vietnamese_iced': return g('tumbler', 48, 70, [l(.14, L.condensed, false, 'rc_l_condensed'), l(.62, L.coldBrew, true)], false);
    case 'cr_salted_caramel_cold': return top(g('tumbler', 48, 72, [l(.06, L.syrup, false, 'rc_l_caramel'), l(.52, L.filter, true), l(.24, L.foam)], false), 'drizzle');
    case 'cr_pumpkin_cream': return top(g('tumbler', 48, 72, [l(.06, L.syrup, false, 'rc_l_vanilla'), l(.52, L.coldBrew, true), l(.24, L.pumpkin, false, 'rc_l_pumpkin')], false), 'cinnamon');
    case 'cr_vanilla_sweet_cold_brew': return g('tumbler', 48, 72, [l(.06, L.syrup, false, 'rc_l_vanilla'), l(.52, L.coldBrew, true), l(.24, L.foam)], false);
    case 'cr_lavender_oat': return g('tall', 46, 72, [l(.08, L.lavender, false, 'rc_l_lavender'), l(.18, L.coffee), l(.50, L.milk, false, 'rc_l_oat'), l(.10, L.foam)]);
    case 'cr_cinnamon_dolce': return top(g('tall', 46, 72, [l(.08, L.syrup, false, 'rc_l_cinnamon'), l(.18, L.coffee), l(.48, L.milk), l(.12, L.foam)]), 'cinnamon');
    case 'cr_iced_mocha': return g('tumbler', 48, 70, [l(.14, L.cocoa, false, 'rc_l_chocolate'), l(.20, L.coffee), l(.46, L.milk, true)], false);
    case 'cr_flat_white_cafe': return g('cup', 60, 46, [l(.34, L.coffee), l(.36, L.milk), l(.08, L.foam)]);
    case 'cr_irish_cream': return g('mug', 52, 60, [l(.10, L.condensed, false, 'rc_l_irish'), l(.18, L.coffee), l(.44, L.milk), l(.12, L.foam)]);
    default: return g('tall', 46, 70, [l(.28, L.coffee), l(.48, L.milk), l(.10, L.foam)]);
  }
}

/**
 * The glass of one of the owner's drinks, from its parts (myGlass in Vetrina.kt): the vessel from ice and milk, each
 * band's height from its volume (coffee from the machine's preset, the milk typed, a splash for what goes in the cup).
 */
export function myGlass(m: MyDrink): GlassSpec {
  const base = drinkById(m.base);
  const coffeeMl = base?.outputMl ? Object.values(base.outputMl)[0] : 40;
  const foamShare = ({ steamed: .10, thin: .22, thick: .36, extra_thick: .50, cold_foam: .45 } as Record<string, number>)[m.froth ?? ''] ?? 0;
  const kinds = myLayers(m);
  const vol = kinds.map((k) => (k === 'CUP' ? 14 : k === 'COFFEE' ? coffeeMl : k === 'MILK' ? m.milk * (1 - foamShare) : m.milk * foamShare * 1.6));
  const total = Math.max(1, vol.reduce((a, b) => a + b, 0));
  const americano = base?.kind === 'americano';
  const ls = kinds.map((k, i) => {
    const f = Math.max(.07, (vol[i] / total) * .80);
    return k === 'CUP' ? l(f, L.syrup) : k === 'COFFEE' ? l(f, americano ? L.americano : L.coffee, m.ice && !hasMilk(m))
      : k === 'MILK' ? l(f, L.milk, m.ice) : l(f, L.foam);
  });
  // Cold milk poured as it is cools the drink: no steam, as with ice or cold foam.
  const hot = !m.ice && m.froth !== 'cold_foam' && !(hasMilk(m) && m.froth == null);
  const TOP: Record<string, Topping> = { WHIPPED_CREAM: 'cream', CARAMEL_DRIZZLE: 'drizzle', COCOA: 'cocoa', CINNAMON: 'cinnamon', CHOCOLATE_SHAVINGS: 'shavings', PISTACHIOS: 'nuts' };
  const toppings = m.top.map((e) => TOP[e.k]).filter(Boolean);
  const out = m.ice ? g('tumbler', 48, 70, ls, false) : m.milk >= 150 ? g('tall', 46, 74, ls, hot) : hasMilk(m) ? g('cup', 62, 50, ls, hot)
    : americano ? g('mug', 50, 60, ls) : g('cup', 56, 42, ls);
  return { ...out, toppings };
}

export function glassOf(d: Drink): GlassSpec {
  if (d.mine) return myGlass(d.mine);
  const dose = d.doseG ?? 0;
  switch (d.kind) {
    case 'espresso': {
      const fill = d.id.startsWith('ristretto_') ? -0.1 : d.id.startsWith('lungo_') ? 0.1 : 0;
      if (dose <= 9) return g('cup', 54, 40, [l(.42 + fill, L.coffee), l(.16, L.crema)]);
      if (dose <= 18) return g('cup', 60, 44, [l(.52 + fill, L.coffee), l(.16, L.crema)]);
      return g('cup', 68, 48, [l(.62 + fill, L.coffee), l(.16, L.crema)]);
    }
    case 'americano':
      if (d.basket === 'single') return g('mug', 42, 52, [l(.68, L.americano), l(.08, L.crema)]);
      if (d.basket === 'double') return g('mug', 46, 56, [l(.72, L.americano), l(.08, L.crema)]);
      return g('mug', 52, 60, [l(.78, L.americano), l(.08, L.crema)]);
    case 'cold_pressed':
      return g('tumbler', dose <= 18 ? 44 : 50, dose <= 18 ? 56 : 62, [l(.56, L.coffee, true), l(.12, L.crema)], false);
    case 'filter':
      return d.tempControl ? g('mug', 50, 60, [l(.80, L.filter)]) : g('tumbler', 48, 64, [l(.74, L.coldBrew, true)], false);
    case 'hot_water': return g('mug', 50, 60, [l(.78, L.water)]);
    case 'froth':
      switch (d.id) {
        case 'froth_steamed': return g('tall', 46, 66, [l(.70, L.milk), l(.08, L.foam)]);
        case 'froth_thin': return g('tall', 46, 66, [l(.58, L.milk), l(.20, L.foam)]);
        case 'froth_extra_thick': return g('tall', 46, 66, [l(.30, L.milk), l(.50, L.foam)]);
        case 'froth_cold': return g('tall', 46, 66, [l(.44, L.milk), l(.36, L.foam)], false);
        default: return g('tall', 46, 66, [l(.44, L.milk), l(.36, L.foam)]);
      }
  }
  return recipeGlass(d.id);
}

const radius = (s: GlassSpec) => s.w * ({ cup: .40, mug: .26, tall: .22, tumbler: .14 }[s.vessel]);
const taper = (s: GlassSpec) => ({ tall: .12, tumbler: .08, cup: 0, mug: 0 }[s.vessel]);
const hasHandle = (s: GlassSpec) => s.vessel === 'cup' || s.vessel === 'mug';
let uid = 0;

/**
 * A lit glass with its layers, pouring in once; hot drinks steam; an amber glow on the floor.
 * [fills] (0..1 per layer) makes it the recipe's staged glass: what is still to pour is a faint block, [glowAt] glows.
 */
export function DrinkGlass({ spec, scale = 1, fills, glowAt = -1, pour = true, steam }: { spec: GlassSpec; scale?: number; fills?: number[]; glowAt?: number; pour?: boolean; steam?: boolean }) {
  const id = `g${uid++}`;
  const { w, h } = spec;
  const r = radius(spec);
  const ins = (w * taper(spec)) / 2;
  const handle = hasHandle(spec);
  const outerW = handle ? w * 1.26 : w;
  const pad = 22; // room for steam above and glow below
  const body = `M0 0 L${ins} ${h - r} Q${ins} ${h} ${ins + r} ${h} L${w - ins - r} ${h} Q${w - ins} ${h} ${w - ins} ${h - r} L${w} 0 Z`;
  const rim = `M0 0 L${ins} ${h - r} Q${ins} ${h} ${ins + r} ${h} L${w - ins - r} ${h} Q${w - ins} ${h} ${w - ins} ${h - r} L${w} 0`;
  let y = h;
  const bands: preact.JSX.Element[] = [];
  const pending: preact.JSX.Element[] = [];
  spec.layers.forEach((ly, i) => {
    const part = ly.f * (fills ? Math.max(0, Math.min(1, fills[i])) : 1);
    const lh = h * part;
    if (lh > 0) {
      bands.push(<rect key={`b${i}`} x={0} y={y - lh} width={w} height={lh} fill={ly.color} class={pour && !fills ? 'pour' : 'fill'} style={{ animationDelay: `${i * 0.35}s` }} />);
      if (ly.ice) for (let k = 0; k < Math.min(4, Math.floor(lh / 9)); k++) {
        bands.push(<rect key={`i${i}${k}`} x={w * (k % 2 ? .52 : .2)} y={y - lh + 3 + k * 9} width={w * .26} height={7} rx={1.5} fill="rgba(255,255,255,.28)" stroke="rgba(255,255,255,.45)" stroke-width={.6} />);
      }
      y -= lh;
    }
  });
  if (fills) {
    let dy = y;
    spec.layers.forEach((ly, i) => {
      const left = ly.f * (1 - Math.max(0, Math.min(1, fills[i])));
      if (left * h < 2) return;
      const lh = h * left;
      pending.push(<rect key={`p${i}`} x={0} y={dy - lh} width={w} height={lh} fill="var(--mute)" opacity={i === glowAt ? undefined : .1} class={i === glowAt ? 'breathe-fill' : ''} />);
      pending.push(<line key={`pl${i}`} x1={0} x2={w} y1={dy - lh} y2={dy - lh} stroke="var(--mute)" stroke-opacity={.25} stroke-width={.6} />);
      dy -= lh;
    });
  }
  const hot = steam ?? spec.hot;
  const full = !fills || fills.every((f) => f >= 1);
  const tops = full && spec.toppings?.length ? toppings(spec.toppings, w, y, h) : null;
  return (
    <svg class="glass-svg" width={outerW * scale} height={(h + pad * 1.6) * scale} viewBox={`0 ${-pad} ${outerW} ${h + pad * 1.6}`} aria-hidden="true">
      <defs>
        <clipPath id={`${id}c`}><path d={body} /></clipPath>
        <clipPath id={`${id}t`}><rect x={-2} y={-pad} width={w + 4} height={h + pad} /></clipPath>
        <linearGradient id={`${id}v`} x1="0" x2="1"><stop offset="0" stop-color="#000" stop-opacity=".22" /><stop offset=".28" stop-opacity="0" /><stop offset=".72" stop-opacity="0" /><stop offset="1" stop-color="#000" stop-opacity=".26" /></linearGradient>
        <linearGradient id={`${id}h`} x1="0" x2="0" y1="0" y2="1"><stop offset="0" stop-color="#fff" stop-opacity=".45" /><stop offset="1" stop-color="#fff" stop-opacity="0" /></linearGradient>
        <radialGradient id={`${id}f`}><stop offset="0" stop-color="#E8B26A" stop-opacity=".5" /><stop offset=".5" stop-color="#E8B26A" stop-opacity=".18" /><stop offset="1" stop-color="#E8B26A" stop-opacity="0" /></radialGradient>
      </defs>
      <ellipse cx={w / 2} cy={h + 1} rx={w * .95} ry={9} fill={`url(#${id}f)`} />
      <g clip-path={`url(#${id}c)`}>
        <rect x={0} y={0} width={w} height={h} fill="rgba(255,255,255,.05)" />
        {bands}
        {pending}
        {y < h ? <line x1={0} x2={w} y1={y + .75} y2={y + .75} stroke="rgba(255,255,255,.35)" stroke-width={1.2} /> : null}
        <rect x={0} y={0} width={w} height={h} fill={`url(#${id}v)`} />
        <rect x={w * .16} y={h * .08} width={4.5} height={h * .78} rx={3} fill={`url(#${id}h)`} />
      </g>
      {tops ? <g clip-path={`url(#${id}t)`}>{tops}</g> : null}
      <path d={rim} fill="none" stroke="var(--edge)" stroke-width={2} stroke-linejoin="round" />
      {handle ? <path d={`M${w - 1} ${h * .22} C${w + w * .3} ${h * .18} ${w + w * .3} ${h * .72} ${w - ins - 2} ${h * .74}`} fill="none" stroke="var(--edge)" stroke-width={2.4} stroke-linecap="round" /> : null}
      {hot && (!fills || fills.some((f) => f > 0)) ? (
        <g class="steam">
          <path d={`M${w * .38} -2 q -5 -9 0 -16 q 5 -7 0 -16`} />
          <path d={`M${w * .6} -2 q 5 -9 0 -16 q -5 -7 0 -16`} />
        </g>
      ) : null}
    </svg>
  );
}

/** The toppings on the surface at [surface]: cream as a dome, the rest scattered along it (on the cream if any). */
function toppings(tops: Topping[], w: number, surface: number, h: number) {
  const out: preact.JSX.Element[] = [];
  const ch = tops.includes('cream') ? Math.min(h * .22, surface * .92) : 0;
  const at = (fx: number) => { const u = 2 * fx - 1; return surface - ch * (1 - u * u * u * u); };
  if (ch > 0) {
    let d = `M0 ${surface + 1}`;
    for (let i = 0; i <= 24; i++) d += ` L${w * i / 24} ${at(i / 24)}`;
    d += ` L${w} ${surface + 1} Z`;
    out.push(<defs><linearGradient id="creamg" x1="0" x2="0" y1="0" y2="1"><stop offset="0" stop-color="#FFFBF5" /><stop offset="1" stop-color="#EFE6D8" /></linearGradient></defs>);
    out.push(<path d={d} fill="url(#creamg)" />);
    for (const k of [1, 2]) {
      const inset = w * (.08 + .13 * k), yy = surface - ch * (.30 + .28 * k);
      out.push(<path d={`M${inset} ${yy + ch * .22} Q${w / 2} ${yy - ch * .06} ${w - inset} ${yy + ch * .22}`} fill="none" stroke="#D6C8B2" stroke-width={1.1} stroke-linecap="round" />);
    }
  }
  // Scattered spots: x spread by the golden ratio, depth by another sequence, the same on every draw.
  const spots = (n: number, from: number, to: number, depth: number, seed = 0) => Array.from({ length: n }, (_, i) => {
    const fx = from + (to - from) * ((.13 + seed + i * .618034) % 1);
    const fy = (.29 + seed + i * .414214) % 1;
    return [w * fx, at(fx) + (fy * depth - .8)] as const;
  });
  tops.forEach((tp, ti) => {
    if (tp === 'drizzle') for (const pass of [0, 1]) {
      let d = '';
      for (let i = 0; i <= 28; i++) {
        const fx = .08 + .84 * i / 28;
        const wave = Math.sin(fx * 13 + pass * 2.1);
        d += `${i ? ' L' : 'M'}${w * fx} ${at(fx) + 1.2 + wave * 1.6 + pass * .8}`;
      }
      out.push(<path d={d} fill="none" stroke="#B8732E" stroke-opacity={.92} stroke-width={1.3} stroke-linecap="round" stroke-linejoin="round" />);
    } else if (tp === 'cocoa' || tp === 'cinnamon') {
      const col = tp === 'cocoa' ? '#4A2A1C' : '#9A5A2E';
      spots(46, .06, .94, 4.2).forEach(([x, y], i) => out.push(<circle cx={x} cy={y} r={.45 + .35 * ((i * .61) % 1)} fill={col} fill-opacity={.55 + .4 * ((i * .37) % 1)} />));
    } else if (tp === 'shavings') {
      spots(14, .10, .90, 4, .2).forEach(([x, y], i) => {
        const len = 2.2 + 2.4 * ((i * .53) % 1);
        out.push(<rect x={x - len / 2} y={y - .6} width={len} height={1.2} rx={.6} fill="#3A2014" transform={`rotate(${-40 + 80 * ((i * .71) % 1)} ${x} ${y})`} />);
      });
    } else if (tp === 'nuts') {
      spots(12, .10, .90, 3.6, .4).forEach(([x, y], i) => out.push(<ellipse cx={x} cy={y} rx={1.4} ry={.9} fill={i % 3 === 0 ? '#6E8F3E' : '#9DBB64'} transform={`rotate(${-30 + 60 * ((i * .43) % 1)} ${x} ${y})`} />));
    }
    void ti;
  });
  return out;
}
