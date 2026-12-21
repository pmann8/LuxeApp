// The web's recipe glasses and steps against the phone's (machine.json carries the phone's layer count and pour steps).
import { describe, expect, it } from 'vitest';
import { glassOf } from './glass';
import { M, drinkById, profileOf } from './machine';
import { baseMilk, espressoBase, recipeSteps } from './steps';
import { t } from './i18n';

const recipes = M.drinks.filter((d) => d.category === 'recipes' || d.category === 'community');

describe('recipes match the phone', () => {
  it('every recipe glass has the phone\'s layers and a pour step inside its steps', () => {
    for (const p of [profileOf('es601', 'eu'), profileOf('es701', 'us'), profileOf('es301', 'eu'), profileOf('es352', 'eu')]) {
      for (const d of recipes.filter((x) => p.drinks.includes(x.id))) {
        const spec = glassOf(d);
        expect(spec.layers.length, d.id).toBe(d.glassLayers);
        const steps = recipeSteps(d, espressoBase(d), baseMilk(d), null, 'M', p);
        expect(steps.length, `${d.id} on ${p.code}`).toBeGreaterThanOrEqual(3);
        if (d.pours) {
          expect(d.pours.length, d.id).toBe(spec.layers.length);
          for (const s of d.pours) expect(s, d.id).toBeLessThan(steps.length);
        }
        for (const s of steps) {
          expect(s.title, d.id).not.toMatch(/^(cs|rs)_/);
          expect(s.detail, d.id).not.toMatch(/^(cs|rs)_/);
        }
        for (const l of spec.layers) if (l.label) expect(t(l.label), d.id).not.toBe(l.label);
      }
    }
  });

  it('every community recipe has a pour map', () => {
    for (const d of recipes.filter((x) => x.category === 'community')) expect(d.pours, d.id).toBeDefined();
  });

  it('filter-based recipes have no espresso to scale and hide without their style', () => {
    expect(espressoBase(drinkById('cr_vietnamese_iced')!)).toBeUndefined();
    expect(espressoBase(drinkById('cr_cookie_butter')!)?.id).toBe('espresso_double');
    expect(profileOf('es601', 'eu').drinks).toContain('cr_pumpkin_cream');
    expect(profileOf('es501', 'eu').drinks).not.toContain('cr_vietnamese_iced');
    expect(profileOf('es501', 'eu').drinks).toContain('cr_iced_mocha');
  });

  it('only milk or cream goes in the jug in the new recipes', () => {
    const p = profileOf('es601', 'eu');
    for (const id of ['cr_cookie_butter', 'cr_cheesecake_foam', 'cr_pumpkin_cream', 'cr_salted_caramel_cold']) {
      const d = drinkById(id)!;
      const steps = recipeSteps(d, espressoBase(d), baseMilk(d), 15, 'M', p);
      const jug = steps.find((s) => /jug/i.test(s.title));
      expect(jug, id).toBeDefined();
      expect(jug!.title, id).toMatch(/^\d+ ml (oat milk|cream) & \d+ ml (milk|cream) in jug$|^Pour \d+ ml cold milk into the jug$/);
    }
  });
});
