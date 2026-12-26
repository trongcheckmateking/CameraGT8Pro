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
  int bank, index;

  PaletteDialog(MainActivity host) {
    a = host;
    library = a.library;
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
      TextView label = groups[i] = a.label(library.groups[i], 12, INK);
      label.setOnClickListener(
          v -> {
            bank = n;
            index = n * 5;
            update();
          });
      tabs.addView(label, a.lp(0, 42, i == 2 ? 1.3f : i == 3 ? .62f : 1.06f));
    }
    body.addView(tabs, a.lp(-1, 46, 0));
    LinearLayout strip = a.line(false);
    for (int i = 0; i < codes.length; i++) {
      final int n = i;
      TextView label = codes[i] = a.label("", 14, INK);
      label.setOnClickListener(
          v -> {
            index = n == 0 ? -1 : bank * 5 + n - 1;
            if (index < 0 || sliders[0].getProgress() == 0) sliders[0].setProgress(100);
            update();
          });
      strip.addView(label, a.lp(0, 40, 1));
    }
    body.addView(strip, a.lp(-1, 50, 0));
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
    w.setGravity(Gravity.BOTTOM);
    w.setLayout(-1, -2);
    update();
  }

  Look draft() {
    return index < 0
        ? null
        : library.get(
            index, sliders[0].getProgress(), sliders[1].getProgress(), sliders[2].getProgress());
  }

  void update() {
    for (int i = 0; i < groups.length; i++) {
      groups[i].setTextColor(i == bank ? LIME : INK);
      groups[i].setBackground(i == bank ? a.bg(0xff353536, 16) : null);
    }
    for (int i = 0; i < codes.length; i++) {
      int n = i == 0 ? -1 : bank * 5 + i - 1;
      codes[i].setText(i == 0 ? "Gốc" : library.codes[n]);
      codes[i].setContentDescription(i == 0 ? "Gốc" : library.codes[n] + " " + library.labels[n]);
      codes[i].setBackground(index == n ? a.bg(LIME, 20) : null);
      codes[i].setTextColor(index == n ? Color.BLACK : INK);
    }
    for (int i = 0; i < 3; i++) {
      sliders[i].setEnabled(index >= 0);
      readings[i].setText(sliders[i].getProgress() + (i == 0 ? "%" : ""));
    }
    Look d = draft();
    boolean shown = a.renderLook(d);
    heading.setText(
        d == null ? "Không áp màu" : d.code + "  ·  " + d.name + (shown ? "" : "  ·  Chỉ khi lưu"));
  }

  void open() {
    sheet.show();
  }
}
