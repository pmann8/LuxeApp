// The brew guide's photos and clips in Chromium: `npm run build && node scripts/guide-check.mjs`.
// Checks that each ES601 step points at Ninja's photo on Ninja's own server and that "?" opens the step's segment
// of the official video (the player itself is not loaded: YouTube is answered by a stub, so this runs offline too).
import { spawn } from 'node:child_process';
import { createRequire } from 'node:module';

const require = createRequire(import.meta.url);
let chromium;
try { ({ chromium } = require('playwright')); } catch { ({ chromium } = require(`${process.env.NODE_PATH ?? ''}/playwright`)); }
const server = spawn(process.execPath, ['node_modules/vite/bin/vite.js', 'preview', '--port', '4182', '--strictPort'], { stdio: 'pipe' });
process.on('exit', () => server.kill()); // a failed check must not leave the preview running
await new Promise((r) => server.stdout.on('data', (d) => String(d).includes('4182') && r()));
const browser = await chromium.launch();
const ctx = await browser.newContext({ viewport: { width: 829, height: 393 }, locale: 'en-GB' });
await ctx.addInitScript(() => { localStorage.setItem('machine.model', 'es601'); localStorage.setItem('machine.region', 'eu'); localStorage.setItem('app.lang', 'en'); });
await ctx.route('https://www.youtube-nocookie.com/**', (r) => r.fulfill({ status: 200, contentType: 'text/html', body: '<body style="background:#000"></body>' }));
await ctx.route('https://assets.sharkninja.com/**', (r) => r.fulfill({ status: 200, contentType: 'image/svg+xml', body: '<svg xmlns="http://www.w3.org/2000/svg" width="1600" height="1600"><rect width="1600" height="1600" fill="#777"/></svg>' }));
let fail = 0;
const check = (what, ok, got) => { console.log(`${ok ? 'ok  ' : 'FAIL'} ${what}: ${got}`); if (!ok) fail++; };
const expect = { 1: ['ES601_01', '143', '151'], 2: [null, '153', '161'], 3: ['ES601_01', '180', '188'], 4: ['ES601_01', '199', '204'], 5: ['ES601_04', '212', '217'], 6: ['ES601_04', '218', '222'] };
let page;
for (const [n, [photo, from, to]] of Object.entries(expect)) {
  page = await ctx.newPage();
  await page.goto(`http://localhost:4182/Luxe/#${encodeURIComponent(JSON.stringify({ name: 'brew', id: 'espresso_single', step: Number(n) - 1 }))}`);
  await page.waitForTimeout(300);
  const src = await page.locator('.step-card .gphoto img').getAttribute('src').catch(() => null);
  check(`step ${n} photo`, photo ? src?.startsWith('https://assets.sharkninja.com/') && src.endsWith(`${photo}.jpg`) : src == null, src ?? 'none (grind: from the dial)');
  await page.getByLabel('Show step clip').click();
  const frame = await page.locator('.clip-over iframe').getAttribute('src');
  check(`step ${n} clip`, frame.startsWith('https://www.youtube-nocookie.com/embed/DIwZvdYx9jo?') && frame.includes(`start=${from}&end=${to}`) && frame.includes('mute=1'), frame.split('?')[1].slice(0, 30));
  // A tap on the video itself (YouTube's Skip ad) must not close it; only the close button or a tap outside does.
  await page.locator('.clip-box').click({ position: { x: 20, y: 20 } });
  check(`step ${n} tap on clip keeps it`, (await page.locator('.clip-over').count()) === 1, 'still open');
  await page.locator('.clip-close').click();
  check(`step ${n} clip closes`, (await page.locator('.clip-over').count()) === 0, 'close button');
  await page.close();
}
// Walk the steps in one page, as a person does: steps 3 and 4 reuse step 1's photo, which is then already cached and
// used to stay hidden (David, 2026-12-16).
page = await ctx.newPage();
await page.goto(`http://localhost:4182/Luxe/#${encodeURIComponent(JSON.stringify({ name: 'brew', id: 'espresso_single', step: 0 }))}`);
for (const n of [1, 2, 3, 4, 5, 6]) {
  await page.waitForTimeout(400);
  if (n !== 2) {
    const shown = await page.locator('.step-card .gp-layer').evaluate((el) => getComputedStyle(el).visibility !== 'hidden').catch(() => false);
    check(`walk: step ${n} photo shown`, shown, shown ? 'visible' : 'hidden');
  }
  if (n < 6) await page.locator('.step-card .cta-ring').first().click();
}
await page.close();
await ctx.addInitScript(() => localStorage.setItem('machine.model', 'es701'));
page = await ctx.newPage();
await page.goto(`http://localhost:4182/Luxe/#${encodeURIComponent(JSON.stringify({ name: 'brew', id: 'espresso_single', step: 3 }))}`);
await page.waitForTimeout(300);
check('ES701 lock: its own photo, no clip', (await page.locator('.step-card .gphoto img').getAttribute('src')).endsWith('ES701_01.jpg') && (await page.getByLabel('Show step clip').count()) === 0, 'photo only');
await browser.close();
server.kill();
process.exit(fail ? 1 : 0);
