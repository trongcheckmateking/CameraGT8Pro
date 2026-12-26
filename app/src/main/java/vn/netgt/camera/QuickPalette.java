package vn.netgt.camera;

import static vn.netgt.camera.Glyph.*;

import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;

/** Inline controls share the photo screen. The finder and shutter never change size. */
final class QuickPalette {
  static final int HEIGHT = 122;
  final MainActivity a;
  final LinearLayout tray, level;
  final TextView title, percent;
  final SeekBar strength;
  FilmCards cards;
  boolean open;
  private Runnable releaseBack;

  QuickPalette(MainActivity a) {
    this.a = a;
    tray = a.line(true);
    tray.setClickable(true);
    tray.setBackground(
        new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] {0x33000000, 0xb8000000, 0xff000000}));
    LinearLayout header = a.line(false);
    TextView original = a.label("Gốc", 13, INK);
    original.setOnClickListener(v -> select(-1));
    header.addView(original, a.lp(62, 44, 0));
    title = a.label("", 13, LIME);
    title.setMaxLines(2);
    title.setOnClickListener(v -> chooseCollection());
    header.addView(title, a.lp(0, 44, 1));
    TextView advanced = a.label("Chỉnh  ›", 13, INK);
    advanced.setContentDescription("Chỉnh sáng, độ đậm và khung ảnh");
    advanced.setOnClickListener(
        v -> {
          if (a.canColor() && !a.blocked()) new PaletteDialog(a).open();
        });
    header.addView(advanced, a.lp(62, 44, 0));
    tray.addView(header, a.lp(-1, 44, 0));
    level = a.line(false);
    level.setPadding(a.dp(15), 0, a.dp(15), 0);
    level.addView(a.label("Cường độ", 13, INK), a.lp(72, 48, 0));
    strength = new SeekBar(a);
    strength.setContentDescription("Cường độ màu");
    strength.setMax(100);
    strength.setOnSeekBarChangeListener(
        new SeekBar.OnSeekBarChangeListener() {
          boolean tracking;

          public void onStartTrackingTouch(SeekBar b) {
            tracking = true;
          }

          public void onStopTrackingTouch(SeekBar b) {
            tracking = false;
            if (open && a.canColor()) a.commitLook(a.selection());
          }

          public void onProgressChanged(SeekBar b, int value, boolean user) {
            Look l = a.selection();
            if (!user || l == null || !open || a.blocked() || !a.canColor()) return;
            Look next = a.library.get(l.id, value, l.tone, l.chroma);
            if (tracking) {
              a.stageLook(next);
              percent.setText(value + "%");
              a.renderLook(next);
            } else a.commitLook(next);
          }
        });
    level.addView(strength, a.lp(0, 48, 1));
    percent = a.label("", 13, LIME);
    level.addView(percent, a.lp(46, 48, 0));
    tray.setVisibility(View.GONE);
    level.setVisibility(View.GONE);
  }

  void toggle() {
    if (open) {
      close();
      return;
    }
    if (!a.canColor() || a.blocked() || a.mode == MainActivity.XPAN) return;
    if (cards == null) {
      cards = new FilmCards(a, true, this::select);
      tray.addView(cards.strip, a.lp(-1, 78, 0));
    }
    open = true;
    if (android.os.Build.VERSION.SDK_INT >= 33) registerBack();
    cards.rendered = null;
    cards.strip.center(cards.slot(selectedId()), false);
    visibility(true);
    a.layout.sync();
  }

  @android.annotation.TargetApi(33)
  private void registerBack() {
    android.window.OnBackInvokedCallback back = this::close;
    android.window.OnBackInvokedDispatcher dispatcher = a.getOnBackInvokedDispatcher();
    dispatcher.registerOnBackInvokedCallback(
        android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, back);
    releaseBack = () -> dispatcher.unregisterOnBackInvokedCallback(back);
  }

  private void visibility(boolean on) {
    tray.setVisibility(on ? View.VISIBLE : View.GONE);
    level.setVisibility(on ? View.VISIBLE : View.GONE);
    a.layout.strip.setVisibility(on || a.mode == MainActivity.XPAN ? View.GONE : View.VISIBLE);
    for (View v : new View[] {a.zoomRow, a.layout.palette}) {
      FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) v.getLayoutParams();
      params.bottomMargin = a.dp(on ? HEIGHT + 4 : 16);
      v.setLayoutParams(params);
    }
    a.layout.palette.setText(on ? "Xong" : "Màu");
  }

  void close() {
    if (!open) return;
    open = false;
    if (releaseBack != null) releaseBack.run();
    releaseBack = null;
    cards.strip.center(cards.slot(selectedId()), false);
    visibility(false);
    a.layout.sync();
  }

  int selectedId() {
    return a.selection() == null ? -1 : a.selection().id;
  }

  void step(int dir) {
    if (!open) return;
    select(cards.id(cards.slot(selectedId()) + dir));
  }

  private void chooseCollection() {
    if (!open || !a.canColor() || a.blocked()) return;
    Look.Library library = a.library;
    String[] entries = new String[library.groups.length];
    int group = selectedId() < 0 ? -1 : selectedId() / 5;
    for (int i = 0; i < entries.length; i++)
      entries[i] =
          library.groups[i] + "   ·   " + library.codes[5 * i] + " – " + library.codes[5 * i + 4];
    new android.app.AlertDialog.Builder(a)
        .setTitle("Bộ màu")
        .setSingleChoiceItems(
            entries,
            group,
            (dialog, i) -> {
              if (i != group) select(i * 5);
              dialog.dismiss();
            })
        .setNegativeButton("Đóng", null)
        .show();
  }

  void select(int id) {
    if (!open) return;
    if (!a.canColor() || a.blocked()) {
      cards.strip.center(cards.slot(selectedId()), false);
      return;
    }
    cards.strip.center(cards.slot(id), true);
    if (id != selectedId()) a.commitLook(id < 0 ? null : a.library.get(id, 100, 0, 0));
  }

  void sync(boolean live) {
    if (!open) return;
    Look l = a.selection();
    int slot = cards.slot(selectedId());
    if (cards.strip.current != slot) cards.strip.center(slot, false);
    cards.refresh();
    cards.mark(selectedId());
    String label =
        l == null
            ? "Vuốt để chọn màu"
            : a.library.groups[l.id / 5] + "  ·  " + l.name + (live ? "" : " · Chỉ khi lưu");
    title.setText(label + "  ⌄");
    title.setContentDescription("Chọn bộ màu, " + label);
    strength.setEnabled(l != null && !a.blocked());
    strength.setProgress(l == null ? 0 : l.amount);
    percent.setText(l == null ? "—" : l.amount + "%");
  }
}
