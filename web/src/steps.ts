// Step lists, ported from BrewScreen.brewSteps and RecipeScreen.recipeSteps (same string keys).
import { t, num } from './i18n';
import { drinkById, type Drink, type Profile, M, drinkName, codes } from './machine';
import { cap, extraText, steps as mySteps } from './mine';

export interface Step { title: string; detail: string; guide?: boolean; froth?: boolean; grind?: boolean; tamp?: boolean }

const nameOf = (d: Drink) => drinkName(d);
const frothName = (f: string) => t(M.froths[f]);

/** The drink's name as the machine's ESPRESSO menu shows it on the display. */
function menuWord(d: Drink) {
  if (d.id.startsWith('ristretto_')) return t('menu_ristretto');
  if (d.id.startsWith('lungo_')) return t('menu_lungo');
  if (d.kind === 'americano') return t('menu_americano');
  if (d.kind === 'cold_pressed') return t('menu_cold_pressed');
  return t('menu_espresso');
}

export function brewSteps(d: Drink, strength: number, mine: number, rec: number | null, p: Profile): Step[] {
  const basket = d.basket ?? 'double';
  const glyph = '•'.repeat(strength);
  return [
    { title: t('step_basket_title', t(M.baskets[basket].name)), detail: t(p.integratedTamper ? 'step_basket_detail_pro' : 'step_basket_detail') },
    { title: t('step_grind_title', mine), detail: rec == null || rec === mine ? t('step_grind_detail', mine) : t('step_grind_detail_own', mine, rec), grind: true },
    { title: t('step_tamp_title'), detail: t(p.integratedTamper ? 'step_tamp_detail_pro' : basket === 'luxe' ? 'step_tamp_detail_quad' : 'step_tamp_detail'), tamp: true },
    { title: t('step_lock_title'), detail: t('step_lock_detail') },
    { title: t('step_select_title', menuWord(d)), detail: t('step_select_detail', menuWord(d)) },
    { title: t('step_brew_title'), detail: t('step_brew_detail', glyph) },
  ];
}

/** The espresso a recipe brews; the single variant swaps the double for the single. */
export function espressoBase(d: Drink): Drink | undefined {
  // A filter base (Vietnamese iced coffee, the cold-brew foams) has no espresso to scale: the recipe brews it itself.
  const id = d.recipe?.base?.startsWith('espresso') ? d.recipe.base : d.community?.base?.startsWith('filter_') ? undefined : d.community?.base;
  return drinkById(id);
}
export const baseMilk = (d: Drink) => d.recipe?.milkMl ?? d.community?.milkMl;

