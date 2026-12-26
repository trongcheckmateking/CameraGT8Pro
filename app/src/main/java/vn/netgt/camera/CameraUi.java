package vn.netgt.camera;

import static vn.netgt.camera.Glyph.*;
import static vn.netgt.camera.MainActivity.*;

import android.graphics.*;
import android.view.*;
import android.widget.*;

/** View hierarchy only. Camera lifecycle and request state stay with the activity. */
final class CameraUi {
  final MainActivity a;
  final int[] order = {NIGHT, VIDEO, PHOTO, PEOPLE, GR, XPAN, PRO};
  LinearLayout controls, bar, dock, rail;
  TextView fire, paper, engineButton;

  void orientation(boolean pan) {
    a.setRequestedOrientation(
        pan
            ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
    a.stage.post(a::fit);
  }

  int degrees() {
    Display d = a.stage.getDisplay();
    return d != null && d.getRotation() == Surface.ROTATION_270 ? 90 : 270;
  }

  int lastDegrees = -1;

  void fitPan() {
    int w = a.frame.getWidth(), h = a.frame.getHeight();
    if (w <= 0 || h <= 0 || a.preview == null || a.cc == null) return;
    lastDegrees = degrees();
    int pw = a.preview.getWidth(), ph = a.preview.getHeight();
    boolean side = a.sensorDegrees() % 180 == 90;
    float scale = Math.max((float) w / (side ? pw : ph), (float) h / (side ? ph : pw));
    Matrix m = new Matrix();
    m.setScale((side ? ph : pw) * scale / w, (side ? pw : ph) * scale / h, w * .5f, h * .5f);
    m.postRotate(lastDegrees, w * .5f, h * .5f);
    a.texture.setTransform(m);
  }

  HorizontalScrollView strip;
  Glyph lamp;
  TextView palette;
  QuickPalette quick;
  TextView exposureButton;
  boolean expanded;
  private float initialX, initialY, press;

  CameraUi(MainActivity a) {
    this.a = a;
  }

  void install() {
    Window w = a.getWindow();
    w.setDecorFitsSystemWindows(false);
    w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

    LinearLayout root = a.line(true);
    root.setBackgroundColor(Color.BLACK);
    root.setOnApplyWindowInsetsListener(
        (v, i) -> {
          Insets in =
              i.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
          v.setPadding(in.left, Math.max(a.dp(22), in.top), in.right, in.bottom);
          return i;
        });
    bar = a.line(false);
    lamp = new Glyph(a, LIGHT, "Đèn liên tục");
    lamp.setOnClickListener(v -> a.toggleLight());
    exposureButton = a.label("EV", 13, INK);
    exposureButton.setOnClickListener(
        v -> {
          expanded = !expanded;
          sync();
        });
    a.grid = new Glyph(a, GRID, "Lưới căn ảnh");
    a.grid.setSelected(a.prefs.getBoolean("grid", false));
    a.grid.setOnClickListener(
        v -> {
          v.setSelected(!v.isSelected());
          a.guide.setSelected(v.isSelected());
          a.prefs.edit().putBoolean("grid", v.isSelected()).apply();
        });
    a.camName = a.chip("Ống kính", INK, 0x99000000);
    a.camName.setSingleLine();
    a.camName.setAutoSizeTextTypeUniformWithConfiguration(
        10, 13, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
    a.camName.setEllipsize(android.text.TextUtils.TruncateAt.END);
    engineButton = a.chip("", LIME, 0xff2a261c);
    engineButton.setSingleLine();
    engineButton.setAutoSizeTextTypeUniformWithConfiguration(
        10, 14, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
    engineButton.setOnClickListener(v -> a.chooseEngine());
    a.camName.setOnClickListener(v -> a.chooseCamera());
    a.tune = new Glyph(a, MENU, "Tùy chỉnh");
    a.tune.setOnClickListener(v -> a.options());
    for (View v : new View[] {lamp, exposureButton, engineButton, a.grid, a.tune})
      bar.addView(v, v == engineButton ? a.lp(0, 44, 3.4f) : a.lp(0, 54, 1));
    root.addView(bar, a.lp(-1, 68, 0));
    a.stage =
        new FrameLayout(a) {
          // Set both dimensions before measuring the TextureView. Changing them in onLayout
          // alone can leave a full-height finder until another layout pass is requested.
          @Override
          protected void onMeasure(int widthSpec, int heightSpec) {
            if (a.mode == XPAN && a.frame != null) {
              int width = MeasureSpec.getSize(widthSpec) - a.dp(12);
              int height = MeasureSpec.getSize(heightSpec) - a.dp(124);
              FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) a.frame.getLayoutParams();
              p.width = Math.max(1, Math.min(width, Math.round(height * 65f / 24)));
              p.height = Math.max(1, Math.round(p.width * 24f / 65));
            }
            super.onMeasure(widthSpec, heightSpec);
          }
        };
    a.stage.setBackgroundColor(Color.BLACK);
    LinearLayout body = a.line(false);
    root.addView(body, a.lp(-1, 0, 1));
    body.addView(a.stage, a.lp(0, -1, 1));
    rail = a.line(true);
    rail.setBackgroundColor(0xff1a1a19);
    body.addView(rail, a.lp(88, -1, 0));
    TextView close = a.label("×", 27, INK);
    close.setContentDescription("Thoát XPan");
    close.setOnClickListener(v -> a.selectMode(PHOTO));
    paper = a.label("Khung", 12, INK);
    paper.setOnClickListener(v -> a.chooseBorder());
    fire = a.label("", 15, INK);
    android.graphics.drawable.GradientDrawable button = a.bg(0xfff47730, 40);
    button.setStroke(a.dp(4), 0xff4b423c);
    fire.setBackground(button);
    fire.setContentDescription("Chụp XPan");
    fire.setOnClickListener(v -> a.shoot());
    Glyph last = new Glyph(a, OPEN, "Mở ảnh vừa chụp"), settings = new Glyph(a, MENU, "Tùy chỉnh");
    last.setOnClickListener(v -> a.openLast());
    settings.setOnClickListener(v -> a.options());
    for (View item : new View[] {close, settings, fire, paper, last})
      rail.addView(item, item == fire ? a.lp(68, 68, 0) : a.lp(-1, 0, 1));
    a.frame = new FrameLayout(a);
    a.stage.addView(a.frame, a.overlay(-1, -1, Gravity.CENTER, 0));
    a.texture = new TextureView(a);
    a.texture.setSurfaceTextureListener(a);
    a.frame.addView(a.texture, a.overlay(-1, -1, Gravity.CENTER, 0));
    a.guide = new Glyph(a, GUIDES, "Khung hình");
    a.guide.setSelected(a.grid.isSelected());
    a.frame.addView(a.guide, a.overlay(-1, -1, Gravity.CENTER, 0));
    bindGestures();
    a.stage.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> a.fit());
    a.quality = a.chip("JPEG", INK, 0x98000000);
    a.quality.setOnClickListener(v -> a.options());
    a.stage.addView(a.quality, a.overlay(-2, 32, Gravity.TOP | Gravity.START, 12));
    a.reportButton = a.chip("Báo cáo", LIME, 0x99000000);
    a.reportButton.setOnClickListener(v -> a.report());
    a.stage.addView(a.reportButton, a.overlay(-2, 32, Gravity.TOP | Gravity.END, 12));
    a.stage.addView(a.camName, a.overlay(92, 40, Gravity.TOP | Gravity.END, 12));
    a.quality.setSingleLine();
    a.quality.setEllipsize(android.text.TextUtils.TruncateAt.END);
    a.quality.setMaxWidth(
        a.dp(Math.min(198, a.getResources().getConfiguration().screenWidthDp - 126)));
    a.message = a.label(a.status, 15, INK);
    a.message.setBackground(a.bg(0xcf171a1c, 15));
    a.message.setPadding(a.dp(17), a.dp(12), a.dp(17), a.dp(12));
    a.message.setOnClickListener(v -> a.retry());
    a.stage.addView(a.message, a.overlay(-2, -2, Gravity.CENTER, 18));
    a.zoomRow = a.line(false);
    a.zoomRow.setBackground(a.bg(0x70000000, 28));
    a.zoomRow.setPadding(a.dp(3), a.dp(3), a.dp(3), a.dp(3));
    a.stage.addView(a.zoomRow, a.overlay(-2, 46, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 16));
    palette = a.chip("Màu", INK, 0xc0151515);
    palette.setPadding(0, 0, 0, 0);
    palette.setContentDescription("Mở bảng màu");
    palette.setOnClickListener(v -> a.showLooks());
    FrameLayout.LayoutParams colorPosition = a.overlay(54, 44, Gravity.BOTTOM | Gravity.END, 8);
    colorPosition.bottomMargin = a.dp(16);
    a.stage.addView(palette, colorPosition);
    quick = new QuickPalette(a);
    a.stage.addView(quick.tray, a.overlay(-1, QuickPalette.HEIGHT, Gravity.BOTTOM, 0));
    controls = a.line(false);
    controls.setPadding(a.dp(14), 0, a.dp(12), 0);
    a.hud = a.label("ISO —", 12, INK);
    a.hud.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
    controls.addView(a.hud, a.lp(0, 40, 1.35f));
    a.exposure = new SeekBar(a);
    a.exposure.setContentDescription("Bù sáng");
    a.exposure.setMax(10);
    a.exposure.setProgress(5);
    a.exposure.setOnSeekBarChangeListener(
        new SeekBar.OnSeekBarChangeListener() {
          public void onStartTrackingTouch(SeekBar b) {}

          public void onStopTrackingTouch(SeekBar b) {}

          public void onProgressChanged(SeekBar b, int p, boolean user) {
            if (user && a.cc != null && !a.busy) {
              a.releaseGuard();
              a.ev = a.evRange().getLower() + p;
              a.showEV();
              a.repeat();
            }
          }
        });
    controls.addView(a.exposure, a.lp(0, 42, 1));
    a.evLabel = a.label("EV 0", 12, LIME);
    a.evLabel.setOnClickListener(
        v -> {
          if (!a.busy && a.cc != null) {
            a.releaseGuard();
            a.ev = 0;
            a.showEV();
            a.repeat();
          }
        });
    controls.addView(a.evLabel, a.lp(58, 44, 0));
    root.addView(controls, a.lp(-1, 44, 0));
    strip =
        new HorizontalScrollView(a) {
          @Override
          protected void onLayout(boolean changed, int l, int t, int r, int b) {
            super.onLayout(changed, l, t, r, b);
            center();
          }
        };
    strip.setHorizontalScrollBarEnabled(false);
    LinearLayout tabs = a.line(false);
    int half = a.getResources().getDisplayMetrics().widthPixels / 2;
    tabs.setPadding(half, 0, half, 0);
    for (int k : order) {
      TextView t = a.tabs[k] = a.label(MODES[k], 14, INK);
      t.setOnClickListener(v -> a.selectMode(k));
      t.setMinWidth(a.dp(66));
      t.setPadding(a.dp(8), 0, a.dp(8), 0);
      tabs.addView(t, a.lp(-2, 48, 0));
    }
    strip.addView(tabs);
    strip.addOnLayoutChangeListener(
        (v, x, y, r, b, ox, oy, or, ob) -> {
          int margin = v.getWidth() / 2;
          if (tabs.getPaddingLeft() != margin) tabs.setPadding(margin, 0, margin, 0);
          strip.post(this::center);
        });
    root.addView(strip, a.lp(-1, 50, 0));
    root.addView(quick.level, a.lp(-1, 50, 0));
    dock = a.line(false);
    a.album = new Glyph(a, OPEN, "Mở ảnh hoặc video vừa lưu");
    a.album.setOnClickListener(v -> a.openLast());
    a.shutter = new Glyph(a, SHUTTER, "Chụp ảnh");
    a.shutter.setOnClickListener(v -> a.shoot());
    a.shutter.setOnTouchListener(
        (v, e) -> {
          if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            press = e.getRawY();
            v.setPressed(true);
            return true;
          }
          if (e.getActionMasked() == MotionEvent.ACTION_UP) {
            v.setPressed(false);
            if (e.getRawY() - press > a.dp(24) && !a.blocked())
              a.selectMode(a.mode == GR ? PHOTO : GR);
            else v.performClick();
          } else if (e.getActionMasked() == MotionEvent.ACTION_CANCEL) v.setPressed(false);
          return true;
        });
    a.flip = new Glyph(a, SWITCH, "Đổi camera trước sau");
    a.flip.setOnClickListener(v -> a.reverse());
    for (View v : new View[] {a.album, a.shutter, a.flip}) dock.addView(v, a.lp(0, 82, 1));
    dock.setPadding(0, 0, 0, a.dp(14));
    root.addView(dock, a.lp(-1, 117, 0));
    a.setContentView(root);
    WindowInsetsController wc = w.getInsetsController();
    if (wc != null) wc.hide(WindowInsets.Type.statusBars());
    a.refresh();
  }

