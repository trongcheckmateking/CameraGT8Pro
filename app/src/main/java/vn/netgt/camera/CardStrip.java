package vn.netgt.camera;

import android.view.*;
import android.widget.*;
import java.util.function.IntConsumer;

/** The card under the center line wins when touch or inertial scrolling stops. */
final class CardStrip extends HorizontalScrollView {
  final LinearLayout row;
  final int pitch, count;
  final boolean compact;
  final IntConsumer selected;
  boolean touching, settling;
  int current;

  CardStrip(MainActivity a, int count, boolean compact, IntConsumer selected) {
    super(a);
    this.count = count;
    this.selected = selected;
    this.compact = compact;
    pitch = a.dp(compact ? 72 : 100);
    row = a.line(false);
    setHorizontalScrollBarEnabled(false);
    setOverScrollMode(OVER_SCROLL_NEVER);
    addView(row);
  }

  void add(TextView label) {
    MainActivity a = (MainActivity) getContext();
    LinearLayout.LayoutParams lp = compact ? a.lp(66, 72, 0) : a.lp(92, 96, 0);
    lp.leftMargin = (pitch - lp.width) / 2;
    lp.rightMargin = pitch - lp.width - lp.leftMargin;
    row.addView(label, lp);
  }

  @Override
  protected void onMeasure(int w, int h) {
    int margin = Math.max(0, (MeasureSpec.getSize(w) - pitch) / 2);
    if (row.getPaddingLeft() != margin) row.setPadding(margin, 0, margin, 0);
    super.onMeasure(w, h);
  }

  @Override
  protected void onLayout(boolean changed, int l, int t, int r, int b) {
    super.onLayout(changed, l, t, r, b);
    if (changed && !touching && !settling) scrollTo(current * pitch, 0);
  }

  void center(int n, boolean animate) {
    removeCallbacks(snap);
    settling = false;
    current = Math.max(0, Math.min(count - 1, n));
    if (animate) smoothScrollTo(current * pitch, 0);
    else scrollTo(current * pitch, 0);
  }

  final Runnable snap = this::finishScroll;

  void finishScroll() {
    if (!touching && settling) {
      int n = Math.max(0, Math.min(count - 1, Math.round((float) getScrollX() / pitch)));
      center(n, true);
      selected.accept(n);
    }
  }

  @Override
  public boolean onTouchEvent(MotionEvent e) {
    boolean consumed = super.onTouchEvent(e);
    int action = e.getActionMasked();
    if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
      touching = true;
      removeCallbacks(snap);
    } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
      touching = false;
      settling = true;
      removeCallbacks(snap);
      postDelayed(snap, 85);
    }
    return consumed;
  }

  @Override
  protected void onScrollChanged(int x, int y, int oldX, int oldY) {
    super.onScrollChanged(x, y, oldX, oldY);
    if (settling && !touching) {
      removeCallbacks(snap);
      postDelayed(snap, 85);
    }
  }

  @Override
  public void fling(int velocity) {
    super.fling(Math.max(-pitch * 12, Math.min(pitch * 12, velocity)));
  }

  @Override
  protected void onDetachedFromWindow() {
    removeCallbacks(snap);
    super.onDetachedFromWindow();
  }
}
