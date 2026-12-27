package vn.netgt.camera;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import vn.netgt.camera.CameraRoll.Item;

/** Three-page canvas. Gestures only transform displayed pixels, never camera surfaces or files. */
final class PhotoPager extends View {
  final PhotoViewer viewer;
  private final GestureDetector taps;
  private final ScaleGestureDetector pinch;
  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
  private final RectF rect = new RectF();
  private final int slop;
  private final float density;
  float open, anchorX, anchorY, zoom = 1;
  private float panX, panY, drag, down, dx, dy, baseX, baseY;
  private int axis;
  private boolean multiple, doubled;
  private VelocityTracker velocity;
  private ValueAnimator motion, fade;
  private Bitmap displayed, previous;
  private float mix = 1;

  PhotoPager(PhotoViewer viewer) {
    super(viewer.a);
    this.viewer = viewer;
    density = getResources().getDisplayMetrics().density;
    slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
    setClickable(true);
    taps =
        new GestureDetector(
            getContext(),
            new GestureDetector.SimpleOnGestureListener() {
              @Override
              public boolean onDown(MotionEvent e) {
                return true;
              }

              @Override
              public boolean onSingleTapConfirmed(MotionEvent e) {
                if (viewer.shown()) performClick();
                return true;
              }

              @Override
              public boolean onDoubleTap(MotionEvent e) {
                doubled = true;
                zoomAt(zoom > 1.01f ? 1 : 2.5f, e.getX(), e.getY());
                return true;
              }
            });
    pinch =
        new ScaleGestureDetector(
            getContext(),
            new ScaleGestureDetector.SimpleOnScaleGestureListener() {
              @Override
              public boolean onScale(ScaleGestureDetector detector) {
                if (displayed != null) {
                  float proposed = zoom * detector.getScaleFactor();
                  if (Float.isFinite(proposed))
                    setZoom(
                        Math.max(1, Math.min(5, proposed)),
                        detector.getFocusX(),
                        detector.getFocusY());
                }
                return true;
              }
            });
    pinch.setQuickScaleEnabled(false);
  }

  @Override
  public boolean performClick() {
    super.performClick();
    viewer.toggleChrome();
    return true;
  }

  void stopMotion() {
    if (motion != null) motion.cancel();
    if (fade != null) fade.cancel();
    previous = null;
    mix = 1;
  }

  void reset() {
    stopMotion();
    if (velocity != null) {
      velocity.recycle();
      velocity = null;
    }
    displayed = viewer.current == null ? null : viewer.current.image();
    zoom = 1;
    panX = panY = drag = down = 0;
    axis = 0;
    invalidate();
  }

  void replace(Bitmap next) {
    if (displayed == next) return;
    if (fade != null) fade.cancel();
    previous = displayed;
    displayed = next;
    if (next == null || !ValueAnimator.areAnimatorsEnabled()) {
      mix = 1;
      previous = null;
      invalidate();
      return;
    }
    mix = 0;
    fade = ValueAnimator.ofFloat(0, 1);
    fade.setDuration(140);
    fade.addUpdateListener(
        v -> {
          mix = (float) v.getAnimatedValue();
          if (mix >= 1) previous = null;
          invalidate();
        });
    fade.start();
  }

  private float fit(Bitmap b) {
    return Math.min((float) getWidth() / b.getWidth(), (float) getHeight() / b.getHeight());
  }

  private void drawImage(
      Canvas c, Bitmap image, float centerX, float centerY, float scale, float alpha) {
    if (image == null || alpha <= 0) return;
    float r = fit(image) * scale * .5f;
    float w = r * image.getWidth(), h = r * image.getHeight();
    rect.set(centerX - w, centerY - h, centerX + w, centerY + h);
    paint.setAlpha(Math.round(255 * alpha));
    c.drawBitmap(image, null, rect, paint);
  }

  @Override
  protected void onDraw(Canvas canvas) {
    float w = getWidth(), h = getHeight();
    if (w <= 0 || h <= 0) return;
    float f = Math.min(1, down / h);
    canvas.drawARGB(Math.round(255 * open * (1 - .9f * f)), 0, 0, 0);
    float centerX = anchorX + (w * .5f + panX + drag - anchorX) * open;
    float centerY = anchorY + (h * .5f + panY + down - anchorY) * open;
    float scale = (.09f + .91f * open) * zoom * (1 - .42f * f);
    if (drag != 0) {
      Item next = viewer.neighbor(drag > 0 ? -1 : 1);
      if (next != null)
        drawImage(
            canvas, next.image(), centerX + (drag > 0 ? -1 : 1) * span(), centerY, scale, open);
    }
    if (previous != null) {
      // Keep the old pixels fully opaque under the new image during the
      // dissolve. Fade uncovered borders when the final print changes shape.
      boolean sameShape =
          Math.abs(
                  (float) previous.getWidth() / previous.getHeight()
                      - (float) displayed.getWidth() / displayed.getHeight())
              < .01f;
      drawImage(canvas, previous, centerX, centerY, scale, open * (sameShape ? 1 : 1 - mix * mix));
    }
    drawImage(canvas, displayed, centerX, centerY, scale, open * mix);
  }

