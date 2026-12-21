// The web timer's pump ear, end to end in a real Chromium: `npm run build && node scripts/ear-check.mjs [out/dir]`.
// Writes a 48 kHz recording of a shot (room noise and a voice-like tone, a 1.3 s pump pulse at 3 s, the pre-infusion
// pause, an 18 s main run from 13.3 s), feeds it to the browser as its microphone, opens the timer and lets the ear
// time the shot on its own. Checks the saved shot (total ≈ 28.3 s, extraction start ≈ 10.3 s) and takes screenshots
// while listening, in the pre-infusion, in the main run and when done. Takes about 40 s (it runs in real time).
import { spawn } from 'node:child_process';
import { mkdirSync, writeFileSync } from 'node:fs';
import { createRequire } from 'node:module';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

const require = createRequire(import.meta.url);
let chromium;
try { ({ chromium } = require('playwright')); } catch { ({ chromium } = require(`${process.env.NODE_PATH ?? ''}/playwright`)); }
const out = process.argv[2] ?? 'shots/ear';
mkdirSync(out, { recursive: true });

// The recording.
const SR = 48_000, mains = 50;
const segs = [['room', 3.0], ['pump', 1.3], ['room', 9.0], ['pump', 18.0], ['room', 6.0]];
const n = Math.round(segs.reduce((a, [, d]) => a + d, 0) * SR);
const pcm = Buffer.alloc(44 + n * 2);
let seed = 7, i = 0;
const rnd = () => { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed / 0x7fffffff * 2 - 1; };
for (const [kind, d] of segs) for (let k = 0, m = Math.round(d * SR); k < m; k++, i++) {
  const t = i / SR;
  let v = 0.02 * rnd() + 0.02 * Math.sin(2 * Math.PI * 220 * t) * (0.5 + 0.5 * Math.sin(2 * Math.PI * 3 * t));
  if (kind === 'pump') v += 0.25 * (Math.sin(2 * Math.PI * mains * t) + 0.3 * Math.sin(2 * Math.PI * 2 * mains * t));
  pcm.writeInt16LE(Math.round(Math.max(-1, Math.min(1, v)) * 32767), 44 + i * 2);
}
pcm.write('RIFF', 0); pcm.writeUInt32LE(36 + n * 2, 4); pcm.write('WAVEfmt ', 8); pcm.writeUInt32LE(16, 16);
pcm.writeUInt16LE(1, 20); pcm.writeUInt16LE(1, 22); pcm.writeUInt32LE(SR, 24); pcm.writeUInt32LE(SR * 2, 28);
pcm.writeUInt16LE(2, 32); pcm.writeUInt16LE(16, 34); pcm.write('data', 36); pcm.writeUInt32LE(n * 2, 40);
const wav = join(tmpdir(), 'luxe-ear-check.wav');
writeFileSync(wav, pcm);

const server = spawn(process.execPath, ['node_modules/vite/bin/vite.js', 'preview', '--port', '4179', '--strictPort'], { stdio: 'pipe' });
process.on('exit', () => server.kill()); // a failed check must not leave the preview running
await new Promise((r) => server.stdout.on('data', (d) => String(d).includes('4179') && r()));
const url = 'http://localhost:4179/Luxe/';
const browser = await chromium.launch({
  args: ['--use-fake-ui-for-media-stream', '--use-fake-device-for-media-stream', `--use-file-for-fake-audio-capture=${wav}%noloop`, '--autoplay-policy=no-user-gesture-required'],
});
const ctx = await browser.newContext({ viewport: { width: 829, height: 393 }, deviceScaleFactor: 2, locale: 'en-GB', colorScheme: 'dark' });
await ctx.grantPermissions(['microphone'], { origin: 'http://localhost:4179' });
await ctx.addInitScript(() => {
  if (sessionStorage.getItem('seeded')) return;
  localStorage.clear();
  Object.entries({ 'machine.model': 'es601', 'machine.region': 'eu', 'app.lang': 'en', theme: 'dark' }).forEach(([k, v]) => localStorage.setItem(k, v));
  sessionStorage.setItem('seeded', '1');
});
const page = await ctx.newPage();
const t0 = Date.now();
await page.goto(url + '#' + encodeURIComponent(JSON.stringify({ name: 'timer', id: 'espresso_single' })));
const at = (s) => page.waitForTimeout(Math.max(0, s * 1000 - (Date.now() - t0)));
let fail = 0;
const check = (what, ok, got) => { console.log(`${ok ? 'ok  ' : 'FAIL'} ${what}: ${got}`); if (!ok) fail++; };
await at(1.5);
check('listening before the pump', await page.getByText('Listening for the pump').isVisible(), 'ear row shown');
await page.screenshot({ path: `${out}/dock_timer_listening_dark.png` });
await at(8);
check('started by the pulse, in pre-infusion', await page.getByText('Pre-infusion · s').isVisible(), 'pre-infusion label');
await page.screenshot({ path: `${out}/dock_timer_pre_dark.png` });
await at(22);
check('main run', await page.getByText('Extraction · s').isVisible(), 'extraction label');
await page.screenshot({ path: `${out}/dock_timer_main_dark.png` });
await at(36);
const shot = await page.evaluate(() => JSON.parse(localStorage.getItem('shots') ?? '[]').at(-1));
check('stopped by the pump', await page.getByRole('button', { name: 'Rate taste' }).isEnabled(), 'taste button on');
check('total ≈ 28.3 s', shot && Math.abs(shot.seconds - 28.3) < 0.6, shot?.seconds);
check('extraction from ≈ 10.3 s', shot && shot.mainStartS != null && Math.abs(shot.mainStartS - 10.3) < 0.6, shot?.mainStartS);
await page.screenshot({ path: `${out}/dock_timer_heard_done_dark.png` });
await browser.close();
server.kill();
process.exit(fail ? 1 : 0);
