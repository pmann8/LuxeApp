import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import {
  allowedDrinks, bootGuestFromHash, checkPin, decodeGuest, defaultDrinks, encodeGuest, guestActive, guestUrl, hostConfig, leaveVisit,
  toggleDrink, validPin, visitingHost, type GuestConfig,
} from './guest';
import { profileOf } from './machine';
import { get, lockedKey, mineKey, sandboxed, set, tempKey } from './store';
import { encodeQr } from './qr';

/** What GuestTest.kt encodes on the phone: the dock's QR opens on the web. */
const PHONE_VECTOR = 'eyJ2IjoxLCJtIjoiZXM2MDEiLCJyIjoiZXUiLCJsIjoiaXQiLCJiIjoiTW9rYWRvciBDYWZmw6giLCJnIjp7ImVzcHJlc3NvX3NpbmdsZSI6MTV9'
  + 'LCJzIjp7ImVzcHJlc3NvX3NpbmdsZSI6Mn0sInQiOiJMTyIsImQiOlsiZXNwcmVzc29fc2luZ2xlIiwicmVjaXBlX2NhcHB1Y2Npbm8iXSwibiI6IkNpYW8hIn0';
const CONFIG: GuestConfig = {
  model: 'es601', region: 'eu', lang: 'it', bean: 'Mokador Caffè', grind: { espresso_single: 15 }, strength: { espresso_single: 2 },
  temp: 'LO', drinks: ['espresso_single', 'recipe_cappuccino'], note: 'Ciao!',
};
const b64 = (s: string) => btoa(s).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
const premier = profileOf('es601', 'eu');
const mini = profileOf('es301', 'eu');

describe('guest link', () => {
  it('decodes what the phone encodes, and encodes the same string', () => {
    expect(decodeGuest(PHONE_VECTOR)).toEqual(CONFIG);
    expect(encodeGuest(CONFIG)).toBe(PHONE_VECTOR);
    expect(guestUrl(CONFIG)).toBe(`https://davidmarinangeli.github.io/Luxe/#guest=${PHONE_VECTOR}`);
  });

  it('round-trips, with or without the optional parts', () => {
    const bare = { ...CONFIG, bean: null, grind: {}, strength: {}, temp: null, note: '' };
    expect(decodeGuest(encodeGuest(bare))).toEqual(bare);
    expect(decodeGuest(encodeGuest(CONFIG))).toEqual(CONFIG);
  });

  it('survives malformed payloads', () => {
    for (const bad of [null, '', '!!!', 'e30', b64('{"v":2,"m":"es601"}'), b64('{"v":1,"m":"ES 601!"}'), b64('[1,2]'), b64('null'), 'A'.repeat(5000), '_w']) {
      expect(decodeGuest(bad)).toBeNull();
    }
    const c = decodeGuest(b64('{"v":1,"m":"es601","r":"mars","l":"xx","g":{"espresso_double":99,"bad id":3,"espresso_single":9},"s":{"espresso_single":7},"t":"HOT","d":["espresso_double","../etc",5],"b":42}'));
    expect(c).toEqual({ model: 'es601', region: 'eu', lang: 'en', bean: null, grind: { espresso_single: 9 }, strength: {}, temp: null, drinks: ['espresso_double'], note: '' });
  });

  it('fits a QR code the phone can scan', () => {
    expect(encodeQr(guestUrl(CONFIG)).version).toBeLessThanOrEqual(15);
  });
});

describe('PIN and drinks', () => {
  it('checks the PIN, 0000 until one is set', () => {
    expect(checkPin(null, '0000')).toBe(true);
    expect(checkPin('12a4', '0000')).toBe(true);
    expect(checkPin('4821', '4821')).toBe(true);
    expect(checkPin('4821', '0000')).toBe(false);
    expect(checkPin('4821', '482')).toBe(false);
    expect(validPin('0042')).toBe(true);
    expect(validPin('42')).toBe(false);
  });

  it('keeps only the drinks the machine makes', () => {
    expect(allowedDrinks(null, premier)).toEqual(['espresso_single', 'espresso_double', 'americano_single', 'americano_double', 'recipe_cappuccino', 'recipe_latte', 'cr_spanish_latte']);
    const m = allowedDrinks(null, mini);
    expect(m).toContain('espresso_double');
    expect(m).not.toContain('espresso_single');
    expect(m).not.toContain('americano_double');
    expect(allowedDrinks('recipe_latte, espresso_double,nope,recipe_latte', premier)).toEqual(['recipe_latte', 'espresso_double']);
    expect(allowedDrinks('cold_pressed_double', mini)).toEqual(defaultDrinks(mini));
    expect(toggleDrink('espresso_single', premier, 'espresso_double')).toBe('espresso_single,espresso_double');
    expect(toggleDrink('espresso_single,espresso_double', premier, 'espresso_double')).toBe('espresso_single');
  });
});

