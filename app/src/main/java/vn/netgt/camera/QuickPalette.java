package vn.netgt.camera;

import static vn.netgt.camera.Glyph.*;

import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;

/** Settings stay inside the finder, without changing the camera surface or mode strip. */
final class QuickPalette {
  final MainActivity a;
  final LinearLayout tray, metrics;
  final Gauge[] gauges = new Gauge[4];

  static final class Gauge extends View {
    private final android.graphics.Paint paint =
        new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
    private int value;

    Gauge(MainActivity a) {
      super(a);
    }

    void setValue(int next) {
      if (next != value) {
        value = next;
        invalidate();
      }
    }

    @Override
    protected void onDraw(android.graphics.Canvas c) {
      float width = getWidth(),
          y = getHeight() * .5f,
          x = width * (.5f + Math.max(-100, Math.min(100, value)) * .005f);
      paint.setStrokeWidth(getHeight() * .35f);
      paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
      paint.setColor(0x38ffffff);
      c.drawLine(0, y, width, y, paint);
      paint.setColor(LIME);
      c.drawLine(x - width * .04f, y, x + width * .04f, y, paint);
    }
  }

  final TextView[] values = new TextView[4];
  final TextView title, percent, frame;
  final SeekBar strength;
  final ColorPad pad;
  final int height;
  FilmCards cards;
  boolean open;
  private Runnable releaseBack;