  void center() {
    View tab = a.tabs[a.mode];
    strip.scrollTo(tab.getLeft() + tab.getWidth() / 2 - strip.getWidth() / 2, 0);
  }

  void sync() {
    boolean pan = a.mode == XPAN;
    if (quick.open && (!a.canColor() || pan)) {
      quick.close();
      return;
    }
    for (View v : new View[] {bar, dock}) v.setVisibility(pan ? View.GONE : View.VISIBLE);
    strip.setVisibility(pan || quick.open ? View.GONE : View.VISIBLE);
    rail.setVisibility(pan ? View.VISIBLE : View.GONE);
    fire.setAlpha(a.ready && !a.busy ? 1 : .45f);
    paper.setText(a.border == 0 ? "Khung" : FilmPrint.PAPERS[a.border]);
    lamp.setSelected(a.torch);
    exposureButton.setTextColor(expanded || a.ev != 0 ? LIME : INK);
    controls.setVisibility(
        !pan && (expanded || a.recording || a.mode == PRO) ? View.VISIBLE : View.GONE);
    a.reportButton.setVisibility(!pan && expanded ? View.VISIBLE : View.GONE);
    boolean available = a.canColor();
    a.camName.setVisibility(pan || expanded ? View.GONE : View.VISIBLE);
    if (pan && engineButton.getParent() == bar) {
      bar.removeView(engineButton);
      a.stage.addView(engineButton, a.overlay(144, 40, Gravity.TOP | Gravity.END, 10));
    } else if (!pan && engineButton.getParent() == a.stage) {
      a.stage.removeView(engineButton);
      bar.addView(engineButton, 2, a.lp(0, 44, 3.4f));
    }
    engineButton.setVisibility(available ? View.VISIBLE : View.GONE);
    engineButton.setText((pan ? "" : "Xử lý  ·  ") + a.engine.label + "  ⌄");
    engineButton.setContentDescription("Chọn xử lý ảnh, hiện tại " + a.engine.label);
    engineButton.setEnabled(!a.blocked());
    palette.setVisibility(available ? View.VISIBLE : View.GONE);
    Look look = a.applied();
    palette.setSelected(look != null);
    palette.setTextColor(quick.open || look != null ? LIME : INK);
    palette.setContentDescription(quick.open ? "Đóng bảng màu" : "Mở bảng màu");
    quick.sync(a.renderLook(look));
    if (look != null) a.quality.setText(look.code + " · " + look.name);
    if (pan) {
      a.quality.setText(
          "XPan     /     65:24      ·      "
              + (look == null ? "Gốc" : look.code + "   " + look.name));
      a.quality.setTextColor(0xffff924e);
    }
    a.quality.setVisibility(
        look != null || a.mode != PHOTO || a.torch || a.highRes || a.vendor != null || expanded
            ? View.VISIBLE
            : View.GONE);
    a.shutter.gr = a.mode == GR;
    if (strip.getWidth() > 0) center();
  }

