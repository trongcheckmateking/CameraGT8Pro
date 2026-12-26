import { readFileSync } from "node:fs";
const { styles } = JSON.parse(readFileSync("app/src/main/assets/presets.json", "utf8"));
const { buildLut, colorPixels } = new Function(
  "styles",
  readFileSync("web/grade.js", "utf8") + ";return {buildLut,colorPixels}",
)(styles);
let count = Buffer.alloc(4);
const cases = [...styles, ...Array.from({ length: 5 }, () => [null, null, ...new Array(9).fill(0)])];
count.writeInt32BE(cases.length);
process.stdout.write(count);
for (const [i, style] of cases.entries()) {
  const cube = buildLut(i);
  const buf = Buffer.alloc(9 * 8 + cube.length * 2 + 4096 * 8);
  let j = 0;
  for (const x of style.slice(2)) j = buf.writeDoubleBE(x, j);
  for (const v of cube) j = buf.writeUInt16BE(v, j);
  const data = new Uint8ClampedArray(4096 * 4),
    out = new Uint8ClampedArray(data.length);
  for (let p = 0; p < 4096; p++) {
    data[4 * p] = Math.floor(p / 256) * 17;
    data[4 * p + 1] = ((p >> 4) & 15) * 17;
    data[4 * p + 2] = (p & 15) * 17;
    data[4 * p + 3] = 255;
  }
  colorPixels(data, out, cube, 78, -12, 8);
  for (const pixels of [data, out])
    for (let p = 0; p < pixels.length; p += 4)
      for (const offset of [3, 0, 1, 2]) buf[j++] = pixels[p + offset];
  process.stdout.write(buf);
}
