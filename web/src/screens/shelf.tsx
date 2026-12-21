// Standby clock overlay (ShelfScreen on the Android dock): OLED-black canvas, minute-only updates (zero per-second
// timers or animations), subtle 1-minute pixel drift to avoid burn-in, and tap-to-wake that swallows the gesture.
import { useEffect, useState } from 'preact/hooks';
import { localeTag, t } from '../i18n';
import { drinkName, type Profile } from '../machine';
import { CLOCK_KEY, daysAgo, hm, shelfClockParts } from '../nav';
import { BEAN_OK_DAYS, activeBean, beanDay, get, mineKey, picks, recKey, scopeOf, shots, tempKey, useStore } from '../store';
import { msToNextMinute, shelfShift } from '../dock';
import { Icon } from '../ui';

function lastShotLine(atMillis: number, taste: string | null | undefined): string {
  const n = daysAgo(atMillis);
  const when = n === 0
    ? t('shelf_last_today', hm(atMillis))
    : n === 1
      ? t('shelf_last_yesterday', hm(atMillis))
      : t('shelf_last_date', new Date(atMillis).toLocaleDateString(localeTag(), { day: 'numeric', month: 'short' }));
  const tasteText = taste ? t(`taste_${taste}`) : t('log_to_rate');
  return `${when} · ${tasteText.toLowerCase()}`;
}

export function Shelf({ p, onWake }: { p: Profile; onWake: () => void }) {
  useStore();
  const [now, setNow] = useState(() => Date.now());
  useEffect(() => {
    let timer: ReturnType<typeof setTimeout> | null = null;
    const arm = () => {
      timer = setTimeout(() => {
        setNow(Date.now());
        arm();
      }, msToNextMinute());
    };
    arm();
    const onVis = () => {
      if (!document.hidden) {
        setNow(Date.now());
        if (timer != null) clearTimeout(timer);
        arm();
      }
    };
    document.addEventListener('visibilitychange', onVis);
    return () => {
      if (timer != null) clearTimeout(timer);
      document.removeEventListener('visibilitychange', onVis);
    };
  }, []);

  const minute = Math.floor(now / 60_000);
  const { dx, dy } = shelfShift(minute);
  const d = new Date(now);
  const loc = localeTag();
  const { time: timeStr, period: timePeriod } = shelfClockParts(d, loc, get(CLOCK_KEY) ?? 'auto');
  const dateStr = d.toLocaleDateString(loc, { weekday: 'long', day: 'numeric', month: 'long' });

  const bean = activeBean();
  const sc = scopeOf(bean?.id);
  const day = bean ? beanDay(bean) : null;
  const last = shots().at(-1) ?? null;
  const usual = picks(p, now)[0]?.drink;
  const grind = usual ? (get(mineKey(usual.id, sc, p.grindMax)) ?? get(recKey(usual.id, sc, p.grindMax))) : null;
  const temp = get(tempKey(sc)) ?? 'M';

  const wake = (e: Event) => {
    e.preventDefault();
    e.stopPropagation();
    onWake();
  };

  return (
    <div class="shelf" role="dialog" aria-modal="true" aria-label={t('shelf_label')}
      onPointerDown={wake} onKeyDown={wake} tabIndex={0}>
      <div class="shelf-inner" style={{ transform: `translate3d(${dx}px, ${dy}px, 0)` }}>
        <div class="shelf-top">
          <span class="lab">{t('shelf_label')}</span>
          <span class="lab">{dateStr}</span>
        </div>
        <div class="shelf-main">
          <div class="shelf-info">
            <div class="h shelf-time">{timeStr}{timePeriod ? <span class="shelf-ampm">{timePeriod}</span> : null}</div>
            {bean ? (
              <p class="shelf-bean">
                {bean.name} · {day == null ? t('roast_unknown_short') : t('shelf_day', day, BEAN_OK_DAYS)}
              </p>
            ) : null}
            {last ? (
              <p class="shelf-shot">
                <span class={`shelf-dot ${last.taste ?? 'unrated'}`} aria-hidden="true" />
                <span>{lastShotLine(last.atMillis, last.taste)}</span>
              </p>
            ) : null}
            {usual ? (
              <p class="shelf-usual">
                {grind == null
                  ? t('shelf_usual_nogrind', drinkName(usual), temp)
                  : t('shelf_usual', drinkName(usual), Number(grind), temp)}
              </p>
            ) : null}
          </div>
          <div class="shelf-wake">
            <span class="shelf-knob" aria-hidden="true"><Icon name="Cup" size={26} /></span>
            <span>{t('shelf_wake')}</span>
          </div>
        </div>
      </div>
    </div>
  );
}