  QuickPalette(MainActivity a) {
    this.a = a;
    height = a.getResources().getConfiguration().screenHeightDp < 660 ? 186 : 216;
    metrics = a.line(false);
    metrics.setVisibility(View.GONE);
    String[] labels = {"Tương phản", "Bão hòa", "Sáng", "Đậm"};
    for (int i = 0; i < 4; i++) {
      LinearLayout cell = a.line(true);
      cell.addView(a.label(labels[i], 12, 0xffcecece), a.lp(-1, 22, 0));
      values[i] = a.label("", 17, LIME);
      cell.addView(values[i], a.lp(-1, 24, 0));
      gauges[i] = new Gauge(a);
      cell.addView(gauges[i], a.lp(54, 9, 0));
      metrics.addView(cell, a.lp(0, -1, 1));
    }
    tray = a.line(true);
    tray.setClickable(true);
    tray.setBackground(
        new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] {0x65000000, 0xd8121212, 0xfa0b0b0b}));
    LinearLayout header = a.line(false);
    TextView original = a.label("Gốc", 13, INK);
    original.setOnClickListener(v -> select(-1));
    header.addView(original, a.lp(62, 42, 0));
    title = a.label("", 13, LIME);
    title.setMaxLines(2);
    header.addView(title, a.lp(0, 42, 1));
    TextView advanced = a.label("Thêm  ›", 13, INK);
    advanced.setContentDescription("Chỉnh chi tiết, so sánh và khung ảnh");
    advanced.setOnClickListener(
        v -> {
          if (a.canColor() && !a.blocked()) new PaletteDialog(a).open();
        });
    header.addView(advanced, a.lp(62, 42, 0));
    tray.addView(header, a.lp(-1, 42, 0));
    LinearLayout bottom = a.line(false);
    bottom.setPadding(a.dp(8), 0, a.dp(8), a.dp(4));
    pad = new ColorPad(a, this::drag);
    bottom.addView(pad, a.lp(0, -1, 1.1f));
    LinearLayout level = a.line(true);
    frame = a.label("Khung ảnh  ›", 13, INK);
    frame.setBackground(a.bg(0x28ffffff, 18));
    frame.setOnClickListener(
        v -> {
          if (editable()) a.chooseBorder();
        });
    level.addView(frame, a.lp(-1, 0, 1.35f));
    percent = a.label("", 12, LIME);
    level.addView(percent, a.lp(-1, 0, 1));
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
            if (open && !a.blocked() && a.canColor()) a.commitLook(a.selection());
          }

          public void onProgressChanged(SeekBar b, int value, boolean user) {
            if (!user || !editable()) return;
            Look l = current();
            adjust(a.library.get(l.id, value, l.tone, l.chroma), !tracking);
          }
        });
    level.addView(strength, a.lp(-1, 38, 0));
    bottom.addView(level, a.lp(0, -1, 1));
    tray.addView(bottom, a.lp(-1, 0, 1));
    tray.setVisibility(View.GONE);
  }

  boolean editable() {
    return open && !a.blocked() && a.canColor();
  }

  Look current() {
    Look l = a.selection();
    return l != null ? l : a.library.get(a.engine.first(), 100, 0, 0);
  }

  void drag(int tone, int chroma, boolean finish) {
    if (!editable()) return;
    Look l = current();
    if (!finish && a.selection() != null && tone == l.tone && chroma == l.chroma) return;
    adjust(a.library.get(l.id, l.amount, tone, chroma), finish);
  }

  private void adjust(Look next, boolean finish) {
    if (finish) {
      a.commitLook(next);
      return;
    }
    // Drawing a gesture must not rebuild the zoom buttons or write preferences each frame.
    a.stageLook(next);
    display(next, a.renderLook(next));
  }

  void toggle() {
    if (open) {
      close();
      return;
    }
    if (!a.canColor() || a.blocked() || a.mode == MainActivity.XPAN) return;
    if (cards == null) {
      cards = new FilmCards(a, this::select, true);
      tray.addView(cards.strip, 1, a.lp(-1, 72, 0));
    }
    open = true;
    if (android.os.Build.VERSION.SDK_INT >= 33) registerBack();
    cards.rendered = null;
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
    metrics.setVisibility(on ? View.VISIBLE : View.GONE);
    tray.setVisibility(on ? View.VISIBLE : View.GONE);
    for (View v : new View[] {a.zoomRow, a.layout.palette}) {
      FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) v.getLayoutParams();
      params.bottomMargin = a.dp(on ? height + 4 : 16);
      v.setLayoutParams(params);
    }
    a.layout.palette.setText(on ? "Xong" : "Màu");
  }

  void close() {
    if (!open) return;
    open = false;
    if (releaseBack != null) releaseBack.run();
    releaseBack = null;
    visibility(false);
    a.layout.sync();
  }

  int selectedId() {
    return a.selection() == null ? -1 : a.selection().id;
  }

  void step(int dir) {
    if (editable()) select(a.engine.step(selectedId(), dir));
  }

  void select(int id) {
    if (!editable() || (id != -1 && !a.engine.owns(id))) return;
    if (id != selectedId()) a.commitLook(id < 0 ? null : a.library.get(id, 100, 0, 0));
  }

  void sync(boolean live) {
    if (!open) return;
    cards.refresh();
    strength.setEnabled(!a.blocked());
    pad.setEnabled(!a.blocked());
    display(a.selection(), live);
  }

  void display(Look l, boolean live) {
    cards.mark(selectedId());
    title.setText(
        a.engine.label + "  ·  " + (l == null ? "Gốc" : l.name) + (live ? "" : " · Khi lưu"));
    int tone = l == null ? 0 : l.tone, chroma = l == null ? 0 : l.chroma;
    pad.setValues(tone, chroma);
    // Relative recipe coefficients, then the independent user offsets.
    int contrast = l == null ? 0 : (int) Math.round(l.recipe[0] * l.amount);
    int saturation = l == null ? 0 : (int) Math.round((l.recipe[1] - 1) * l.amount);
    int[] readings = {contrast, saturation, tone, chroma};
    for (int i = 0; i < 4; i++) {
      values[i].setText((readings[i] > 0 ? "+" : "") + readings[i]);
      gauges[i].setValue(readings[i]);
    }
    frame.setText(
        a.printStyle.paper == 0
            ? "Khung ảnh  ›"
            : "Khung · " + FilmPrint.PAPERS[a.printStyle.paper] + "  ›");
    strength.setProgress(l == null ? 0 : l.amount);
    percent.setText("Cường độ   " + (l == null ? "—" : l.amount + "%"));
  }
}
