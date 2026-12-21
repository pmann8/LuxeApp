// Screenshots of the real web build: `npm run build && npm run shots [-- out/dir]`.
// Starts `vite preview`, seeds a lived-in log (like AllScreensShots on the phone), opens each screen by its hash
// route and writes PNGs: dark and light, portrait phone (393×852) and the dock's landscape (829×393).
import { spawn } from 'node:child_process';
import { mkdirSync } from 'node:fs';
import { createRequire } from 'node:module';

const require = createRequire(import.meta.url);
let chromium;
try { ({ chromium } = require('playwright')); } catch { ({ chromium } = require(`${process.env.NODE_PATH ?? ''}/playwright`)); }

const out = process.argv[2] ?? 'shots';
const only = process.argv[3]?.split(',');
mkdirSync(out, { recursive: true });
const server = spawn(process.execPath, ['node_modules/vite/bin/vite.js', 'preview', '--port', '4178', '--strictPort'], { stdio: 'pipe' });
process.on('exit', () => server.kill()); // a failed check must not leave the preview running
await new Promise((r) => server.stdout.on('data', (d) => String(d).includes('4178') && r()));
const url = 'http://localhost:4178/Luxe/';

const H = 3_600_000, D = 24 * H, now = Date.now();
const shot = (id, ago, drinkId, seconds, yieldMl, grindUsed, taste, extra = {}) => ({
  id, atMillis: now - ago, drinkId, beanId: 1, grindUsed, grindRec: 12, strengthDots: 2, brewTemp: 'M',
  seconds, firstDripSeconds: 14.1, yieldMl, taste, recipeId: null, mainStartS: null, doseG: null, ...extra,
});
const seed = {
  'machine.model': 'es601', 'machine.region': 'eu', 'app.lang': 'en',
  'care.filter': String(Math.floor(now / 86_400_000) - 40), 'care.clean': String(Math.floor(now / 86_400_000) - 12), 'care.hd': '3',
  'grind.mine.1.espresso_single': '13', 'grind.rec.1.espresso_single': '12', 'grind.rec.1.espresso_double': '12',
  'grind.mine.1.americano_single': '14', 'grind.rec.1.americano_double': '13', 'temp.1': 'LO',
  beans: JSON.stringify([
    { id: 1, name: 'Mokador 100% Arabica', roastEpochDay: Math.floor(now / 86_400_000) - 24, active: true },
    { id: 2, name: 'Lavazza Super Crema', roastEpochDay: -1, active: false },
    { id: 3, name: 'Gardelli Ethiopia', roastEpochDay: Math.floor(now / 86_400_000) - 120, active: false },
  ]),
  shots: JSON.stringify([
    shot(1, 2 * D + 2 * H, 'espresso_single', 29.4, 30, 12, 'balanced'),
    shot(2, 2 * D, 'espresso_single', 31.0, 31, 12, 'balanced'),
    shot(3, D + 4 * H, 'espresso_double', 31.1, 31, 12, 'balanced'),
    shot(4, D, 'espresso_single', 30.2, 30, 12, 'balanced'),
    shot(5, 5 * H, 'espresso_double', 30.5, 44, 12, 'balanced', { recipeId: 'recipe_cappuccino' }),
    shot(6, 2 * H, 'espresso_single', 37.7, 29, 13, 'bitter'),
    shot(7, 5 * 60_000, 'espresso_single', 32.8, 32, 13, null),
  ]),
  // A kitchen like AllScreensShots: oat milk and a few sauces in, vanilla syrup not (the Menu's unlock line names it).
  ...Object.fromEntries(['oat', 'caramel', 'chocolate', 'honey', 'cinnamon', 'cocoa', 'cream', 'tonic'].map((i) => [`inv.${i}`, '1'])),
  // Two drinks of the owner's own (MY_LATTE / MY_ICED in AllScreensShots).
  'mydrink.my_c': JSON.stringify({ name: 'Vanilla oat latte', base: 'espresso_double', milk: 180, froth: 'STEAMED', ice: false, plant: true, cupx: [{ k: 'VANILLA_SYRUP', t: 1, x: '' }], topx: [{ k: 'CINNAMON', t: 0, x: '' }] }),
  'mydrink.my_b': JSON.stringify({ name: 'Iced caramel latte', base: 'espresso_double', milk: 160, ice: true, plant: false, cupx: [{ k: 'CARAMEL_SAUCE', t: 2, x: '' }], topx: [{ k: 'CARAMEL_DRIZZLE', t: 0, x: '' }, { k: 'WHIPPED_CREAM', t: 0, x: '' }] }),
  'inv.oat.note': 'Oatly Barista', 'inv.chocolate.note': 'Lindt 70%',
  made: `froth_thick@${now - 3 * H};recipe_cortado@${now - 4 * H}`,
  // The bitter shot's after photo, read by Gemini (its JPEG is not seeded: the bezel shows empty).
  pucks: JSON.stringify([{ id: 1, atMillis: now - 2 * H, shotId: 6, stage: 'after', photo: 'none', verdict: 'Compact puck', checks: '+Dry surface\n!Dirty rim at 3 o\'clock', source: 'gemini', issue: 'ok' }]),
};
const screens = {
  home: { name: 'home' },
  guest_home: { name: 'guest' },
  guest_pin: { name: 'guest' },
  menu: { name: 'home', cat: 'menu' },
  home_iced: { name: 'home', cat: 'cold' },
  unlock: { name: 'unlock' },
  mine_new: { name: 'mine' },
  mine_edit: { name: 'mine', id: 'my_c' },
  mine_milk: { name: 'mine', id: 'my_c', page: 1 },
  mine_glass: { name: 'mine', id: 'my_b', page: 2 },
  mine_top: { name: 'mine', id: 'my_b', page: 3 },
  mine_name: { name: 'mine', page: 4 },
  mine_recipe: { name: 'recipe', id: 'my_c', step: 0 },
  inventory: { name: 'inventory' },
  brew: { name: 'brew', id: 'espresso_single' },
  brew_tamp: { name: 'brew', id: 'espresso_single', step: 2 },
  brew_basket: { name: 'brew', id: 'espresso_single', step: 0 },
  brew_grind: { name: 'brew', id: 'espresso_single', step: 1 },
  brew_lock: { name: 'brew', id: 'espresso_single', step: 3 },
  brew_select: { name: 'brew', id: 'espresso_single', step: 4 },
  brew_grind: { name: 'brew', id: 'espresso_single', step: 1 },
  recipe: { name: 'recipe', id: 'recipe_flat_white', step: 0 },
  aulait_fill: { name: 'recipe', id: 'recipe_cafe_au_lait', step: 3 },
  timer: { name: 'timer', id: 'espresso_single' },
  timer_run: { name: 'timer', id: 'espresso_single' },
  timer_done: { name: 'timer', id: 'espresso_single' },
  coach_ask: { name: 'coach', shot: 7 },
  coach_bitter: { name: 'coach', shot: 6 },
  coach_details: { name: 'coach', shot: 6, details: true },
  log: { name: 'log' },
  beans: { name: 'beans' },
  care: { name: 'care' },
  care_clean: { name: 'care', topic: 'clean' },
  beans_edit: { name: 'beans', edit: 'edit', id: 1 },
  beans_new: { name: 'beans', edit: 'new' },
  beans_switch: { name: 'beans', edit: 'switch', id: 2 },
  settings: { name: 'setup' },
  puck: { name: 'puck', id: 'espresso_single' },
  puck_after: { name: 'puck', shot: 7 },
  puck_verdict: { name: 'puck', shot: 6 },
  puck_nokey: { name: 'puck', id: 'espresso_single' },
};
const allSizes = {
  phone: { width: 393, height: 852 }, dock: { width: 829, height: 393 },
  // iPhones on their side, with the safe-area insets iOS reports (notch on one side, the same inset mirrored on the
  // other, home bar at the bottom). Chromium has no notch, so the insets are set on the --sa-* properties instead.
  // They run as mobile, so the viewport tag (fit.ts) scales the dock's layout down to them as on the phone.
  iphone: { width: 812, height: 375, sa: { l: 44, r: 44, b: 21 }, mobile: true },
  iphone_safari: { width: 812, height: 330, sa: { l: 44, r: 44, b: 21 }, mobile: true },
  iphone_max: { width: 932, height: 430, sa: { l: 59, r: 59, b: 21 }, mobile: true },
  iphone_se: { width: 667, height: 375, mobile: true },
};
// SHOTS_SIZES=iphone,iphone_se picks others; phone and dock by default.
const sizes = Object.fromEntries((process.env.SHOTS_SIZES ?? 'phone,dock').split(',').map((k) => [k, allSizes[k]]));

