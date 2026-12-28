package vn.netgt.camera;

import static vn.netgt.camera.Glyph.INK;
import static vn.netgt.camera.Glyph.LIME;

import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import java.util.ArrayList;

/** Persistent lens buttons and a continuous, logarithmic zoom dial. */
final class ZoomRail extends LinearLayout {
  final MainActivity a;
  final Dial dial;
  private final int slop;
  private float low, high, grMm, startX, startY, lastSteps, pending;
  private int widthDp, pointer = -1;
  private boolean tracking, moved, vertical, queued;
  private boolean scheduled;
  private final ArrayList<Float> stops = new ArrayList<>();
  private int selected = -2;
  private final Paint selector = new Paint(Paint.ANTI_ALIAS_FLAG);
  private long tickTime = -500;
  private boolean rolling;

  void switched(String lens, long elapsed) {
    if (!dial.isShown() || !allowed() || lens == null) return;
    dial.lensName = a.moduleLabel(lens);
    dial.switchAt = SystemClock.uptimeMillis();
    if (elapsed - tickTime >= 160 && a.prefs.getBoolean("lensTick", false)) {
      performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
      tickTime = elapsed;
    }
    dial.invalidate();
  }

  private float displayed() {
    float z = a.viewZoom();
    return android.animation.ValueAnimator.areAnimatorsEnabled()
        ? a.zoomFlow.dialRatio(z, SystemClock.uptimeMillis())
        : z;
  }

  // Draw a single moving highlight underneath the existing buttons. Each
  // button keeps its original hit target while the highlight travels.
  @Override
  protected void dispatchDraw(Canvas c) {
    if (!stops.isEmpty() && getChildCount() == stops.size()) {
      float z = displayed();
      int index = 0;
      while (index + 1 < stops.size() && z >= stops.get(index + 1)) index++;
      View v = getChildAt(index);
      float x = (v.getLeft() + v.getRight()) * .5f;
      if (index + 1 < stops.size() && z > stops.get(index)) {
        float t =
            (float)
                (Math.log(z / stops.get(index))
                    / Math.log(stops.get(index + 1) / stops.get(index)));
        x += t * (getChildAt(index + 1).getLeft() - v.getLeft());
      }
      if (!rolling && z == a.viewZoom() && selected >= 0) {
        View dest = getChildAt(selected);
        x = (dest.getLeft() + dest.getRight()) * .5f;
      }
      float hw = v.getWidth() * .5f, hh = v.getHeight() * .5f, cy = getHeight() * .5f;
      selector.setColor(0xa8101010);
      c.drawRoundRect(x - hw, cy - hh, x + hw, cy + hh, hh, hh, selector);
      if (z != a.viewZoom()) postInvalidateOnAnimation();
    }
    super.dispatchDraw(c);
  }

  private final Runnable hide = () -> hideDial();
  private final Runnable hold =
      () -> {
        if (pointer != -1 && allowed()) {
          tracking = true;
          reveal();
        }
      };
  private final Runnable apply = this::advance;

  ZoomRail(MainActivity host) {
    super(host);
    a = host;
    setGravity(Gravity.CENTER);
    int p = a.dp(3);
    setPadding(p, p, p, p);
    slop = ViewConfiguration.get(a).getScaledTouchSlop();
    dial = new Dial();
    dial.setVisibility(GONE);
  }

  private boolean allowed() {
    return a.ready
        && !a.busy
        && a.vendor == null
        && !(a.recording && a.lockZoom)
        && a.zoomRange.getUpper() > a.zoomRange.getLower();
  }

  void sync() {
    if (a.cc == null || a.vendor != null || a.zoomRange.getUpper() <= a.zoomRange.getLower()) {
      cancel();
      setVisibility(GONE);
      return;
    }
    float mm = a.mode == MainActivity.GR ? a.equivalent() : 0;
    if (mm <= 0 || !a.zoomRange.contains(28f / mm) || !a.zoomRange.contains(40f / mm)) mm = 0;
    int width = getResources().getConfiguration().screenWidthDp;
    if (width != widthDp || low != a.zoomRange.getLower() || high != a.zoomMax() || grMm != mm) {
      cancel();
      widthDp = width;
      low = a.zoomRange.getLower();
      high = a.zoomMax();
      grMm = mm;
      build();
    }
    if (!allowed() || a.layout.quick.open) cancel();
    setVisibility(a.layout.quick.open ? INVISIBLE : VISIBLE);
    dial.setContentDescription(
        high >= 120 && a.mode == MainActivity.PHOTO
            ? "Zoom ảnh đến 120× · Có các mốc 1, 20, 60 và 120×"
            : "Kéo theo cung để đổi mức zoom");
    update(a.viewZoom());
  }

