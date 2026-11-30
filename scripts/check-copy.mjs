// Fails when published text breaks the copy rules in docs/CONTENT.md.
// Runs over tracked files only, so private material cannot trip it.

import { execFileSync } from 'node:child_process';
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, join } from 'node:path';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');

const TEXT = new Set([
  '.md', '.txt', '.js', '.cjs', '.mjs', '.kt', '.kts', '.xml', '.html',
  '.css', '.json', '.yml', '.yaml', '.toml', '.properties', '.gradle', '.sql',
]);

const SKIP = new Set(['package-lock.json']);

// The rulebook and its word lists contain the words they forbid.
const RULEBOOK = new Set(['docs/CONTENT.md', 'scripts/copy-rules.json']);

// Consumer-facing surfaces must not show data-model or implementation terms.
const CONSUMER = new Set([
  'android/app/src/main/res/values/strings.xml',
]);

const rules = JSON.parse(readFileSync(join(root, 'scripts/copy-rules.json'), 'utf8'));

const compile = (list) => list.map(({ pattern, label }) => [new RegExp(pattern, 'i'), label]);
const banned = compile(rules.banned);
const jargon = compile(rules.jargon);
const placeholder = compile(rules.placeholder);

const files = execFileSync('git', ['ls-files', '-z'], { cwd: root, encoding: 'utf8' })
  .split('\0')
  .filter(Boolean)
  .filter((file) => !SKIP.has(file) && TEXT.has(file.slice(file.lastIndexOf('.'))));

const failures = [];

for (const file of files) {
  let source;
  try {
    source = readFileSync(join(root, file), 'utf8');
  } catch {
    continue;
  }
  const checks = RULEBOOK.has(file)
    ? []
    : [...placeholder, ...banned, ...(CONSUMER.has(file) ? jargon : [])];

  source.split(/\r?\n/).forEach((line, index) => {
    if (line.includes('\u2014')) failures.push(`${file}:${index + 1}  em dash (U+2014)`);
    if (line.includes('\u2013')) failures.push(`${file}:${index + 1}  en dash (U+2013)`);
    for (const [pattern, label] of checks) {
      if (pattern.test(line)) failures.push(`${file}:${index + 1}  ${label}`);
    }
  });
}

if (failures.length) {
  console.error('Copy check failed. See docs/CONTENT.md.');
  for (const failure of failures) console.error(`  ${failure}`);
  process.exit(1);
}

console.log(`Copy check passed: ${files.length} tracked text files.`);
