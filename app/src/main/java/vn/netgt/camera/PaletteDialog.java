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
  final TextView[] groups, codes = new TextView[6], readings = new TextView[3];
  final SeekBar[] sliders = new SeekBar[3];
  int bank, index, paintedBank = -1;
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

  // Sample each recipe directly without building five full LUTs.
  void samples() {
    if (bank == paintedBank) return;
    paintedBank = bank;
    for (int n = 0; n < 6; n++) {
      int[] colors =
          thumbnail != null
              ? thumbnail.clone()
              : new int[] {0xff25536a, 0xff8fc3cd, 0xffffebc5, 0xffc68457, 0xff513635};
      if (n > 0) {
        double[] p = library.coefficients[bank * 5 + n - 1];
        char[] rgb = new char[3];
        for (int i = 0; i < colors.length; i++) {
          int color = colors[i];
          FilmCube.node(
              rgb,
              p,
              0,
              Color.red(color) / 255.,
              Color.green(color) / 255.,
              Color.blue(color) / 255.);
          colors[i] = Color.rgb(rgb[0] / 257, rgb[1] / 257, rgb[2] / 257);
        }
      }
      android.graphics.drawable.Drawable sample;
      if (thumbnail != null) {
        android.graphics.Bitmap bmp =
            android.graphics.Bitmap.createBitmap(
                colors, 64, 48, android.graphics.Bitmap.Config.ARGB_8888);
        sample = new android.graphics.drawable.BitmapDrawable(a.getResources(), bmp);
      } else {
        android.graphics.drawable.GradientDrawable strip =
            new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT, colors);
        strip.setCornerRadius(a.dp(6));
        sample = strip;
      }
      sample.setBounds(0, 0, a.dp(40), a.dp(30));
      codes[n].setCompoundDrawables(null, sample, null, null);
      codes[n].setCompoundDrawablePadding(a.dp(4));
      codes[n].setPadding(0, a.dp(6), 0, a.dp(5));
    }
  }

  PaletteDialog(MainActivity host) {
    a = host;
    library = a.library;
    thumbnail = samplePreview();
    paper = a.border;
    index = a.selection() == null ? -1 : a.selection().id;
    bank = index < 0 ? 0 : index / 5;
    sheet = new Dialog(a, android.R.style.Theme_Material_Dialog_NoActionBar);
    LinearLayout body = a.line(true);
    body.setPadding(a.dp(13), a.dp(10), a.dp(13), a.dp(18));
    heading = a.label("", 16, INK);
    body.addView(heading, a.lp(-1, 40, 0));
    LinearLayout tabs = a.line(false);
    groups = new TextView[library.groups.length];
    for (int i = 0; i < groups.length; i++) {
      final int n = i;
      TextView label = groups[i] = a.label(library.groups[i], 11, INK);
      label.setOnClickListener(
          v -> {
            bank = n;
            index = n * 5;
            update();
          });
      tabs.addView(label, a.lp(0, 42, i == 2 ? 1.3f : i >= 3 ? .66f : 1.06f));
    }
    body.addView(tabs, a.lp(-1, 46, 0));
    LinearLayout strip = a.line(false);
    for (int i = 0; i < codes.length; i++) {
      final int n = i;
      TextView label = codes[i] = a.label("", 12, INK);
      label.setOnClickListener(
          v -> {
            index = n == 0 ? -1 : bank * 5 + n - 1;
            if (index < 0 || sliders[0].getProgress() == 0) sliders[0].setProgress(100);
            update();
          });
      strip.addView(label, a.lp(0, 64, 1));
    }
    body.addView(strip, a.lp(-1, 70, 0));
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
          sliders[0].setProgress(100);
          sliders[1].setProgress(0);
          sliders[2].setProgress(0);
          update();
        });
    ab.setOnTouchListener(
        (v, e) -> {
          if (e.getActionMasked() == MotionEvent.ACTION_DOWN) a.renderLook(null);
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
    samples();
    pad.setVisibility(index >= 0 ? View.VISIBLE : View.GONE);
    pad.invalidate();
    for (int i = 0; i < groups.length; i++) {
      groups[i].setTextColor(i == bank ? LIME : INK);
      groups[i].setBackground(i == bank ? a.bg(0xff353536, 16) : null);
    }
    for (int i = 0; i < codes.length; i++) {
      int n = i == 0 ? -1 : bank * 5 + i - 1;
      codes[i].setText(i == 0 ? "Gốc" : library.codes[n]);
      codes[i].setContentDescription(i == 0 ? "Gốc" : library.codes[n] + " " + library.labels[n]);
      codes[i].setBackground(index == n ? a.bg(LIME, 10) : null);
      codes[i].setTextColor(index == n ? Color.BLACK : INK);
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
        d == null ? "Không áp màu" : d.code + "  ·  " + d.name + (shown ? "" : "  ·  Chỉ khi lưu"));
  }

  void open() {
    sheet.show();
  }
}
