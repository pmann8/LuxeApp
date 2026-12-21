// Standalone "Buy me a bag of coffee" screen (Proposal A — The Countertop Pour), plus the compact
// animated gift-with-bean button for Home and the gentle 3rd-balanced-shot milestone pill for Coach.
import { useState } from 'preact/hooks';
import { t, tp } from '../i18n';
import { M } from '../machine';
import { beans, get, set, shots, useStore } from '../store';
import { BackButton, Cta, Ghost, Lab } from '../ui';
import type { Go } from '../nav';

export const SUPPORT_NUDGE_KEY = 'support.nudge';
export const SUPPORT_MILESTONE_BALANCED = 3;

export function supportUrl(): string {
  const u = (M.supportUrl ?? '').trim();
  return /^https?:\/\//.test(u) ? u : '';
}

export function shouldShowMilestone(balancedCount: number): boolean {
  return supportUrl() !== '' && balancedCount >= SUPPORT_MILESTONE_BALANCED && get(SUPPORT_NUDGE_KEY) !== 'dismissed';
}

const TIERS = [
  { title: 'support_tier_1_title', sub: 'support_tier_1_sub', coffee: 36, crema: 14 },
  { title: 'support_tier_2_title', sub: 'support_tier_2_sub', coffee: 56, crema: 16 },
  { title: 'support_tier_3_title', sub: 'support_tier_3_sub', coffee: 72, crema: 18 },
] as const;

/** Gift box with a crema-amber coffee bean gently popping out from the tilted lid. */
export function GiftBeanGlyph({ size = 22 }: { size?: number }) {
  return (
    <svg class="gift-bean-svg" width={size} height={size} viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <g class="gift-bean-pop">
        <ellipse cx="13" cy="7.2" rx="4.2" ry="3.3" transform="rotate(-24 13 7.2)" fill="var(--acc)" />
        <path d="M10.4 7.8c1.4-1.2 3.1.2 4.8-1.2" stroke="var(--on-fill)" stroke-width="1.35" stroke-linecap="round" />
      </g>
      <g class="gift-lid">
        <rect x="3.5" y="10.2" width="17" height="3.5" rx="1.2" stroke="currentColor" stroke-width="1.75" stroke-linejoin="round" />
      </g>
      <rect x="5" y="13.7" width="14" height="7.5" rx="1.8" stroke="currentColor" stroke-width="1.75" stroke-linejoin="round" />
      <line x1="12" y1="14.2" x2="12" y2="20.7" stroke="var(--acc)" stroke-width="2" />
    </svg>
  );
}

/** Compact circular Home top-bar button with the animated gift+bean glyph. */
export function GiftBeanButton({ onClick }: { onClick: () => void }) {
  if (!supportUrl()) return null;
  return (
    <button class="round-ic glass gift-btn" onClick={onClick} aria-label={t('support_cta')} title={t('support_cta')}>
      <GiftBeanGlyph size={20} />
    </button>
  );
}

/** Dismissible milestone pill on Coach Verdict after the 3rd balanced shot. */
export function SupportMilestonePill({ balancedCount, go }: { balancedCount: number; go: Go }) {
  const [gone, setGone] = useState(false);
  if (gone || !shouldShowMilestone(balancedCount)) return null;
  const dismiss = (e: Event) => {
    e.stopPropagation();
    set(SUPPORT_NUDGE_KEY, 'dismissed');
    setGone(true);
  };
  const open = () => {
    set(SUPPORT_NUDGE_KEY, 'dismissed');
    go({ name: 'support' });
  };
  return (
    <div class="support-milestone" role="button" tabIndex={0} onClick={open}>
      <GiftBeanGlyph size={20} />
      <span class="support-milestone-text">{t('support_milestone', balancedCount)}</span>
      <span class="support-milestone-open">{t('support_milestone_open')}</span>
      <button class="support-milestone-x" aria-label={t('web_close')} onClick={dismiss}>×</button>
    </div>
  );
}

export function Support({ go }: { go: Go }) {
  useStore();
  const [tierIdx, setTierIdx] = useState(1);
  const [copied, setCopied] = useState(false);
  const url = supportUrl();
  const tier = TIERS[tierIdx] ?? TIERS[1];
  const shotCount = shots().length;
  const beanCount = beans().length;

  const openTip = () => {
    if (url) window.open(url, '_blank', 'noopener,noreferrer');
  };
  const copyLink = async () => {
    if (!url) return;
    try {
      await navigator.clipboard.writeText(url);
      setCopied(true);
      setTimeout(() => setCopied(false), 2200);
    } catch {
      openTip();
    }
  };

  return (
    <main class="page support">
      <div class="title-row">
        <BackButton onClick={() => go({ name: 'home' }, true)} />
        <Lab>{t('support_eyebrow')}</Lab>
      </div>

      <div class="support-body">
        <section class="glass card support-stage">
          <div class="support-porthole">
            <div class="support-porthole-in">
              <div class="support-steam" aria-hidden="true">
                <i /><i /><i />
              </div>
              <div class="support-stream" aria-hidden="true" />
              <div class="support-cup" aria-hidden="true">
                <div class="support-cup-coffee" style={{ height: `${tier.coffee}%` }} />
                <div class="support-cup-crema" style={{ height: `${tier.crema}%` }} />
              </div>
            </div>
          </div>

          <div class="support-stats">
            <div class="support-stat">
              <strong>{shotCount > 0 ? tp('support_stat_shots', shotCount) : t('support_stat_zero_ads')}</strong>
              <span>{t(shotCount > 0 ? 'support_stat_shots_sub' : 'support_stat_forever')}</span>
            </div>
            <div class="support-stat">
              <strong>{beanCount > 0 ? tp('support_stat_bags', beanCount) : t('support_stat_offline')}</strong>
              <span>{t(beanCount > 0 ? 'support_stat_bags_sub' : 'support_stat_offline_sub')}</span>
            </div>
          </div>
        </section>

        <section class="support-story-col">
          <div class="support-copy">
            <h1 class="h title">{t('support_headline')}</h1>
            <p class="soft">{t('support_story')}</p>
          </div>

          <div class="support-tiers">
            {TIERS.map((item, idx) => (
              <button
                class={`support-tier ${idx === tierIdx ? 'on' : ''}`}
                onClick={() => setTierIdx(idx)}
              >
                <strong>{t(item.title)}</strong>
                <span>{t(item.sub)}</span>
              </button>
            ))}
          </div>

          <div class="support-actions">
            <Cta wide icon="Bean" label={t('support_cta')} onClick={openTip} />
            <Ghost icon="Arrow" label={t(copied ? 'support_link_copied' : 'support_copy_link')} onClick={() => void copyLink()} />
          </div>
        </section>
      </div>
    </main>
  );
}
