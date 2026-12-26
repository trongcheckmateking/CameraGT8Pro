package vn.netgt.camera;

// Work in 8-bit sRGB. No spatial sharpening, smoothing or local edge enhancement.
final class Tone {
  static int luma(int rgb) {
    return (54 * ((rgb >> 16) & 255) + 183 * ((rgb >> 8) & 255) + 19 * (rgb & 255) + 128) >> 8;
  }

  static int percentile(int[] h, int total, int percent) {
    int target = (total * percent + 99) / 100, n = 0;
    for (int i = 0; i < 256; i++) if ((n += h[i]) >= target) return i;
    return 255;
  }

  static int strength(int[] h, int total, boolean portrait) {
    if (total < 128) return 0;
    int black = percentile(h, total, 2),
        mid = percentile(h, total, 50),
        white = percentile(h, total, 98);
    // Avoid high-key, dim, uniform and already punchy exposures.
    if (black <= 14 || black >= 94 || mid < 70 || mid > 210 || white < 145 || white - black < 85)
      return 0;
    int v = Math.min(14, Math.min((black - 10) / 3, (98 - black) / 2));
    return portrait ? v / 2 : v;
  }

  static int[] offsets(int strength) {
    int[] map = new int[256];
    for (int y = 0; y < 256; y++) {
      double rise = Math.min(1, y / 52.0), fall = Math.max(0, Math.min(1, (228 - y) / 162.0));
      map[y] = (int) Math.round(strength * rise * fall * fall * (3 - 2 * fall));
    }
    return map;
  }

  static int adjust(int rgb, int[] map) {
    int m = Math.min((rgb >>> 16) & 255, Math.min((rgb >>> 8) & 255, rgb & 255));
    int delta = Math.min(m / 3, map[luma(rgb)]);
    return rgb - delta * 0x010101;
  }

  // Decision for optional highlight protection. Ignore very dark and high-key scenes.
  // +1 means protect, -1 means release, 0 keeps the previous state.
  static int meter(int[] pixels) {
    int near = 0, bright = 0;
    long sum = 0;
    if (pixels.length < 64) return 0;
    for (int pixel : pixels) {
      int y = luma(pixel);
      sum += y;
      if (y >= 248) near++;
      if (y >= 222) bright++;
    }
    int avg = (int) (sum / pixels.length);
    if (avg < 48 || avg > 204 || bright * 100 < pixels.length) return -1;
    if (near * 100 >= pixels.length * 3) return 1;
    return 0;
  }

  static int orientation(int sensor, int phone, boolean front) {
    return (sensor + (front ? -phone : phone) + 360) % 360;
  }
}
