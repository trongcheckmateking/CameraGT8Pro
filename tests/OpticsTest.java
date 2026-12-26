package vn.netgt.camera;

import static vn.netgt.camera.Optics.*;

import java.util.*;

public final class OpticsTest {
  static void check(boolean ok, String why) {
    if (!ok) throw new AssertionError(why);
  }

  static int gray(int y) {
    return 0xff000000 | 0x10101 * y;
  }

  static int[] run(Profile p, int[] input, int w, int stripe) {
    int[] image = input.clone();
    int h = input.length / w;
    int[] src = new int[(stripe + 2) * w], out = new int[stripe * w], carry = new int[w];
    for (int y = 0; y < h; y += stripe) {
      int n = Math.min(stripe, h - y);
      System.arraycopy(y == 0 ? image : carry, 0, src, 0, w);
      System.arraycopy(image, y * w, src, w, n * w);
      System.arraycopy(image, Math.min(h - 1, y + n) * w, src, (n + 1) * w, w);
      System.arraycopy(src, n * w, carry, 0, w);
      p.rows(src, out, w, n);
      System.arraycopy(out, 0, image, y * w, n * w);
    }
    return image;
  }

  static double rms(int[] a, int off) {
    double v = 0;
    for (int p : a) {
      int x = off == 0 ? Tone.luma(p) - 67 : (p >> 16 & 255) - (p & 255);
      v += x * x;
    }
    return Math.sqrt(v / a.length);
  }

  static double contrast(int[] p) {
    double sum = 0;
    for (int a : p) sum += Math.abs(Tone.luma(a) - 128);
    return sum / p.length;
  }

  public static void main(String[] args) {
    check(lens(true, 23, 3) == Lens.MAIN, "digital tele");
    check(lens(true, 65, 1) == Lens.TELE, "native tele");
    check(lens(false, 24, 1) == Lens.FRONT, "front");
    check(lens(true, 16, 1) == Lens.ULTRA, "ultra");
    check(darkness(Light.AUTO, false, 100, 500000, 185) == 0, "day");
    check(darkness(Light.AUTO, false, 1600, 100000000, 24) == 1, "dark");
    check(darkness(Light.DAY, true, 1600, 100000000, 24) == 0, "forced day");
    check(
        gtLens(5, 1.8f) == Lens.MAIN
            && gtLens(15.38f, 2.6f) == Lens.TELE
            && gtLens(2.31f, 2) == Lens.ULTRA,
        "RMX5200 lens pairs");
    check(gtLens(5, 2.6f) == null && gtLens(Float.NaN, 2) == null, "unknown module");
    check(
        !memoryFits(50000000L, false, 1L << 30)
            && !memoryFits(13000000, true, 100L << 20)
            && memoryFits(13000000, false, 128L << 20),
        "memory guard");
    Sky blue = new Sky();
    for (int i = 0; i < 512; i++) blue.sample(0xffbfc7dd);
    check(blue.correction(Lens.MAIN, 0, 512) == -3, "bright sky bounded correction");
    check(
        blue.correction(Lens.MAIN, 1, 512) == 0 && blue.correction(Lens.MAIN, 0, 5000) == 0,
        "night or isolated blue");
    check(
        Sky.adjust(0xffd1d1d1, -3) == 0xffd1d1d1 && Sky.adjust(0xffcc9785, 3) == 0xffcc9785,
        "neutral and warm mask");
    check(new Profile(Lens.TELE, 0, false, false).veil(13, 199) == 0, "high key tele");
    int w = 513, h = 193;
    int[] noise = new int[w * h], edge = noise.clone(), cloth = noise.clone(), flat = noise.clone();
    Random rnd = new Random(55);
    for (int k = 0; k < noise.length; k++) {
      int y = 67 + rnd.nextInt(17) - 8, r = y + rnd.nextInt(25) - 12, b = y + rnd.nextInt(25) - 12;
      noise[k] = 0xff000000 | (r << 16) | (y << 8) | b;
      edge[k] = gray(k % w < w / 2 ? 12 : 235);
      cloth[k] = gray(128 + new int[] {-12, -7, 4, 12, 6, -1}[k % w % 6]);
      flat[k] = gray(k / w);
    }
    for (Lens lens : new Lens[] {Lens.ULTRA, Lens.MAIN, Lens.TELE}) {
      Profile day = new Profile(lens, 0, false, false), night = new Profile(lens, 1, false, false);
      int[] dn = run(night, noise, w, 64), dd = run(day, cloth, w, 64);
      double lum = rms(dn, 0) / rms(noise, 0),
          chr = rms(dn, 1) / rms(noise, 1),
          boost = contrast(dd) / contrast(cloth);
      System.out.printf(
          Locale.US, "%s day texture %.3f, night luma %.3f, chroma %.3f\n", lens, boost, lum, chr);
      check(boost > 1.01 && boost < 1.18, "detail");
      check(lum < .88 && chr < .72, "insufficient noise reduction");
      check(Arrays.equals(run(night, noise, w, h), dn), "tile seam");
      check(
          Arrays.equals(run(day, edge, w, 64), edge)
              && Arrays.equals(run(night, edge, w, 64), edge),
          "edge halo");
      check(Arrays.equals(run(day, flat, w, 64), flat), "banding");
      for (int p : dd) check(Tone.luma(p) <= 143 && Tone.luma(p) >= 113, "range");
    }
  }
}
