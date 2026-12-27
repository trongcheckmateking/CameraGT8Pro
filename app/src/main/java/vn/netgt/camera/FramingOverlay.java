package vn.netgt.camera;

import android.graphics.*;
import android.view.*;
import android.widget.*;

/** Samples a bounded number of actual preview frames without configuring another output surface. */
final class FramingOverlay extends View {
  final MainActivity a;
  final TextView status;
  final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
  final int[] pixels = new int[Framing.W * Framing.H];
  final float d;
  Shader rim;
  Framing scan;
  long next;
  Bitmap small;

  FramingOverlay(MainActivity host) {
    super(host);
    a = host;
    d = getResources().getDisplayMetrics().density;
    status = a.chip("", Glyph.INK, 0xe4111111);
    status.setPadding(a.dp(9), a.dp(6), a.dp(9), a.dp(6));
    status.setOnClickListener(
        v -> {
          if (scan != null && scan.finished) start();
          else stop();
        });
    status.setVisibility(GONE);
    setVisibility(GONE);
  }

  void toggle() {
    if (scan != null) {
      stop();
      return;
    }
    if (a.blocked() || !a.ready || a.vendor != null || a.mode == MainActivity.XPAN) {
      a.say("Chờ khung ngắm sẵn sàng");
      return;
    }
    start();
  }

  void start() {
    stop();
    scan = new Framing();
    next = 0;
    a.grid.setSelected(true);
    a.grid.setContentDescription("Tắt gợi ý góc chụp");
    a.guide.setSelected(false);
    status.setText("Giữ yên điện thoại để phân tích bố cục");
    status.setVisibility(VISIBLE);
    setVisibility(VISIBLE);
    postDelayed(expire, 4800);
  }

  private final Runnable expire = this::stop;

  void stop() {
    if (scan == null) return;
    removeCallbacks(expire);
    scan = null;
    release();
    a.grid.setSelected(false);
    a.grid.setContentDescription("Gợi ý góc chụp");
    a.guide.setSelected(a.prefs.getBoolean("grid", true));
    status.setVisibility(GONE);
    setVisibility(GONE);
  }

  private void release() {
    if (small != null) {
      small.recycle();
      small = null;
    }
  }

  void update(long now) {
    if (scan == null || scan.finished || now < next || !a.ready || !a.resumed || a.busy) return;
    next = now + 170;
    try {
      if (small == null) small = Bitmap.createBitmap(Framing.W, Framing.H, Bitmap.Config.ARGB_8888);
      if (a.texture.getBitmap(small) == null) return;
      small.getPixels(pixels, 0, Framing.W, 0, 0, Framing.W, Framing.H);
      scan.add(pixels);
      status.setText(scan.message);
      invalidate();
      if (scan.finished) {
        release();
        removeCallbacks(expire);
        postDelayed(expire, 6000);
      }
    } catch (RuntimeException | OutOfMemoryError e) {
      stop();
      a.say("Chưa đọc được hình xem trước");
    }
  }

  @Override
  protected void onDetachedFromWindow() {
    stop();
    super.onDetachedFromWindow();
  }

  @Override
  protected void onSizeChanged(int w, int h, int ow, int oh) {
    rim =
        new SweepGradient(
            w * .5f,
            h * .5f,
            new int[] {0xffff8556, 0xffffcb31, 0xff5ce090, 0xff5898ff, 0xffed88bf, 0xffff8556},
            null);
  }

  @Override
  protected void onDraw(Canvas c) {
    if (scan == null) return;
    int w = getWidth(), h = getHeight();
    p.setStyle(Paint.Style.STROKE);
    p.setShader(rim);
    for (int i = 3; i >= 1; i--) {
      p.setStrokeWidth(i * 5 * d);
      p.setAlpha(i == 1 ? 220 : 50);
      c.drawRect(0, 0, w, h, p);
    }
    p.setShader(null);
    p.setStyle(Paint.Style.FILL);
    if (!scan.finished) {
      float line = h * (scan.samples / (float) Framing.COUNT);
      for (int i = 0; i < 29; i++)
        for (int j = 0; j < 29; j++) {
          float y = (j + .5f) * h / 29, f = Math.max(0, 1 - Math.abs(y - line) / (h * .33f));
          p.setColor(Color.argb((int) (17 + 109 * f), 255, 255, 255));
          c.drawCircle((i + .5f) * w / 29, y, d * (.45f + f * 1.15f), p);
        }
    } else if (scan.target) {
      p.setColor(Glyph.LIME);
      c.drawCircle(scan.x * w, scan.y * h, 4 * d, p);
      p.setColor(Color.WHITE);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(d * 2);
      c.drawCircle(scan.aimX * w, scan.aimY * h, 14 * d, p);
    }
  }
}
