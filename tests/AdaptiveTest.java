package vn.netgt.camera;

import static vn.netgt.camera.Optics.*;

import java.util.*;

public final class AdaptiveTest {
  static void check(boolean ok, String reason) {
    if (!ok) throw new AssertionError(reason);
  }

  public static void main(String[] args) {
    int count = 0;
    for (Lens lens : Lens.values())
      for (Engine e : Engine.values()) {
        for (int k = 0; k <= 10; k++) {
          Profile normal =
              new Profile(lens, k / 10f, false, true, e, lens == Lens.TELE ? 3 : .6f, false);
          Profile crop = new Profile(lens, k / 10f, false, true, e, 6f, false);
          Profile blur = new Profile(lens, k / 10f, false, true, e, 1f, true);
          check(blur.detail == 0 && normal.detail >= crop.detail, "zoom guard");
          check(
              new Profile(lens, k / 10f, true, true, e, 1f, false).detail == 0, "portrait detail");
          for (int haze : new int[] {0, 12, 32, 60, 86}) {
            Veil model = new Veil();
            int[] hist = new int[256];
            for (int i = 0; i < 4096; i++) {
              int y = haze + ((i & 255) * (243 - haze) / 255);
              int p = 0xff000000 | (y << 16) | (y << 8) | y;
              model.sample(p);
              hist[y]++;
            }
            int base =
                normal.veil(Tone.strength(hist, 4096, false), Tone.percentile(hist, 4096, 50));
            int level = model.adjust(base, hist, normal, e, false);
            check(base > 0 || level == 0, "veto");
            check(
                level >= 0 && level <= 11 && (lens != Lens.TELE || level <= 5), "correction limit");
            check(!((normal.dark > .24f || lens == Lens.FRONT) && level > base), "dark scene");
            check(model.adjust(base, hist, normal, e, true) <= base, "portrait");
            count++;
          }
        }
      }
    int[] p = new int[Framing.W * Framing.H];
    Arrays.fill(p, 0xff777777);
    Framing flat = new Framing();
    for (int i = 0; i < 6; i++) flat.add(p);
    check(flat.finished && !flat.target, "flat");
    for (int j = 20; j < 45; j++)
      for (int i = 1; i < 10; i++) p[j * Framing.W + i] = (i % 4 < 2) ? 0xffeeeeee : 0xff111111;
    Framing left = new Framing();
    for (int i = 0; i < 6; i++) left.add(p);
    check(left.finished && left.target && left.x < .25 && left.message.contains("trái"), "left");
    Framing movement = new Framing();
    for (int n = 0; n < 16; n++) {
      Arrays.fill(p, (n % 2 == 0) ? 0xff111111 : 0xffcccccc);
      movement.add(p);
    }
    check(
        movement.finished && !movement.target && movement.message.contains("di chuyển"),
        "movement");
    System.out.println(
        "PASS " + count + " lens/style/lighting checks and framing (flat, left, moving)");
  }
}
