package vn.netgt.camera;

import android.graphics.*;
import android.view.*;

/** Drag sideways for chroma and vertically for brightness. Sliders allow fine adjustment. */
final class ColorPad extends View {
  interface Listener {
    void update(int tone, int chroma, boolean finish);
  }

  final Listener listener;
  private int brightness, saturation;

  void setValues(int tone, int chroma) {
    brightness = tone;
    saturation = chroma;
    invalidate();
  }

  final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
  final int pad;
  private Shader horizontal, vertical;
  private int tint = 0xff5c5956;

  void tint(int rgb) {
    if (tint == rgb) return;
    tint = rgb;
    onSizeChanged(getWidth(), getHeight(), 0, 0);
    invalidate();
  }

  private long lastTap = -1000;
  private float downX, downY, tapX, tapY;
  private boolean tapped;

  ColorPad(MainActivity a, Listener listener) {
    super(a);
    this.listener = listener;
    pad = a.dp(9);
    setContentDescription("Kéo ngang đổi độ đậm, kéo lên xuống đổi sáng");
  }

  @Override
  protected void onSizeChanged(int w, int h, int oldW, int oldH) {
    int width = Math.max(1, w - 2 * pad), height = Math.max(1, h - 2 * pad);
    horizontal = new LinearGradient(0, 0, width, 0, 0xff514e4b, tint, Shader.TileMode.CLAMP);
    vertical = new LinearGradient(0, 0, 0, height, 0x12ffffff, 0xed050608, Shader.TileMode.CLAMP);
  }

  @Override
  protected void onDraw(Canvas c) {
    float w = getWidth() - 2 * pad, h = getHeight() - 2 * pad;
    if (w < 1 || h < 1) return;
    c.translate(pad, pad);
    paint.setStyle(Paint.Style.FILL);
    paint.setShader(horizontal);
    c.drawRoundRect(0, 0, w, h, pad * 1.4f, pad * 1.4f, paint);
    paint.setShader(vertical);
    c.drawRoundRect(0, 0, w, h, pad * 1.4f, pad * 1.4f, paint);
    paint.setShader(null);
    float dx = (w - 2 * pad) / 10, dy = (h - 2 * pad) / 10, size = Math.min(dx, dy) * .23f;
    float cx = pad + (100 + saturation) * dx / 20, cy = pad + (100 - brightness) * dy / 20;
    paint.setColor(0x14ffffff);
    for (int i = 0; i <= 10; i++)
      for (int j = 0; j <= 10; j++) {
        float x = pad + i * dx, y = pad + j * dy;
        c.drawRect(x - size, y - size, x + size, y + size, paint);
      }
    paint.setColor(0x68ffffff);
    for (int i = 0; i <= 10; i++) {
      float x = pad + i * dx, y = pad + i * dy;
      c.drawRect(x - size, cy - size, x + size, cy + size, paint);
      c.drawRect(cx - size, y - size, cx + size, y + size, paint);
    }
    paint.setColor(0xeeffffff);
    c.drawRect(cx - size * 1.3f, cy - size * 1.3f, cx + size * 1.3f, cy + size * 1.3f, paint);
    paint.setStyle(Paint.Style.STROKE);
    paint.setStrokeWidth(1.5f);
    paint.setColor(0x3effffff);
    c.drawRect(w / 2 - size, h / 2 - size, w / 2 + size, h / 2 + size, paint);
    c.drawRoundRect(0, 0, w, h, pad * 1.4f, pad * 1.4f, paint);
  }

  private int clamp(int n) {
    return Math.abs(n) < 5 ? 0 : Math.min(100, Math.max(-100, n));
  }

  @Override
  public boolean onTouchEvent(MotionEvent event) {
    if (!isEnabled()) return false;
    int action = event.getActionMasked();
    if (action == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
    if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL)
      getParent().requestDisallowInterceptTouchEvent(false);
    if (action == MotionEvent.ACTION_CANCEL) {
      listener.update(brightness, saturation, true);
      return true;
    }
    if (action != MotionEvent.ACTION_DOWN
        && action != MotionEvent.ACTION_UP
        && action != MotionEvent.ACTION_MOVE) return true;
    if (action == MotionEvent.ACTION_DOWN) {
      downX = event.getX();
      downY = event.getY();
      tapped = true;
    }
    if (Math.hypot(event.getX() - downX, event.getY() - downY) > pad) tapped = false;
    int tone =
        100 - Math.round(200 * (event.getY() - 2 * pad) / Math.max(1, getHeight() - 4 * pad));
    int color =
        Math.round(200 * (event.getX() - 2 * pad) / Math.max(1, getWidth() - 4 * pad)) - 100;
    if (action == MotionEvent.ACTION_UP) {
      if (tapped
          && event.getEventTime() - lastTap <= ViewConfiguration.getDoubleTapTimeout()
          && Math.hypot(event.getX() - tapX, event.getY() - tapY) < 2 * pad) {
        tone = color = 0;
        lastTap = -1000;
      } else {
        lastTap =
            tapped
                    && event.getEventTime() - event.getDownTime()
                        < ViewConfiguration.getLongPressTimeout()
                ? event.getEventTime()
                : -1000;
        tapX = event.getX();
        tapY = event.getY();
      }
    }
    setValues(clamp(tone), clamp(color));
    listener.update(brightness, saturation, action == MotionEvent.ACTION_UP);
    return true;
  }
}
