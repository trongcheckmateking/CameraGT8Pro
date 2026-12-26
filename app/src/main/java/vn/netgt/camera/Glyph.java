package vn.netgt.camera;

import android.content.Context;
import android.graphics.*;
import android.view.View;

final class Glyph extends View {
  static final int OPEN = 1,
      SWITCH = 2,
      SHUTTER = 3,
      GRID = 4,
      TUNE = 5,
      MARK = 6,
      GUIDES = 7,
      MENU = 8,
      LIGHT = 9,
      PALETTE = 10;
  static final int INK = 0xfff5f7f4, LIME = 0xffffb500, RED = 0xffff6059;
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final int kind;
  boolean movie, recording, gr;
  float fx = -1, fy;

  Glyph(Context c, int shape, String description) {
    super(c);
    kind = shape;
    setContentDescription(description);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setStrokeJoin(Paint.Join.ROUND);
  }

  @Override
  protected void onDraw(Canvas c) {
    float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
    p.setStyle(Paint.Style.STROKE);
    p.setColor(isSelected() ? LIME : INK);
    if (kind == GUIDES) {
      if (isSelected()) {
        p.setColor(0x77ffffff);
        p.setStrokeWidth(d * .65f);
        for (int i = 1; i <= 2; i++) {
          c.drawLine(w * i / 3, 0, w * i / 3, h, p);
          c.drawLine(0, h * i / 3, w, h * i / 3, p);
        }
      }
      if (fx >= 0) {
        p.setColor(LIME);
        p.setStrokeWidth(1.7f * d);
        c.drawCircle(fx, fy, 28 * d, p);
        c.drawCircle(fx, fy, 1.8f * d, p);
      }
      return;
    }
    c.translate(w / 2, h / 2);
    float s = kind == SHUTTER ? Math.min(w, h) / 80 : Math.min(1.18f * d, Math.min(w, h) / 32);
    c.scale(s, s);
    p.setStrokeWidth(1.65f);
    if (kind == SHUTTER) {
      if (gr) {
        p.setColor(LIME);
        p.setStrokeWidth(3);
        c.drawRoundRect(-37, -19, 37, 19, 20, 20, p);
        p.setStyle(Paint.Style.FILL);
        c.drawRoundRect(-32, -14, 32, 14, 15, 15, p);
        return;
      }
      p.setStrokeWidth(2.5f);
      c.drawCircle(0, 0, 35, p);
      p.setStyle(Paint.Style.FILL);
      p.setColor(movie ? RED : INK);
      if (recording) c.drawRoundRect(-13, -13, 13, 13, 4, 4, p);
      else c.drawCircle(0, 0, 29, p);
    } else if (kind == LIGHT) {
      Path path = new Path();
      path.moveTo(2, -10);
      path.lineTo(-7, 2);
      path.lineTo(-1, 2);
      path.lineTo(-2, 10);
      path.lineTo(7, -2);
      path.lineTo(1, -2);
      path.close();
      c.drawPath(path, p);
      if (!isSelected()) c.drawLine(-9, -9, 9, 9, p);
    } else if (kind == MENU) {
      for (int y = -7; y <= 7; y += 7) c.drawLine(-9, y, y == 7 ? 1 : 9, y, p);
    } else if (kind == PALETTE) {
      c.drawCircle(0, -4, 6, p);
      c.drawCircle(4, 3, 6, p);
      c.drawCircle(-4, 3, 6, p);
    } else if (kind == OPEN) {
      c.drawRoundRect(-10, -9, 10, 9, 3, 3, p);
      c.drawCircle(4, -3, 1.5f, p);
      Path path = new Path();
      path.moveTo(-10, 5);
      path.lineTo(-4, -1);
      path.lineTo(1, 4);
      path.lineTo(5, 1);
      path.lineTo(10, 6);
      c.drawPath(path, p);
    } else if (kind == SWITCH) {
      for (int i = 0; i < 2; i++) {
        c.drawArc(-10, -9, 10, 9, 195, 135, false, p);
        c.drawLine(8.65f, -4.5f, 8.65f, -10, p);
        c.drawLine(8.65f, -4.5f, 3, -4.5f, p);
        c.rotate(180);
      }
    } else if (kind == TUNE) {
      for (int i = -1; i <= 1; i++) {
        int x = i == 0 ? 4 : -4;
        c.drawLine(-10, i * 7, x - 2.8f, i * 7, p);
        c.drawLine(x + 2.8f, i * 7, 10, i * 7, p);
        c.drawCircle(x, i * 7, 2.5f, p);
      }
    } else if (kind == GRID) {
      p.setStrokeWidth(1.2f);
      c.drawRoundRect(-9, -9, 9, 9, 2, 2, p);
      for (int i = -3; i <= 3; i += 6) {
        c.drawLine(-9, i, 9, i, p);
        c.drawLine(i, -9, i, 9, p);
      }
    } else if (kind == MARK) {
      p.setColor(LIME);
      p.setStrokeWidth(2.6f);
      for (int i = 0; i < 4; i++) {
        c.drawLine(-10, -10, -10, -5, p);
        c.drawLine(-10, -10, -5, -10, p);
        c.rotate(90);
      }
      p.setColor(INK);
      p.setStrokeWidth(2.2f);
      c.drawCircle(0, 0, 5.5f, p);
    }
  }
}
