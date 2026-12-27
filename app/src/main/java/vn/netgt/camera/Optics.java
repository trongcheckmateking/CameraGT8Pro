package vn.netgt.camera;

/** Independent of Camera2 so field selection and tone behavior can be tested on the JVM. */
final class Optics {
  enum Lens {
    ULTRA,
    MAIN,
    TELE,
    FRONT
  }

  enum Light {
    AUTO,
    DAY,
    NIGHT,
    OFF
  }

  static final String[] LIGHT_NAMES = {"Tự động", "Ngày", "Đêm", "Tắt"};

  static Lens lens(boolean rear, float physicalMm, float zoom) {
    if (!rear) return Lens.FRONT;
    if (physicalMm > 0)
      return physicalMm < 18 ? Lens.ULTRA : physicalMm >= 42 ? Lens.TELE : Lens.MAIN;
    return zoom < .91f ? Lens.ULTRA : zoom >= 2.9f ? Lens.TELE : Lens.MAIN;
  }

  // Only used as a fallback for an RMX5200 if a physical ID is unavailable.
  // Do not use a 35mm-equivalent crop as proof of a camera switch.
  static Lens gtLens(float focal, float aperture) {
    if (!Float.isFinite(focal) || !Float.isFinite(aperture)) return null;
    if (Math.abs(focal - 2.31) < .16 && Math.abs(aperture - 2) < .12) return Lens.ULTRA;
    if (Math.abs(focal - 5.0) < .35 && Math.abs(aperture - 1.8) < .15) return Lens.MAIN;
    if (Math.abs(focal - 15.38) < .7 && Math.abs(aperture - 2.6) < .15) return Lens.TELE;
    return null;
  }

  static boolean memoryFits(long pixels, boolean framed, long free) {
    // Reserve space for row buffers, the decoder, the LUT and the camera UI.
    return pixels > 0 && pixels <= 16500000 && free >= pixels * (framed ? 10L : 5L) + (24L << 20);
  }

  static float equivalent(float focal, float w, float h) {
    double diagonal = Math.hypot(w, h);
    return focal > 0 && diagonal > 0 ? (float) (43.2666 * focal / diagonal) : 0;
  }

  static float darkness(Light light, boolean explicitNight, int iso, long exposure, int median) {
    if (light == Light.DAY || light == Light.OFF) return 0;
    if (light == Light.NIGHT || explicitNight) return 1;
    double noise = clamp((iso - 200) / 950.0);
    double slow = clamp((exposure - 10000000) / 32000000.0);
    double dark = clamp((110 - median) / 72.);
    // A low-key scene at base ISO is not sufficient to trigger full denoising.
    return (float) clamp(Math.max(noise, .60 * slow + .40 * dark));
  }

  static double clamp(double x) {
    return Math.min(1, Math.max(0, x));
  }

  /**
   * Optional landscape correction. Only sample weakly blue, bright pixels. AnTuTu tower series,
   * 2025-10-21: median B-R was 18/19/20 in that narrow mask. This is a bounded reference for one
   * lighting condition, not a white balance model.
   */
  static final class Sky {
    final int[] histogram = new int[256];
    int count;

    static int span(int p) {
      int r = p >> 16 & 255, g = p >> 8 & 255, b = p & 255, c = b - r;
      if (g < r || b <= g || c < 6 || c >= 55) return 0;
      int y = Tone.luma(p);
      return y >= 180 && y <= 224 ? c : 0;
    }

    void sample(int p) {
      int c = span(p);
      if (c != 0) {
        histogram[c]++;
        count++;
      }
    }

    int correction(Lens lens, float dark, int pixels) {
      if (lens == Lens.FRONT || dark > .18f || count < 128 || 5L * count < pixels) return 0;
      int center = Tone.percentile(histogram, count, 50);
      if (center < 10 || center > 32) return 0;
      int target = lens == Lens.ULTRA ? 18 : lens == Lens.TELE ? 20 : 19;
      int delta = target - center;
      return Math.abs(delta) < 4
          ? 0
          : Integer.signum(delta) * Math.min(3, (Math.abs(delta) + 2) / 3);
    }

    static int adjust(int p, int correction) {
      int span = span(p);
      if (span == 0) return p;
      int y = Tone.luma(p);
      int fade = Math.min(Math.min(y - 180, 224 - y), Math.min(span - 6, 55 - span));
      int delta = Profile.round(correction * Math.min(7, fade), 7);
      // Split across R and B, keeping the green channel and near-neutral edges fixed.
      int r = p >> 16 & 255, b = p & 255;
      int redShift = delta / 2, blueShift = delta - redShift;
      if (b + blueShift > 254 || r - redShift < 1) return p;
      return p - redShift * 65536 + blueShift;
    }
  }

  /**
   * Ridge estimate trained on synthetic patches (tools/train_veil.py). Only re-weight the existing
   * correction, never override a histogram veto.
   */
  static final class Veil {
    final int[] minima = new int[256];
    long spread;
    int n;

