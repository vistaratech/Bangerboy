// Makes every app icon from public/icon.svg. Run: npm run icons
import { existsSync, readdirSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import sharp from 'sharp';

const PAPER = '#FEF5E1';
const svg = readFileSync('public/icon.svg', 'utf8');
// The drawing without its rounded background, for icons where the phone cuts the shape.
const key = Buffer.from(svg.replace(/<rect width="256"[^>]*\/>/, ''));

const full = (size, out) => sharp(Buffer.from(svg), { density: 300 }).resize(size, size).png().toFile(out);

async function onPaper(width, height, keySize, out, background = PAPER) {
  const input = await sharp(key, { density: 300 }).resize(keySize, keySize).png().toBuffer();
  await sharp({ create: { width, height, channels: 4, background } })
    .composite([{ input, gravity: 'centre' }]).png().toFile(out);
}

await full(192, 'public/icon-192.png');
await full(512, 'public/icon-512.png');
await onPaper(512, 512, 380, 'public/icon-maskable.png');

const res = 'android/app/src/main/res';
if (existsSync(res)) {
  const scale = { mdpi: 1, hdpi: 1.5, xhdpi: 2, xxhdpi: 3, xxxhdpi: 4 };
  for (const [name, x] of Object.entries(scale)) {
    const dir = join(res, `mipmap-${name}`);
    await full(48 * x, join(dir, 'ic_launcher.png'));
    await full(48 * x, join(dir, 'ic_launcher_round.png'));
    await onPaper(108 * x, 108 * x, Math.round(74 * x), join(dir, 'ic_launcher_foreground.png'), { r: 0, g: 0, b: 0, alpha: 0 });
  }
  for (const dir of readdirSync(res).filter((d) => existsSync(join(res, d, 'splash.png')))) {
    const file = join(res, dir, 'splash.png');
    const { width, height } = await sharp(readFileSync(file)).metadata();
    await onPaper(width, height, Math.round(Math.min(width, height) * 0.4), file);
  }
}
console.log('Icons made');