  private void build() {
    removeAllViews();
    selected = -2;
    stops.clear();
    if (grMm > 0) {
      stops.add(28f / grMm);
      stops.add(40f / grMm);
    } else {
      if (low < .98f) stops.add(Math.max(low, .6f));
      for (float f : new float[] {1, 2, 3, 6}) if (a.zoomRange.contains(f)) stops.add(f);
      if (stops.isEmpty()) stops.add(low);
    }
    int cell = Math.max(28, Math.min(grMm > 0 ? 78 : 45, (widthDp - 130) / stops.size()));
    for (int i = 0; i < stops.size(); i++) {
      final float z = stops.get(i);
      final int focal = i == 0 ? 28 : 40;
      TextView t = a.label("", cell < 42 ? 10 : 12, INK);
      t.setSingleLine();
      t.setMaxLines(1);
      t.setTextSize(
          android.util.TypedValue.COMPLEX_UNIT_PX,
          Math.min(t.getTextSize(), cell < 42 ? a.dp(10) : a.dp(12)));
      t.setOnClickListener(
          v -> {
            if (!allowed()) {
              if (a.recording && a.lockZoom) a.say("Đang khóa zoom khi quay");
              return;
            }
            if (grMm > 0) a.grTap(focal, SystemClock.uptimeMillis());
            else glide(z);
            if (allowed()) {
              reveal();
              later(high >= 120 && a.mode == MainActivity.PHOTO ? 2400 : 850);
            }
          });
      t.setOnLongClickListener(
          v -> {
            openDial();
            return true;
          });
      addView(t, a.lp(cell, 40, 0));
    }
  }

  void update(float z) {
    if (getChildCount() == 0) return;
    // A canvas redraw is enough during a gesture. Do not relayout text each frame.
    boolean moving = queued && dial.isShown();
    invalidate();
    dial.invalidate();
    int active = 0;
    double closest = Double.MAX_VALUE;
    for (int i = 0; i < stops.size(); i++) {
      double d = Math.abs(Math.log(z / stops.get(i)));
      if (d < closest) {
        closest = d;
        active = i;
      }
    }
    if (grMm > 0 && Math.abs(z * grMm - 35) < .5f) active = 0;
    if (moving && rolling && selected == active) return;
    rolling = moving;
    for (int i = 0; i < getChildCount(); i++) {
      boolean picked = i == active;
      if (!picked && selected != -2 && selected != i) continue;
      TextView item = (TextView) getChildAt(i);
      if (selected != active) {
        item.setTextColor(picked ? LIME : INK);
      }
      float f = picked && !moving ? z : stops.get(i);
      String text =
          grMm > 0
              ? "≈" + Math.round(f * grMm) + " mm"
              : f >= 20 ? Math.round(f) + "×" : a.ratio(f);
      if (!picked && grMm == 0) text = text.replace("×", "");
      if (!text.contentEquals(item.getText())) item.setText(text);
      if (picked && grMm == 0 && Math.abs(z - stops.get(i)) > .005f)
        item.setContentDescription(text + " · Chạm về " + a.ratio(stops.get(i)));
      else item.setContentDescription(text);
    }
    selected = active;
    dial.invalidate();
  }

  private void hideDial() {
    dial.setVisibility(GONE);
  }

  private void later(long delay) {
    removeCallbacks(hide);
    postDelayed(hide, delay);
  }

  private void reveal() {
    removeCallbacks(hide);
    if (a.layout.quick.open) return;
    if (dial.getVisibility() != VISIBLE) {
      dial.setVisibility(VISIBLE);
      Motion.enter(dial, 0, a.dp(12));
    }
  }

  void openDial() {
    if (!allowed()) {
      a.say("Zoom chưa khả dụng trong chế độ này");
      return;
    }
    reveal();
    later(4200);
  }

  float target() {
    return queued ? pending : a.viewZoom();
  }

  boolean moving() {
    return queued;
  }

  void glide(float z) {
    if (!allowed() || !Float.isFinite(z)) return;
    if (a.session == null || !android.animation.ValueAnimator.areAnimatorsEnabled()) {
      cancel();
      a.setZoom(z);
    } else input(z);
  }

  // Reversing a fast drag takes control at the last sent ratio. Otherwise
  // the camera could keep zooming in while the user's finger moves out.
  void scaleBy(float factor) {
    if (!allowed() || !Float.isFinite(factor) || factor <= 0 || factor == 1f) return;
    float base = target();
    if ((base - a.viewZoom()) * (factor - 1f) < 0) base = a.viewZoom();
    input(base * factor);
  }

  void input(float z) {
    if (!allowed() || !Float.isFinite(z)) return;
    reveal();
    pending = Math.max(a.zoomRange.getLower(), Math.min(z, a.zoomMax()));
    queued = true;
    dial.invalidate();
    schedule();
  }

