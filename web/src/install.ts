// Installing the web app (fullscreen, in the app drawer). Chrome/Edge/Samsung fire `beforeinstallprompt`: we keep it
// and offer an "Install" chip on Home that calls it. iPhone Safari has no prompt at all: the chip shows the
// Share → Add to Home Screen steps instead. Nothing shows once the app runs installed.
import { useEffect, useState } from 'preact/hooks';

type Prompt = Event & { prompt(): Promise<void>; userChoice: Promise<{ outcome: 'accepted' | 'dismissed' }> };
let deferred: Prompt | null = null;
let installed = false;
const subs = new Set<() => void>();
const emit = () => subs.forEach((f) => f());

/** Call once at start, before rendering, so an early event is not missed. */
export function listenForInstall() {
  addEventListener('beforeinstallprompt', (e) => { e.preventDefault(); deferred = e as Prompt; emit(); });
  addEventListener('appinstalled', () => { deferred = null; installed = true; emit(); });
}

export const standalone = () => matchMedia('(display-mode: standalone)').matches || matchMedia('(display-mode: fullscreen)').matches || (navigator as any).standalone === true;
export const ios = () => /iPhone|iPad|iPod/.test(navigator.userAgent) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);

export function useInstall() {
  const [, tick] = useState(0);
  useEffect(() => { const f = () => tick((n) => n + 1); subs.add(f); return () => { subs.delete(f); }; }, []);
  const can = !installed && !standalone() && deferred != null;
  const iosHint = !installed && !standalone() && deferred == null && ios();
  return {
    /** The browser can install it with one tap. */
    can,
    /** iPhone/iPad: only by hand, from Safari's Share menu. */
    iosHint,
    async install() {
      const p = deferred;
      if (!p) return;
      await p.prompt();
      const r = await p.userChoice.catch(() => null);
      if (r?.outcome === 'accepted') { deferred = null; installed = true; }
      emit();
    },
  };
}
