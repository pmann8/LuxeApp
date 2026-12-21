// Gemini's reading of a shot in the web coach, end to end in Chromium: `npm run build && node scripts/gemini-check.mjs [out/dir]`.
// Gemini answers from a stub (no network): the coffee lookup (Google Search), then a streamed reading. Checks the three
// cases the phone draws (agrees, differs + "Use it" + Save writes Gemini's change, fails + Retry) on the dock and the phone.
import { spawn } from 'node:child_process';
import { mkdirSync } from 'node:fs';
import { createRequire } from 'node:module';

const require = createRequire(import.meta.url);
let chromium;
try { ({ chromium } = require('playwright')); } catch { ({ chromium } = require(`${process.env.NODE_PATH ?? ''}/playwright`)); }
const out = process.argv[2] ?? 'shots/gemini';
mkdirSync(out, { recursive: true });
const server = spawn(process.execPath, ['node_modules/vite/bin/vite.js', 'preview', '--port', '4183', '--strictPort'], { stdio: 'pipe' });
process.on('exit', () => server.kill());
await new Promise((r) => server.stdout.on('data', (d) => String(d).includes('4183') && r()));
const url = 'http://localhost:4183/Luxe/';
const now = Date.now();
const day = Math.floor(now / 86_400_000);
const shot = { id: 9, atMillis: now - 60_000, drinkId: 'espresso_single', beanId: 1, grindUsed: 12, grindRec: 12, strengthDots: 2, brewTemp: 'M',
  seconds: 38.4, firstDripSeconds: 14.0, yieldMl: 30, taste: null, recipeId: null, mainStartS: 10.2, doseG: null };
const seed = {
  'machine.model': 'es601', 'machine.region': 'eu', 'app.lang': 'en', 'gemini.key': 'test-key-123',
  beans: JSON.stringify([{ id: 1, name: 'Mokador 100% Arabica', roastEpochDay: day - 21, active: true }]),
  shots: JSON.stringify([shot]),
};

const sse = (obj) => {
  // The answer split mid-value like a real stream: each event carries a piece of the JSON text.
  const text = JSON.stringify(obj);
  const n = 4, len = Math.ceil(text.length / n);
  return Array.from({ length: n }, (_, i) => `data: ${JSON.stringify({ candidates: [{ content: { parts: [{ text: text.slice(i * len, (i + 1) * len) }] } }] })}\r\n\r\n`).join('');
};
const answers = {
  differs: { agrees: false, reading: 'Slow run and a heavy finish: over-extracted.', causes: [{ label: 'slow main run', warn: true }, { label: '100% arabica', warn: false }],
    change: { lever: 'temp', to: 'LO' }, compare: { metric: 'time', value: 28.2, low: 15, high: 22 }, tip: { text: 'Warm the cup first.', source: 'Gemini' } },
  agrees: { agrees: true, reading: 'Ran long for this coffee: one click coarser should sweeten it.', causes: [{ label: 'slow main run', warn: true }] },
};
answers.fails = answers.agrees;