  private void schedule() {
    if (!scheduled) {
      scheduled = true;
      postOnAnimation(apply);
    }
  }

  private void advance() {
    scheduled = false;
    if (!queued) return;
    if (!allowed()) {
      cancel();
      return;
    }
    // Gesture pacing is a camera constraint even when window animations are off.
    if (a.session == null) {
      flush();
      return;
    }
    step(SystemClock.uptimeMillis());
    if (queued) schedule();
  }

  void step(long now) {
    if (queued && allowed() && a.zoomFlow.ready(now)) {
      float next = a.zoomFlow.next(a.viewZoom(), pending, now);
      if (next == pending) queued = false;
      if (!queued && Math.abs(a.viewZoom() - next) < .0001f) update(a.viewZoom());
      a.setZoom(next);
    }
  }

  void flush() {
    a.zoomPreview.stop();
    removeCallbacks(apply);
    scheduled = false;
    a.zoomFlow.resetMotion();
    if (!queued) return;
    queued = false;
    if (allowed()) a.setZoom(pending);
    update(a.viewZoom());
  }

  void finish() {
    removeCallbacks(hold);
    pointer = -1;
    tracking = false;
    if (a.session == null) flush();
    later(1400);
  }

  void cancel() {
    a.zoomPreview.stop();
    removeCallbacks(hold);
    removeCallbacks(apply);
    removeCallbacks(hide);
    pointer = -1;
    boolean repaint = queued;
    tracking = moved = queued = scheduled = false;
    a.zoomFlow.resetMotion();
    dial.lensName = null;
    dial.switchAt = -1000;
    hideDial();
    if (repaint) update(a.viewZoom());
  }

  @Override
  protected void onDetachedFromWindow() {
    cancel();
    super.onDetachedFromWindow();
  }

  @Override
  public boolean dispatchTouchEvent(MotionEvent e) {
    // Keep child buttons accessible to TalkBack. A drag never also selects a preset.
    if (!allowed()) return super.dispatchTouchEvent(e);
    return gesture(e, false);
  }

