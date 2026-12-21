// My inventory (Pantry on the phone): generic ingredients ticked, a brand or note optional per item. The Menu shows
// only the drinks whose needs are all met; the rest wait behind one quiet line saying what would bring them back.
// Same keys as the phone's `setting` table: `inv.<id>` = "1" in the kitchen, "0" not, absent = the item's default;
// `inv.<id>.note` = the brand or note.
import { t } from './i18n';
import { M, drinksIn, type Drink, type Ingredient, type Profile } from './machine';
import { get, set } from './store';
import { myDrinks, toDrink } from './mine';

export const invKey = (id: string) => `inv.${id}`;
export const noteKey = (id: string) => `inv.${id}.note`;
export const ingredient = (id: string) => M.ingredients.find((i) => i.id === id)!;
export const ingName = (i: Ingredient) => t(i.name);

/** What is in the kitchen. */
export function have(): Set<string> {
  return new Set(M.ingredients.filter((i) => { const v = get(invKey(i.id)); return v == null ? i.default : v === '1'; }).map((i) => i.id));
}
export const note = (id: string) => (get(noteKey(id)) ?? '').trim() || null;
export const tick = (id: string, on: boolean) => set(invKey(id), on ? '1' : '0');
export function saveNote(id: string, text: string) {
  set(noteKey(id), text.trim());
  if (text.trim()) tick(id, true);
}

/** Needs of [d] not met by what is in the kitchen. */
export const missing = (d: Drink, h: Set<string>) => (d.needs ?? []).filter((n) => !n.some((a) => h.has(a)));

/** Every composed drink the machine can make: the owner's own, the manual's recipes, then the community's. */
export const menuDrinks = (p: Profile) => [
  ...myDrinks().filter((m) => !m.base || p.drinks.includes(m.base)).map(toDrink), ...drinksIn('recipes', p), ...drinksIn('community', p),
];

/**
 * Each single item that would bring hidden drinks onto the Menu, with those drinks, most first. Only drinks one item
 * away count; a milk need offers its first alternative (plain milk unlocks it as well as any plant milk).
 */
export function unlocks(drinks: Drink[], h: Set<string>): [Ingredient, Drink[]][] {
  const by = new Map<string, Drink[]>();
  for (const d of drinks) {
    const miss = missing(d, h);
    if (miss.length !== 1) continue;
    const id = miss[0][0];
    by.set(id, [...(by.get(id) ?? []), d]);
  }
  return [...by.entries()].map(([id, ds]) => [ingredient(id), ds] as [Ingredient, Drink[]]).sort((a, b) => b[1].length - a[1].length);
}

/** "4 more with vanilla syrup · 2 with chai": the quiet line at the end of the Menu. */
export function unlockLine(u: [Ingredient, Drink[]][]) {
  if (!u.length) return null;
  const s = u.slice(0, 2).map(([i, ds], k) => t(k === 0 ? 'menu_more_with' : 'menu_with', ds.length, ingName(i).toLowerCase())).join(' · ');
  return s.charAt(0).toUpperCase() + s.slice(1);
}
