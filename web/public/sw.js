// Luxe offline cache: network first for the page (so updates land), cache first for hashed assets.
const CACHE = 'luxe-v2';
// Ninja's product photos for the guides, hotlinked from Ninja's image server and kept once seen (never in the repo).
const PHOTOS = 'luxe-photos';
const PHOTO_HOST = 'assets.sharkninja.com';
self.addEventListener('install', (e) => { self.skipWaiting(); e.waitUntil(caches.open(CACHE).then((c) => c.addAll(['./', './manifest.webmanifest']))); });
self.addEventListener('activate', (e) => {
  e.waitUntil(caches.keys().then((ks) => Promise.all(ks.filter((k) => k !== CACHE && k !== PHOTOS).map((k) => caches.delete(k)))).then(() => self.clients.claim()));
});
self.addEventListener('fetch', (e) => {
  const req = e.request;
  if (req.method !== 'GET') return;
  if (new URL(req.url).host === PHOTO_HOST) {
    e.respondWith(caches.open(PHOTOS).then((c) => c.match(req.url).then((hit) => hit || fetch(req).then((r) => { if (r.ok) c.put(req.url, r.clone()); return r; }))));
    return;
  }
  if (new URL(req.url).origin !== location.origin) return;
  if (req.mode === 'navigate') {
    e.respondWith(fetch(req).then((r) => { if (r.ok) { const copy = r.clone(); caches.open(CACHE).then((c) => c.put('./', copy)); } return r; }).catch(() => caches.match('./')));
    return;
  }
  e.respondWith(caches.match(req).then((hit) => hit || fetch(req).then((r) => {
    if (r.ok) { const copy = r.clone(); caches.open(CACHE).then((c) => c.put(req, copy)); }
    return r;
  })));
});