export function recipeSteps(d: Drink, base: Drink | undefined, milk: number | undefined, grind: number | null, temp: string, p: Profile): Step[] {
  const s = (a: string, b: string): Step => ({ title: t(a), detail: t(b) });
  const baseName = base ? nameOf(base).toLowerCase() : '';
  const basketStep = (): Step => ({
    title: t('rs_basket', t(M.baskets[base!.basket!].name).toLowerCase()),
    detail: t('rs_basket_detail_esp', baseName, num(base!.doseG ?? 0), num(Object.values(base!.outputMl ?? {})[0] ?? 0)),
  });
  const brewStep = (): Step => ({ title: t('rs_brew', baseName), detail: grind != null ? t('rs_brew_detail', String(grind)) : t('rs_brew_detail_nogrind'), guide: true });
  const jugStep = (m: number): Step =>
    m < p.jugMinMl ? { title: t('rs_jug_min'), detail: t('rs_jug_min_detail', m, p.jugMinMl) }
      : m > p.jugMaxMl ? { title: t('rs_jug_max'), detail: t(p.isMini ? 'rs_jug_max_detail_mini' : 'rs_jug_max_detail', m, p.jugMaxMl) }
        : { title: t('rs_jug', m), detail: t(p.isMini ? 'gs_froth_jug_detail_mini' : 'rs_jug_detail') };
  /** Filter coffee's basket: the Luxe basket on full-size models; on the Minis the double (and Luxe for 10–12 oz in the US). */
  const filterBasketStep = (): Step => (!p.isMini ? s('rs_filter_basket', 'rs_filter_basket_detail')
    : p.luxeBasket ? s('rs_filter_basket_size', 'rs_filter_basket_detail_mini_us')
      : { title: t('rs_basket', t(M.baskets.double.name).toLowerCase()), detail: t('rs_filter_basket_detail_mini_eu') });
  const manualStretch = (f: string): [string, string] =>
    f === 'steamed' ? ['gs_wand_stretch_steamed', 'gs_wand_stretch_steamed_detail']
      : f === 'thick' || f === 'extra_thick' ? ['gs_wand_stretch_thick', 'gs_wand_stretch_thick_detail']
        : ['gs_wand_stretch_thin', 'gs_wand_stretch_thin_detail'];
  const frothStep = (f: string): Step => {
    if (p.frothMode === 'manual') {
      const [tk, dk] = manualStretch(f);
      return { title: t(tk), detail: [t('gs_wand_purge_detail'), t(dk), t('gs_wand_heat_detail'), t('gs_wand_clean_detail')].join(' '), froth: false };
    }
    return { title: t('rs_froth', frothName(f)), detail: t(p.isMini ? 'rs_froth_detail_plus' : 'rs_froth_detail'), froth: true };
  };
  const pourStep = (m: number): Step => ({ title: t('rs_pour'), detail: m < p.jugMinMl ? t('rs_pour_part', m) : t('rs_pour_detail') });
  const brewOn = (key: string, detail: string): Step => ({ title: t(key, baseName), detail: t(detail), guide: true });
  const pourWith = (detail: string): Step => ({ title: t('rs_pour'), detail: t(detail) });
  /** Brew straight onto what is in the cup (a spread, sauce or syrup): the hot shot melts it. */
  const brewOver = (): Step => brewOn('cs_brew_over', 'cs_melt');

  const m = d.mine;
  if (m) {
    return mySteps(m).map((k): Step => {
      switch (k) {
        case 'CUP': return { title: t('my_s_cup'), detail: cap([...m.cup.map(extraText), ...(m.ice ? [t('my_s_ice')] : [])].join(' + ')) + '.' };
        case 'COLD_MILK_FIRST': case 'COLD_MILK': return { title: t('my_s_cold_milk', m.milk), detail: t('my_s_cold_milk_detail') };
        case 'BASKET': return { title: t('rs_basket', t(M.baskets[base!.basket!].name).toLowerCase()), detail: t('my_s_basket_detail', baseName) };
        case 'BREW': return brewStep();
        case 'JUG': return jugStep(m.milk);
        case 'FROTH': return p.frothMode === 'manual' ? frothStep(m.froth!)
          : { title: t('rs_froth', frothName(m.froth!)), detail: t(m.plant ? 'my_s_froth_plant' : 'my_s_froth_dairy'), froth: true };
        case 'POUR': return pourStep(m.milk);
        case 'FINISH': return { title: t('my_s_finish'), detail: cap(m.top.map(extraText).join(', ')) + '.' };
      }
    });
  }
  switch (d.id) {
    case 'recipe_flat_white': case 'recipe_cappuccino': case 'recipe_latte':
      return [basketStep(), brewStep(), jugStep(milk!), frothStep(d.froth!), pourStep(milk!)];
    case 'recipe_cafe_au_lait':
      return [filterBasketStep(), s('rs_filter_classic', 'rs_filter_classic_detail'), s('rs_aulait_jug', p.isMini ? 'rs_aulait_jug_detail_mini' : 'rs_aulait_jug_detail'), frothStep('steamed'), pourWith('rs_aulait_pour_detail')];
    case 'recipe_cold_brew_foam':
      return [filterBasketStep(), s('rs_coldbrew', 'rs_coldbrew_detail'), s('rs_cream_jug', 'rs_cream_jug_detail'), frothStep('cold_foam'), pourWith('rs_foam_top')];
    case 'recipe_hot_cocoa':
      return [s('rs_cocoa_cup', 'rs_cocoa_cup_detail'), { title: t('rs_jug', 150), detail: t('rs_jug_detail') }, frothStep('thick'), pourWith('rs_cocoa_pour')];
    case 'cr_cortado':
      return [basketStep(), brewStep(), jugStep(milk!), frothStep('thin'), { title: t('rs_pour'), detail: t('cs_cortado_pour', milk!) }];
    case 'cr_marocchino':
      return [s('cs_maro_glass', 'cs_maro_glass_detail'), basketStep(), brewOn('cs_brew_into', 'cs_maro_brew_detail'), jugStep(milk!), frothStep('thin'), { title: t('cs_maro_pour'), detail: t('cs_maro_pour_detail', milk!) }];
    case 'cr_mocha':
      return [s('cs_mocha_cup', 'cs_mocha_cup_detail'), basketStep(), brewOn('cs_brew_on_chocolate', 'cs_stir_smooth'), jugStep(milk!), frothStep('thin'), pourStep(milk!)];
    case 'cr_honey_cinnamon':
      return [s('cs_honey_cup', 'cs_honey_cup_detail'), basketStep(), brewOn('cs_brew_on_honey', 'cs_honey_brew_detail'), jugStep(milk!), frothStep('thin'), s('cs_honey_pour', 'cs_honey_pour_detail')];
    case 'cr_caramel_macchiato':
      return [s('cs_cm_glass', 'cs_cm_glass_detail'), basketStep(), jugStep(milk!), brewOn('cs_brew_aside', 'cs_cm_brew_detail'), frothStep('thin'), s('cs_cm_milk', 'cs_cm_milk_detail'), s('cs_cm_top', 'cs_cm_top_detail')];
    case 'cr_affogato':
      return [s('cs_aff_cup', 'cs_aff_cup_detail'), basketStep(), brewOn('cs_brew_aside', 'cs_aff_brew_detail'), s('cs_aff_pour', 'cs_aff_pour_detail')];
    case 'cr_shakerato':
      return [s('cs_shk_sugar', 'cs_shk_sugar_detail'), basketStep(), brewOn('cs_brew_on_sugar', 'cs_strong_stir'), s('cs_shk_shake', 'cs_shk_shake_detail'), s('cs_shk_pour', 'cs_shk_pour_detail')];
    case 'cr_freddo_cappuccino':
      return [basketStep(), brewOn('cs_brew_on_sugar', 'cs_freddo_brew_detail'), jugStep(milk!), frothStep('cold_foam'), s('cs_freddo_glass', 'cs_freddo_glass_detail')];
    case 'cr_spanish_latte':
      return [s('cs_sp_glass', 'cs_sp_glass_detail'), basketStep(), brewOn('cs_brew_on_condensed', 'cs_strong_stir'), { title: t('cs_ice_milk', milk ?? 170), detail: t('cs_sp_milk_detail') }];
    case 'cr_oatmeal_cookie':
      return [s('cs_oat_glass', 'cs_oat_glass_detail'), basketStep(), { title: t('cs_oat_brew'), detail: t('cs_oat_brew_detail'), guide: true }, { title: t('cs_oat_milk', milk ?? 240), detail: t('cs_oat_milk_detail') }];
    case 'cr_espresso_tonic':
      return [s('cs_tonic_glass', 'cs_tonic_glass_detail'), basketStep(), brewOn('cs_brew_aside', 'cs_tonic_brew_detail'), s('cs_tonic_pour', 'cs_tonic_pour_detail')];
    case 'cr_dirty_chai':
      return [{ title: t('cs_chai_glass'), detail: t('cs_chai_glass_detail', milk ?? 150) }, basketStep(), brewOn('cs_brew_aside', 'cs_chai_brew_detail'), s('cs_chai_pour', 'cs_chai_pour_detail')];
    case 'cr_london_fog':
      return [s('cs_fog_tea', 'cs_fog_tea_detail'), s('cs_fog_vanilla', 'cs_fog_vanilla_detail'), jugStep(milk ?? 120), frothStep('thin'), pourWith('cs_fog_pour')];
    case 'cr_matcha_cloud':
      return [s('cs_cloud_jug', 'cs_cloud_jug_detail'), frothStep('cold_foam'), s('cs_cloud_glass', 'cs_cloud_glass_detail'), pourWith('cs_cloud_pour')];
    case 'cr_matcha_hot':
      return [s('cs_hot_jug', 'cs_hot_jug_detail'), frothStep('steamed'), pourWith('cs_hot_pour')];
    case 'cr_matcha_iced':
      return [s('cs_iced_paste', 'cs_iced_paste_detail'), s('cs_iced_milk', 'cs_iced_milk_detail'), s('cs_iced_foam', 'cs_iced_foam_detail')];
    case 'cr_brown_sugar':
      return [s('cs_bs_glass', 'cs_bs_glass_detail'), basketStep(), brewOn('cs_bs_brew', 'cs_bs_brew_detail'), { title: t('cs_bs_milk', milk ?? 165), detail: t('cs_bs_milk_detail') }];
    case 'cr_sweet_cream':
      return [s('cs_sc_jug', 'cs_sc_jug_detail'), frothStep('cold_foam'), pourWith('cs_on_top'), s('cs_sc_clean', 'cs_sc_clean_detail')];
    case 'cr_ice_cubes':
      return [filterBasketStep(), s('cs_ice_brew', 'cs_ice_brew_detail'), s('cs_ice_tray', 'cs_ice_tray_detail')];
    // ----- second batch (2026-12-21): flavourings in the cup (or folded into the foam after), only milk/cream in the jug -----
    case 'cr_cookie_butter':
      return [s('cs_cb_cup', 'cs_cb_cup_detail'), basketStep(), brewOver(), jugStep(milk!), frothStep('thin'), s('cs_cb_pour', 'cs_cb_pour_detail')];
    case 'cr_white_mocha':
      return [s('cs_wm_cup', 'cs_wm_cup_detail'), basketStep(), brewOn('cs_brew_on_chocolate', 'cs_stir_smooth'), jugStep(milk!), frothStep('thin'), pourStep(milk!)];
    case 'cr_pistachio_latte':
      return [s('cs_pi_cup', 'cs_pi_cup_detail'), basketStep(), brewOver(), { title: t('cs_ice_milk', milk ?? 180), detail: t('cs_pi_milk_detail') }, s('cs_pi_top', 'cs_pi_top_detail')];
    case 'cr_dirty_matcha':
      return [s('cs_dm_paste', 'cs_dm_paste_detail'), { title: t('cs_ice_milk', milk ?? 170), detail: t('cs_dm_milk_detail') }, basketStep(), brewOn('cs_brew_aside', 'cs_dm_brew_detail'), s('cs_dm_pour', 'cs_dm_pour_detail')];
    case 'cr_proffee':
      return [s('cs_pf_glass', 'cs_pf_glass_detail'), basketStep(), brewOn('cs_brew_aside', 'cs_pf_brew_detail'), s('cs_pf_pour', 'cs_pf_pour_detail')];
    case 'cr_espresso_martini':
      return [basketStep(), brewOn('cs_brew_aside', 'cs_em_brew_detail'), s('cs_em_shaker', 'cs_em_shaker_detail'), s('cs_em_shake', 'cs_em_shake_detail'), s('cs_em_strain', 'cs_em_strain_detail')];
    case 'cr_maple_latte':
      return [s('cs_mp_cup', 'cs_mp_cup_detail'), basketStep(), brewOver(), jugStep(milk!), frothStep('thin'), pourStep(milk!)];
    case 'cr_cheesecake_foam':
      return [s('cs_ck_glass', 'cs_ck_glass_detail'), basketStep(), brewOn('cs_brew_aside', 'cs_ck_brew_detail'), s('cs_ck_jug', 'cs_ck_jug_detail'), frothStep('cold_foam'), s('cs_ck_mix', 'cs_ck_mix_detail'), s('cs_spoon_top', 'cs_ck_top_detail')];
    case 'cr_vietnamese_iced':
      return [filterBasketStep(), s('cs_vn_glass', 'cs_vn_glass_detail'), s('cs_vn_brew', 'cs_vn_brew_detail'), s('cs_vn_stir', 'cs_vn_stir_detail')];
    case 'cr_salted_caramel_cold':
      return [filterBasketStep(), s('cs_sco_glass', 'cs_sco_glass_detail'), s('cs_sco_brew', 'cs_sco_brew_detail'), s('rs_cream_jug', 'rs_cream_jug_detail'), frothStep('cold_foam'), s('cs_sco_top', 'cs_sco_top_detail')];
    case 'cr_pumpkin_cream':
      return [filterBasketStep(), s('cs_ice_vanilla', 'cs_pk_glass_detail'), s('rs_coldbrew', 'rs_coldbrew_detail'), s('rs_cream_jug', 'rs_cream_jug_detail'), frothStep('cold_foam'), s('cs_pk_mix', 'cs_pk_mix_detail'), s('cs_spoon_top', 'cs_pk_top_detail')];
    case 'cr_vanilla_sweet_cold_brew':
      return [filterBasketStep(), s('cs_ice_vanilla', 'cs_vs_glass_detail'), s('rs_coldbrew', 'rs_coldbrew_detail'), s('rs_cream_jug', 'rs_cream_jug_detail'), frothStep('cold_foam'), s('cs_vs_top', 'cs_vs_top_detail')];
    case 'cr_lavender_oat':
      return [s('cs_lv_cup', 'cs_lv_cup_detail'), basketStep(), brewOver(), jugStep(milk!), frothStep('thin'), pourStep(milk!)];
    case 'cr_cinnamon_dolce':
      return [s('cs_cd_cup', 'cs_cd_cup_detail'), basketStep(), brewOver(), jugStep(milk!), frothStep('thin'), s('cs_honey_pour', 'cs_cd_pour_detail')];
    case 'cr_iced_mocha':
      return [s('cs_im_glass', 'cs_im_glass_detail'), basketStep(), brewOn('cs_brew_on_chocolate', 'cs_stir_smooth'), { title: t('cs_ice_milk', milk ?? 180), detail: t('cs_im_milk_detail') }];
    case 'cr_flat_white_cafe':
      return [basketStep(), { title: t('rs_brew', baseName), detail: t('cs_fw_brew_detail', grind != null ? String(grind) : 'RECOMMENDED'), guide: true }, jugStep(milk!), frothStep('thin'), s('cs_fw_pour', 'cs_fw_pour_detail')];
    case 'cr_irish_cream':
      return [s('cs_ir_cup', 'cs_ir_cup_detail'), basketStep(), brewOver(), jugStep(milk!), frothStep('thin'), pourStep(milk!)];
  }
  switch (d.kind) {
    case 'filter': {
      const minK = p.filterSizes[0] ?? 'S';
      const maxK = p.filterSizes[p.filterSizes.length - 1] ?? 'XL';
      // The Mini guides name sizes by volume only (175 / 235 ml), not by the full-size S…XL letters.
      const label = (k: string) => (p.isMini ? `${M.filterSizesMl[k]} ml` : `${k} (${M.filterSizesMl[k]} ml)`);
      const minLabel = label(minK);
      const maxLabel = label(maxK);
      const out = [
        filterBasketStep(),
        { title: t('gs_filter_size'), detail: t('gs_filter_size_detail_range', nameOf(d), minLabel, maxLabel) },
        s('gs_filter_strength', 'gs_filter_strength_detail'),
        s('gs_filter_grind', 'gs_filter_grind_detail'),
        s('gs_filter_tamp', p.isMini ? 'gs_filter_tamp_detail_mini' : 'gs_filter_tamp_detail'),
      ];
      if (!d.tempControl) out.push(s('gs_ice', 'gs_ice_detail'));
      out.push({ title: t('gs_filter_brew'), detail: d.tempControl ? codes(p, t('gs_filter_brew_detail_temp', temp)) : t('gs_filter_brew_detail') });
      return out;
    }
    case 'froth':
      if (p.frothMode === 'manual') {
        const [tk, dk] = manualStretch(d.froth!);
        return [
          s('gs_froth_jug', 'gs_froth_jug_detail_mini'),
          s('gs_wand_purge', 'gs_wand_purge_detail'),
          s(tk, dk),
          s('gs_wand_heat', 'gs_wand_heat_detail'),
          s('gs_wand_clean', 'gs_wand_clean_detail'),
        ];
      }
      // Mini Plus: no whisk, FROTH button, froth temperature on _h06.
      return [s('gs_froth_jug', p.isMini ? 'gs_froth_jug_detail_mini' : 'gs_froth_jug_detail'), { title: t('gs_froth_type'), detail: t('gs_froth_type_detail', frothName(d.froth!)) },
        { title: t(p.isMini ? 'gs_froth_go_plus' : 'gs_froth_go'), detail: t(d.froth === 'cold_foam' ? 'gs_froth_go_cold' : p.isMini ? 'gs_froth_go_detail_plus' : 'gs_froth_go_detail'), froth: true }];
    case 'hot_water':
      return [s('gs_hw_cup', 'gs_hw_cup_detail'), s('gs_hw_temp', 'gs_hw_temp_detail'), s('gs_hw_go', 'gs_hw_go_detail')];
  }
  return [];
}
