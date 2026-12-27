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
    horizontal =
        new LinearGradient(
            0, 0, Math.max(1, w - 2 * pad), 0, 0xff414246, 0xffb46c41, Shader.TileMode.CLAMP);
    vertical =
        new LinearGradient(
            0, 0, 0, Math.max(1, h - 2 * pad), 0x70fffbea, 0xa8000000, Shader.TileMode.CLAMP);
  }

  @Override
  protected void onDraw(Canvas c) {
    float w = getWidth() - pad * 2, h = getHeight() - pad * 2;
    if (w < 1 || h < 1) return;
    c.translate(pad, pad);
    paint.setShader(horizontal);
    c.drawRoundRect(0, 0, w, h, pad, pad, paint);
    paint.setShader(vertical);
    c.drawRoundRect(0, 0, w, h, pad, pad, paint);
    paint.setShader(null);
    for (int i = 1; i < 24; i++)
      for (int j = 1; j < 10; j++) {
        paint.setColor(i == 12 || j == 5 ? 0xafffffff : 0x5affffff);
        c.drawCircle(i * w / 24, j * h / 10, pad * .09f, paint);
      }
    float x = w * (100 + saturation) / 200f;
    float y = h * (100 - brightness) / 200f;
    paint.setColor(Color.WHITE);
    c.drawCircle(x, y, pad * .74f, paint);
    paint.setColor(0xff1b1a19);
    c.drawCircle(x, y, pad * .44f, paint);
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
    int tone = 100 - Math.round(200 * (event.getY() - pad) / Math.max(1, getHeight() - 2 * pad));
    int color = Math.round(200 * (event.getX() - pad) / Math.max(1, getWidth() - 2 * pad)) - 100;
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
