package vn.netgt.camera;

import android.graphics.*;
import java.util.*;

/** Center crop in display coordinates, then add a margin outside the photo. */
final class FilmPrint {
  static final String[] PAPERS = {"Không khung", "Trắng", "Đen", "Kem", "Theo ảnh"};
  static final String[] BADGES = {"NÉT GT", "RICOH GR", "HASSELBLAD", "ZEISS", "LEICA"};
  static final int[] ACCENT = {0xff927647, 0xffba7700, 0xffce6418, 0xff104bb4, 0xffb83136};

  static final int[] LIGHT_ACCENT = {0xffecd199, 0xffffba4c, 0xffffa863, 0xff90b4ff, 0xffff787a};
  private final Bitmap image;
  private final int orientation, w, h, width, height, pad;
  final int foot;
  private final Shot shot;
  private final Look look;
  private final String model;
  private final FrameStyle f;

  // Flip horizontally in display space, including for 90/270 degree JPEGs.
  static int reflected(int orientation) {
    return orientation < 1 || orientation > 8 ? 2 : ((orientation - 1) ^ 1) + 1;
  }

  static Matrix upright(int orientation) {
    Matrix m = new Matrix();
    switch (orientation) {
      case 2:
        m.setScale(-1, 1);
        break;
      case 3:
        m.setRotate(180);
        break;
      case 4:
        m.setScale(1, -1);
        break;
      case 5:
        m.setRotate(90);
        m.postScale(-1, 1);
        break;
      case 6:
        m.setRotate(90);
        break;
      case 7:
        m.setRotate(-90);
        m.postScale(-1, 1);
        break;
      case 8:
        m.setRotate(-90);
        break;
    }
    return m;
  }

  static Bitmap compose(Bitmap image, int orientation, Shot shot, Look look, String model) {
    FilmPrint print = new FilmPrint(image, orientation, shot, look, model);
    Bitmap out =
        Bitmap.createBitmap(print.outerWidth(), print.outerHeight(), Bitmap.Config.ARGB_8888);
    print.draw(new Canvas(out), false);
    return out;
  }

  FilmPrint(Bitmap image, int orientation, Shot shot, Look look, String model) {
    this.image = image;
    this.orientation = orientation;
    this.shot = shot;
    this.look = look;
    this.model = model;
    boolean swap = orientation >= 5 && orientation <= 8;
    w = swap ? image.getHeight() : image.getWidth();
    h = swap ? image.getWidth() : image.getHeight();
    if (shot.xpan) {
      int units = Math.min(w / 65, h / 24);
      if (units == 0) throw new IllegalArgumentException("Small XPan");
      width = 65 * units;
      height = 24 * units;
    } else if (shot.square) {
      width = height = Math.min(w, h);
    } else {
      width = w;
      height = h;
    }
    f = shot.frame;
    pad = f.paper > 0 ? Math.max(1, Math.round(width * f.margin / 1000f)) : 0;
    foot = f.hasFooter() ? Math.round(width * .105f) : pad;
  }

  int outerWidth() {
    return width + 2 * pad;
  }

  int outerHeight() {
    return height + pad + foot;
  }

  // Preview and export share dimensions, clipping and caption layout.
  void draw(Canvas c, boolean footerOnly) {
    int paper = Color.WHITE;
    if (f.paper == 2) paper = 0xff161715;
    if (f.paper == 3) paper = 0xfff4ebda;
    if (f.paper == 4) {
      int r = 0, g = 0, b = 0;
      for (int i = 0; i < 8; i++)
        for (int j = 0; j < 8; j++) {
          int pixel =
              image.getPixel(
                  (2 * i + 1) * image.getWidth() / 16, (2 * j + 1) * image.getHeight() / 16);
          r += Color.red(pixel);
          g += Color.green(pixel);
          b += Color.blue(pixel);
        }
      paper = Color.rgb(170 + r / 192, 170 + g / 192, 170 + b / 192);
    }
    c.drawColor(paper);
    if (!footerOnly) {
      c.save();
      c.clipRect(pad, pad, width + pad, height + pad);
      Matrix m = upright(orientation);
      RectF bounds = new RectF(0, 0, image.getWidth(), image.getHeight());
      m.mapRect(bounds);
      m.postTranslate(pad - bounds.left - (w - width) / 2, pad - bounds.top - (h - height) / 2);
      c.drawBitmap(image, m, null);
      c.restore();
    }
    if (!f.hasFooter()) return;
    int family = f.engine.ordinal(), color = f.paper == 2 ? 0xfff8f8f7 : 0xff191917;
    int accent =
        f.accent == 1
            ? color
            : f.accent == 2 ? (f.paper == 2 ? 0xfff1bd73 : 0xff93630c) : ACCENT[family];
    if (f.paper == 2 && f.accent == 0) accent = LIGHT_ACCENT[family];
    String device = f.device ? (model == null || model.isEmpty() ? "Android" : model) : "";
    String title = join(f.signature, device);
    String badge = f.brand ? BADGES[family] : "";
    String code =
        f.style ? (look == null || !look.active() ? "Gốc" : look.code + "  /  " + look.name) : "";
    String info = String.format(Locale.US, "%.1f×", shot.zoom);
    if (shot.iso > 0) info += "   ISO " + shot.iso;
    if (shot.exposure > 0)
      info +=
          "   "
              + (shot.exposure >= 1000000000L
                  ? String.format(Locale.US, "%.1f s", shot.exposure / 1e9)
                  : "1/" + Math.round(1e9 / shot.exposure) + " s");
    if (shot.xpan) info += "   65:24";
    if (!f.exposure) info = "";
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    float y = height + pad + foot * .48f, sub = y + width * .029f;
    if (f.layout == 1) {
      p.setTextAlign(Paint.Align.CENTER);
      float x = width / 2f + pad;
      text(c, p, join(badge, title), x, y, width * .94f, width * .027f, accent, true);
      text(c, p, join(info, code), x, sub, width * .94f, width * .018f, color, false);
    } else {
      float right = width + pad;
      float leftMax = width * (badge.isEmpty() && code.isEmpty() ? 1f : .59f);
      text(c, p, title, pad, y, leftMax, width * .028f, color, true);
      text(c, p, info, pad, sub, leftMax, width * .018f, color, false);
      p.setTextAlign(Paint.Align.RIGHT);
      if (f.brand && family == Engine.V.ordinal() && f.accent == 0) {
        p.setTextSize(width * .027f);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setColor(ACCENT[family]);
        c.drawRect(
            right - p.measureText(badge) - width * .018f,
            y - width * .026f,
            right,
            y + width * .005f,
            p);
        text(c, p, badge, right - width * .009f, y, width * .35f, width * .027f, Color.WHITE, true);
      } else {
        text(c, p, badge, right, y, width * .38f, width * .027f, accent, true);
      }
      text(c, p, code, right, sub, width * .38f, width * .017f, color, false);
    }
  }

  private static String join(String a, String b) {
    return a.isEmpty() ? b : b.isEmpty() ? a : a + "   ·   " + b;
  }

  private static void text(
      Canvas c,
      Paint p,
      String value,
      float x,
      float y,
      float max,
      float size,
      int color,
      boolean bold) {
    if (value.isEmpty()) return;
    p.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    p.setColor(color);
    p.setTextSize(size);
    float need = p.measureText(value);
    if (need > max) p.setTextSize(size * max / need);
    c.drawText(value, x, y, p);
  }
}
