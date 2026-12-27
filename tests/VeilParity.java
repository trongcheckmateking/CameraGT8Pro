package vn.netgt.camera;

import static vn.netgt.camera.Optics.*;

import java.util.Scanner;

/** The preview and Android must make the same decision given the same histogram and lens. */
public final class VeilParity {
  public static void main(String[] args) {
    Scanner in = new Scanner(System.in).useLocale(java.util.Locale.ROOT);
    int checks = 0;
    for (int level = 0; level < 96; level += 7) {
      Veil model = new Veil();
      int[] hist = new int[256];
      for (int i = 0; i < 512; i++) {
        int v = level + (i % 256) * (245 - level) / 255;
        int p =
            0xff000000
                | (v << 16)
                | ((v - ((i * 7) % 15) * v / 255) << 8)
                | Math.max(0, v - (i * 9) % 18);
        model.sample(p);
        hist[Tone.luma(p)]++;
      }
      double estimate = in.nextDouble();
      if (Math.abs(estimate - model.estimate(hist)) > .00001)
        throw new AssertionError("Mismatch in model");
      for (Engine engine : Engine.values())
        for (Lens lens : new Lens[] {Lens.ULTRA, Lens.MAIN, Lens.TELE}) {
          Profile profile = new Profile(lens, 0, false, false, engine);
          int base = profile.veil(Tone.strength(hist, 512, false), Tone.percentile(hist, 512, 50));
          if (model.adjust(base, hist, profile, engine, false) != in.nextInt())
            throw new AssertionError("Decision mismatch " + level + " " + lens + " " + engine);
          checks++;
        }
    }
    if (in.hasNext()) throw new AssertionError("Extra test data");
    System.out.println("Matched " + checks + " daytime decisions for the veil model");
  }
}
