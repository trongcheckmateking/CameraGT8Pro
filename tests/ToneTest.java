package vn.netgt.camera;

import java.util.Arrays;

final class ToneTest {
  static void check(boolean ok, String message) {
    if (!ok) throw new AssertionError(message);
  }

  static int scene(int low, int mid, int top, boolean portrait) {
    int[] h = new int[256];
    h[low] += 50;
    h[mid] += 900;
    h[top] += 50;
    return Tone.strength(h, 1000, portrait);
  }

  public static void main(String[] args) {
    int[] patches = new int[1000];
    Arrays.fill(patches, 0xff999999);
    check(Tone.meter(patches) == -1, "neutral exposure");
    Arrays.fill(patches, 0, 45, 0xfffefefe);
    check(Tone.meter(patches) == 1, "clipped window");
    Arrays.fill(patches, 0, 45, 0xffededed);
    check(Tone.meter(patches) == 0, "guard hysteresis");
    Arrays.fill(patches, 0xfffefefe);
    check(Tone.meter(patches) == -1, "white studio scene");
    Arrays.fill(patches, 0xff0c0c0c);
    Arrays.fill(patches, 0, 60, 0xffffffff);
    check(Tone.meter(patches) == -1, "night point lights");
    int strength = scene(55, 150, 225, false);
    check(strength > 0 && strength <= 14, "No adjustment on moderate veil");
    check(scene(55, 150, 225, true) == strength / 2, "Portrait");
    check(scene(5, 124, 250, false) == 0, "Contrast");
    check(scene(30, 55, 170, false) == 0, "Night");
    check(scene(142, 196, 244, false) == 0, "High-key");
    check(scene(76, 100, 149, false) == 0, "Flat");
    check(scene(55, 230, 255, false) == 0, "White background");
    check(Tone.strength(new int[256], 0, false) == 0, "Empty image");
    int[] sample = {0, 5, 16, 32, 48, 64, 90, 128, 160, 192, 224, 240, 255};
    for (int max = 0; max <= 14; max++) {
      int[] curve = Tone.offsets(max);
      int prev = -1;
      for (int x = 0; x <= 255; x++) {
        int rgb = 0xff000000 | x * 0x010101;
        int out = Tone.adjust(rgb, curve);
        check((out & 255) >= prev, "reversed gray");
        check(out == (0xff000000 | (out & 255) * 0x010101), "neutrality");
        if (x >= 228 || x == 0) check(rgb == out, "protected tones");
        if (x > 0) check((out & 255) > 0, "shadow crush");
        prev = out & 255;
      }
      if (max == 14)
        System.out.println(
            "sRGB gray, max adjustment: "
                + Arrays.toString(Arrays.stream(sample).map(v -> v - curve[v]).toArray()));
    }
    int[] curve = Tone.offsets(14);
    for (int rgb = 0; rgb < 16777216; rgb++) {
      int v = rgb | 0xff000000, out = Tone.adjust(v, curve);
      int a = (v & 255) - (out & 255),
          b = ((v >>> 8) & 255) - ((out >>> 8) & 255),
          c = ((v >>> 16) & 255) - ((out >>> 16) & 255);
      check(a == b && b == c && a >= 0 && a <= 14 && (out >>> 24) == 255, "hue or overflow");
      if (Tone.luma(v) >= 228) check(v == out, "bright");
    }
    for (int sensor : new int[] {90, 270})
      for (int phone : new int[] {0, 90, 180, 270}) {
        int back = Tone.orientation(sensor, phone, false),
            front = Tone.orientation(sensor, phone, true);
        check(back >= 0 && back < 360 && front >= 0 && front < 360, "range");
        check(
            (back - phone + 360) % 360 == sensor && (front + phone) % 360 == sensor, "orientation");
      }
    System.out.println(
        "PASS: 5 preview meter cases, tone bypass cases, portrait, 15 gray ramps, all 16,777,216"
            + " sRGB triples (max), 16 rotation cases.");
  }
}
