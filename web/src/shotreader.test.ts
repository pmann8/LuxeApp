// Same cases as app/src/test/.../gemini/ShotReaderTest.kt.
import { describe, expect, it } from 'vitest';
import { check, parseLookup, partial, pieces, readingFromJson, readingToJson, valid, type Current } from './shotreader';

const cur: Current = { grind: 12, strengthDots: 2, temp: 'M' };
const full = `{"agrees": false, "reading": "Corto e acido.", "causes": [{"label": "21,8 s", "warn": true}],
  "change": {"lever": "temp", "to": "HI"}, "tip": {"text": "Scalda la tazza.", "source": "Gemini"}}`;

describe('ShotReader', () => {
  it('partial shows only closed pieces', () => {
    expect(partial('{"agr')).toBeNull();
    const a = partial('{"agrees": false, "reading": "Corto e ac')!;
    expect(a.agrees).toBe(false);
    expect(a.reading).toBeNull();
    const b = partial('{"agrees": false, "reading": "Corto, e acido.", "causes": [{"label": "21,8 s", "wa')!;
    expect(b.reading).toBe('Corto, e acido.');
    expect(b.causes).toEqual([]);
    const c = partial(full)!;
    expect(c.change).toEqual({ lever: 'temp', to: 'HI' });
    expect(c.tip?.text).toBe('Scalda la tazza.');
  });

  it('check keeps one valid change', () => {
    const r = pieces(JSON.parse(full));
    expect(check(r, cur, { lever: 'grind', to: '11' })!.change).toEqual({ lever: 'temp', to: 'HI' });
    const same = check(r, cur, { lever: 'temp', to: 'HI' })!;
    expect(same.agrees).toBe(true);
    expect(same.change).toBeNull();
    expect(check({ ...r, change: { lever: 'grind', to: '30' } }, cur, null)).toBeNull();
    expect(check({ ...r, change: { lever: 'temp', to: 'M' } }, cur, null)).toBeNull();
    expect(check({ ...r, change: null }, cur, null)).toBeNull();
    expect(check({ ...r, reading: ' ' }, cur, null)).toBeNull();
    expect(check({ ...r, agrees: true }, cur, null)!.change).toBeNull();
    expect(valid({ lever: 'strength', to: '•••' }, cur)?.to).toBe('3');
    expect(valid({ lever: 'temp', to: 'bassa' }, cur)?.to).toBe('LO');
  });

  it('round-trips the kept reading', () => {
    const r = check(pieces(JSON.parse(full)), cur, null)!;
    expect(readingFromJson(readingToJson(r))).toEqual(r);
  });

  it('lookup reads the four lines and sources', () => {
    const info = parseLookup({
      candidates: [{ content: { parts: [{ text: 'specie: 100% arabica\ntostatura: media\norigine: miscela\nnote: sconosciute' }] },
        groundingMetadata: { groundingChunks: [{ web: { uri: 'https://x', title: 'mokador.it' } }] } }],
    })!;
    expect(info.species).toBe('100% arabica');
    expect(info.roast).toBe('media');
    expect(info.notes).toBeNull();
    expect(info.sources).toEqual(['mokador.it']);
  });

  it('taste leads the change', () => {
    const r = pieces(JSON.parse(full));
    expect(check({ ...r, change: { lever: 'grind', to: '10' } }, cur, null, 'balanced')).toBeNull();
    expect(check({ ...r, change: { lever: 'grind', to: '10' } }, cur, null, 'bitter')).toBeNull();
    expect(check({ ...r, change: { lever: 'grind', to: '13' } }, cur, null, 'bitter')!.change).toEqual({ lever: 'grind', to: '13' });
    expect(check({ ...r, change: { lever: 'temp', to: 'LO' } }, cur, null, 'bitter')!.change).toEqual({ lever: 'temp', to: 'LO' });
    expect(check({ ...r, change: { lever: 'temp', to: 'LO' } }, cur, null, 'sour')).toBeNull();
    expect(check({ ...r, change: { lever: 'strength', to: '1' } }, cur, null, 'sour')!.change).toEqual({ lever: 'strength', to: '1' });
  });

  it('validates 60-step Mini grind range', () => {
    const miniCur: Current = { grind: 18, strengthDots: 2, temp: 'M', grindMax: 60 };
    expect(valid({ lever: 'grind', to: '40' }, miniCur)).toEqual({ lever: 'grind', to: '40' });
    expect(valid({ lever: 'grind', to: '61' }, miniCur)).toBeNull();
    expect(valid({ lever: 'grind', to: '26' }, cur)).toBeNull();
  });
});
