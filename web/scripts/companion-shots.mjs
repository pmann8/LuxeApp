// Screenshots of the companion page (what the pocket phone sees after scanning a QR code on the dock):
// `npm run companion && npm run companion-shots [-- out/dir]`.
// A small stand-in for the dock's PuckServer serves the built page from the APK's assets with the same routes
// (/p /k /c /u /s /a), answers uploads, and reports a made-up verdict after a moment, so every state renders.
import { createServer } from 'node:http';
import { mkdirSync, readFileSync, existsSync } from 'node:fs';
import { createRequire } from 'node:module';
import { join, extname } from 'node:path';

const require = createRequire(import.meta.url);
let chromium;
try { ({ chromium } = require('playwright')); } catch { ({ chromium } = require(`${process.env.NODE_PATH ?? ''}/playwright`)); }

const out = process.argv[2] ?? 'shots';
const lang = process.argv[3] ?? 'en';
mkdirSync(out, { recursive: true });
const dir = new URL('../../app/src/main/assets/companion/', import.meta.url).pathname;
const html = readFileSync(join(dir, 'companion.html'), 'utf8');
const statuses = {};
const types = { '.js': 'text/javascript', '.css': 'text/css', '.ttf': 'font/ttf' };
const page = (res, code, cfg) => {
  res.writeHead(code, { 'Content-Type': 'text/html; charset=utf-8' });
  res.end(html.replace('"__LUXE_CFG__"', JSON.stringify({ ...cfg, lang })));
};
const later = (ms, f) => setTimeout(f, ms);

const server = createServer((req, res) => {
  const [path, query = ''] = req.url.split('?');
  const tok = path.split('/')[2];
  const body = () => new Promise((r) => { const b = []; req.on('data', (c) => b.push(c)); req.on('end', () => r(Buffer.concat(b))); });
  if (req.method === 'GET' && path === '/') return page(res, 200, { kind: 'home' });
  if (req.method === 'GET' && path.startsWith('/a/')) {
    const f = join(dir, path.slice(3));
    if (!existsSync(f)) { res.writeHead(404); return res.end(); }
    res.writeHead(200, { 'Content-Type': types[extname(f)] ?? 'application/octet-stream' });
    return res.end(readFileSync(f));
  }
  if (req.method === 'GET' && path.startsWith('/s/')) {
    res.writeHead(200, { 'Content-Type': 'application/json' });
    return res.end(JSON.stringify(statuses[tok] ?? { state: 'unknown' }));
  }
  if (req.method === 'GET' && path.startsWith('/p/')) return page(res, 200, { kind: 'puck', token: tok, stage: new URLSearchParams(query).get('stage') ?? 'after', maxPx: 1600 });
  if (req.method === 'GET' && path.startsWith('/k/')) return page(res, 200, { kind: 'key', token: tok });
  if (req.method === 'GET' && path.startsWith('/c/')) return page(res, 200, { kind: 'clips', token: tok, model: 'es601' });
  if (req.method === 'GET' && path.startsWith('/x/')) return page(res, 410, { kind: 'expired', what: 'puck' });
  if (req.method === 'POST') {
    return body().then(() => {
      res.writeHead(200, { 'Content-Type': 'application/json' });
      res.end('{"ok":true}');
      if (path.startsWith('/u/')) {
        statuses[tok] = { state: 'analysing' };
        later(1500, () => statuses[tok] = {
          state: 'done', source: 'gemini', issue: 'channeling',
          verdict: lang === 'it' ? 'Canale sul lato sinistro' : 'Channel on the left side',
          checks: lang === 'it'
            ? ['+ Foto nitida', '+ Esposizione corretta', '! Un foro a ore 10: livella e pressa in modo uniforme']
            : ['+ Sharp photo', '+ Exposure fine', '! A pinhole at 10 o\'clock: level and tamp evenly'],
        });
      }
      if (path.startsWith('/k/')) { statuses[tok] = { state: 'testing' }; later(1200, () => statuses[tok] = { state: 'done' }); }
    });
  }
  res.writeHead(404);
  res.end();
});
await new Promise((r) => server.listen(4179, r));
const base = 'http://localhost:4179';

const browser = await chromium.launch();
// A puck seen from above, drawn on a canvas, stands in for the camera.
const draw = await browser.newPage();
const jpeg = Buffer.from((await draw.evaluate(() => {
  const c = document.createElement('canvas'); c.width = c.height = 1200;
  const g = c.getContext('2d');
  g.fillStyle = '#76706a'; g.fillRect(0, 0, 1200, 1200);
  g.fillStyle = '#bfc1c4'; g.beginPath(); g.arc(600, 600, 450, 0, 7); g.fill();
  const r = g.createRadialGradient(560, 520, 40, 600, 600, 400); r.addColorStop(0, '#5a3a22'); r.addColorStop(1, '#2e1d10');
  g.fillStyle = r; g.beginPath(); g.arc(600, 600, 400, 0, 7); g.fill();
  g.fillStyle = '#1b0f07'; g.beginPath(); g.arc(380, 430, 18, 0, 7); g.fill();
  return c.toDataURL('image/jpeg', 0.9);
})).split(',')[1], 'base64');
await draw.close();

for (const theme of ['dark', 'light']) {
  const ctx = await browser.newContext({ viewport: { width: 412, height: 915 }, deviceScaleFactor: 1, colorScheme: theme });
  const p = await ctx.newPage();
  const snap = async (name) => { await p.waitForTimeout(350); await p.screenshot({ path: `${out}/cmp_${name}_${theme}.png` }); };
  await p.goto(`${base}/`); await snap('home');
  await p.goto(`${base}/x/old`); await snap('expired');
  await p.goto(`${base}/p/t1-${theme}`); await snap('puck');
  await p.setInputFiles('input[type=file]', { name: 'puck.jpg', mimeType: 'image/jpeg', buffer: jpeg });
  await p.waitForSelector('.cmp-photo img'); await snap('puck_preview');
  await p.click('.cta-ring');
  await p.waitForSelector('.cmp-wait'); await snap('puck_analysing');
  await p.waitForSelector('.cmp-verdict', { timeout: 8000 }); await p.waitForTimeout(500); await snap('puck_verdict');
  await p.goto(`${base}/k/t2-${theme}`); await snap('key');
  await p.fill('.cmp-field', 'AIzaSyD-example-key-1234567890');
  await p.click('.cta-ring');
  await p.waitForSelector('.cmp-seal.ok', { timeout: 8000 }); await snap('key_ok');
  await p.goto(`${base}/c/t3-${theme}`);
  const clip = (n) => ({ name: n, mimeType: n.endsWith('mp4') ? 'video/mp4' : 'image/jpeg', buffer: Buffer.alloc(200_000) });
  await p.setInputFiles('input[type=file]', ['brew_01.mp4', 'brew_02.mp4', 'brew_poster_01.jpg', 'setup_03.mp4'].map(clip));
  await p.waitForFunction(() => document.querySelectorAll('.cmp-file.ok').length === 4);
  await snap('clips');
  await ctx.close();
}
await browser.close();
server.close();
console.log(`companion shots in ${out}`);
