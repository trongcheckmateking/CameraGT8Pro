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
      PALETTE = 10,
      BACK = 11,
      RESET = 12,
      SOFT = 13,
      FRAME = 14,
      LENS = 15,
      FORMAT = 16,
      HDR = 17,
      CLOCK = 18,
      STACK = 19,
      STAMP = 20,
      GEAR = 21,
      SUN = 22,
      SHARE = 23,
      INFO = 24,
      EXTERNAL = 25,
      PLAY = 26;
  static final int INK = 0xfff5f7f4, LIME = 0xffffb500, RED = 0xffff6059;
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final int kind;
  boolean movie, recording, gr, dark;
  int focusColor = LIME;
  float fx = -1, fy;
  boolean saving;
  int burst;
  int tilt = Integer.MIN_VALUE;

  void level(int degrees) {
    int next = degrees < 0 ? Integer.MIN_VALUE : ((degrees + 45) % 90) - 45;
    if (next != tilt) {
      tilt = next;
      invalidate();
    }
  }

  Bitmap thumb;
  long focusStarted;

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
    p.setShader(null);
    p.setStyle(Paint.Style.STROKE);
    p.setColor(dark || kind == MENU && isSelected() ? Color.BLACK : isSelected() ? LIME : INK);
    if (kind == GUIDES) {
      if (isSelected()) {
        p.setColor(0x77ffffff);
        p.setStrokeWidth(d * .65f);
        for (int i = 1; i <= 2; i++) {
          c.drawLine(w * i / 3, 0, w * i / 3, h, p);
          c.drawLine(0, h * i / 3, w, h * i / 3, p);
        }
      }
      if (fx < 0 && tilt != Integer.MIN_VALUE) {
        c.save();
        c.translate(w * .5f, h * .5f);
        p.setStrokeWidth(2 * d);
        p.setColor(0xccffffff);
        c.drawLine(-52 * d, 0, -30 * d, 0, p);
        c.drawLine(30 * d, 0, 52 * d, 0, p);
        c.rotate(-tilt);
        p.setColor(Math.abs(tilt) <= 1 ? LIME : 0xccffffff);
        c.drawLine(-24 * d, 0, 24 * d, 0, p);
        c.restore();
      }
      if (fx >= 0) {
        p.setColor(focusColor);
        p.setStrokeWidth(1.7f * d);
        float progress =
            android.animation.ValueAnimator.areAnimatorsEnabled()
                ? Math.min(1f, (android.os.SystemClock.uptimeMillis() - focusStarted) / 180f)
                : 1;
        c.drawCircle(fx, fy, (28 + 12 * (1 - progress) * (1 - progress)) * d, p);
        if (progress < 1) postInvalidateOnAnimation();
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
      p.setColor(0xff171717);
      p.setStrokeWidth(5);
      c.drawCircle(0, 0, 36, p);
      p.setStyle(Paint.Style.FILL);
      p.setColor(movie ? RED : 0xffe6e6e6);
      if (recording) c.drawRoundRect(-13, -13, 13, 13, 4, 4, p);
      else c.drawCircle(0, 0, 32, p);
      if (burst > 0) {
        p.setTextSize(22);
        p.setColor(Color.BLACK);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(String.valueOf(burst), 0, 8, p);
      }
    } else if (kind == SUN) {
      c.drawCircle(0, 0, 5.5f, p);
      for (int k = 0; k < 8; k++) {
        c.drawLine(0, 8, 0, 11, p);
        c.rotate(45);
      }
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
      p.setStyle(Paint.Style.FILL);
      for (int i = -1; i <= 1; i++)
        for (int j = -1; j <= 1; j += 2) c.drawCircle(i * 6, j * 3, 1.8f, p);
    } else if (kind == FORMAT) {
      c.drawRect(-9, -9, 9, 9, p);
    } else if (kind == HDR) {
      p.setStyle(Paint.Style.FILL);
      p.setTextSize(10);
      p.setTextAlign(Paint.Align.CENTER);
      c.drawText("HDR", 0, 4, p);
    } else if (kind == CLOCK) {
      c.drawCircle(0, 1, 9, p);
      c.drawLine(-2, -11, 2, -11, p);
      c.drawLine(0, 1, 0, -5, p);
    } else if (kind == STACK) {
      c.drawRect(-4, -10, 10, 4, p);
      for (int k = 7; k <= 10; k += 3) {
        c.drawLine(-k, -14 + k, -k, k, p);
        c.drawLine(-k, k, 14 - k, k, p);
      }
    } else if (kind == STAMP) {
      p.setStyle(Paint.Style.FILL);
      c.drawCircle(0, -5, 5, p);
      c.drawRect(-3, -3, 3, 5, p);
      c.drawRoundRect(-9, 3, 9, 7, 2, 2, p);
      c.drawRect(-8, 9, 8, 10, p);
    } else if (kind == GEAR) {
      c.drawCircle(0, 0, 4, p);
      c.drawCircle(0, 0, 8.5f, p);
      for (int k = 0; k < 8; k++) {
        c.drawLine(0, -9, 0, -11, p);
        c.rotate(45);
      }
    } else if (kind == SHARE) {
      c.drawCircle(-8, 0, 2.7f, p);
      c.drawCircle(7, -8, 2.7f, p);
      c.drawCircle(7, 8, 2.7f, p);
      c.drawLine(-5.5f, -1.5f, 4.5f, -6.6f, p);
      c.drawLine(-5.5f, 1.5f, 4.5f, 6.6f, p);
    } else if (kind == INFO) {
      c.drawCircle(0, 0, 10, p);
      c.drawLine(0, -1, 0, 5, p);
      p.setStyle(Paint.Style.FILL);
      c.drawCircle(0, -5, 1.2f, p);
    } else if (kind == EXTERNAL) {
      Path path = new Path();
      path.moveTo(-1, -9);
      path.lineTo(-9, -9);
      path.lineTo(-9, 9);
      path.lineTo(9, 9);
      path.lineTo(9, 1);
      c.drawPath(path, p);
      c.drawLine(-1, 1, 10, -10, p);
      c.drawLine(10, -10, 3, -10, p);
      c.drawLine(10, -10, 10, -3, p);
    } else if (kind == PLAY) {
      Path path = new Path();
      path.moveTo(-5, -9);
      path.lineTo(10, 0);
      path.lineTo(-5, 9);
      path.close();
      p.setStyle(Paint.Style.FILL);
      c.drawPath(path, p);
    } else if (kind == BACK) {
      c.drawLine(-9, 0, 9, 0, p);
      c.drawLine(-9, 0, -2, -7, p);
      c.drawLine(-9, 0, -2, 7, p);
    } else if (kind == RESET) {
      c.drawArc(-8, -8, 8, 8, 8, 302, false, p);
      c.drawLine(7, -10, 7, -4, p);
      c.drawLine(7, -4, 1, -4, p);
    } else if (kind == SOFT) {
      c.drawCircle(0, 0, 10, p);
      p.setStyle(Paint.Style.FILL);
      p.setColor(isSelected() ? 0xffffb531 : 0x669b9b9b);
      c.drawCircle(0, 0, 8, p);
    } else if (kind == LENS) {
      c.drawCircle(0, 0, 6, p);
      p.setStrokeWidth(1.2f);
      for (int i = 0; i < 20; i++) {
        c.drawLine(0, -9, 0, -10, p);
        c.rotate(18);
      }
    } else if (kind == FRAME) {
      c.drawRoundRect(-9, -9, 9, 9, 3, 3, p);
      c.drawLine(-9, 4, 9, 4, p);
      c.drawLine(-5, 6.5f, -2, 6.5f, p);
    } else if (kind == PALETTE) {
      p.setStrokeWidth(1.1f);
      p.setColor(0xffffb737);
      c.drawRoundRect(-9, -9, 9, 9, 2, 2, p);
      p.setStyle(Paint.Style.FILL);
      for (int x = -3; x <= 3; x++)
        for (int y = -3; y <= 3; y++) {
          p.setAlpha(35 + (x + 3) * 16 + (3 - y) * 13);
          c.drawRect(x * 2.25f - .75f, y * 2.25f - .75f, x * 2.25f + .75f, y * 2.25f + .75f, p);
        }
    } else if (kind == OPEN) {
      if (saving) {
        p.setColor(LIME);
        float start = android.os.SystemClock.uptimeMillis() * .36f % 360;
        c.drawArc(-20, -20, 20, 20, start, 110, false, p);
        if (android.animation.ValueAnimator.areAnimatorsEnabled()
            && isShown()
            && (!(getContext() instanceof MainActivity)
                || !((MainActivity) getContext()).roll.viewer.shown())) postInvalidateDelayed(32);
        p.setColor(INK);
      }
      if (thumb != null) {
        float size = Math.min(thumb.getWidth(), thumb.getHeight());
        int x = (int) ((thumb.getWidth() - size) / 2), y = (int) ((thumb.getHeight() - size) / 2);
        Path clip = new Path();
        clip.addRoundRect(-15, -15, 15, 15, 5, 5, Path.Direction.CW);
        c.clipPath(clip);
        p.setFilterBitmap(true);
        c.drawBitmap(
            thumb, new Rect(x, y, x + (int) size, y + (int) size), new RectF(-15, -15, 15, 15), p);
        return;
      }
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
      if (isSelected())
        p.setShader(
            new LinearGradient(
                -9,
                -9,
                9,
                9,
                new int[] {0xff57c0ff, 0xffff85ad, 0xffffc130},
                null,
                Shader.TileMode.CLAMP));
      p.setStrokeWidth(1.2f);
      c.drawRoundRect(-9, -9, 9, 9, 2, 2, p);
      for (int i = -3; i <= 3; i += 6) {
        c.drawLine(-9, i, 9, i, p);
        c.drawLine(i, -9, i, 9, p);
      }
      p.setStyle(Paint.Style.FILL);
      c.drawCircle(4.8f, 4.8f, 2.2f, p);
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
