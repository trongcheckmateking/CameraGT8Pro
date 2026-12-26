package vn.netgt.camera;

import static vn.netgt.camera.Glyph.*;

import android.graphics.Color;
import android.widget.TextView;

/** The last five looks precede Original so swiping either way works from the start. */
final class FilmCards {
  final TextView[] codes;
  final CardStrip strip;
  final MainActivity a;
  final boolean compact;
  Engine rendered;

  FilmCards(MainActivity a, boolean compact, java.util.function.IntConsumer select) {
    this.a = a;
    this.compact = compact;
    Look.Library library = a.library;
    codes = new TextView[library.codes.length + 1];
    strip = new CardStrip(a, codes.length, compact, slot -> select.accept(id(slot)));
    for (int slot = 0; slot < codes.length; slot++) {
      int n = id(slot);
      TextView card = codes[n + 1] = a.label(n < 0 ? "Gốc" : library.codes[n], 12, INK);
      card.setContentDescription(
          n < 0
              ? "Không phủ màu"
              : library.groups[n / 5] + " " + library.codes[n] + " " + library.labels[n]);
      card.setOnClickListener(v -> select.accept(n));
      strip.add(card);
    }
  }

  int id(int slot) {
    return Math.floorMod(slot - 5, codes.length) - 1;
  }

  int slot(int id) {
    return (id + 6) % codes.length;
  }

  void refresh() {
    if (rendered == a.engine) return;
    samples(a, codes, compact);
    rendered = a.engine;
  }

  void mark(int index) {
    for (int i = 0; i < codes.length; i++) {
      boolean chosen = index == i - 1;
      TextView card = codes[i];
      if (card.isSelected() == chosen && card.getBackground() != null) continue;
      card.setSelected(chosen);
      card.setBackground(a.bg(chosen ? LIME : 0xff282829, 10));
      card.setTextColor(chosen ? Color.BLACK : INK);
      card.setAlpha(chosen ? 1f : .78f);
      card.setScaleX(chosen ? 1f : .9f);
      card.setScaleY(chosen ? 1f : .9f);
    }
  }

  // Sample the middle square once, and release the bitmap before showing the dialog.
  // A five-patch strip is available if the camera is still starting.
  static int[] samplePreview(MainActivity a) {
    if (!a.texture.isAvailable() || a.texture.getWidth() == 0 || a.texture.getHeight() == 0)
      return null;
    float ratio = (float) a.texture.getWidth() / a.texture.getHeight();
    int w = Math.min(240, Math.round(64 * Math.max(1, ratio)));
    int h = Math.min(240, Math.round(64 * Math.max(1, 1 / ratio)));
    android.graphics.Bitmap bmp = null;
    try {
      bmp = a.texture.getBitmap(w, h);
      if (bmp == null) return null;
      int[] pixels = new int[64 * 48];
      bmp.getPixels(pixels, 0, 64, (w - 64) / 2, (h - 48) / 2, 64, 48);
      return pixels;
    } catch (RuntimeException ignored) {
      return null;
    } finally {
      if (bmp != null) bmp.recycle();
    }
  }

  static void samples(MainActivity a, TextView[] codes, boolean compact) {
    int[] thumbnail = samplePreview(a);
    int[] base =
        thumbnail != null
            ? thumbnail.clone()
            : new int[] {0xff25536a, 0xff8fc3cd, 0xffffebc5, 0xffc68457, 0xff513635};
    char[] rgb = new char[3];
    if (a.engine != Engine.GT)
      for (int i = 0; i < base.length; i++) {
        int c = base[i];
        a.engine.node(rgb, 0, Color.red(c) / 255., Color.green(c) / 255., Color.blue(c) / 255.);
        base[i] = Color.rgb(rgb[0] / 257, rgb[1] / 257, rgb[2] / 257);
      }
    for (int n = 0; n < codes.length; n++) {
      int[] colors = base.clone();
      if (n > 0)
        for (int i = 0; i < colors.length; i++) {
          int c = colors[i];
          FilmCube.node(
              rgb,
              a.library.coefficients[n - 1],
              0,
              Color.red(c) / 255.,
              Color.green(c) / 255.,
              Color.blue(c) / 255.);
          colors[i] = Color.rgb(rgb[0] / 257, rgb[1] / 257, rgb[2] / 257);
        }
      android.graphics.drawable.Drawable sample;
      if (thumbnail != null) {
        android.graphics.Bitmap bmp =
            android.graphics.Bitmap.createBitmap(
                colors, 64, 48, android.graphics.Bitmap.Config.ARGB_8888);
        sample = new android.graphics.drawable.BitmapDrawable(a.getResources(), bmp);
      } else
        sample =
            new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT, colors);
      sample.setBounds(0, 0, a.dp(compact ? 60 : 80), a.dp(compact ? 45 : 60));
      codes[n].setCompoundDrawables(null, sample, null, null);
      codes[n].setCompoundDrawablePadding(a.dp(compact ? 3 : 5));
      codes[n].setPadding(0, a.dp(compact ? 3 : 5), 0, a.dp(compact ? 3 : 5));
    }
  }
}
