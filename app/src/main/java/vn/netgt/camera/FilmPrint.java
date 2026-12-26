package vn.netgt.camera;

import android.graphics.*;
import java.util.*;

/** Center crop in display coordinates, then add a margin outside the photo. */
final class FilmPrint {
  static final String[] PAPERS = {"Không khung", "Trắng", "Đen", "Kem", "Theo ảnh"};
  static final String[] BADGES = {"NÉT GT", "RICOH GR", "HASSELBLAD", "ZEISS", "LEICA"};
  static final int[] ACCENT = {0xff927647, 0xffba7700, 0xffce6418, 0xff104bb4, 0xffb83136};

  static int family(Look l) {
    return l == null ? 0 : l.id / 5;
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
    boolean swap = orientation >= 5 && orientation <= 8;
    int w = swap ? image.getHeight() : image.getWidth(),
        h = swap ? image.getWidth() : image.getHeight();
    int width = w, height = h;
    if (shot.xpan) {
      int units = Math.min(w / 65, h / 24);
      if (units == 0) throw new IllegalArgumentException("Small XPan");
      width = 65 * units;
      height = 24 * units;
    }
    int pad = shot.frame > 0 ? Math.round(width * .022f) : 0,
        foot = shot.frame > 0 ? Math.round(width * .105f) : 0;
    Bitmap out = Bitmap.createBitmap(width + 2 * pad, height + pad + foot, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(out);
    int paper = Color.WHITE;
    if (shot.frame == 2) paper = 0xff161715;
    if (shot.frame == 3) paper = 0xfff4ebda;
    if (shot.frame == 4) {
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
    c.save();
    c.clipRect(pad, pad, width + pad, height + pad);
    Matrix m = upright(orientation);
    RectF bounds = new RectF(0, 0, image.getWidth(), image.getHeight());
    m.mapRect(bounds);
    m.postTranslate(pad - bounds.left - (w - width) / 2, pad - bounds.top - (h - height) / 2);
    c.drawBitmap(image, m, null);
    c.restore();
    if (shot.frame == 0) return out;
    int family = family(look), color = shot.frame == 2 ? 0xfff8f8f7 : 0xff191917;
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    p.setColor(color);
    p.setTypeface(Typeface.DEFAULT_BOLD);
    float y = height + pad + foot * .48f;
    p.setTextSize(width * .028f);
    String device = (model == null || model.isEmpty() ? "Android" : model);
    while (p.measureText(device) > width * .50f && p.getTextSize() > width * .012f)
      p.setTextSize(p.getTextSize() * .92f);
    c.drawText(device, pad, y, p);
    String info = String.format(Locale.US, "%.1f×", shot.zoom);
    if (shot.iso > 0) info += "   ISO " + shot.iso;
    if (shot.exposure > 0)
      info +=
          "   "
              + (shot.exposure >= 1000000000L
                  ? String.format(Locale.US, "%.1f s", shot.exposure / 1e9)
                  : "1/" + Math.round(1e9 / shot.exposure) + " s");
    if (shot.xpan) info += "   65:24";
    p.setTextSize(width * .017f);
    p.setTypeface(Typeface.DEFAULT);
    c.drawText(info, pad, y + width * .027f, p);
    p.setTextAlign(Paint.Align.RIGHT);
    p.setTypeface(Typeface.DEFAULT_BOLD);
    p.setTextSize(width * .027f);
    float right = width + pad;
    String badge = BADGES[family];
    p.setColor(ACCENT[family]);
    if (family == 3) {
      float size = p.measureText(badge);
      c.drawRect(right - size - width * .018f, y - width * .026f, right, y + width * .005f, p);
      p.setColor(Color.WHITE);
      c.drawText(badge, right - width * .009f, y, p);
    } else {
      if (shot.frame == 2) p.setColor(0xfff1bd73);
      c.drawText(badge, right, y, p);
    }
    p.setTypeface(Typeface.DEFAULT);
    p.setColor(color);
    p.setTextSize(width * .016f);
    c.drawText(
        look == null ? "NÉT GT LAB" : "NÉT GT   /   STYLE " + look.code,
        right,
        y + width * .028f,
        p);
    return out;
  }
}
