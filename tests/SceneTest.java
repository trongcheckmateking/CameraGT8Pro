package vn.netgt.camera;

import static vn.netgt.camera.Optics.*;
import static vn.netgt.camera.OpticsTest.*;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import javax.imageio.ImageIO;

/** Check the filter on textured sRGB scenes, before the separate JPEG encoding step. */
public final class SceneTest {
  static void inspect(String name, boolean night, boolean portrait) throws Exception {
    BufferedImage pic = ImageIO.read(new File("web/static/" + name + ".jpg"));
    int w = pic.getWidth(), h = pic.getHeight();
    int[] src = pic.getRGB(0, 0, w, h, null, 0, w);
    for (Lens module : new Lens[] {Lens.ULTRA, Lens.MAIN, Lens.TELE}) {
      Profile profile = new Profile(module, night ? 1 : 0, portrait, false);
      int[] filtered = run(profile, src, w, 64);
      long gradient = 0, newGradient = 0, changed = 0, clipped = 0, drift = 0;
      for (int i = w; i < src.length; i++) {
        int y = Tone.luma(src[i]), z = Tone.luma(filtered[i]);
        drift += z - y;
        if (y >= 242 || y < 5) check(src[i] == filtered[i], "highlight protection");
        if (src[i] != filtered[i]) changed++;
        for (int shift = 0; shift < 24; shift += 8) {
          int a = src[i] >> shift & 255, b = filtered[i] >> shift & 255;
          if (a > 0 && a < 255 && (b == 0 || b == 255)) clipped++;
        }
        int dy = Math.abs(y - Tone.luma(src[i - w]));
        if (dy >= 12) {
          gradient += dy;
          newGradient += Math.abs(z - Tone.luma(filtered[i - w]));
        }
      }
      double retention = (double) newGradient / gradient;
      double clipRate = clipped / (3. * src.length);
      System.out.printf(
          Locale.US,
          "%s %s | gradient %.4f | new clipped channels %.3f%% | luma bias %.4f | changed %.1f%%%n",
          name,
          module,
          retention,
          100 * clipRate,
          (double) drift / src.length,
          100. * changed / src.length);
      if (portrait) check(changed == 0, "daylight portrait should remain untouched");
      else check(changed > 0, "filter not applied");
      check(retention > .92 && retention < 1.1, "gradient retention");
      check(clipped == 0, "clipping");
      check(Math.abs(drift) < src.length * .3, "tone drift");
    }
  }

  public static void main(String[] args) throws Exception {
    inspect("coast", false, false);
    inspect("night", true, false);
    inspect("smile", false, true);
  }
}
