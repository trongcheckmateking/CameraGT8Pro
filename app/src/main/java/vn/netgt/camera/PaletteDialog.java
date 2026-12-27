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
  final FilmCards cards;

  void select(int n) {
    if (!a.engine.owns(n)) return;
    if (index != n) {
      sliders[0].setProgress(100);
      sliders[1].setProgress(0);
      sliders[2].setProgress(0);
    }
    index = n;

    update();
  }

  PaletteDialog(MainActivity host) {
    a = host;
    library = a.library;
    paper = a.border;
    index = a.selection() == null ? -1 : a.selection().id;
    cards = new FilmCards(a, this::select);
    codes = cards.codes;
    sheet = new Dialog(a, android.R.style.Theme_Material_Dialog_NoActionBar);
    LinearLayout body = a.line(true);
    body.setPadding(a.dp(13), a.dp(10), a.dp(13), a.dp(18));
    heading = a.label("", 16, INK);
    body.addView(heading, a.lp(-1, 40, 0));
    strip = cards.strip;
    cards.refresh();
    body.addView(strip, a.lp(-1, 74, 0));
    pad =
        new ColorPad(
            a,
            (tone, chroma, finish) -> {
              if (index < 0) index = a.engine.first();
              sliders[1].setProgress(tone);
              sliders[2].setProgress(chroma);
              update();
            });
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
    pad.setValues(sliders[1].getProgress(), sliders[2].getProgress());
    cards.mark(index);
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
