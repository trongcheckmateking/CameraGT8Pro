// Nét GT. Original sRGB display-referred recipes. These names indicate a stylistic reference.
// Each row is [code, title, contrast, chroma, midtone, shadows, highlights, tint, foliage, sky, lift].
const clamp = (x, l = 0, h = 1) => Math.max(l, Math.min(h, x));
const N = 33,
  step = N - 1,
  row = N * 3,
  plane = N * row;
function node(style, r, g, b) {
  const [, id, c, s, light, sh, hi, t, green, blue, lift] = style;
  let y = 0.2126 * r + 0.7152 * g + 0.0722 * b;
  // Blend chroma-selective adjustments down over warm skin hues, avoiding hard masks.
  const skin =
    clamp((r - b) * 6) * clamp((r - g) * 10) * clamp((g - b) * 10) * clamp(y * 5) * clamp((1 - y) * 5);
  const f = Math.max(0, g - Math.max(r, b)),
    sky = Math.max(0, b - r),
    mid = 4 * y * (1 - y);
  const base = y + mid * ((y - 0.5) * c * (1 - skin * 0.27) + light) + lift * (1 - y) * (1 - y);
  const sat = s === 0 ? 0 : 1 + (s - 1) * (1 - skin * 0.6);
  const w = mid * (sh * (1 - y) + hi * y) * (1 - skin * 0.51),
    tint = t * mid;
  let a = (r - y) * sat + w - tint * 0.4 + f * green * 1.2 - sky * blue;
  let d = (g - y) * sat + tint + sky * blue * 0.25 + f * green * 0.4;
  let e = (b - y) * sat - w - tint * 0.4 - f * green + sky * blue * 0.4;
  // Compress out-of-gamut excursions together to avoid flat clipped primary colors.
  const l = clamp(base),
    gain = Math.min(1, (1 - l) / Math.max(0.00001, a, d, e), l / Math.max(0.00001, -a, -d, -e));
  return [a, d, e].map((v) => clamp(l + v * gain));
}
function buildLut(id) {
  const cube = new Uint16Array(N * plane);
  let k = 0;
  for (let z = 0; z < N; z++)
    for (let y = 0; y < N; y++)
      for (let x = 0; x < N; x++) {
        const v =
          id >= styles.length
            ? engineNode(id - styles.length, x / step, y / step, z / step)
            : node(styles[id], x / step, y / step, z / step);
        for (let c = 0; c < 3; c++) cube[k++] = Math.round(v[c] * 65535);
      }
  return cube;
}
const ix = new Uint8Array(256),
  fr = new Float32Array(256);
for (let i = 0; i < 256; i++) {
  ix[i] = Math.min(step - 1, Math.floor((i * step) / 255));
  fr[i] = (i * step) / 255 - ix[i];
}
function lutch(l, k, a, b, c) {
  const j = k + plane;
  return (
    (((l[k] * (1 - a) + l[k + 3] * a) * (1 - b) + (l[k + row] * (1 - a) + l[k + row + 3] * a) * b) * (1 - c) +
      ((l[j] * (1 - a) + l[j + 3] * a) * (1 - b) + (l[j + row] * (1 - a) + l[j + row + 3] * a) * b) * c) /
    257
  );
}
function colorPixels(data, out, l, amount, tone, sat) {
  const weight = amount * 0.01;
  for (let i = 0; i < data.length; i += 4) {
    let r = data[i],
      g = data[i + 1],
      b = data[i + 2];
    if (l && weight) {
      const k = ix[r] * 3 + ix[g] * row + ix[b] * plane,
        a = fr[r],
        m = fr[g],
        c = fr[b];
      r += weight * (lutch(l, k, a, m, c) - r);
      g += weight * (lutch(l, k + 1, a, m, c) - g);
      b += weight * (lutch(l, k + 2, a, m, c) - b);
    }
    const y = 0.2126 * r + 0.7152 * g + 0.0722 * b,
      t = (tone * 0.38 * y * (255 - y)) / 16256.25;
    out[i] = r + t + (r - y) * sat * 0.006;
    out[i + 1] = g + t + (g - y) * sat * 0.006;
    out[i + 2] = b + t + (b - y) * sat * 0.006;
    out[i + 3] = data[i + 3];
  }
}

// Base rendering. Changing color strength never attenuates the selected engine.
function engineNode(id, r, g, b) {
  const y = 0.2126 * r + 0.7152 * g + 0.0722 * b,
    mid = 4 * y * (1 - y);
  const range = Math.max(r, g, b) - Math.min(r, g, b),
    skin = clamp((r - g) * 8) * clamp((g - b) * 10) * mid;
  let light = y,
    sat = 1,
    warm = 0;
  switch (id) {
    case 1:
      light += mid * (0.18 * (y - 0.49) - 0.009);
      warm = mid * range * (y - 0.45) * 0.095;
      sat += 0.074 * (1 - range);
      break;
    case 2:
      light += mid * (0.022 + 0.013 * skin - 0.067 * clamp((y - 0.55) / 0.45));
      sat -= 0.036 + 0.052 * skin;
      warm = mid * skin * 0.012;
      break;
    case 3:
      light += mid * (0.095 * (y - 0.45) + 0.004);
      sat += 0.115 * (1 - range) * (1 - skin);
      break;
    case 4:
      light += mid * (0.177 * (y - 0.55) - 0.017 * clamp((y - 0.74) / 0.26));
      sat += 0.07 * clamp((g - r) * 4) + 0.08 * clamp((b - r) * 3) - 0.045 * skin;
      warm = mid * range * (y - 0.39) * 0.13;
      break;
  }
  if ((light - y) * (y - 0.5) > 0) {
    const t = clamp((32 * Math.min(y, 1 - y) - 1) / 3);
    const blend = t * t * (3 - 2 * t);
    light = y + (light - y) * blend;
    sat = 1 + (sat - 1) * blend;
    warm *= blend;
  }
  light = clamp(light);
  const red = (r - y) * sat + warm,
    green = (g - y) * sat,
    blue = (b - y) * sat - warm;
  const gain = Math.min(
    1,
    (1 - light) / Math.max(0.00001, red, green, blue),
    light / Math.max(0.00001, -red, -green, -blue),
  );
  return [red, green, blue].map((v) => clamp(light + v * gain));
}
