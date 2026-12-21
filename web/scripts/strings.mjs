// Copies the Android app's strings (7 languages) into the web app, so both say the same words.
// Run by `npm run strings` (and before dev/build). Source: app/src/main/res/values{,-it,-de,-cs,-es,-pt,-fr}/strings.xml.
import { readFileSync, writeFileSync, mkdirSync } from 'node:fs';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url));
const res = resolve(here, '../../app/src/main/res');
const out = resolve(here, '../src/gen');

function unescape(s) {
  return s
    .replace(/^"(.*)"$/s, '$1')
    .replace(/\\n/g, '\n').replace(/\\'/g, "'").replace(/\\"/g, '"').replace(/\\@/g, '@').replace(/\\\?/g, '?')
    .replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&quot;/g, '"').replace(/&apos;/g, "'").replace(/&amp;/g, '&');
}

function parse(file) {
  const xml = readFileSync(file, 'utf8').replace(/<!--[\s\S]*?-->/g, '');
  const map = {};
  for (const m of xml.matchAll(/<string\s+name="([^"]+)"[^>]*>([\s\S]*?)<\/string>/g)) map[m[1]] = unescape(m[2].trim());
  for (const m of xml.matchAll(/<plurals\s+name="([^"]+)"[^>]*>([\s\S]*?)<\/plurals>/g)) {
    for (const q of m[2].matchAll(/<item\s+quantity="([^"]+)">([\s\S]*?)<\/item>/g)) map[`${m[1]}#${q[1]}`] = unescape(q[2].trim());
  }
  return map;
}

const LANGS = [
  ['en', 'values'],
  ['it', 'values-it'],
  ['de', 'values-de'],
  ['cs', 'values-cs'],
  ['es', 'values-es'],
  ['pt', 'values-pt'],
  ['fr', 'values-fr'],
];

mkdirSync(out, { recursive: true });
const counts = [];
for (const [code, dir] of LANGS) {
  const data = parse(`${res}/${dir}/strings.xml`);
  writeFileSync(`${out}/strings.${code}.json`, JSON.stringify(data, null, 0));
  counts.push(`${Object.keys(data).length} ${code}`);
}
console.log(`strings: ${counts.join(', ')}`);
