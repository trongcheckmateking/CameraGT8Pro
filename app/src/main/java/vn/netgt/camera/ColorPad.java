package vn.netgt.camera;

import android.graphics.*;
import android.view.*;

/** Drag sideways for chroma and vertically for brightness. Sliders allow fine adjustment. */
final class ColorPad extends View {
  final PaletteDialog sheet;
  final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
  final int pad;
  private long lastTap = -1000;
  private float downX, downY, tapX, tapY;
  private boolean tapped;

  ColorPad(PaletteDialog sheet) {
    super(sheet.a);
    this.sheet = sheet;
    pad = sheet.a.dp(12);
    setContentDescription("Kéo ngang đổi độ đậm, kéo lên xuống đổi sáng");
  }

  @Override
  protected void onDraw(Canvas c) {
    float w = getWidth() - pad * 2, h = getHeight() - pad * 2;
    if (w < 1 || h < 1) return;
    c.translate(pad, pad);
    paint.setShader(new LinearGradient(0, 0, w, 0, 0xff414246, 0xffb46c41, Shader.TileMode.CLAMP));
    c.drawRoundRect(0, 0, w, h, pad, pad, paint);
    paint.setShader(new LinearGradient(0, 0, 0, h, 0x70fffbea, 0xa8000000, Shader.TileMode.CLAMP));
    c.drawRoundRect(0, 0, w, h, pad, pad, paint);
    paint.setShader(null);
    for (int i = 1; i < 24; i++)
      for (int j = 1; j < 10; j++) {
        paint.setColor(i == 12 || j == 5 ? 0xafffffff : 0x5affffff);
        c.drawCircle(i * w / 24, j * h / 10, pad * .09f, paint);
      }
    float x = w * (100 + sheet.sliders[2].getProgress()) / 200f;
    float y = h * (100 - sheet.sliders[1].getProgress()) / 200f;
    paint.setColor(Color.WHITE);
    c.drawCircle(x, y, pad * .74f, paint);
    paint.setColor(0xff1b1a19);
    c.drawCircle(x, y, pad * .44f, paint);
  }

  @Override
  public boolean onTouchEvent(MotionEvent event) {
    if (!isEnabled()) return false;
    int action = event.getActionMasked();
    if (action == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
    if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL)
      getParent().requestDisallowInterceptTouchEvent(false);
    if (action == MotionEvent.ACTION_CANCEL) return true;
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
    sheet.sliders[1].setProgress(Math.abs(tone) < 5 ? 0 : tone);
    sheet.sliders[2].setProgress(Math.abs(color) < 5 ? 0 : color);
    sheet.update();
    return true;
  }
}
