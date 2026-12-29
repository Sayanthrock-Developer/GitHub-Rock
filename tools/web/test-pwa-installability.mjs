import assert from 'node:assert/strict';
import { access, readFile } from 'node:fs/promises';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

// Usage: node tools/web/test-pwa-installability.mjs [pwa-dir]
// Default is the source PWA in web/; the Pages workflow passes the
// assembled _site/web directory so what is deployed is what is checked.
const scriptDirectory = path.dirname(fileURLToPath(import.meta.url));
const repositoryRoot = path.resolve(scriptDirectory, '..', '..');
const pwaRoot = process.argv[2]
  ? path.resolve(process.cwd(), process.argv[2])
  : path.join(repositoryRoot, 'web');

const readPwaFile = (relativePath) =>
  readFile(path.join(pwaRoot, relativePath), 'utf8');

const manifest = JSON.parse(await readPwaFile('manifest.webmanifest'));
const html = await readPwaFile('index.html');
const serviceWorker = await readPwaFile('sw.js');

assert.equal(manifest.display, 'standalone');
assert.equal(manifest.start_url, '.');
assert.equal(manifest.scope, '.');
assert.ok(manifest.name, 'Manifest is missing its name.');
assert.ok(Array.isArray(manifest.icons) && manifest.icons.length > 0,
  'Manifest icons must be a non-empty array.');

for (const icon of manifest.icons) {
  const iconPath = path.resolve(pwaRoot, icon.src);
  assert.ok(
    iconPath.startsWith(`${pwaRoot}${path.sep}`),
    `Manifest icon escapes the PWA directory: ${icon.src}`
  );
  await access(iconPath);
}

assert.match(html, /rel="manifest"/);
assert.match(html, /beforeinstallprompt/);
assert.match(html, /serviceWorker.*register\("sw\.js"\)/s);
assert.match(serviceWorker, /manifest\.webmanifest/);
assert.match(serviceWorker, /index\.html/);

console.log(`PWA installability checks passed for ${pwaRoot}.`);
