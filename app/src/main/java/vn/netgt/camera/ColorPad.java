package vn.netgt.camera;

import android.graphics.*;
import android.view.*;

/** Drag sideways for chroma and vertically for brightness. Sliders allow fine adjustment. */
final class ColorPad extends View {
  final PaletteDialog sheet;
  final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
  final int pad;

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
    for (int i = 1; i < 8; i++) {
      paint.setColor(i == 4 ? 0x99ffffff : 0x33ffffff);
      c.drawLine(i * w / 8, 0, i * w / 8, h, paint);
      c.drawLine(0, i * h / 8, w, i * h / 8, paint);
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
    sheet.sliders[1].setProgress(
        100 - Math.round(200 * (event.getY() - pad) / Math.max(1, getHeight() - 2 * pad)));
    sheet.sliders[2].setProgress(
        Math.round(200 * (event.getX() - pad) / Math.max(1, getWidth() - 2 * pad)) - 100);
    sheet.update();
    return true;
  }
}