    void sample(int p) {
      int r = p >> 16 & 255, g = p >> 8 & 255, b = p & 255;
      int lo = Math.min(r, Math.min(g, b));
      minima[lo]++;
      spread += Math.max(r, Math.max(g, b)) - lo;
      n++;
    }

    double estimate(int[] hist) {
      if (n < 128) return 0;
      int lo = Tone.percentile(hist, n, 2),
          mid = Tone.percentile(hist, n, 50),
          hi = Tone.percentile(hist, n, 98);
      int dark = Tone.percentile(minima, n, 2);
      return Math.min(
          82,
          Math.max(
              0,
              -19.1796445
                  - .2351 * lo
                  - .1158061 * mid
                  + .0306489 * hi
                  + 1.4170936 * dark
                  + .5308732 * spread / n
                  - .6073207 * lo * dark / 255));
    }

    int adjust(int base, int[] hist, Profile profile, Engine engine, boolean portrait) {
      if (base <= 0 || n < 128 || profile.lens == Lens.FRONT || profile.dark > .60f) return base;
      int mid = Tone.percentile(hist, n, 50);
      double evidence = clamp((estimate(hist) - 6) / 42);
      double style =
          engine == Engine.L
              ? .92
              : engine == Engine.H
                  ? .96
                  : engine == Engine.GR ? .98 : engine == Engine.V ? 1.03 : 1;
      double gain = (.58 + .58 * evidence) * style;
      if (portrait || mid > 175 || profile.dark > .24f) gain = Math.min(1, gain);
      int cap = profile.lens == Lens.TELE ? 5 : profile.lens == Lens.ULTRA ? 9 : 11;
      return Math.min(cap, Math.max(0, (int) Math.round(base * gain)));
    }
  }

  /** Filter immutable original rows. Callers keep one untouched row above and below a strip. */
  static final class Profile {
    final Lens lens;
    final float dark;
    final int[] weight = new int[256];
    final int smooth, colour, detail, threshold, limit;

    Profile(Lens lens, float dark, boolean portrait, boolean texture) {
      this(lens, dark, portrait, texture, Engine.GT);
    }

    Profile(Lens lens, float dark, boolean portrait, boolean texture, Engine engine) {
      this(lens, dark, portrait, texture, engine, lens == Lens.ULTRA ? .6f : 1f, false);
    }

    Profile(
        Lens lens,
        float dark,
        boolean portrait,
        boolean texture,
        Engine engine,
        float zoom,
        boolean uncertain) {
      this.lens = lens;
      this.dark = dark;
      int yNoise, cNoise, boost, noise;
      switch (lens) {
        case ULTRA:
          yNoise = 48;
          cNoise = 78;
          boost = 15;
          noise = 26;
          break;
        case TELE:
          yNoise = 40;
          cNoise = 69;
          boost = 18;
          noise = 24;
          break;
        case MAIN:
          yNoise = 30;
          cNoise = 58;
          boost = 19;
          noise = 20;
          break;
        default:
          yNoise = 34;
          cNoise = 58;
          boost = 0;
          noise = 19;
      }
      // Keep street grain on the main, protect small coloured detail on the ultra-wide,
      // and make the warm portrait rendering gentler when the tele is used in low light.
      float chromaScale = 1;
      if (engine == Engine.GR && lens == Lens.ULTRA) chromaScale = 1.09f;
      if (engine == Engine.V && lens == Lens.TELE) chromaScale = 1.06f;
      if (engine == Engine.H && lens == Lens.TELE) chromaScale = 1.04f;
      smooth = Math.round(dark * yNoise * engine.lumaNoise);
      colour = Math.round(dark * cNoise * engine.chromaNoise * chromaScale);
      // Use the identified module first. A 3x request can still be a digital main crop.
      float nativeZoom = lens == Lens.TELE ? 3f : lens == Lens.ULTRA ? .6f : 1f;
      float crop = Math.max(1f, zoom / nativeZoom);
      float guard = 1f / (1f + .42f * (crop - 1f));
      if (engine == Engine.V && lens == Lens.ULTRA) guard *= .90f;
      if (engine == Engine.GR && lens == Lens.ULTRA) guard *= .92f;
      if (engine == Engine.H && lens == Lens.TELE) guard *= .94f;
      if (engine == Engine.L && lens == Lens.TELE) guard *= .94f;
      detail =
          uncertain || portrait || lens == Lens.FRONT
              ? 0
              : Math.round(
                  boost
                      * guard
                      * engine.texture
                      * (texture ? (lens == Lens.TELE ? 1.15f : 1.30f) : 1f)
                      * (1 - dark));
      threshold = Math.round(2 + dark * 6);
      limit = lens == Lens.TELE ? 2 : (texture ? 4 : 3);
      float sigma = 10 + noise * dark;
      for (int i = 0; i < weight.length; i++)
        weight[i] = (int) (256 * Math.exp(-.5 * i * i / (sigma * sigma)) + .5);
    }