  void bindGestures() {
    ScaleGestureDetector scale =
        new ScaleGestureDetector(
            a,
            new ScaleGestureDetector.SimpleOnScaleGestureListener() {
              public boolean onScale(ScaleGestureDetector d) {
                a.setZoom(a.zoom * d.getScaleFactor());
                return true;
              }
            });
    a.texture.setOnTouchListener(
        (v, e) -> {
          scale.onTouchEvent(e);
          if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            a.focusTap = true;
            initialX = e.getX();
            initialY = e.getY();
          }
          if (e.getPointerCount() > 1) a.focusTap = false;
          if (e.getActionMasked() == MotionEvent.ACTION_UP && a.focusTap) {
            float dx = e.getX() - initialX, dy = e.getY() - initialY;
            if (a.mode != XPAN && Math.abs(dx) > a.dp(50) && Math.abs(dx) > Math.abs(dy)) {
              if (quick.open) {
                quick.step(dx > 0 ? -1 : 1);
                return true;
              }
              for (int i = 0; i < order.length; i++)
                if (a.mode == order[i]) {
                  a.selectMode(
                      order[Math.max(0, Math.min(order.length - 1, i + (dx > 0 ? -1 : 1)))]);
                  break;
                }
            } else if (Math.abs(dx) + Math.abs(dy) < a.dp(16)) a.focus(e.getX(), e.getY());
          }
          return true;
        });
  }
}
