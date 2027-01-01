// Generates the companion app icons (PNG, ICO, ICNS) from the same simple
// blue "R" mark as web/icon.svg, using only Node built-ins. The icon files
// committed in the repository are placeholders because the GitHub connector
// used to publish them only carries UTF-8 text; this script replaces them
// with real binary icons before every Tauri build (beforeBuildCommand).
import { deflateSync } from "node:zlib";
import { mkdirSync, writeFileSync } from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const iconsDir = path.resolve(
  path.dirname(fileURLToPath(import.meta.url)),
  "..",
  "src-tauri",
  "icons"
);
mkdirSync(iconsDir, { recursive: true });

const crcTable = Array.from({ length: 256 }, (_, n) => {
  let c = n;
  for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
  return c >>> 0;
});
function crc32(buffer) {
  let c = 0xffffffff;
  for (const byte of buffer) c = crcTable[(c ^ byte) & 0xff] ^ (c >>> 8);
  return (c ^ 0xffffffff) >>> 0;
}
function chunk(type, data) {
  const length = Buffer.alloc(4);
  length.writeUInt32BE(data.length);
  const body = Buffer.concat([Buffer.from(type, "ascii"), data]);
  const crc = Buffer.alloc(4);
  crc.writeUInt32BE(crc32(body));
  return Buffer.concat([length, body, crc]);
}

// Draw the mark on a 108x108 grid, scaled to the requested size.
function pixel(x, y, size) {
  const gx = (x / size) * 108;
  const gy = (y / size) * 108;
  const radius = 24;
  const inRounded =
    gx >= 0 && gx < 108 && gy >= 0 && gy < 108 &&
    !((gx < radius || gx > 108 - radius) && (gy < radius || gy > 108 - radius) &&
      Math.hypot(Math.min(Math.abs(gx - radius), Math.abs(gx - (108 - radius))),
                 Math.min(Math.abs(gy - radius), Math.abs(gy - (108 - radius)))) > radius &&
      ((gx < radius && gy < radius && Math.hypot(gx - radius, gy - radius) > radius) ||
       (gx > 108 - radius && gy < radius && Math.hypot(gx - (108 - radius), gy - radius) > radius) ||
       (gx < radius && gy > 108 - radius && Math.hypot(gx - radius, gy - (108 - radius)) > radius) ||
       (gx > 108 - radius && gy > 108 - radius && Math.hypot(gx - (108 - radius), gy - (108 - radius)) > radius)));
  if (!inRounded) return [0, 0, 0, 0];
  // White "R": stem, bowl and leg (approximation of web/icon.svg).
  const stem = gx >= 32 && gx < 47 && gy >= 30 && gy < 78;
  const bowlOuter = gx >= 47 && gx < 78 && gy >= 30 && gy < 63;
  const bowlHole = gx >= 47 && gx < 63 && gy >= 42 && gy < 52;
  const leg = gy >= 63 && gy < 78 && gx >= 50 + (gy - 63) * 0.87 && gx < 63 + (gy - 63) * 1.27;
  if (stem || (bowlOuter && !bowlHole) || leg) return [255, 255, 255, 255];
  return [0x29, 0x7c, 0xf6, 255];
}

function png(size) {
  const raw = Buffer.alloc(size * (size * 4 + 1));
  for (let y = 0; y < size; y++) {
    const row = y * (size * 4 + 1);
    raw[row] = 0;
    for (let x = 0; x < size; x++) {
      const [r, g, b, a] = pixel(x, y, size);
      const offset = row + 1 + x * 4;
      raw[offset] = r; raw[offset + 1] = g; raw[offset + 2] = b; raw[offset + 3] = a;
    }
  }
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(size, 0);
  ihdr.writeUInt32BE(size, 4);
  ihdr[8] = 8; ihdr[9] = 6; // 8-bit RGBA
  return Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
    chunk("IHDR", ihdr),
    chunk("IDAT", deflateSync(raw)),
    chunk("IEND", Buffer.alloc(0)),
  ]);
}

const sizes = { "32x32.png": 32, "128x128.png": 128, "128x128@2x.png": 256, "icon.png": 512 };
const pngs = {};
for (const [name, size] of Object.entries(sizes)) {
  pngs[size] = png(size);
  writeFileSync(path.join(iconsDir, name), pngs[size]);
}

// ICO wrapping the 256px PNG.
const icoHeader = Buffer.alloc(6);
icoHeader.writeUInt16LE(0, 0); icoHeader.writeUInt16LE(1, 2); icoHeader.writeUInt16LE(1, 4);
const icoEntry = Buffer.alloc(16);
icoEntry[0] = 0; icoEntry[1] = 0; icoEntry[2] = 0; icoEntry[3] = 0;
icoEntry.writeUInt16LE(1, 4); icoEntry.writeUInt16LE(32, 6);
icoEntry.writeUInt32LE(pngs[256].length, 8); icoEntry.writeUInt32LE(22, 12);
writeFileSync(path.join(iconsDir, "icon.ico"), Buffer.concat([icoHeader, icoEntry, pngs[256]]));

// ICNS wrapping PNGs (ic07=128, ic08=256, ic09=512).
const icnsParts = [["ic07", pngs[128]], ["ic08", pngs[256]], ["ic09", pngs[512]]].map(([type, data]) => {
  const head = Buffer.alloc(8);
  head.write(type, 0, "ascii");
  head.writeUInt32BE(data.length + 8, 4);
  return Buffer.concat([head, data]);
});
const icnsBody = Buffer.concat(icnsParts);
const icnsHead = Buffer.alloc(8);
icnsHead.write("icns", 0, "ascii");
icnsHead.writeUInt32BE(icnsBody.length + 8, 4);
writeFileSync(path.join(iconsDir, "icon.icns"), Buffer.concat([icnsHead, icnsBody]));

// The Arch Linux package step also uses site/assets/icon-512.png.
const siteAssets = path.resolve(iconsDir, "..", "..", "..", "site", "assets");
mkdirSync(siteAssets, { recursive: true });
writeFileSync(path.join(siteAssets, "icon-512.png"), pngs[512]);

console.log("Companion icons generated in", iconsDir);
