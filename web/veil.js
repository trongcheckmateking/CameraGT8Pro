// The web sample has no camera metadata. Use values from the entire sample for the
// same conservative daytime decision as Optics.Veil. Never infer a physical ID.
function measureVeil(rgba) {
  const y = new Uint32Array(256),
    minima = new Uint32Array(256);
  let spread = 0;
  const n = rgba.length / 4;
  for (let i = 0; i < rgba.length; i += 4) {
    const r = rgba[i],
      g = rgba[i + 1],
      b = rgba[i + 2],
      minimum = Math.min(r, g, b);
    y[(54 * r + 183 * g + 19 * b + 128) >> 8]++;
    minima[minimum]++;
    spread += Math.max(r, g, b) - minimum;
  }
  function percentile(hist, p) {
    let target = Math.ceil((n * p) / 100);
    for (let i = 0; i < 256; i++) if ((target -= hist[i]) <= 0) return i;
    return 255;
  }
  const lo = percentile(y, 2),
    mid = percentile(y, 50),
    hi = percentile(y, 98),
    dark = percentile(minima, 2);
  const base =
    n < 128 || lo <= 14 || lo >= 94 || mid < 70 || mid > 210 || hi < 145 || hi - lo < 85
      ? 0
      : Math.floor(Math.min(14, (lo - 10) / 3, (98 - lo) / 2));
  const estimate =
    n < 128
      ? 0
      : Math.max(
          0,
          Math.min(
            82,
            -19.1796445 -
              0.2351 * lo -
              0.1158061 * mid +
              0.0306489 * hi +
              1.4170936 * dark +
              (0.5308732 * spread) / n -
              (0.6073207 * lo * dark) / 255,
          ),
        );
  return { base, mid, estimate };
}
function correctionLevel() {
  if (!source || !options9.clarity || !["photo", "people"].includes(mode)) return 0;
  const { base, mid, estimate } = source.veil;
  if (!base) return 0;
  const portrait = mode === "people",
    tele = !front && zoom >= 2.9,
    ultra = !front && zoom < 0.91;
  const night = options9.night && sc === 2;
  const start = tele ? 144 : ultra ? 152 : 158;
  let level = Math.round(
    (portrait ? Math.floor(base / 2) : base) * (tele ? 0.88 : ultra ? 0.8 : 1) * (night ? 0.14 : 1),
  );
  level = Math.round(Math.min(level, tele ? 5 : 10) * clamp((201 - mid) / (201 - start), 0, 1));
  if (!options9.smart || night || front) return level;
  let gain = (0.58 + 0.58 * clamp((estimate - 6) / 42, 0, 1)) * [1, 0.98, 0.96, 1.03, 0.92][engine];
  if (portrait || mid > 175) gain = Math.min(1, gain);
  return Math.min(tele ? 5 : ultra ? 9 : 11, Math.round(level * gain));
}
function clearVeil(from, level) {
  if (!level) return from;
  const lut = new Uint8Array(256);
  for (let y = 0; y < 256; y++) {
    const t = clamp((228 - y) / 162, 0, 1);
    lut[y] = Math.round(level * Math.min(1, y / 52) * t * t * (3 - 2 * t));
  }
  const out = new ImageData(from.width, from.height),
    d = out.data;
  d.set(from.data);
  for (let i = 0; i < d.length; i += 4) {
    const r = d[i],
      g = d[i + 1],
      b = d[i + 2];
    const delta = Math.min(Math.floor(Math.min(r, g, b) / 3), lut[(54 * r + 183 * g + 19 * b + 128) >> 8]);
    d[i] -= delta;
    d[i + 1] -= delta;
    d[i + 2] -= delta;
  }
  return out;
}
