package vn.netgt.camera;

import static vn.netgt.camera.Glyph.*;
import static vn.netgt.camera.MainActivity.*;

import android.graphics.*;
import android.view.*;
import android.widget.*;

/** View hierarchy only. Camera lifecycle and request state stay with the activity. */
final class CameraUi {
  final MainActivity a;
  final int[] order = {NIGHT, VIDEO, PHOTO, GR, PEOPLE, XPAN, PRO};
  LinearLayout controls, bar, dock, rail;
  TextView fire, paper;
  Glyph panAlbum;
  private View curtain;

  void exposureStarted(int ticket) {
    if (ticket != a.captureIndex || !a.waiting || a.roll.viewer.shown()) return;
    actions.play(ticket);
    if (!android.animation.ValueAnimator.areAnimatorsEnabled()) return;
    curtain.animate().cancel();
    curtain.setAlpha(.32f);
    curtain.animate().alpha(0f).setDuration(118).start();
  }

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
  FramingOverlay framing;
  CameraSheets sheets;
  Glyph lamp;
  Glyph palette, frameButton;
  QuickPalette quick;
  TextView exposureButton;
  boolean expanded;
  private float initialX, initialY;
  final ShutterActions actions;
  private int startEv;
  private boolean dragEv;

  CameraUi(MainActivity a) {
    actions = new ShutterActions(a);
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
    int screen = a.getResources().getConfiguration().screenHeightDp;
    int top = screen < 680 ? 64 : screen < 790 ? 76 : Math.min(144, screen - 718);
    bar = a.line(false);
    bar.setPadding(a.dp(14), 0, a.dp(14), a.dp(8));
    lamp = new Glyph(a, LIGHT, "Đèn liên tục");
    lamp.setOnClickListener(v -> a.toggleLight());
    exposureButton = a.label("EV  0.0", 12, INK);
    exposureButton.setOnClickListener(
        v -> {
          expanded = !expanded;
          sync();
        });
    a.grid = new Glyph(a, GRID, "Gợi ý góc chụp");
    a.grid.setOnClickListener(v -> framing.toggle());
    sheets = new CameraSheets(a);
    a.camName = a.chip("Ống kính", INK, 0x99000000);
    a.camName.setSingleLine();
    a.camName.setAutoSizeTextTypeUniformWithConfiguration(
        10, 13, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
    a.camName.setEllipsize(android.text.TextUtils.TruncateAt.END);
    a.camName.setOnClickListener(v -> a.chooseCamera());
    a.tune = new Glyph(a, MENU, "Tùy chỉnh");
    a.tune.setOnClickListener(v -> sheets.quick());
    LinearLayout left = a.line(false);
    left.setBackground(a.bg(0xff0d0d0d, 25));
    Glyph lens = new Glyph(a, LENS, "Chọn camera do ROM cung cấp");
    lens.setOnClickListener(v -> a.chooseCamera());
    left.addView(lamp, a.lp(38, 40, 0));
    left.addView(lens, a.lp(36, 40, 0));
    left.addView(exposureButton, a.lp(60, 40, 0));
    bar.addView(left, a.lp(-2, 40, 0));
    bar.addView(new View(a), a.lp(0, -1, 1));
    for (View button : new View[] {a.grid, a.tune}) {
      button.setBackground(a.bg(0xff0d0d0d, 24));
      LinearLayout.LayoutParams params = a.lp(40, 40, 0);
      params.leftMargin = a.dp(10);
      bar.addView(button, params);
    }
    root.addView(bar, a.lp(-1, top, 0));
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
    panAlbum = last;
    last.setOnClickListener(v -> a.openLast());
    settings.setOnClickListener(v -> a.options());
    for (View item : new View[] {close, settings, fire, paper, last})
      rail.addView(item, item == fire ? a.lp(68, 68, 0) : a.lp(-1, 0, 1));
    a.frame =
        new FrameLayout(a) {
          final Path panels = new Path();

          @Override
          protected void dispatchDraw(Canvas c) {
            if (quick == null || !quick.open) {
              super.dispatchDraw(c);
              return;
            }
            int w = getWidth(), h = getHeight(), gap = a.dp(6), side = a.dp(15), r = a.dp(17);
            panels.rewind();
            panels.addRoundRect(side, 0, w - side, h, r, r, Path.Direction.CW);
            if (quick.selectedId() >= 0)
              panels.addRoundRect(-w, 0, side - gap, h, r, r, Path.Direction.CW);
            panels.addRoundRect(w - side + gap, 0, 2 * w, h, r, r, Path.Direction.CW);
            c.save();
            c.clipPath(panels);
            super.dispatchDraw(c);
            c.restore();
          }
        };
    a.stage.addView(a.frame, a.overlay(-1, -1, Gravity.CENTER, 0));
    a.texture = new TextureView(a);
    a.texture.setSurfaceTextureListener(a);
    a.frame.addView(a.texture, a.overlay(-1, -1, Gravity.CENTER, 0));
    curtain = new View(a);
    curtain.setBackgroundColor(Color.BLACK);
    curtain.setAlpha(0);
    curtain.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    a.frame.addView(curtain, a.overlay(-1, -1, Gravity.CENTER, 0));
    a.guide = new Glyph(a, GUIDES, "Khung hình");
    a.guide.setSelected(a.prefs.getBoolean("grid", true));
    a.frame.addView(a.guide, a.overlay(-1, -1, Gravity.CENTER, 0));
    framing = new FramingOverlay(a);
    a.frame.addView(framing, a.overlay(-1, -1, Gravity.CENTER, 0));
    a.frame.addView(framing.status, a.overlay(-1, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL, 15));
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
    a.zoomRow = new ZoomRail(a);
    FrameLayout.LayoutParams dialPos =
        a.overlay(-1, 118, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0);
    dialPos.bottomMargin = a.dp(64);
    a.stage.addView(a.zoomRow.dial, dialPos);
    a.zoomRow.setBackgroundColor(Color.TRANSPARENT);
    a.zoomRow.setPadding(a.dp(3), a.dp(3), a.dp(3), a.dp(3));
    a.stage.addView(a.zoomRow, a.overlay(-2, 46, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 16));
    palette = new Glyph(a, PALETTE, "Mở bảng màu");
    palette.setOnClickListener(v -> a.showLooks());
    frameButton = new Glyph(a, FRAME, "Khung ảnh");
    frameButton.setOnClickListener(v -> a.chooseBorder());
    for (Glyph icon : new Glyph[] {palette, frameButton}) {
      icon.setBackground(a.bg(0x88060606, 24));
      FrameLayout.LayoutParams pos =
          a.overlay(40, 40, Gravity.BOTTOM | (icon == palette ? Gravity.END : Gravity.START), 16);
      pos.bottomMargin = a.dp(17);
      a.stage.addView(icon, pos);
    }
    quick = new QuickPalette(a);
    root.addView(quick.metrics, 1, a.lp(-1, top, 0));
    a.frame.addView(quick.badge, a.overlay(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 5));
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
              a.setEv(a.evRange().getLower() + p);
            }
          }
        });
    controls.addView(a.exposure, a.lp(0, 42, 1));
    a.evLabel = a.label("EV 0", 12, LIME);
    a.evLabel.setOnClickListener(
        v -> {
          if (!a.busy && a.cc != null) {
            a.setEv(0);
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
      t.setOnClickListener(
          v -> {
            if (a.blocked()) return;
            if (k != PHOTO || a.mode != PHOTO) a.selectMode(k);
            else if (a.canColor()) a.chooseEngine();
            else a.say("Chọn JPEG thường để dùng màu");
          });
      t.setAllCaps(true);
      t.setMinWidth(a.dp(76));
      t.setPadding(a.dp(8), 0, a.dp(8), 0);
      tabs.addView(t, a.lp(-2, 48, 0));
    }
    TextView more = a.label("THÊM NỮA", 14, INK);
    more.setOnClickListener(v -> sheets.more());
    tabs.addView(more, 5, a.lp(112, 48, 0));
    strip.addView(tabs);
    strip.addOnLayoutChangeListener(
        (v, x, y, r, b, ox, oy, or, ob) -> {
          int margin = v.getWidth() / 2;
          if (tabs.getPaddingLeft() != margin) tabs.setPadding(margin, 0, margin, 0);
          strip.post(this::center);
        });

    dock = a.line(false);
    a.album = new Glyph(a, OPEN, "Mở ảnh hoặc video vừa lưu");
    a.album.setOnClickListener(v -> a.openLast());
    a.shutter = new Glyph(a, SHUTTER, "Chụp ảnh");
    a.shutter.setOnClickListener(v -> a.shoot());
    a.shutter.setOnTouchListener(actions);
    a.flip = new Glyph(a, SWITCH, "Đổi camera trước sau");
    a.flip.setOnClickListener(
        v -> {
          if (a.blocked()) return;
          if (android.animation.ValueAnimator.areAnimatorsEnabled())
            v.animate().rotationBy(180).setDuration(240).start();
          a.reverse();
        });
    for (View v : new View[] {a.album, a.shutter, a.flip}) dock.addView(v, a.lp(0, 82, 1));
    dock.setPadding(0, a.dp(32), 0, 0);
    root.addView(dock, a.lp(-1, quick.height + 10, 0));
    root.addView(strip, a.lp(-1, 72, 0));
    strip.setPadding(0, 0, 0, a.dp(16));
    root.addView(quick.tray, a.lp(-1, quick.height, 0));
    FrameLayout host = new FrameLayout(a);
    host.addView(root, new FrameLayout.LayoutParams(-1, -1));
    a.roll = new CameraRoll(a);
    host.addView(a.roll.viewer, new FrameLayout.LayoutParams(-1, -1));
    a.setContentView(host);
    a.roll.restore();
    WindowInsetsController wc = w.getInsetsController();
    if (wc != null) wc.hide(WindowInsets.Type.statusBars());
    a.refresh();
  }

  void modeMotion(int before) {
    if (strip.isShown()) Motion.enter(strip, (before < a.mode ? 1 : -1) * a.dp(22), 0);
  }

  void center() {
    View tab = a.tabs[a.mode];
    strip.scrollTo(tab.getLeft() + tab.getWidth() / 2 - strip.getWidth() / 2, 0);
  }

  void sync() {
    boolean pan = a.mode == XPAN;
    if (pan || quick.open || a.blocked() || !a.ready) framing.stop();
    if (quick.open || a.busy || !a.ready) a.zoomRow.cancel();
    if (quick.open && (!a.canColor() || pan)) {
      quick.close();
      return;
    }
    bar.setVisibility(pan || quick.open ? View.GONE : View.VISIBLE);
    dock.setVisibility(pan ? View.GONE : View.VISIBLE);
    strip.setVisibility(pan || quick.open ? View.GONE : View.VISIBLE);
    int dockHeight = a.dp(quick.open ? 82 : quick.height + 10);
    if (dock.getLayoutParams().height != dockHeight) {
      dock.getLayoutParams().height = dockHeight;
      dock.setPadding(0, quick.open ? 0 : a.dp(32), 0, 0);
      dock.requestLayout();
    }
    a.album.setVisibility(View.VISIBLE);
    a.flip.setVisibility(quick.open ? View.INVISIBLE : View.VISIBLE);
    a.frame.invalidate();
    if (a.zoomRow.getVisibility() != View.GONE)
      a.zoomRow.setVisibility(quick.open ? View.INVISIBLE : View.VISIBLE);
    rail.setVisibility(pan ? View.VISIBLE : View.GONE);
    fire.setAlpha(a.ready && !a.busy ? 1 : .45f);
    paper.setText(a.printStyle.paper == 0 ? "Khung" : FilmPrint.PAPERS[a.printStyle.paper]);
    lamp.setSelected(a.torch);
    lamp.setVisibility(a.canFlash() ? View.VISIBLE : View.GONE);
    lamp.setEnabled(a.ready && !a.blocked());
    a.grid.setVisibility(a.vendor == null ? View.VISIBLE : View.GONE);
    a.grid.setEnabled(a.ready && !a.blocked());
    exposureButton.setVisibility(a.canEv() || a.manual() ? View.VISIBLE : View.GONE);
    exposureButton.setEnabled(a.canEv() && a.ready && !a.busy);
    if (!a.canEv()) expanded = false;
    exposureButton.setTextColor(expanded || a.ev != 0 ? LIME : INK);
    controls.setVisibility(
        !pan && a.canEv() && (expanded || a.recording || a.mode == PRO) ? View.VISIBLE : View.GONE);
    a.reportButton.setVisibility(!pan && expanded ? View.VISIBLE : View.GONE);
    boolean available = a.canColor();
    a.camName.setVisibility(
        pan || expanded || quick.open || a.mode == PHOTO ? View.GONE : View.VISIBLE);
    a.tabs[PHOTO].setContentDescription(
        a.mode == PHOTO && available ? "Ảnh, chạm lại để chọn xử lý ảnh" : "Ảnh");
    a.tabs[PHOTO].setText(a.mode == PHOTO && available ? "Ảnh ▴" : "Ảnh");
    for (int k : order) {
      android.graphics.drawable.GradientDrawable pill = a.bg(0xff0b0b0b, 24);
      pill.setStroke(a.dp(1), 0xff242424);
      a.tabs[k].setBackground(k == a.mode ? pill : null);
    }
    palette.setVisibility(available && !quick.open ? View.VISIBLE : View.GONE);
    frameButton.setVisibility(available && !quick.open && !pan ? View.VISIBLE : View.GONE);
    frameButton.setSelected(a.printStyle.paper != 0);
    Look look = a.applied();
    palette.setSelected(look != null);

    palette.setContentDescription(quick.open ? "Đóng bảng màu" : "Mở bảng màu");
    quick.sync(a.renderLook(look));
    if (look != null) a.quality.setText(a.engine.label + " · " + look.code);
    if (pan) {
      a.quality.setText(
          "XPan     /     65:24      ·      "
              + (look == null ? "Gốc" : look.code + "   " + look.name));
      a.quality.setTextColor(0xffff924e);
    }
    a.quality.setVisibility(
        !quick.open && (a.mode != PHOTO || a.torch || a.highRes || a.vendor != null || expanded)
            ? View.VISIBLE
            : View.GONE);
    a.shutter.gr = a.mode == GR;
    if (strip.getWidth() > 0) center();
  }

  void bindGestures() {
    // MotionEvents delivered to a scaled child are in its local coordinates.
    // Restore screen distances before computing a two-finger scale.
    Matrix screenSpace = new Matrix();
    ScaleGestureDetector scale =
        new ScaleGestureDetector(
            a,
            new ScaleGestureDetector.SimpleOnScaleGestureListener() {
              public boolean onScale(ScaleGestureDetector d) {
                a.zoomRow.scaleBy(d.getScaleFactor());
                return true;
              }

              @Override
              public void onScaleEnd(ScaleGestureDetector d) {
                a.zoomRow.finish();
              }
            });
    scale.setQuickScaleEnabled(false);
    a.texture.setOnTouchListener(
        (v, e) -> {
          if (e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
            a.zoomRow.cancel();
            a.focusTap = false;
          }
          if (e.getPointerCount() > 1 && v.getScaleX() != 1f) {
            MotionEvent physical = MotionEvent.obtain(e);
            try {
              screenSpace.setScale(v.getScaleX(), v.getScaleY(), v.getPivotX(), v.getPivotY());
              physical.transform(screenSpace);
              scale.onTouchEvent(physical);
            } finally {
              physical.recycle();
            }
          } else scale.onTouchEvent(e);
          if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            a.focusTap = true;
            dragEv = false;
            startEv = a.ev;
            initialX = e.getX();
            initialY = e.getY();
          }
          if (e.getPointerCount() > 1) a.focusTap = false;
          if (a.focusTap
              && !quick.open
              && a.point != null
              && !a.blocked()
              && a.canEv()
              && e.getActionMasked() == MotionEvent.ACTION_MOVE) {
            float dx = e.getX() - initialX, dy = e.getY() - initialY;
            if (!dragEv && Math.abs(dy) > a.dp(15) && Math.abs(dy) > 1.6f * Math.abs(dx))
              dragEv = true;
            if (dragEv) {
              int next = a.evRange().clamp(startEv - Math.round(dy / a.dp(28)));
              if (next != a.ev) a.setEv(next);
              return true;
            }
          }
          if (e.getActionMasked() == MotionEvent.ACTION_UP && a.focusTap && !dragEv) {
            float dx = e.getX() - initialX, dy = e.getY() - initialY;
            if (a.mode != XPAN && Math.abs(dx) > a.dp(50) && Math.abs(dx) > Math.abs(dy)) {
              if (quick.open) {
                quick.step(dx > 0 ? -1 : 1);
                return true;
              }
              if (a.mode == PEOPLE && dx < 0) {
                sheets.more();
                return true;
              }
              for (int i = 0; i < order.length; i++)
                if (a.mode == order[i]) {
                  a.selectMode(
                      order[Math.max(0, Math.min(order.length - 1, i + (dx > 0 ? -1 : 1)))]);
                  break;
                }
            } else if (Math.abs(dx) + Math.abs(dy) < a.dp(16)) {
              a.focus(e.getX(), e.getY());
              if (!quick.open
                  && !a.blocked()
                  && a.mode == PHOTO
                  && a.vendor == null
                  && a.prefs.getBoolean("tapShot", false)) a.shoot();
            }
          }
          return true;
        });
  }
}