    int veil(int strength, int median) {
      // Bright sky occupies more of a telephoto scene. A raised black percentile
      // alone is a poor haze cue in that case. Preserve the original sky rendition.
      double start = lens == Lens.TELE ? 144 : lens == Lens.ULTRA ? 152 : 158;
      return (int)
          Math.round(
              Math.min(veil(strength), lens == Lens.TELE ? 5 : 10)
                  * clamp((201 - median) / (201 - start)));
    }

    int veil(int strength) {
      return Math.round(
          strength
              * (1 - .86f * dark)
              * (lens == Lens.ULTRA ? .80f : lens == Lens.TELE ? .88f : 1f));
    }

    static int bounded(int x, int limit) {
      return Math.max(-limit, Math.min(limit, x));
    }

    boolean bypass() {
      return detail == 0 && smooth == 0 && colour == 0;
    }

    // Do not drive an in-gamut sample to black or saturation in this stage.
    static int channel(int original, int delta) {
      if (delta == 0) return original;
      return delta > 0
          ? Math.min(original + delta, original == 255 ? 255 : 254)
          : Math.max(original + delta, original == 0 ? 0 : 1);
    }

    static int round(int x, int div) {
      return (x + (x < 0 ? -div / 2 : div / 2)) / div;
    }

    void rows(int[] src, int[] out, int width, int rows) {
      if (bypass()) {
        System.arraycopy(src, width, out, 0, width * rows);
        return;
      }
      boolean clean = colour == 0 && smooth == 0;
      // src has two halo rows. Preserve borders and do not sample across tile boundaries.
      for (int k = 0; k < rows * width; k++) {
        int i = k + width, p = src[i], x = k % width;
        if (x == 0 || x == width - 1) {
          out[k] = p;
          continue;
        }
        int y = Tone.luma(p);
        if (y < 5 || y >= 242 || clean && (y < 32 || y > 220)) {
          out[k] = p;
          continue;
        }
        int r = p >> 16 & 255, g = p >> 8 & 255, b = p & 255;
        // Leave saturated lights and deep backgrounds alone in dark scenes.
        if (dark > .5f
            && (Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) > 112 || y < 10)) {
          out[k] = p;
          continue;
        }
        int total = 256, rr = 0, gg = 0, bb = 0, lo = y, hi = y, sum = 0;
        for (int d = 0; d < 4; d++) {
          int n = src[i + (d == 0 ? -1 : d == 1 ? 1 : d == 2 ? -width : width)];
          int ny = Tone.luma(n);
          sum += ny;
          lo = Math.min(lo, ny);
          hi = Math.max(hi, ny);
          if (clean) continue;
          int w = weight[Math.abs(ny - y)];
          if (w == 0) continue;
          int dr = (n >> 16 & 255) - r, dg = (n >> 8 & 255) - g, db = (n & 255) - b;
          int dist = Math.max(Math.abs(dr - dg), Math.abs(db - dg));
          // Avoid color bleeding across isoluminant edges.
          if (dist > 64) continue;
          if (dist > 32) w >>= 1;
          total += w;
          rr += w * dr;
          gg += w * dg;
          bb += w * db;
        }
        int avg = clean ? 0 : round(54 * rr + 183 * gg + 19 * bb, 256 * total);
        // On night scenes, progressively back off smoothing around letters and lights.
        int edgeGuard =
            lens == Lens.ULTRA
                ? Math.max(12, 100 - Math.max(0, hi - lo - 13) * 6)
                : Math.max(30, 100 - Math.max(0, hi - lo - 24) * 3);
        int luma = clean ? 0 : bounded(round(smooth * avg * edgeGuard, 10000), 5);
        // Only increase contrast on moderate structure. A strong edge vetoes the whole kernel.
        int residual = round(4 * y - sum, 4);
        if (detail > 0
            && hi - lo >= 6
            && hi - lo < 46
            && Math.abs(residual) > threshold
            && y >= 32
            && y <= 220) {
          int boost = Math.min(limit, round(Math.abs(residual) * detail, 100));
          luma = Integer.signum(residual) * boost;
        }
        if (clean) {
          int room = luma > 0 ? 254 - Math.max(r, Math.max(g, b)) : Math.min(r, Math.min(g, b)) - 1;
          out[k] = room <= 0 ? p : p + 0x10101 * bounded(luma, room);
          continue;
        }
        int dr = bounded(round((rr - avg * total) * colour, 100 * total), 10);
        int dg = bounded(round((gg - avg * total) * colour, 100 * total), 10);
        int db = bounded(round((bb - avg * total) * colour, 100 * total), 10);
        out[k] =
            (p & 0xff000000)
                | (channel(r, luma + dr) << 16)
                | (channel(g, luma + dg) << 8)
                | channel(b, luma + db);
      }
    }
  }
}