  private float span() {
    return getWidth() + 14 * density;
  }

  private void setZoom(float value, float x, float y) {
    float scale = value / zoom;
    panX = panX * scale + (x - getWidth() * .5f) * (1 - scale);
    panY = panY * scale + (y - getHeight() * .5f) * (1 - scale);
    zoom = value;
    clamp();
    invalidate();
  }

  private void clamp() {
    if (displayed == null) return;
    float fit = fit(displayed) * zoom;
    float x = Math.max(0, (displayed.getWidth() * fit - getWidth()) * .5f);
    float y = Math.max(0, (displayed.getHeight() * fit - getHeight()) * .5f);
    panX = Math.max(-x, Math.min(x, panX));
    panY = Math.max(-y, Math.min(y, panY));
  }

  private interface Frame {
    void tick(float t);
  }

  private void animateTo(int ms, Frame step) {
    if (motion != null) motion.cancel();
    if (!ValueAnimator.areAnimatorsEnabled()) {
      step.tick(1);
      return;
    }
    motion = ValueAnimator.ofFloat(0, 1);
    motion.setDuration(ms);
    motion.setInterpolator(new DecelerateInterpolator(1.6f));
    motion.addUpdateListener(v -> step.tick((float) v.getAnimatedValue()));
    motion.start();
  }

  void zoomAt(float value, float x, float y) {
    if (displayed == null) return;
    float before = zoom;
    animateTo(200, t -> setZoom(before + (value - before) * t, x, y));
  }

  private void settle(float speedX, float speedY, boolean cancel) {
    if (!cancel
        && axis == 2
        && (down > getHeight() * .17f || down > slop && speedY > 900 * density)) {
      viewer.dismiss();
      return;
    }
    boolean change =
        !cancel
            && axis == 1
            && (Math.abs(drag) > getWidth() * .22f
                || Math.abs(drag) > slop && Math.abs(speedX) > 550 * density && speedX * drag > 0);
    Item next = change ? viewer.neighbor(drag > 0 ? -1 : 1) : null;
    float start = drag, dyStart = down, target = next == null ? 0 : Math.copySign(span(), drag);
    animateTo(
        next == null ? 165 : 220,
        t -> {
          drag = start + (target - start) * t;
          down = dyStart * (1 - t);
          if (dyStart > 0) viewer.bars(1 - Math.min(.9f, down / getHeight() * 2));
          invalidate();
          if (t >= 1 && next != null) viewer.select(next);
        });
  }

  @Override
  public boolean onTouchEvent(MotionEvent e) {
    int action = e.getActionMasked();
    if (action == MotionEvent.ACTION_DOWN) {
      if (motion != null) motion.cancel();
      if (velocity != null) velocity.recycle();
      velocity = VelocityTracker.obtain();
      dx = e.getX() - drag;
      dy = e.getY() - down;
      baseX = panX;
      baseY = panY;
      axis = 0;
      multiple = doubled = false;
    }
    if (velocity != null) velocity.addMovement(e);
    if (e.getPointerCount() > 1) {
      multiple = true;
      drag = down = 0;
      viewer.bars(1);
    }
    pinch.onTouchEvent(e);
    taps.onTouchEvent(e);
    if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_UP) {
      float vx = 0, vy = 0;
      if (velocity != null) {
        velocity.computeCurrentVelocity(1000);
        vx = velocity.getXVelocity();
        vy = velocity.getYVelocity();
        velocity.recycle();
        velocity = null;
      }
      if (!doubled && (drag != 0 || down != 0)) settle(vx, vy, action == MotionEvent.ACTION_CANCEL);
      return true;
    }
    if (action != MotionEvent.ACTION_MOVE || multiple || doubled) return true;
    float x = e.getX() - dx, y = e.getY() - dy;
    if (zoom > 1.01f) {
      panX = baseX + x;
      panY = baseY + y;
      clamp();
    } else {
      if (axis == 0 && Math.hypot(x, y) > slop) axis = Math.abs(x) > Math.abs(y) ? 1 : 2;
      if (axis == 1) drag = viewer.neighbor(x > 0 ? -1 : 1) == null ? x * .18f : x;
      if (axis == 2) {
        down = Math.max(0, y);
        viewer.bars(1 - Math.min(.9f, down / getHeight() * 2));
      }
    }
    invalidate();
    return true;
  }
}
