import data from './gen/machine.json';
import { t } from './i18n';

/** Written from the Android app's MachineFacts / CommunityAdvice / MachineProfile (WebDataExport). */
export interface Drink {
  id: string; name: string; category: string; kind: string;
  basket?: string; doseG?: number; outputMl?: Record<string, number>;
  defaultStrength: number; tempControl: boolean; froth?: string;
  recipe?: { base: string; milkMl?: number; froth: string; creamMl?: number };
  community?: { base?: string; milkMl?: number; tag?: string; source?: string; url?: string };
  /** The Menu (Pantry on the phone): kind of drink, where it comes from, what it needs (each need: any of these). */
  menuKind?: string; source?: string; needs?: string[][];
  /** The phone's recipe glass: how many layers it has and the step that pours each (RecipeScreen.pourMap). */
  glassLayers?: number; pours?: number[];
  /** The owner's own drinks (mine.ts): their name as typed, and their parts. */
  label?: string; mine?: import('./mine').MyDrink;
}
export interface Ingredient { id: string; name: string; shelf: string; default: boolean }
export interface Profile {
  code: string; isMini: boolean; grindMax: number; grindDefault: number; grindNudgeClicks: number;
  drinks: string[]; singleBasket: boolean; quadBasket: boolean; luxeBasket: boolean;
  hasAmericano: boolean; hasTempButton: boolean; hasMilkTempSetting: boolean; integratedTamper: boolean;
  /** Hidden-menu codes: froth temperature and water hardness (they moved down one on the Minis). */
  frothTempCode: string; hardnessCode: string;

  jugMinMl: number; jugMaxMl: number; mainsHz: number;
  frothMode: 'auto' | 'manual'; froths: string[]; frothChoices: string[]; filterSizes: string[];
}
export interface Model { id: string; code: string; promptName: string; isMini: boolean; name: string; short: string; summary: string }

export const M = data as unknown as {
  grind: { finest: number; coarsest: number };
  espressoRatio?: Record<string, number>;
  supportUrl?: string;
  filterSizesMl: Record<string, number>;
  baskets: Record<string, { name: string; short: string }>;
  froths: Record<string, string>;
  categories: Record<string, string>;
  models: Model[];
  drinks: Drink[];
  profiles: Record<string, Profile>;
  community: { shotMinS: number; shotMaxS: number };
  beanFreshDays: number;
  ingredients: Ingredient[];
  myBases: string[];
  shelves: Record<string, string>;
  menuKinds: Record<string, string>;
  sources: Record<string, string>;
};

/** MachineProfile.codes on the phone: on a Mini, brew temperature is the TEMP button and froth temperature is _h06. */
export const codes = (p: Profile, text: string) => (!p.isMini ? text
  : text.replace(/_h06/g, '\u0000').replace(/_h07/g, '_h06').replace(/\u0000/g, 'TEMP'));

// Drinks that live in the store (the owner's own, mine.ts), registered at start so every screen finds them by id.
let extra: () => Drink[] = () => [];
export const registerDrinks = (f: () => Drink[]) => { extra = f; };
export const drinkById = (id?: string | null) => M.drinks.find((d) => d.id === id) ?? (id?.startsWith('my_') ? extra().find((d) => d.id === id) : undefined);
/** A drink's name: the owner's own words for their drinks, else the string. */
export const drinkName = (d: Drink) => d.label || t(d.name);
export const profileOf = (model: string, region: string): Profile => M.profiles[`${model}-${region}`] ?? M.profiles['es601-eu'];

/** Categories in the phone app's order, without "Mine" (custom drinks come later on the web). */
export const CATEGORIES = ['espresso', 'coffee', 'milk', 'cold', 'recipes', 'community'];

export function drinksIn(category: string, p: Profile): Drink[] {
  return M.drinks.filter((d) => d.category === category && p.drinks.includes(d.id));
}

export const hasBrewGuide = (d: Drink) => ['espresso', 'americano', 'cold_pressed'].includes(d.kind);