const browser = await chromium.launch();
for (const [size, { sa, mobile, ...viewport }] of Object.entries(sizes)) for (const theme of ['dark', 'light']) {
  const ctx = await browser.newContext({ viewport, deviceScaleFactor: 2, locale: 'en-GB', colorScheme: theme,
    ...(mobile ? { isMobile: true, hasTouch: true, screen: viewport } : {}) });
  // On 'interactive', before the app's module runs (fit.ts reads the insets at start, as iOS gives them at once).
  if (sa) await ctx.addInitScript((sa) => document.addEventListener('readystatechange', () => {
    if (document.readyState !== 'interactive') return;
    const st = document.createElement('style');
    st.textContent = `:root:root { ${Object.entries(sa).map(([k, v]) => `--sa-${k}: ${v}px;`).join(' ')} }`;
    document.head.append(st);
  }), sa);
  // Every screen starts from the same seeded log (a timed shot on one page must not show up in the next one's log).
  await ctx.addInitScript((s) => { if (!sessionStorage.getItem('seeded')) { localStorage.clear(); for (const [k, v] of Object.entries(s)) localStorage.setItem(k, v); sessionStorage.setItem('seeded', '1'); } }, { ...seed, theme });
  for (const [name, route] of Object.entries(screens)) {
    if (only && !only.includes(name)) continue;
    const page = await ctx.newPage();
    // The timer runs on a fake clock: a whole shot (first drop at 14.1 s, stop at 32.2 s) in no time.
    if (name.startsWith('timer_')) await page.clock.install();
    // Puck screens: a Gemini key set, except the one that shows the check switched off.
    if (name.startsWith('puck')) await page.addInitScript((on) => { if (on) localStorage.setItem('gemini.key', 'test-key'); else localStorage.removeItem('gemini.key'); }, name !== 'puck_nokey');
    if (name.startsWith('guest_')) await page.addInitScript(() => localStorage.setItem('guest.on', 'on'));
    await page.goto(url + '#' + encodeURIComponent(JSON.stringify(route)));
    if (name.startsWith('timer_')) {
      await page.getByRole('button', { name: 'Start', exact: true }).click();
      await page.clock.runFor(14_100);
      await page.getByRole('button', { name: 'First drip', exact: true }).click();
      await page.clock.runFor(name === 'timer_done' ? 18_100 : 9_000);
      if (name === 'timer_done') await page.getByRole('button', { name: 'Stop', exact: true }).click();
      await page.clock.runFor(200);
    }
    if (name === 'guest_pin') await page.locator('.top-actions button').click();
    await page.waitForTimeout(name.startsWith('brew_') ? 3000 : 1200);
    await page.screenshot({ path: `${out}/${size}_${name}_${theme}.png` });
    if (process.env.SHOTS_LOG) console.log(size, name, theme, await page.evaluate(() => [innerWidth, visualViewport.scale, document.documentElement.scrollWidth, document.documentElement.scrollHeight]));
    if (name.startsWith('guest_')) await page.evaluate(() => localStorage.removeItem('guest.on'));
    await page.close();
  }
  await ctx.close();
}
await browser.close();
server.kill();
console.log(`shots in ${out}/`);
process.exit(0);
