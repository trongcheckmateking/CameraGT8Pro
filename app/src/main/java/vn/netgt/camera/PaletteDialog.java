package vn.netgt.camera;

import static vn.netgt.camera.Glyph.*;

import android.app.Dialog;
import android.graphics.Color;
import android.view.*;
import android.widget.*;

/** Controls preview a draft. Dismissing with Back restores the committed look. */
final class PaletteDialog {
  final MainActivity a;
  final Dialog sheet;
  final Look.Library library;
  final TextView heading;
  final TextView[] codes, readings = new TextView[3];
  final SeekBar[] sliders = new SeekBar[3];
  int index;
  final CardStrip strip;
  final ColorPad pad;
  final TextView frame;
  int paper;
  final int[] thumbnail;

  // Sample the middle square once, and release the bitmap before showing the dialog.
  // A five-patch strip is available if the camera is still starting.
  int[] samplePreview() {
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

  void samples() {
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
              library.coefficients[n - 1],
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
      sample.setBounds(0, 0, a.dp(80), a.dp(60));
      codes[n].setCompoundDrawables(null, sample, null, null);
      codes[n].setCompoundDrawablePadding(a.dp(5));
      codes[n].setPadding(0, a.dp(5), 0, a.dp(5));
    }
  }

  void select(int n) {
    index = n;
    if (n < 0 || sliders[0].getProgress() == 0) sliders[0].setProgress(100);
    strip.center(index + 1, true);
    update();
  }

