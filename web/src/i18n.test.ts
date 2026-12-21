import { afterEach, describe, expect, it } from 'vitest';
import { LANGS, currentLang, langEnglishName, localeTag, parseLang, setLang, t, tp } from './i18n';
import { WEB_STRINGS } from './web-strings';

describe('i18n (en, it, de, cs, es, pt, fr)', () => {
  afterEach(() => { setLang('en'); });

  it('parses browser and saved language codes cleanly', () => {
    expect(parseLang('de-DE')).toBe('de');
    expect(parseLang('de-AT')).toBe('de');
    expect(parseLang('cs-CZ')).toBe('cs');
    expect(parseLang('cz')).toBe('cs');
    expect(parseLang('es-MX')).toBe('es');
    expect(parseLang('pt-BR')).toBe('pt');
    expect(parseLang('fr-CA')).toBe('fr');
    expect(parseLang('it-CH')).toBe('it');
    expect(parseLang('en-US')).toBe('en');
    expect(parseLang('ja-JP')).toBeNull();
  });

  it('keeps WEB_STRINGS key parity across all 7 languages', () => {
    const base = Object.keys(WEB_STRINGS.en).sort();
    for (const l of LANGS) {
      expect(Object.keys(WEB_STRINGS[l]).sort()).toEqual(base);
    }
  });

  it('maps locale tags and Gemini English names for every language', () => {
    expect(localeTag('en')).toBe('en-GB');
    expect(localeTag('it')).toBe('it-IT');
    expect(localeTag('de')).toBe('de-DE');
    expect(localeTag('cs')).toBe('cs-CZ');
    expect(localeTag('es')).toBe('es-ES');
    expect(localeTag('pt')).toBe('pt-PT');
    expect(localeTag('fr')).toBe('fr-FR');
    expect(langEnglishName('de')).toBe('German');
    expect(langEnglishName('cs')).toBe('Czech');
    expect(langEnglishName('es')).toBe('Spanish');
    expect(langEnglishName('pt')).toBe('Portuguese');
    expect(langEnglishName('fr')).toBe('French');
  });

  it('formats all 7 languages and locale-specific plural rules', () => {
    for (const [code, label] of [
      ['en', 'English'], ['it', 'Italiano'], ['de', 'Deutsch'], ['cs', 'Čeština'],
      ['es', 'Español'], ['pt', 'Português'], ['fr', 'Français'],
    ] as const) {
      setLang(code);
      expect(currentLang()).toBe(code);
      expect(t(`onb_lang_${code}`)).toBe(label);
    }

    setLang('cs');
    const one = tp('ed_days_ago', 1);
    const few = tp('ed_days_ago', 3);
    const many = tp('ed_days_ago', 5);
    expect(one).not.toBe(few);
    expect(few).not.toBe(many);

    setLang('fr');
    expect(tp('ed_days_ago', 1)).not.toBe(tp('ed_days_ago', 2));
  });
});