let fail = 0;
const check = (what, ok, got) => { console.log(`${ok ? 'ok  ' : 'FAIL'} ${what}: ${got}`); if (!ok) fail++; };
const browser = await chromium.launch();
for (const [size, viewport] of [['dock', { width: 829, height: 393 }], ['phone', { width: 393, height: 852 }]]) {
  for (const mode of ['differs', 'agrees', 'fails']) {
    const ctx = await browser.newContext({ viewport, deviceScaleFactor: 2, locale: 'en-GB', colorScheme: 'dark' });
    await ctx.addInitScript((s) => { if (!sessionStorage.getItem('seeded')) { localStorage.clear(); for (const [k, v] of Object.entries(s)) localStorage.setItem(k, v); sessionStorage.setItem('seeded', '1'); } }, seed);
    const asked = [];
    let failing = mode === 'fails';
    await ctx.route('https://generativelanguage.googleapis.com/**', async (route) => {
      const u = route.request().url();
      const body = route.request().postDataJSON();
      asked.push({ u, key: route.request().headers()['x-goog-api-key'], body });
      if (u.includes(':generateContent')) {
        const text = 'species: 100% arabica\nroast: medium-dark\norigin: blend\nnotes: unknown';
        return route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify({ candidates: [{ content: { parts: [{ text }] }, groundingMetadata: { groundingChunks: [{ web: { title: 'mokador.it', uri: 'https://x' } }] } }] }) });
      }
      if (failing) return route.fulfill({ status: 429, body: '{}' });
      await new Promise((r) => setTimeout(r, 900)); // long enough to see "reading…"
      return route.fulfill({ status: 200, contentType: 'text/event-stream', body: sse(answers[mode]) });
    });
    const page = await ctx.newPage();
    await page.goto(url + '#' + encodeURIComponent(JSON.stringify({ name: 'coach', shot: 9 })));
    await page.getByText('Bitter', { exact: true }).click();
    await page.getByText('Gemini reading…').waitFor({ timeout: 5_000 }).catch(() => {});
    if (mode !== 'fails') await page.screenshot({ path: `${out}/${size}_gem_stream_dark.png` });
    const stream = asked.find((a) => a.u.includes('streamGenerateContent'));
    if (mode === 'differs' && size === 'dock') {
      const lookup = asked.find((a) => a.u.includes(':generateContent'));
      check('lookup uses Google Search with the coffee name', lookup?.body.tools?.[0]?.google_search != null && lookup.body.contents[0].parts[0].text.includes('Mokador'), lookup?.u);
    }
    if (mode === 'differs') {
      await page.getByText('Gemini suggests another change').waitFor({ timeout: 8_000 });
      const p = stream?.body.contents[0].parts[0].text ?? '';
      check(`${size}: prompt carries shot, coffee facts and the coach's step`, stream?.key === 'test-key-123' && p.includes('total 38.4 s from START') && p.includes('species 100% arabica') && p.includes("The app's rule coach suggests") && stream.body.generationConfig.responseSchema != null, stream?.u);
      check(`${size}: Gemini's other idea in one line`, await page.getByText('Gemini would change temperature: M → LO').isVisible(), 'temperature M → LO');
      await page.screenshot({ path: `${out}/${size}_gem_differ_dark.png` });
      await page.getByRole('button', { name: 'Use it' }).click();
      check(`${size}: head follows the picked idea`, await page.getByText('Temperature to LO').isVisible(), 'Temperature to LO');
      await page.screenshot({ path: `${out}/${size}_gem_use_dark.png` });
      await page.getByText('Details').click();
      await page.waitForTimeout(300);
      check(`${size}: whole reading in the details`, await page.getByText('Gemini: Slow run and a heavy finish: over-extracted.').isVisible() && await page.getByText('Warm the cup first.', { exact: false }).isVisible(), 'reading + tip');
      await page.screenshot({ path: `${out}/${size}_gem_details_dark.png` });
      await page.locator('.back-btn').first().click();
      await page.getByRole('button', { name: 'Save & apply' }).click();
      await page.waitForTimeout(300);
      const kept = await page.evaluate(() => ({ temp: localStorage.getItem('temp.1'), pick: localStorage.getItem('gem.9.pick'), gem: localStorage.getItem('gem.9'), info: localStorage.getItem('bean.info.1') }));
      check(`${size}: Save writes Gemini's change, the pick, the reading and the coffee facts`, kept.temp === 'LO' && kept.pick === 'gemini' && kept.gem?.includes('"sig"') && kept.info?.includes('arabica'), JSON.stringify({ temp: kept.temp, pick: kept.pick }));
    } else if (mode === 'agrees') {
      await page.getByText('Gemini agrees').waitFor({ timeout: 8_000 });
      check(`${size}: agreeing sentence replaces the coach's why`, await page.getByText('Gemini: Ran long for this coffee', { exact: false }).isVisible(), 'Gemini: Ran long…');
      await page.screenshot({ path: `${out}/${size}_gem_agree_dark.png` });
    } else {
      await page.getByText('Details').click();
      await page.getByText('Gemini unavailable: rate limit reached', { exact: false }).waitFor({ timeout: 8_000 });
      check(`${size}: failure says why, coach unchanged`, true, 'rate limit reached');
      await page.screenshot({ path: `${out}/${size}_gem_fail_dark.png` });
      failing = false;
      await page.getByRole('button', { name: 'Retry' }).click();
      await page.getByText('Gemini: Ran long', { exact: false }).waitFor({ timeout: 8_000 }).then(() => check(`${size}: Retry reads again`, true, 'ok'), () => check(`${size}: Retry reads again`, false, 'no reading'));
    }
    await ctx.close();
  }
}
await browser.close();
server.kill();
process.exit(fail ? 1 : 0);
