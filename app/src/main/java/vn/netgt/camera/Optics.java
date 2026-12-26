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

  /** Filter immutable original rows. Callers keep one untouched row above and below a strip. */
  static final class Profile {
    final Lens lens;
    final float dark;
    final int[] weight = new int[256];
    final int smooth, colour, detail, threshold, limit;

    Profile(Lens lens, float dark, boolean portrait, boolean texture) {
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
          boost = 26;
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
      smooth = Math.round(dark * yNoise);
      colour = Math.round(dark * cNoise);
      detail =
          portrait || lens == Lens.FRONT
              ? 0
              : Math.round(boost * (texture ? 1.35f : 1f) * (1 - dark));
      threshold = Math.round(2 + dark * 6);
      limit = texture ? 5 : 3;
      float sigma = 10 + noise * dark;
      for (int i = 0; i < weight.length; i++)
        weight[i] = (int) (256 * Math.exp(-.5 * i * i / (sigma * sigma)) + .5);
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
        int edgeGuard = Math.max(30, 100 - Math.max(0, hi - lo - 24) * 3);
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
