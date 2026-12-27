import { readFileSync } from "node:fs";
import vm from "node:vm";
const env = {
  clamp: (x, lo, hi) => Math.max(lo, Math.min(x, hi)),
  mode: "photo",
  front: false,
  sc: 0,
  source: {},
  options9: { smart: true, clarity: true, night: true },
};
vm.runInNewContext(readFileSync("web/veil.js", "utf8"), env);
for (let level = 0; level < 96; level += 7) {
  const rgb = [];
  for (let i = 0; i < 512; i++) {
    const v = level + Math.floor(((i % 256) * (245 - level)) / 255);
    rgb.push(v, v - Math.floor((((i * 7) % 15) * v) / 255), Math.max(0, v - ((i * 9) % 18)), 255);
  }
  env.source.veil = env.measureVeil(rgb);
  const results = [env.source.veil.estimate];
  for (let e = 0; e < 5; e++)
    for (const z of [0.6, 1, 3]) {
      env.zoom = z;
      env.engine = e;
      results.push(env.correctionLevel());
    }
  console.log(results.join(" "));
}