  private boolean gesture(MotionEvent e, boolean arc) {
    int action = e.getActionMasked();
    if (action == MotionEvent.ACTION_DOWN) {
      if (!allowed()) return false;
      removeCallbacks(hide);
      pointer = e.getPointerId(0);
      startX = e.getX();
      startY = e.getY();
      lastSteps = 0;
      tracking = false;
      moved = vertical = false;
      if (!arc) postDelayed(hold, 310);
      return true;
    }
    if (action == MotionEvent.ACTION_CANCEL
        || action == MotionEvent.ACTION_POINTER_DOWN
        || e.findPointerIndex(pointer) < 0
        || !allowed()) {
      cancel();
      return true;
    }
    float dx = e.getX() - startX, dy = e.getY() - startY;
    if (action == MotionEvent.ACTION_MOVE || action == MotionEvent.ACTION_UP) {
      if (!moved && Math.hypot(dx, dy) > slop) {
        moved = true;
        tracking = true;
        vertical = !arc && Math.abs(dy) > Math.abs(dx);
        removeCallbacks(hold);
        a.lastGrTap = -1000;
      }
      if (moved) {
        float steps = (vertical ? -dy : dx) / a.dp(94);
        if (arc) steps = dial.turn(e.getX(), e.getY()) - dial.turn(startX, startY);
        scaleBy((float) Math.pow(2, steps - lastSteps));
        lastSteps = steps;
      }
      if (action == MotionEvent.ACTION_UP) {
        boolean click = !tracking && !arc;
        finish();
        if (arc && !tracking && !moved) dial.jump(startX, startY);
        if (click)
          for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            if (startX >= v.getLeft() && startX < v.getRight()) {
              v.performClick();
              break;
            }
          }
      }
    }
    return true;
  }

  final class Dial extends View {
    final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    final float density = getResources().getDisplayMetrics().density;
    final float[] labels = {.5f, .6f, 1, 2, 3, 4, 6, 10, 15, 20, 30, 60, 100};
    final RectF badge = new RectF();
    String lensName;
    long switchAt = -1000;

    Dial() {
      super(a);
      setContentDescription("Kéo theo cung để đổi mức zoom");
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
      return gesture(e, true);
    }

    final int[] shortcuts = {1, 20, 60, 120};

    float xFor(int index) {
      float center = getWidth() * .5f;
      float cell = (center - 48 * density) / 2;
      return index < 2 ? cell * (index + .5f) : getWidth() - cell * (3.5f - index);
    }

    void jump(float x, float y) {
      if (high < 120 || a.mode != MainActivity.PHOTO || y > 42 * density) return;
      for (int i = 0; i < shortcuts.length; i++) {
        if (Math.abs(x - xFor(i))
            <= Math.min(32 * density, (getWidth() * .5f - 48 * density) / 4)) {
          glide(shortcuts[i]);
          later(2300);
          return;
        }
      }
    }

    float radius() {
      return getWidth() * .72f;
    }

    float centerY() {
      return radius() + 49 * density;
    }

    float turn(float x, float y) {
      return (float) (Math.atan2(x - getWidth() * .5f, centerY() - y) * radius() / (94 * density));
    }

    @Override
    protected void onDraw(Canvas c) {
      float z = displayed(), d = density, r = radius(), cx = getWidth() / 2f, cy = centerY();
      pen.setColor(0xdd101113);
      pen.setStyle(Paint.Style.FILL);
      c.drawCircle(cx, cy, r, pen);
      pen.setColor(0xeb111214);
      badge.set(cx - 44 * d, 3 * d, cx + 44 * d, 38 * d);
      c.drawRoundRect(badge, 19 * d, 19 * d, pen);
      pen.setTextAlign(Paint.Align.CENTER);
      pen.setTextSize(18 * d);
      pen.setColor(LIME);
      pen.setTypeface(Typeface.DEFAULT_BOLD);
      c.drawText(grMm > 0 ? "≈" + Math.round(z * grMm) + " mm" : a.ratio(z), cx, 27 * d, pen);
      if (high >= 120 && a.mode == MainActivity.PHOTO) {
        pen.setTextSize(12 * d);
        for (int i = 0; i < shortcuts.length; i++) {
          float x = xFor(i);
          float half = Math.min(26 * d, (cx - 48 * d) / 4 - 2 * d);
          badge.set(x - half, 5 * d, x + half, 37 * d);
          pen.setColor(0xd91e1e21);
          c.drawRoundRect(badge, 16 * d, 16 * d, pen);
          pen.setColor(Math.abs(z - shortcuts[i]) < .02f ? LIME : INK);
          c.drawText(shortcuts[i] + "×", x, 25 * d, pen);
        }
      }
      if (a.cropFactor > 1 || lensName != null) {
        pen.setTypeface(Typeface.DEFAULT);
        pen.setTextSize(12 * d);
        long age = SystemClock.uptimeMillis() - switchAt;
        float pulse =
            age >= 0 && age < 280 && android.animation.ValueAnimator.areAnimatorsEnabled()
                ? 1 - age / 280f
                : 0;
        pen.setColor(pulse > 0 ? LIME : 0xffdedede);
        if (pulse > 0) postInvalidateOnAnimation();
        c.drawText(
            a.cropFactor > 1 ? "Zoom số · Cắt từ " + a.ratio(a.zoom) : lensName,
            cx,
            (110 + 4 * pulse * pulse) * d,
            pen);
      }
      pen.setStrokeCap(Paint.Cap.ROUND);
      pen.setStrokeWidth(d);
      if (z != a.viewZoom()) postInvalidateOnAnimation();
      double step = 94 * d / r / Math.log(2);
      double tickAngle = 94 * d / (12 * r);
      double centerTick = Math.log(z) * 12 / Math.log(2);
      int first =
          (int) Math.ceil(Math.max(Math.log(low) * 12 / Math.log(2), centerTick - .89 / tickAngle));
      int endTick =
          (int)
              Math.floor(Math.min(Math.log(high) * 12 / Math.log(2), centerTick + .89 / tickAngle));
      for (int k = first; k <= endTick; k++) {
        double angle = (k - centerTick) * tickAngle;
        float sin = (float) Math.sin(angle), cos = (float) Math.cos(angle);
        float end = r - (k % 6 == 0 ? 17 : 11) * d;
        pen.setColor(k % 6 == 0 ? 0xffefefef : 0xff858588);
        c.drawLine(
            cx + sin * (r - 4 * d), cy - cos * (r - 4 * d), cx + sin * end, cy - cos * end, pen);
      }
      pen.setTypeface(Typeface.DEFAULT);
      pen.setTextSize(12 * d);
      float last = -99 * d;
      for (int k = -1; k <= labels.length; k++) {
        float f = k < 0 ? low : k == labels.length ? high : labels[k];
        if (k >= 0 && k < labels.length && (f <= low || f >= high)) continue;
        double angle = Math.log(f / z) * step;
        if (Math.abs(angle) > .82) continue;
        float x = cx + (r - 31 * d) * (float) Math.sin(angle);
        if (x - last < 30 * d && f != high) continue;
        if (f < high && f > high * .8f) continue;
        pen.setColor(0xfffafafa);
        c.drawText(
            a.ratio(f).replace("×", ""),
            x,
            cy - (r - 31 * d) * (float) Math.cos(angle) + 4 * d,
            pen);
        last = x;
      }
      pen.setColor(LIME);
      pen.setStrokeWidth(2.5f * d);
      c.drawLine(cx, cy - r - 4 * d, cx, cy - r + 18 * d, pen);
    }
  }
}
