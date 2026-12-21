import { describe, expect, it } from 'vitest';
import { codes, drinkById, profileOf } from './machine';
import { recipeSteps } from './steps';

describe('Ninja Luxe Café Mini profiles', () => {
  it('ES301 US manual wand keeps hot milk recipes and 60-step grind scale', () => {
    const p = profileOf('es301', 'us');
    expect(p.code).toBe('ES301');
    expect(p.isMini).toBe(true);
    expect(p.grindMax).toBe(60);
    expect(p.grindNudgeClicks).toBe(2);
    expect(p.frothMode).toBe('manual');
    expect(p.froths).toEqual([]);
    expect(p.frothChoices).toEqual(['steamed', 'thin', 'thick']);
    expect(p.singleBasket).toBe(false);
    expect(p.quadBasket).toBe(false);
    expect(p.hasAmericano).toBe(false);
    expect(p.hasTempButton).toBe(true);
    expect(p.frothTempCode).toBe('_h06');
    expect(p.hardnessCode).toBe('_h07');
    expect(p.luxeBasket).toBe(true);
    expect(p.filterSizes).toEqual(['S', 'S+', 'M', 'M+']);

    expect(p.drinks).toContain('recipe_cappuccino');
    expect(p.drinks).toContain('recipe_latte');
    expect(p.drinks).toContain('cr_cortado');
    expect(p.drinks).toContain('froth_thin');
    expect(p.drinks).not.toContain('froth_cold');
    expect(p.drinks).not.toContain('cr_sweet_cream');
    expect(p.drinks).not.toContain('cold_pressed_double');
    expect(p.drinks).not.toContain('espresso_quad');
    expect(p.drinks).not.toContain('americano_double');

    const cap = recipeSteps(drinkById('recipe_cappuccino')!, drinkById('espresso_double'), 150, 18, 'M', p);
    expect(cap).toHaveLength(5);
    expect(cap[3].froth).toBe(false);

    const frothGuide = recipeSteps(drinkById('froth_thin')!, undefined, undefined, null, 'M', p);
    expect(frothGuide).toHaveLength(5);
    expect(frothGuide.every((s) => !s.froth)).toBe(true);
  });

  it('ES301 EU/UK has only the double basket and 175 / 235 ml coffee in it', () => {
    const p = profileOf('es301', 'eu');
    expect(p.singleBasket).toBe(false);
    expect(p.luxeBasket).toBe(false);
    expect(p.filterSizes).toEqual(['S', 'S+']);
    expect(p.drinks).not.toContain('espresso_single');
    expect(p.drinks).not.toContain('hot_water');
    const steps = recipeSteps(drinkById('filter_classic')!, undefined, undefined, 20, 'M', p);
    expect(steps[0].detail).toContain('175');
    expect(steps[1].detail).toContain('235 ml');
    expect(steps[1].detail).not.toContain('S+');
  });

  it('Mini Plus: ES351 has no hot water, ES352 (EU/UK) has; single basket only in the EU/UK', () => {
    const eu = profileOf('es351', 'eu');
    expect(eu.code).toBe('ES351');
    expect(eu.grindMax).toBe(60);
    expect(eu.frothMode).toBe('auto');
    expect(eu.froths).toEqual(['steamed', 'thin', 'thick']);
    expect(eu.singleBasket).toBe(true);
    expect(eu.hasAmericano).toBe(false);
    expect(eu.drinks).not.toContain('hot_water');

    const hw = profileOf('es352', 'eu');
    expect(hw.code).toBe('ES352');
    expect(hw.drinks).toContain('hot_water');

    const us = profileOf('es351', 'us');
    expect(us.code).toBe('ES351');
    expect(us.singleBasket).toBe(false);
    expect(us.hasAmericano).toBe(false);
  });

  it('rewrites hidden-menu codes on a Mini', () => {
    expect(codes(profileOf('es352', 'eu'), 'Temp _h06, froth _h07')).toBe('Temp TEMP, froth _h06');
    expect(codes(profileOf('es601', 'eu'), 'Temp _h06')).toBe('Temp _h06');
  });
});
