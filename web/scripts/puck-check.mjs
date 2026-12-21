// The web puck check end to end in Chromium: `npm run build && node scripts/puck-check.mjs [out/dir]`.
// Draws a puck photo in the page, "takes" it through the file input, and checks the on-device verdict (no key), then
// with a key and Gemini answered by a stub (no network): the class is saved and the coach reads it (sour + channeling →
// fix the puck first). Screenshots of the puck screen and the coach on the dock and the phone.
import { spawn } from 'node:child_process';
import { mkdirSync } from 'node:fs';
import { createRequire } from 'node:module';

const require = createRequire(import.meta.url);
let chromium;
try { ({ chromium } = require('playwright')); } catch { ({ chromium } = require(`${process.env.NODE_PATH ?? ''}/playwright`)); }
const out = process.argv[2] ?? 'shots/puck';
mkdirSync(out, { recursive: true });
const server = spawn(process.execPath, ['node_modules/vite/bin/vite.js', 'preview', '--port', '4181', '--strictPort'], { stdio: 'pipe' });
process.on('exit', () => server.kill()); // a failed check must not leave the preview running
await new Promise((r) => server.stdout.on('data', (d) => String(d).includes('4181') && r()));
const url = 'http://localhost:4181/Luxe/';
const now = Date.now();
const shot = { id: 7, atMillis: now - 60_000, drinkId: 'espresso_single', beanId: null, grindUsed: 13, grindRec: 12, strengthDots: 2, brewTemp: 'M',
  seconds: 24.1, firstDripSeconds: 12.0, yieldMl: null, taste: null, recipeId: null, mainStartS: 10.2, doseG: null };
const seed = { 'machine.model': 'es601', 'machine.region': 'eu', 'app.lang': 'en', shots: JSON.stringify([shot]) };

/** A spent puck seen from above: steel rim, dark coffee with grain, three pinholes. Returns a JPEG as base64. */
const drawPuck = () => {
  const c = document.createElement('canvas'); c.width = 1200; c.height = 1200;
  const g = c.getContext('2d');
  g.fillStyle = '#8a8f94'; g.fillRect(0, 0, 1200, 1200);
  g.beginPath(); g.arc(600, 600, 470, 0, 7); g.fillStyle = '#c9ced3'; g.fill();
  g.beginPath(); g.arc(600, 600, 420, 0, 7); g.fillStyle = '#3b2616'; g.fill();
  let s = 3; const r = () => ((s = (s * 16807) % 2147483647) / 2147483647);
  for (let i = 0; i < 40000; i++) { const a = r() * 6.283, d = Math.sqrt(r()) * 415; g.fillStyle = r() > .5 ? '#2a190d' : '#55381f'; g.fillRect(600 + d * Math.cos(a), 600 + d * Math.sin(a), 3, 3); }
  for (const [x, y] of [[520, 480], [700, 650], [610, 760]]) { g.beginPath(); g.arc(x, y, 9, 0, 7); g.fillStyle = '#0d0805'; g.fill(); }
  return c.toDataURL('image/jpeg', .9).split(',')[1];
};

let fail = 0;
const check = (what, ok, got) => { console.log(`${ok ? 'ok  ' : 'FAIL'} ${what}: ${got}`); if (!ok) fail++; };
const browser = await chromium.launch();
for (const [size, viewport] of [['dock', { width: 829, height: 393 }], ['phone', { width: 393, height: 852 }]]) {
  const ctx = await browser.newContext({ viewport, deviceScaleFactor: 2, locale: 'en-GB', colorScheme: 'dark' });
  await ctx.addInitScript((s) => { if (!sessionStorage.getItem('seeded')) { localStorage.clear(); for (const [k, v] of Object.entries(s)) localStorage.setItem(k, v); sessionStorage.setItem('seeded', '1'); } }, seed);
  // Gemini answers from a stub: the page's request is checked, nothing leaves the machine.
  let asked = null;
  await ctx.route('https://generativelanguage.googleapis.com/**', async (route) => {
    asked = { url: route.request().url(), key: route.request().headers()['x-goog-api-key'], body: route.request().postDataJSON() };
    const text = JSON.stringify({ verdict: 'Channeled puck', issue: 'channeling', checks: [{ ok: false, text: 'Pinholes at 11 and 5 o\'clock' }, { ok: true, text: 'Puck intact, no cracks' }, { ok: true, text: 'No standing water' }] });
    await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify({ candidates: [{ content: { parts: [{ text }] } }] }) });
  });
  const page = await ctx.newPage();
  await page.goto(url + '#' + encodeURIComponent(JSON.stringify({ name: 'puck', shot: 7 })));
  await page.waitForTimeout(600);
  await page.screenshot({ path: `${out}/${size}_puck_empty_dark.png` });
  const jpeg = Buffer.from(await page.evaluate(drawPuck), 'base64');
  // 1. No key: photo checks only.
  await page.locator('input[type=file]').setInputFiles({ name: 'puck.jpg', mimeType: 'image/jpeg', buffer: jpeg });
  await page.getByText('Photo received').waitFor({ timeout: 10_000 });
  check(`${size}: on-device checks`, await page.getByText('Sharp focus').isVisible() && await page.getByText('Good exposure').isVisible(), 'exposure + sharpness ok');
  check(`${size}: no Gemini call without a key`, asked == null, asked ? 'called' : 'not called');
  await page.screenshot({ path: `${out}/${size}_puck_device_dark.png` });
  // 2. With a key: Gemini's class is saved.
  // With no key the field starts open; older layouts showed a button first.
  if (await page.getByText('Add Gemini key').isVisible()) await page.getByText('Add Gemini key').click();
  await page.getByPlaceholder('Paste API key').fill('test-key-123');
  await page.getByText('Save', { exact: true }).click();
  await page.locator('input[type=file]').setInputFiles({ name: 'puck.jpg', mimeType: 'image/jpeg', buffer: jpeg });
  await page.getByText('Channeled puck').waitFor({ timeout: 10_000 });
  check(`${size}: Gemini asked with the key, photo and shot context`, asked?.key === 'test-key-123' && asked.url.includes('gemini-3.1-flash-lite') &&
    asked.body.contents[0].parts[1].inline_data.mime_type === 'image/jpeg' && asked.body.contents[0].parts[0].text.includes('24.1 s from START'), asked?.url);
  const issue = await page.evaluate(() => JSON.parse(localStorage.getItem('pucks')).at(-1).issue);
  check(`${size}: class saved on the row`, issue === 'channeling', issue);
  await page.screenshot({ path: `${out}/${size}_puck_gemini_dark.png` });
  // 3. The coach reads it: sour + channeling → fix the puck first.
  await page.getByRole('button', { name: 'Rate taste' }).click();
  await page.getByText('Sour', { exact: true }).click();
  await page.getByText('Fix puck prep first').waitFor({ timeout: 5_000 });
  check(`${size}: coach puts the puck first`, true, 'Fix puck prep first');
  await page.screenshot({ path: `${out}/${size}_coach_puck_dark.png` });
  await page.getByText('Details').click();
  await page.waitForTimeout(400);
  check(`${size}: puck tile in the details`, await page.getByText('Puck: channeling').isVisible(), 'Puck: channeling');
  await page.screenshot({ path: `${out}/${size}_coach_details_puck_dark.png` });
  await ctx.close();
}
await browser.close();
server.kill();
process.exit(fail ? 1 : 0);
