package vn.netgt.camera;

import static vn.netgt.camera.Glyph.*;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;

/** In-place palette. The live TextureView and camera session stay attached throughout. */
final class QuickPalette {
  final MainActivity a;
  final LinearLayout tray, metrics, tools, capsule, reset, lightButton, centerPad;
  final LightTray lights;
  final TextView title;
  final TextView[] values = new TextView[4];
  final LinearLayout[] cells = new LinearLayout[4];
  final View[] dots = new View[6];
  final LinearLayout badge, indicators;
  final SeekBar strength;
  final ColorPad pad;
  final int height;
  boolean open;
  private Runnable releaseBack;

  QuickPalette(MainActivity a) {
    this.a = a;
    int screen = a.getResources().getConfiguration().screenHeightDp;
    height = screen < 680 ? 134 : screen < 790 ? 154 : 176;
    metrics = a.line(false);
    metrics.setPadding(a.dp(14), 0, a.dp(12), a.dp(8));
    Glyph back = new Glyph(a, BACK, "Quay lại");
    back.setBackground(outline(22));
    back.setOnClickListener(v -> back());
    metrics.addView(back, a.lp(40, 40, 0));
    metrics.addView(new View(a), a.lp(0, 1, 1));
    capsule = a.line(false);
    capsule.setContentDescription("Chỉnh màu nâng cao và khung ảnh");
    capsule.setOnClickListener(
        v -> {
          if (editable()) new PaletteDialog(a).open();
        });
    capsule.setBackground(outline(26));
    capsule.setPadding(a.dp(5), 0, a.dp(5), 0);
    int width = Math.min(72, (a.getResources().getConfiguration().screenWidthDp - 92) / 4);
    String[] labels = {"Tông màu", "Độ bão hòa", "Cường độ", "Ánh sáng"};
    for (int i = 0; i < 4; i++) {
      LinearLayout cell = cells[i] = a.line(true);
      cell.addView(values[i] = a.label("", 12, INK), a.lp(-1, 17, 0));
      cell.addView(a.label(labels[i], width < 65 ? 10 : 11, 0xff999999), a.lp(-1, 17, 0));
      capsule.addView(cell, a.lp(width, 44, 0));
    }
    metrics.addView(capsule, a.lp(-2, 46, 0));
    metrics.addView(new View(a), a.lp(0, 1, 1));
    metrics.setVisibility(View.GONE);
    badge = a.line(true);
    title = a.label("", 13, INK);
    title.setBackground(a.bg(0x93070707, 6));
    title.setPadding(a.dp(9), 0, a.dp(9), 0);
    title.setOnClickListener(
        v -> {
          if (editable()) {
            showLights(false);
            a.chooseEngine();
          }
        });
    badge.addView(title, a.lp(-2, 30, 0));
    indicators = a.line(false);
    for (int i = 0; i < dots.length; i++) {
      final int slot = i;
      FrameLayout hit = new FrameLayout(a);
      View dot = dots[i] = new View(a);
      hit.addView(dot, a.overlay(7, 7, Gravity.CENTER, 0));
      hit.setOnClickListener(v -> select(slot == 0 ? -1 : a.engine.first() + slot - 1));
      indicators.addView(hit, a.lp(21, 34, 0));
    }
    badge.addView(indicators, a.lp(-2, 34, 0));
    badge.setVisibility(View.GONE);
    tray = a.line(true);
    tools = a.line(false);
    reset = action(RESET, "Đặt lại");
    reset.setOnClickListener(
        v -> {
          if (editable()) {
            a.softLight = 0;
            a.commitLook(null);
          }
        });
    tools.addView(reset, a.lp(0, -1, 1));
    centerPad = a.line(true);
    int size = Math.min(124, height - 27);
    pad = new ColorPad(a, this::drag);
    centerPad.addView(pad, a.lp(size, size, 0));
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
            Look l = a.selection();
            if (Look.styleId(l) < 0) return;
            adjust(a.library.get(l.id, value, l.tone, l.chroma), !tracking);
          }
        });

    strength.setProgressTintList(android.content.res.ColorStateList.valueOf(0xffa6b7be));
    strength.setThumbTintList(android.content.res.ColorStateList.valueOf(0xfff9ffff));
    centerPad.addView(strength, a.lp(size + 6, 26, 0));
    tools.addView(centerPad, a.lp(size + 6, -1, 0));
    lightButton = action(SOFT, "Ánh sáng");
    lightButton.setOnClickListener(
        v -> {
          if (editable()) showLights(true);
        });
    tools.addView(lightButton, a.lp(0, -1, 1));
    tray.addView(tools, a.lp(-1, height, 0));
    lights = new LightTray(a, this, height);
    tray.addView(lights, a.lp(-1, height, 0));
    tray.setVisibility(View.GONE);
  }

  private GradientDrawable outline(int radius) {
    GradientDrawable bg = a.bg(0xff030303, radius);
    bg.setStroke(a.dp(1), 0xff252525);
    return bg;
  }

  private LinearLayout action(int kind, String label) {
    LinearLayout entry = a.line(true);
    Glyph icon = new Glyph(a, kind, label);
    GradientDrawable circle = a.bg(0xff242424, 24);
    circle.setStroke(a.dp(1), 0xff424242);
    icon.setBackground(circle);
    entry.addView(icon, a.lp(42, 42, 0));
    entry.addView(a.label(label, 12, INK), a.lp(-1, 26, 0));
    entry.setContentDescription(label);
    return entry;
  }

  void showLights(boolean show) {
    tools.setVisibility(show ? View.GONE : View.VISIBLE);
    lights.open(show);
  }

  void back() {
    if (lights.getVisibility() == View.VISIBLE) showLights(false);
    else close();
  }

  boolean editable() {
    return open && !a.blocked() && a.canColor();
  }

  void drag(int tone, int chroma, boolean finish) {
    if (!editable()) return;
    Look l = a.selection();
    if (!finish && l != null && tone == l.tone && chroma == l.chroma) return;
    adjust(
        Look.styleId(l) < 0
            ? a.library.standard(a.engine, tone, chroma)
            : a.library.get(l.id, l.amount, tone, chroma),
        finish);
  }

  private void adjust(Look next, boolean finish) {
    if (finish) {
      a.commitLook(next);
      return;
    }
    // Drawing a gesture must not rebuild the zoom buttons or write preferences each frame.
    a.stageLook(next);
    display(next, a.renderLook(a.library.illuminated(next, a.engine, a.softLight)));
  }

  void toggle() {
    if (open) {
      close();
      return;
    }
    if (!a.canColor() || a.blocked() || a.mode == MainActivity.XPAN) return;
    open = true;
    if (android.os.Build.VERSION.SDK_INT >= 33) registerBack();
    visibility(true);
    a.layout.sync();
    Motion.enter(metrics, 0, -a.dp(10));
    Motion.enter(tray, 0, a.dp(30));
    Motion.enter(badge, 0, a.dp(10));
  }

  @android.annotation.TargetApi(33)
  private void registerBack() {
    android.window.OnBackInvokedCallback back = this::back;
    android.window.OnBackInvokedDispatcher dispatcher = a.getOnBackInvokedDispatcher();
    dispatcher.registerOnBackInvokedCallback(
        android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, back);
    releaseBack = () -> dispatcher.unregisterOnBackInvokedCallback(back);
  }

  private void visibility(boolean on) {
    if (!on) showLights(false);
    for (View v : new View[] {metrics, tray, badge}) v.setVisibility(on ? View.VISIBLE : View.GONE);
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
    return Look.styleId(a.selection());
  }

  void step(int dir) {
    if (editable()) {
      select(a.engine.step(selectedId(), dir));
      Motion.enter(badge, dir * a.dp(30), 0);
    }
  }

  void select(int id) {
    if (!editable() || (id != -1 && !a.engine.owns(id))) return;
    if (id < 0 || id != selectedId()) a.commitLook(id < 0 ? null : a.library.get(id, 100, 0, 0));
  }

  void sync(boolean live) {
    if (!open) return;
    pad.setEnabled(!a.blocked());
    strength.setEnabled(!a.blocked());
    for (int i = 0; i < dots.length; i++) {
      int id = i == 0 ? -1 : a.engine.first() + i - 1;
      View hit = indicators.getChildAt(i);
      hit.setContentDescription(i == 0 ? "Tiêu chuẩn" : a.library.labels[id]);
      boolean active = id == selectedId();
      hit.setSelected(active);
      GradientDrawable dot =
          a.bg(i == 0 ? 0x00000000 : active ? Color.WHITE : 0x67ffffff, i == 0 ? 1 : 4);
      if (i == 0) dot.setStroke(a.dp(2), active ? Color.WHITE : 0x88ffffff);
      dots[i].setBackground(dot);
    }
    lights.mark();
    display(a.selection(), live);
  }

  private String signed(int n) {
    return n == 0 ? "00" : n > 0 ? "+" + n : Integer.toString(n);
  }

  void display(Look l, boolean live) {
    String text = (l == null ? "Tiêu chuẩn" : l.name) + (live ? "" : " · Khi lưu");
    title.setText(text);
    title.setContentDescription(text + ", chọn hãng xử lý");
    int tone = l == null ? 0 : l.tone, chroma = l == null ? 0 : l.chroma;
    values[0].setText(signed(tone));
    values[1].setText(signed(chroma));
    boolean standard = Look.styleId(l) < 0;
    values[2].setText(standard ? "" : Integer.toString(l.amount));
    values[3].setText(a.library.lights[a.softLight]);
    cells[2].setVisibility(standard ? View.GONE : View.VISIBLE);
    strength.setVisibility(standard ? View.INVISIBLE : View.VISIBLE);
    strength.setProgress(l == null ? 0 : l.amount);
    pad.tint(standard ? 0xff595450 : a.library.bands[l.id][1]);
    pad.setValues(tone, chroma);
    reset.setAlpha(l == null && a.softLight == 0 ? .48f : 1);
    lightButton.getChildAt(0).setSelected(a.softLight != 0);
  }
}
