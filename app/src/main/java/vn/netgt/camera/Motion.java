package vn.netgt.camera;

import android.animation.ValueAnimator;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** Animate the controls only. Keep the camera surface and its geometry fixed. */
final class Motion {
  private static final DecelerateInterpolator EASE = new DecelerateInterpolator(1.4f);

  static void enter(View v, float x, float y) {
    v.animate().cancel();
    boolean animate = ValueAnimator.areAnimatorsEnabled();
    v.setTranslationX(animate ? x : 0);
    v.setTranslationY(animate ? y : 0);
    v.setAlpha(animate ? .45f : 1);
    if (animate)
      v.animate()
          .alpha(1)
          .translationX(0)
          .translationY(0)
          .setDuration(175)
          .setInterpolator(EASE)
          .start();
  }

  static void press(View v, boolean down) {
    v.animate().cancel();
    if (!ValueAnimator.areAnimatorsEnabled()) {
      v.setScaleX(1);
      v.setScaleY(1);
      return;
    }
    float size = down ? .9f : 1;
    v.animate()
        .scaleX(size)
        .scaleY(size)
        .setDuration(down ? 72 : 150)
        .setInterpolator(EASE)
        .start();
  }
}
