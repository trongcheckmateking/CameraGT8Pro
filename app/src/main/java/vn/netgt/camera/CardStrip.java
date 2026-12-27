package vn.netgt.camera;

import android.view.*;
import android.widget.*;
import java.util.function.IntConsumer;

/** A single, always visible set of five styles. A drag advances one style. */
final class CardStrip extends LinearLayout {
  private final IntConsumer advance;
  private final int threshold;
  private float startX, startY;
  private boolean single;

  CardStrip(MainActivity a, IntConsumer advance) {
    super(a);
    this.advance = advance;
    threshold = a.dp(24);
    setGravity(Gravity.CENTER);
    setOrientation(HORIZONTAL);
    setPadding(a.dp(7), 0, a.dp(7), 0);
  }

  void add(TextView card) {
    MainActivity a = (MainActivity) getContext();
    LayoutParams params = a.lp(0, 66, 1);
    params.leftMargin = params.rightMargin = a.dp(2);
    addView(card, params);
  }

  private boolean swipe(MotionEvent e) {
    float dx = e.getX() - startX;
    return single && Math.abs(dx) > threshold && Math.abs(dx) > Math.abs(e.getY() - startY);
  }

  @Override
  public boolean onInterceptTouchEvent(MotionEvent e) {
    switch (e.getActionMasked()) {
      case MotionEvent.ACTION_DOWN:
        startX = e.getX();
        startY = e.getY();
        single = true;
        getParent().requestDisallowInterceptTouchEvent(true);
        return false;
      case MotionEvent.ACTION_POINTER_DOWN:
        single = false;
        break;
      case MotionEvent.ACTION_MOVE:
        return swipe(e);
    }
    return false;
  }

  @Override
  public boolean onTouchEvent(MotionEvent e) {
    if (e.getPointerCount() > 1) single = false;
    if (e.getActionMasked() == MotionEvent.ACTION_UP && swipe(e))
      advance.accept(e.getX() < startX ? 1 : -1);
    return true;
  }
}
