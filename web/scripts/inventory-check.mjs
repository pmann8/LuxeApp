// My inventory in Chromium, tapped as on a phone: `npm run build && npm run check:inventory`.
// Every ingredient must take a tap (nothing lying over it), change its tick and keep it after a reload, on a phone
// held upright, on its side and on the dock. A tap goes to whatever is on top at that point, as a finger's does.
import { spawn } from 'node:child_process';
import { createRequire } from 'node:module';

const require = createRequire(import.meta.url);
let chromium;
try { ({ chromium } = require('playwright')); } catch { ({ chromium } = require(`${process.env.NODE_PATH ?? ''}/playwright`)); }
const server = spawn(process.execPath, ['node_modules/vite/bin/vite.js', 'preview', '--port', '4186', '--strictPort'], { stdio: 'pipe' });
process.on('exit', () => server.kill()); // a failed check must not leave the preview running
await new Promise((r) => server.stdout.on('data', (d) => String(d).includes('4186') && r()));
const browser = await chromium.launch();
let fail = 0;
const check = (what, ok, got) => { console.log(`${ok ? 'ok  ' : 'FAIL'} ${what}: ${got}`); if (!ok) fail++; };
const sizes = { phone: { width: 393, height: 852 }, side: { width: 812, height: 375 }, dock: { width: 829, height: 393 } };
for (const [size, viewport] of Object.entries(sizes)) {
  const ctx = await browser.newContext({ viewport, screen: viewport, isMobile: true, hasTouch: true, locale: 'en-GB' });
  await ctx.addInitScript(() => { localStorage.setItem('machine.model', 'es601'); localStorage.setItem('machine.region', 'eu'); localStorage.setItem('app.lang', 'en'); });
  const page = await ctx.newPage();
  // Reopened by its route after a blank page: a plain reload of the app starts on Home.
  const open = async () => {
    await page.goto('about:blank');
    await page.goto(`http://localhost:4186/Luxe/#${encodeURIComponent(JSON.stringify({ name: 'inventory' }))}`);
  };
  await open();
  await page.locator('.tick-chip').first().waitFor();
  await page.waitForTimeout(400);
  const chips = page.locator('.tick-chip');
  const n = await chips.count();
  const state = () => chips.evaluateAll((els) => els.map((e) => e.getAttribute('aria-pressed') === 'true'));
  const before = await state();
  const dead = [];
  for (let i = 0; i < n; i++) {
    const chip = chips.nth(i);
    await chip.scrollIntoViewIfNeeded();
    const b = await chip.boundingBox();
    await page.touchscreen.tap(b.x + b.width / 2, b.y + b.height / 2);
    await page.waitForTimeout(20);
    if ((await chip.getAttribute('aria-pressed') === 'true') === before[i]) dead.push(await chip.innerText());
  }
  check(`${size}: every ingredient takes a tap`, n > 0 && !dead.length, dead.length ? `${dead.length} of ${n} dead: ${dead.join(', ')}` : `${n} ticked or unticked`);
  await open();
  await chips.first().waitFor();
  const after = await state();
  check(`${size}: kept after a reload`, after.every((v, i) => v !== before[i]), `${after.filter((v, i) => v !== before[i]).length} of ${n}`);
  const hit = await page.locator('.sub-head .back').evaluate((el) => { const r = el.getBoundingClientRect(); return el.contains(document.elementFromPoint(r.x + r.width / 2, r.y + r.height / 2)); });
  check(`${size}: back button reachable`, hit, hit ? 'on top' : 'covered');
  await ctx.close();
}
await browser.close();
server.kill();
process.exit(fail ? 1 : 0);
