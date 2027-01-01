// Keeps the whole app on the phone so it works without internet. V is set by tools/web_build.py.
const V = 'd2780acbdb';
const CACHE = 'pmp-web-' + V;
const FILES = ['./', 'app.css?v=' + V, 'app.js?v=' + V, 'data/study.json?v=' + V, 'data/questions.json?v=' + V, 'manifest.webmanifest',
  'icons/icon-180.png', 'icons/icon-192.png', 'fonts/figtree_regular.ttf', 'fonts/figtree_semibold.ttf', 'fonts/serif_regular.ttf', 'fonts/serif_semibold.ttf'];

self.addEventListener('install', e => {
  // The page itself skips the browser's own cache, so it always names the same version as this worker.
  e.waitUntil(caches.open(CACHE).then(c => c.addAll(FILES.map(f => f === './' ? new Request(f, { cache: 'reload' }) : f))).then(() => self.skipWaiting()));
});
self.addEventListener('activate', e => {
  e.waitUntil(caches.keys().then(ks => Promise.all(ks.filter(k => k.startsWith('pmp-web-') && k !== CACHE).map(k => caches.delete(k)))).then(() => self.clients.claim()));
});
self.addEventListener('fetch', e => {
  const u = new URL(e.request.url);
  if (e.request.method !== 'GET' || u.origin !== location.origin) return;
  const ask = e.request.mode === 'navigate' ? './' : e.request;
  e.respondWith(caches.open(CACHE).then(c => c.match(ask)).then(hit => hit || fetch(e.request)));
});
