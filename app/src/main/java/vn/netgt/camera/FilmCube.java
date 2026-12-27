package vn.netgt.camera;

/** 33 x 33 x 33 RGB lattice, red changes fastest. No Android dependencies. */
final class FilmCube {
  static final int N = 33, ROW = N * 3, PLANE = N * ROW;
  static final int[] BASE = new int[256];
  static final float[] PART = new float[256];
  final char[] data = new char[N * PLANE];

  static {
    for (int i = 0; i < 256; i++) {
      BASE[i] = Math.min(N - 2, i * (N - 1) / 255);
      PART[i] = (float) (i * (N - 1) / 255.0 - BASE[i]);
    }
  }

  // The finished lattice is read-only. Publish a single immutable value per cache,
  // so preview and JPEG workers never observe the other worker's key with stale pixels.
  private static volatile FilmCube rendered, graded;
  private final Engine engine;
  private final double[] key;

  static FilmCube render(Engine engine) {
    FilmCube hit = rendered;
    if (hit != null && hit.engine == engine) return hit;
    return rendered = new FilmCube(null, engine);
  }

  static FilmCube forRecipe(double[] recipe) {
    FilmCube hit = graded;
    if (hit != null && java.util.Arrays.equals(hit.key, recipe)) return hit;
    return graded = new FilmCube(recipe, null);
  }

  FilmCube(double[] recipe) {
    this(recipe, null);
  }

  private FilmCube(double[] recipe, Engine engine) {
    this.engine = engine;
    key = recipe == null ? null : recipe.clone();
    int index = 0;
    for (int b = 0; b < N; b++)
      for (int g = 0; g < N; g++)
        for (int r = 0; r < N; r++) {
          if (engine != null) engine.node(data, index, r / (N - 1.), g / (N - 1.), b / (N - 1.));
          else node(data, key, index, r / (N - 1.), g / (N - 1.), b / (N - 1.));
          index += 3;
        }
  }

  static double unit(double x) {
    return Math.max(0, Math.min(1, x));
  }

  // Keep in sync with web/grade.js. Check every node with the CLI test.
  static void node(char[] data, double[] p, int k, double r, double g, double b) {
    double contrast = p[0],
        s = p[1],
        light = p[2],
        shadow = p[3],
        high = p[4],
        t = p[5],
        green = p[6],
        blue = p[7],
        lift = p[8];
    double y = .2126 * r + .7152 * g + .0722 * b;
    double skin =
        unit((r - b) * 6)
            * unit((r - g) * 10)
            * unit((g - b) * 10)
            * unit(y * 5)
            * unit((1 - y) * 5);
    double f = Math.max(0, g - Math.max(r, b)), sky = Math.max(0, b - r), mid = 4 * y * (1 - y);
    double l =
        unit(y + mid * ((y - .5) * contrast * (1 - skin * .27) + light) + lift * (1 - y) * (1 - y));
    double sat = s == 0 ? 0 : 1 + (s - 1) * (1 - skin * .6);
    double w = mid * (shadow * (1 - y) + high * y) * (1 - skin * .51), tint = t * mid;
    double a = (r - y) * sat + w - tint * .4 + f * green * 1.2 - sky * blue;
    double d = (g - y) * sat + tint + sky * blue * .25 + f * green * .4;
    double e = (b - y) * sat - w - tint * .4 - f * green + sky * blue * .4;
    double max = Math.max(a, Math.max(d, e)), min = Math.min(a, Math.min(d, e));
    double gain =
        Math.min(1, Math.min((1 - l) / Math.max(.00001, max), l / Math.max(.00001, -min)));
    data[k] = (char) Math.round(unit(l + a * gain) * 65535);
    data[k + 1] = (char) Math.round(unit(l + d * gain) * 65535);
    data[k + 2] = (char) Math.round(unit(l + e * gain) * 65535);
  }

  private float channel(int k, float a, float b, float c) {
    char[] lut = data;
    int j = k + PLANE;
    return (((lut[k] * (1 - a) + lut[k + 3] * a) * (1 - b)
                    + (lut[k + ROW] * (1 - a) + lut[k + ROW + 3] * a) * b)
                * (1 - c)
            + ((lut[j] * (1 - a) + lut[j + 3] * a) * (1 - b)
                    + (lut[j + ROW] * (1 - a) + lut[j + ROW + 3] * a) * b)
                * c)
        / 257f;
  }

  static int clip(float x) {
    return Math.max(0, Math.min(255, (int) (x + .5f)));
  }

  // No per-pixel heap allocation, in-place output with original alpha.
  void apply(int[] block, int size, int amount, int tone, int chroma) {
    float mix = amount * .01f, sat = chroma * .006f;
    for (int i = 0; i < size; i++) {
      int p = block[i], rr = p >>> 16 & 255, gg = p >>> 8 & 255, bb = p & 255;
      int k = BASE[rr] * 3 + BASE[gg] * ROW + BASE[bb] * PLANE;
      float a = PART[rr], b = PART[gg], c = PART[bb];
      float r = rr + mix * (channel(k, a, b, c) - rr);
      float g = gg + mix * (channel(k + 1, a, b, c) - gg);
      float v = bb + mix * (channel(k + 2, a, b, c) - bb);
      float y = .2126f * r + .7152f * g + .0722f * v, off = tone * .38f * y * (255 - y) / 16256.25f;
      block[i] =
          (p & 0xff000000)
              | (clip(r + off + (r - y) * sat) << 16)
              | (clip(g + off + (g - y) * sat) << 8)
              | clip(v + off + (v - y) * sat);
    }
  }
}
