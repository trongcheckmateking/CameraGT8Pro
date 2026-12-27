package vn.netgt.camera;

import static vn.netgt.camera.Glyph.*;

import android.graphics.Color;
import android.widget.TextView;

/** Reuse five card views, computing thumbnails only for the current engine. */
final class FilmCards {
  final TextView[] codes = new TextView[Engine.STYLES];
  final CardStrip strip;
  final boolean bands;
  final MainActivity a;
  Engine rendered;
  private int selected = -1;

  FilmCards(MainActivity a, java.util.function.IntConsumer select, boolean bands) {
    this.bands = bands;
    this.a = a;
    strip = new CardStrip(a, direction -> select.accept(a.engine.step(selected, direction)));
    for (int i = 0; i < codes.length; i++) {
      final int slot = i;
      TextView card = codes[i] = a.label("", 11, INK);
      card.setOnClickListener(v -> select.accept(a.engine.first() + slot));
      strip.add(card);
    }
  }

  void refresh() {
    if (rendered == a.engine) return;
    for (int i = 0; i < codes.length; i++) {
      int id = a.engine.first() + i;
      codes[i].setText(a.library.codes[id]);
      codes[i].setContentDescription(
          a.engine.label + " " + a.library.codes[id] + " " + a.library.labels[id]);
    }
    // A thumbnail allocation failure must not interrupt a capture session.
    try {
      if (bands) drawBands();
      else samples(a, codes);
    } catch (OutOfMemoryError pressure) {
      for (TextView label : codes) label.setCompoundDrawables(null, null, null, null);
    }
    rendered = a.engine;
  }

  private void drawBands() {
    int width = Math.min(56, (a.getResources().getConfiguration().screenWidthDp - 34) / 5 - 8);
    for (int i = 0; i < codes.length; i++) {
      int[] colors = a.library.bands[a.engine.first() + i];
      android.graphics.drawable.GradientDrawable sample =
          new android.graphics.drawable.GradientDrawable(
              android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT, colors);
      float[] stops = {0f, .2f, .2f, .4f, .4f, .6f, .6f, .8f, .8f, 1f};
      int[] palette = new int[10];
      for (int k = 0; k < 10; k++) palette[k] = colors[k / 2];
      sample.setColors(palette, stops);
      sample.setCornerRadius(a.dp(6));
      sample.setBounds(0, 0, a.dp(Math.max(20, width)), a.dp(39));
      codes[i].setCompoundDrawables(null, sample, null, null);
      codes[i].setCompoundDrawablePadding(a.dp(4));
    }
  }

  void mark(int index) {
    selected = index;
    for (int i = 0; i < codes.length; i++) {
      boolean chosen = index == a.engine.first() + i;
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

  // Sample the center once per opening or engine change.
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
    } catch (RuntimeException | OutOfMemoryError ignored) {
      return null;
    } finally {
      if (bmp != null) bmp.recycle();
    }
  }

  static void samples(MainActivity a, TextView[] codes) {
    int[] thumbnail = samplePreview(a);
    int[] base =
        thumbnail != null
            ? thumbnail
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
      for (int i = 0; i < colors.length; i++) {
        int c = colors[i];
        FilmCube.node(
            rgb,
            a.library.coefficients[a.engine.first() + n],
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
      int width = Math.min(54, (a.getResources().getConfiguration().screenWidthDp - 24) / 5 - 10);
      sample.setBounds(0, 0, a.dp(width), a.dp(40));
      codes[n].setCompoundDrawables(null, sample, null, null);
      codes[n].setCompoundDrawablePadding(a.dp(3));
      codes[n].setPadding(0, a.dp(3), 0, a.dp(3));
    }
  }
}
