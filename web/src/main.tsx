import { render } from 'preact';
import { App } from './app';
import { currentLang } from './i18n';
import { fitViewport } from './fit';
import { listenForInstall } from './install';
import { bootGuestFromHash } from './guest';
import './styles.css';

// A host's countertop QR (#guest=…): the host's menu in an in-memory sandbox, before anything reads the store.
bootGuestFromHash();
document.documentElement.lang = currentLang();
// Chrome/Android's install prompt: kept for the "Install" chip on Home and the Settings button (install.ts).
listenForInstall();
render(<App />, document.getElementById('app')!);
// A phone on its side gets the dock's layout at the dock's width, scaled to the screen (fit.ts).
fitViewport();

// Offline: the service worker keeps the app shell and every asset it has loaded.
if ('serviceWorker' in navigator && import.meta.env.PROD) {
  navigator.serviceWorker.register(`${import.meta.env.BASE_URL}sw.js`);
}