describe('guest sessions', () => {
  beforeEach(() => localStorage.clear());
  afterEach(() => { leaveVisit(); localStorage.clear(); });

  it('a host link never touches the visitor’s own Luxe', () => {
    localStorage.setItem('machine.model', 'es301');
    localStorage.setItem('beans', '[{"id":7,"name":"Mine","roastEpochDay":-1,"active":true}]');
    localStorage.setItem('grind.mine.7.espresso_double@60', '30');
    const before = JSON.stringify(Object.fromEntries(Array.from({ length: localStorage.length }, (_, i) => [localStorage.key(i), localStorage.getItem(localStorage.key(i)!)])));

    expect(bootGuestFromHash(`#guest=${PHONE_VECTOR}`)).toBe(true);
    expect(sandboxed()).toBe(true);
    expect(guestActive()).toBe(true);
    expect(visitingHost()?.bean).toBe('Mokador Caffè');
    // The host's machine, coffee and grind, read from the sandbox.
    expect(get('machine.model')).toBe('es601');
    expect(get(mineKey('espresso_single', '1'))).toBe('15');
    expect(get(tempKey('1'))).toBe('LO');
    // Writes stay in memory; the host's settings do not move at all.
    set('shots', '[]');
    set(mineKey('espresso_single', '1'), '3');
    expect(get(mineKey('espresso_single', '1'))).toBe('15');

    leaveVisit();
    expect(sandboxed()).toBe(false);
    expect(get('machine.model')).toBe('es301');
    const after = JSON.stringify(Object.fromEntries(Array.from({ length: localStorage.length }, (_, i) => [localStorage.key(i), localStorage.getItem(localStorage.key(i)!)])));
    expect(after).toBe(before);
  });

  it('ignores a bad link', () => {
    expect(bootGuestFromHash('#guest=nonsense')).toBe(false);
    expect(bootGuestFromHash('#{"name":"home"}')).toBe(false);
    expect(sandboxed()).toBe(false);
  });

  it('on the host’s own device, locks grind, intensity and temperature while guest mode is on', () => {
    set('strength.espresso_double', '2');
    set('guest.on', 'on');
    expect(guestActive()).toBe(true);
    set('strength.espresso_double', '3');
    set('temp.none', 'HI');
    set('theme', 'light');
    expect(get('strength.espresso_double')).toBe('2');
    expect(get('temp.none')).toBeNull();
    expect(get('theme')).toBe('light');
    set('guest.on', 'off');
    set('strength.espresso_double', '3');
    expect(get('strength.espresso_double')).toBe('3');
    expect(lockedKey('grind.mine.1.espresso_double')).toBe(true);
    expect(lockedKey('guest.pin')).toBe(false);
  });

  it('the host config carries the grind of the espressos the drinks brew', () => {
    set('beans', '[{"id":3,"name":"Mokador","roastEpochDay":-1,"active":true}]');
    set('guest.drinks', 'espresso_single,recipe_cappuccino');
    set('guest.note', 'Ciao!');
    set('grind.mine.3.espresso_single', '15');
    set('grind.rec.3.espresso_double', '11');
    set('strength.espresso_single', '2');
    set('temp.3', 'LO');
    const c = hostConfig('es601', 'eu', 'it');
    expect(c.grind).toEqual({ espresso_single: 15, espresso_double: 11 });
    expect(c.strength).toEqual({ espresso_single: 2 });
    expect(c.temp).toBe('LO');
    expect(c.bean).toBe('Mokador');
    expect(c.drinks).toEqual(['espresso_single', 'recipe_cappuccino']);
  });
});
