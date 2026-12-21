// The grinder's and the frother's ears on guide steps, end to end in Chromium: `npm run build && node scripts/steps-ear-check.mjs [out/dir]`.
// Feeds a 48 kHz recording to the browser as its microphone: (1) the brew guide's grind step hears a 5 s grind ending
// with the grinder's beep and moves on to Tamp; (2) a latte's froth step hears the start beep, the steam and the three
// end beeps and moves on to Pour. Real time, about 30 s.
import { spawn } from 'node:child_process';
import { mkdirSync, writeFileSync } from 'node:fs';
import { createRequire } from 'node:module';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

const require = createRequire(import.meta.url);
let chromium;
try { ({ chromium } = require('playwright')); } catch { ({ chromium } = require(`${process.env.NODE_PATH ?? ''}/playwright`)); }
const out = process.argv[2] ?? 'shots/steps-ear';
mkdirSync(out, { recursive: true });

const SR = 48_000;
/** room noise + voice, with [a, b) spans of hiss (grinder / steam) and of the 4065 Hz beep. */
function wav(name, seconds, hiss, beeps, hissAmp) {
  const n = Math.round(seconds * SR);
  const pcm = Buffer.alloc(44 + n * 2);
  let seed = 7;
  const rnd = () => { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed / 0x7fffffff * 2 - 1; };
  for (let i = 0; i < n; i++) {
    const t = i / SR;
    let v = 0.004 * rnd() + 0.01 * Math.sin(2 * Math.PI * 220 * t) * (0.5 + 0.5 * Math.sin(2 * Math.PI * 3 * t));
    if (hiss.some(([a, b]) => t >= a && t < b)) v += hissAmp * rnd();
    if (beeps.some(([a, b]) => t >= a && t < b)) v += 0.12 * Math.sin(2 * Math.PI * 4065 * t);
    pcm.writeInt16LE(Math.round(Math.max(-1, Math.min(1, v)) * 32767), 44 + i * 2);
  }
  pcm.write('RIFF', 0); pcm.writeUInt32LE(36 + n * 2, 4); pcm.write('WAVEfmt ', 8); pcm.writeUInt32LE(16, 16);
  pcm.writeUInt16LE(1, 20); pcm.writeUInt16LE(1, 22); pcm.writeUInt32LE(SR, 24); pcm.writeUInt32LE(SR * 2, 28);
  pcm.writeUInt16LE(2, 32); pcm.writeUInt16LE(16, 34); pcm.write('data', 36); pcm.writeUInt32LE(n * 2, 40);
  const f = join(tmpdir(), `luxe-${name}.wav`);
  writeFileSync(f, pcm);
  return f;
}
const grindWav = wav('grind', 14, [[4, 9]], [[8.94, 9.42]], 0.3);
const frothWav = wav('froth', 22, [[4.5, 14]], [[4, 4.5], [14, 14.5], [15, 15.5], [16, 16.5]], 0.05);

const server = spawn(process.execPath, ['node_modules/vite/bin/vite.js', 'preview', '--port', '4184', '--strictPort'], { stdio: 'pipe' });
process.on('exit', () => server.kill());
await new Promise((r) => server.stdout.on('data', (d) => String(d).includes('4184') && r()));
const url = 'http://localhost:4184/Luxe/';
let fail = 0;
const check = (what, ok, got) => { console.log(`${ok ? 'ok  ' : 'FAIL'} ${what}: ${got}`); if (!ok) fail++; };

async function run(file, route, viewport, size, steps) {
  const browser = await chromium.launch({
    args: ['--use-fake-ui-for-media-stream', '--use-fake-device-for-media-stream', `--use-file-for-fake-audio-capture=${file}%noloop`, '--autoplay-policy=no-user-gesture-required'],
  });
  const ctx = await browser.newContext({ viewport, deviceScaleFactor: 2, locale: 'en-GB', colorScheme: 'dark' });
  await ctx.grantPermissions(['microphone'], { origin: 'http://localhost:4184' });
  await ctx.addInitScript(() => {
    if (sessionStorage.getItem('seeded')) return;
    localStorage.clear();
    Object.entries({ 'machine.model': 'es601', 'machine.region': 'eu', 'app.lang': 'en', theme: 'dark' }).forEach(([k, v]) => localStorage.setItem(k, v));
    sessionStorage.setItem('seeded', '1');
  });
  const page = await ctx.newPage();
  const t0 = Date.now();
  await page.goto(url + '#' + encodeURIComponent(JSON.stringify(route)));
  const at = (s) => page.waitForTimeout(Math.max(0, s * 1000 - (Date.now() - t0)));
  for (const [s, what, fn, shot] of steps) {
    await at(s);
    const [ok, got] = await fn(page);
    check(`${size}: ${what}`, ok, got);
    if (shot) await page.screenshot({ path: `${out}/${size}_${shot}_dark.png` });
  }
  await browser.close();
}
const vis = (txt) => async (p) => [await p.getByText(txt, { exact: false }).first().isVisible(), txt];
for (const [size, viewport] of [['dock', { width: 829, height: 393 }], ['phone', { width: 393, height: 852 }]]) {
  await run(grindWav, { name: 'brew', id: 'espresso_single', step: 1 }, viewport, size, [
    [2.5, 'listening on the grind step', vis('Listening for the grinder'), 'grind_listening'],
    [7.5, 'hears the grinder', vis('Grinding…'), 'grind_on'],
    [11.5, 'moves on to Tamp after the grind', async (p) => [await p.locator('.step-title').innerText() === 'Tamp', await p.locator('.step-title').innerText()], 'grind_done'],
  ]);
  await run(frothWav, { name: 'recipe', id: 'recipe_latte', step: 3 }, viewport, size, [
    [2.5, 'listening on the froth step', vis('Listening for the frother'), 'froth_listening'],
    [9, 'frothing since the start beep', vis('Frothing…'), 'froth_on'],
    [18.5, 'moves on to Pour after three beeps', async (p) => { const s = await p.locator('.step-card.open .step-title').innerText(); return [s.startsWith('Pour') || s.startsWith('Swirl'), s]; }, 'froth_done'],
  ]);
}
server.kill();
process.exit(fail ? 1 : 0);