  PaletteDialog(MainActivity host) {
    a = host;
    library = a.library;
    thumbnail = samplePreview();
    paper = a.border;
    index = a.selection() == null ? -1 : a.selection().id;
    codes = new TextView[library.codes.length + 1];
    sheet = new Dialog(a, android.R.style.Theme_Material_Dialog_NoActionBar);
    LinearLayout body = a.line(true);
    body.setPadding(a.dp(13), a.dp(10), a.dp(13), a.dp(18));
    heading = a.label("", 16, INK);
    body.addView(heading, a.lp(-1, 40, 0));
    strip = new CardStrip(a, codes.length, position -> select(position - 1));
    for (int i = 0; i < codes.length; i++) {
      final int n = i - 1;
      TextView label = codes[i] = a.label(n < 0 ? "Gốc" : library.codes[n], 12, INK);
      label.setContentDescription(
          n < 0
              ? "Không phủ màu"
              : library.groups[n / 5] + " " + library.codes[n] + " " + library.labels[n]);
      label.setOnClickListener(v -> select(n));
      strip.add(label);
    }
    samples();
    strip.center(index + 1, false);
    body.addView(strip, a.lp(-1, 108, 0));
    pad = new ColorPad(this);
    body.addView(pad, a.lp(-1, 108, 0));
    Look last = a.selection();
    int[] value = {
      last == null ? 100 : last.amount, last == null ? 0 : last.tone, last == null ? 0 : last.chroma
    };
    String[] labels = {"Cường độ", "Độ sáng", "Độ đậm"};
    for (int i = 0; i < 3; i++) {
      LinearLayout r = a.line(false);
      r.addView(a.label(labels[i], 13, INK), a.lp(76, 44, 0));
      SeekBar slider = sliders[i] = new SeekBar(a);
      slider.setContentDescription(labels[i]);
      slider.setMin(i == 0 ? 0 : -100);
      slider.setMax(100);
      slider.setProgress(value[i]);
      r.addView(slider, a.lp(0, 44, 1));
      r.addView(readings[i] = a.label("", 13, INK), a.lp(42, 44, 0));
      slider.setOnSeekBarChangeListener(
          new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar, int v, boolean user) {
              if (user) update();
            }

            public void onStartTrackingTouch(SeekBar bar) {}

            public void onStopTrackingTouch(SeekBar bar) {}
          });
      body.addView(r, a.lp(-1, 44, 0));
    }
    frame = a.label("", 13, INK);
    frame.setOnClickListener(
        v ->
            new android.app.AlertDialog.Builder(a)
                .setTitle("Khung ngoài ảnh")
                .setSingleChoiceItems(
                    FilmPrint.PAPERS,
                    paper,
                    (dialog, i) -> {
                      paper = i;
                      dialog.dismiss();
                      update();
                    })
                .setNegativeButton("Đóng", null)
                .show());
    body.addView(frame, a.lp(-1, 42, 0));
    LinearLayout footer = a.line(false);
    TextView clear = a.label("Đặt lại", 14, INK),
        ok = a.label("Áp dụng", 14, Color.BLACK),
        ab = a.label("Giữ xem gốc", 14, INK);
    clear.setOnClickListener(
        v -> {
          index = -1;
          strip.center(0, true);
          sliders[0].setProgress(100);
          sliders[1].setProgress(0);
          sliders[2].setProgress(0);
          update();
        });
    ab.setOnTouchListener(
        (v, e) -> {
          if (e.getActionMasked() == MotionEvent.ACTION_DOWN)
            a.previewEffect.attach(a.texture, null, Engine.GT);
          if (e.getActionMasked() == MotionEvent.ACTION_UP
              || e.getActionMasked() == MotionEvent.ACTION_CANCEL) update();
          return true;
        });
    ok.setBackground(a.bg(LIME, 24));
    ok.setOnClickListener(
        v -> {
          a.border = paper;
          a.prefs.edit().putInt("border", paper).apply();
          a.commitLook(draft());
          sheet.dismiss();
        });
    footer.addView(clear, a.lp(0, 44, 1));
    footer.addView(ab, a.lp(0, 44, 1.44f));
    footer.addView(ok, a.lp(0, 44, 1));
    body.addView(footer, a.lp(-1, 58, 0));
    ScrollView scroll = new ScrollView(a);
    scroll.addView(body);
    sheet.setContentView(scroll);
    sheet.setOnDismissListener(
        d -> {
          a.refresh();
        });
    Window w = sheet.getWindow();
    w.setBackgroundDrawable(a.bg(0xff18191b, 20));
    w.setDimAmount(0f);
    boolean pan = a.mode == MainActivity.XPAN;
    w.setGravity(pan ? Gravity.END | Gravity.CENTER_VERTICAL : Gravity.BOTTOM);
    w.setLayout(pan ? a.dp(330) : -1, -2);
    update();
  }

  Look draft() {
    return index < 0
        ? null
        : library.get(
            index, sliders[0].getProgress(), sliders[1].getProgress(), sliders[2].getProgress());
  }

  void update() {
    pad.setVisibility(index >= 0 ? View.VISIBLE : View.GONE);
    pad.invalidate();
    for (int i = 0; i < codes.length; i++) {
      boolean chosen = index == i - 1;
      TextView card = codes[i];
      if (card.isSelected() != chosen || card.getBackground() == null) {
        card.setSelected(chosen);
        card.setBackground(a.bg(chosen ? LIME : 0xff282829, 10));
        card.setTextColor(chosen ? Color.BLACK : INK);
        card.setAlpha(chosen ? 1f : .74f);
        card.setScaleX(chosen ? 1f : .9f);
        card.setScaleY(chosen ? 1f : .9f);
      }
    }
    for (int i = 0; i < 3; i++) {
      sliders[i].setEnabled(index >= 0);
      readings[i].setText(sliders[i].getProgress() + (i == 0 ? "%" : ""));
    }
    Look d = draft();
    int family = FilmPrint.family(d != null && d.active() ? d : null);
    frame.setText(
        "Khung    /    "
            + FilmPrint.PAPERS[paper]
            + (paper == 0 ? "" : "    ·    " + FilmPrint.BADGES[family])
            + "     ›");
    frame.setTextColor(paper == 1 || paper == 3 || paper == 4 ? 0xff191917 : INK);
    frame.setBackground(
        a.bg(new int[] {0xff323232, 0xfff9f9f9, 0xff080808, 0xfff4ebda, 0xffc3d6d5}[paper], 12));
    boolean shown = a.renderLook(d);
    heading.setText(
        d == null
            ? a.engine.label + "    /    Không phủ màu"
            : library.groups[d.id / 5] + "   /   " + d.name + (shown ? "" : "  ·  Chỉ khi lưu"));
  }

  void open() {
    sheet.show();
  }
}
