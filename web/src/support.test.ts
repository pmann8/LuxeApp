import { beforeEach, describe, expect, it } from 'vitest';
import { LANGS, setLang, t, tp } from './i18n';
import { M } from './machine';
import { SUPPORT_NUDGE_KEY, shouldShowMilestone, supportUrl } from './screens/support';
import { set } from './store';

const SUPPORT_KEYS = [
  'support_sec',
  'support_body',
  'support_cta',
  'support_eyebrow',
  'support_headline',
  'support_story',
  'support_settings_hint',
  'support_tier_1_title',
  'support_tier_1_sub',
  'support_tier_2_title',
  'support_tier_2_sub',
  'support_tier_3_title',
  'support_tier_3_sub',
  'support_qr_dock',
  'support_show_cup',
  'support_copy_link',
  'support_link_copied',
  'support_stat_shots_sub',
  'support_stat_bags_sub',
  'support_stat_zero_ads',
  'support_stat_forever',
  'support_stat_offline',
  'support_stat_offline_sub',
  'support_milestone',
  'support_milestone_open',
  'support_qr_show',
  'support_qr_hide',
  'support_qr_hint',
  'support_open_failed',
];

describe('Support ("Buy me a bag of coffee" — Proposal A)', () => {
  beforeEach(() => {
    set(SUPPORT_NUDGE_KEY, '');
  });

  it('exports supportUrl from Android WebDataExport', () => {
    expect(typeof M.supportUrl).toBe('string');
    if (M.supportUrl) {
      expect(supportUrl()).toMatch(/^https?:\/\//);
    }
  });

  it('shows milestone nudge at 3+ balanced shots until dismissed', () => {
    if (!supportUrl()) return;
    expect(shouldShowMilestone(2)).toBe(false);
    expect(shouldShowMilestone(3)).toBe(true);
    set(SUPPORT_NUDGE_KEY, 'dismissed');
    expect(shouldShowMilestone(3)).toBe(false);
  });

  it('has all support strings and plurals translated in every locale', () => {
    for (const lang of LANGS) {
      setLang(lang);
      for (const k of SUPPORT_KEYS) {
        const val = k === 'support_milestone' ? t(k, 3) : t(k);
        expect(val, `${lang}.${k}`).not.toBe(k);
        expect(val.trim().length, `${lang}.${k}`).toBeGreaterThan(0);
      }
      for (const n of [1, 3, 14]) {
        expect(tp('support_stat_shots', n), `${lang}.shots.${n}`).toContain(String(n));
        expect(tp('support_stat_bags', n), `${lang}.bags.${n}`).toContain(String(n));
      }
    }
    setLang('en');
  });
});
