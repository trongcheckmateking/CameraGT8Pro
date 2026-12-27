package vn.netgt.camera;

import static vn.netgt.camera.Optics.*;
import static vn.netgt.camera.OpticsTest.*;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import javax.imageio.ImageIO;

/** Optional offline evaluation on public, already rendered review samples. No photo is exported. */
public final class LaunchSamples {
  static final int[] ids = {35, 36, 37, 38, 39, 40, 41, 44, 45, 49, 50, 51, 52, 53};
  static final Lens[] lenses = {
    Lens.ULTRA,
    Lens.MAIN,
    Lens.TELE,
    Lens.ULTRA,
    Lens.ULTRA,
    Lens.MAIN,
    Lens.MAIN,
    Lens.TELE,
    Lens.TELE,
    Lens.ULTRA,
    Lens.MAIN,
    Lens.MAIN,
    Lens.TELE,
    Lens.TELE
  };

  public static void main(String[] args) throws Exception {
    System.out.println(
        "sample,lens,light,engine,y02,y50,y98,blue_pct,blue_median,sky_delta,old_veil,new_veil,edge_ratio,mean_abs_luma,new_black_pct,new_white_pct");
    for (int n = 0; n < ids.length; n++) {
      String id = "A" + ids[n];
      Lens lens = lenses[n];
      BufferedImage picture = ImageIO.read(new File(args[0], id + ".pic"));
      int w = picture.getWidth(), h = picture.getHeight();
      // Exclude the white GT frame, printed details, and a safety margin on each side.
      int x = (int) (.05 * w), y = (int) ((w > .8 * h ? .19 : .14) * h);
      w -= x * 2;
      h -= y * 2;
      int[] src = picture.getRGB(x, y, w, h, null, 0, w);
      int[] hist = new int[256];
      Sky sky = new Sky();
      Veil veil = new Veil();
      for (int p : src) {
        hist[Tone.luma(p)]++;
        sky.sample(p);
        veil.sample(p);
      }
      int median = Tone.percentile(hist, src.length, 50);
      boolean night = ids[n] >= 49;
      float zoom = lens == Lens.TELE ? 3f : lens == Lens.ULTRA ? .6f : 1f;
      for (Engine engine : Engine.values()) {
        Profile profile = new Profile(lens, night ? 1 : 0, false, true, engine, zoom, false);
        int skyShift = sky.correction(lens, profile.dark, src.length);
        int strength = Tone.strength(hist, src.length, false);
        int before = profile.veil(strength, median),
            after = veil.adjust(before, hist, profile, engine, false);
        int[] offsets = Tone.offsets(after);
        int[] out = run(profile, src, w, 64);
        long grad0 = 0, grad1 = 0, difference = 0;
        for (int i = 0; i < out.length; i++) {
          int p = out[i];
          if (skyShift != 0) p = Sky.adjust(p, skyShift);
          if (after > 0) p = Tone.adjust(p, offsets);
          out[i] = p;
          int yy = Tone.luma(src[i]), zz = Tone.luma(p);
          difference += Math.abs(zz - yy);
          if (i >= w) {
            int dy = Math.abs(yy - Tone.luma(src[i - w]));
            if (dy >= 12) {
              grad0 += dy;
              grad1 += Math.abs(zz - Tone.luma(out[i - w]));
            }
          }
        }
        double gradient = (double) grad1 / grad0;
        int span = sky.count == 0 ? 0 : Tone.percentile(sky.histogram, sky.count, 50);
        // Measure spatial detail before the engine curve. Count newly clipped pixels after it.
        if (engine != Engine.GT) FilmCube.render(engine).apply(out, out.length, 100, 0, 0);
        int black = 0, white = 0;
        for (int i = 0; i < out.length; i++) {
          int a = Tone.luma(src[i]), b = Tone.luma(out[i]);
          if (a > 0 && b == 0) black++;
          if (a < 255 && b == 255) white++;
        }
        double darkPct = 100.0 * black / out.length, brightPct = 100.0 * white / out.length;
        System.out.printf(
            Locale.US,
            "%s,%s,%s,%s,%d,%d,%d,%.1f,%d,%d,%d,%d,%.4f,%.3f,%.4f,%.4f%n",
            id,
            lens,
            night ? "night" : "day",
            engine,
            Tone.percentile(hist, src.length, 2),
            median,
            Tone.percentile(hist, src.length, 98),
            sky.count * 100. / src.length,
            span,
            skyShift,
            before,
            after,
            gradient,
            (double) difference / src.length,
            darkPct,
            brightPct);
        if (n < 3) check(skyShift == 0 && Math.abs(span - (18 + n)) <= 1, "tower sky");
        if (night) check(skyShift == 0 && gradient > .93, "night");
        check(gradient > .88 && gradient < 1.11, "excess detail");
        check(darkPct < .05 && brightPct < .05, "clipped pixels " + id + " " + engine);
      }
    }
  }
}
