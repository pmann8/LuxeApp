// One-link custom drinks (#drink=…): the same payload as MyDrinks.shareCode on the phone, and nothing odd gets in.
import { describe, expect, it } from 'vitest';
import { clean, drinkInHash, fromShareCode, myDrinks, shareCode, shareUrl, type MyDrink } from './mine';

/** Also in MyDrinkShareTest.kt. */
const VECTOR = 'eyJ2IjoxLCJuYW1lIjoiTm9ubmEncyBsYXR0ZSIsImJhc2UiOiJlc3ByZXNzb19kb3VibGUiLCJtaWxrIjoxODAsImZyb3RoIjoiVEhJTiIsImljZSI6ZmFsc2UsInBsYW50Ijp0cnVlLCJjdXB4IjpbeyJrIjoiVkFOSUxMQV9TWVJVUCIsInQiOjIsIngiOiIifV0sInRvcHgiOlt7ImsiOiJDSU5OQU1PTiIsInQiOjAsIngiOiIifV19';
const DRINK: MyDrink = {
  id: 'my_abc', name: " Nonna's latte ", base: 'espresso_double', milk: 180, froth: 'thin', ice: false, plant: true,
  cup: [{ k: 'VANILLA_SYRUP', t: 2, x: '' }, { k: 'OTHER', t: 0, x: '  ' }], top: [{ k: 'CINNAMON', t: 0, x: '' }],
};
const code = (json: string) => btoa(unescape(encodeURIComponent(json))).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');

describe('shared drinks', () => {
  it('matches the phone\'s vector', () => {
    expect(shareCode(DRINK)).toBe(VECTOR);
    expect(shareUrl(DRINK)).toBe(`https://davidmarinangeli.github.io/Luxe/#drink=${VECTOR}`);
  });

  it('round-trips under a new id, unicode included', () => {
    expect(fromShareCode(VECTOR, 'my_new')).toEqual({ ...clean(DRINK), id: 'my_new' });
    const u: MyDrink = { ...DRINK, name: 'Café ☕ crème', milk: 0, froth: null, ice: true, base: 'cold_pressed_double' };
    expect(fromShareCode(shareCode(u), 'x')).toEqual({ ...clean(u), id: 'x' });
    expect(fromShareCode(VECTOR)!.id).not.toBe('my_abc');
  });

  it('refuses what the editor could not have made', () => {
    for (const bad of [
      '', '  ', '!!!', 'e30', 'x'.repeat(4000),
      code('{"name":"x","milk":100}'), code('{"v":2,"name":"x","milk":100}'), code('{"v":1,"name":"","milk":100}'),
      code('{"v":1,"name":"x"}'), code('{"v":1,"name":"x","base":"rm -rf","milk":0}'), code('{"v":1,"name":"x","milk":100,"froth":"BOILING"}'),
      code('{"v":1,"name":"x","milk":9000}'), code('{"v":1,"name":"x","milk":100,"cupx":[{"k":"ARSENIC","t":1,"x":""}]}'),
      code('{"v":1,"name":"x","milk":100,"cupx":[{"k":"HONEY","t":99,"x":""}]}'), code(`{"v":1,"name":"${'n'.repeat(61)}","milk":100}`),
      code('[1,2,3]'), code('{"v":1,"name":"x","milk":"100"}'),
    ]) expect(fromShareCode(bad), bad.slice(0, 40)).toBeNull();
    expect(fromShareCode(code('{"v":1,"name":"Hot milk","milk":150,"froth":"STEAMED"}'))).not.toBeNull();
  });

  it('reads the hash and saves nothing on its own', () => {
    expect(drinkInHash(`#drink=${VECTOR}`)).toBe(VECTOR);
    expect(drinkInHash('#guest=abc')).toBeNull();
    const before = myDrinks().length;
    fromShareCode(VECTOR);
    expect(myDrinks().length).toBe(before);
  });
});
