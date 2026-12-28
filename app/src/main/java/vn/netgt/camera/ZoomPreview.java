package vn.netgt.camera;

import android.animation.ValueAnimator;
import android.os.SystemClock;

/** Uses Android view transforms, never reads pixels back or changes the saved JPEG. */
final class ZoomPreview implements Runnable {
  final ZoomFrames frames = new ZoomFrames();
  private final MainActivity a;
  private boolean posted;
  private long until;
  private float applied = 1;

  ZoomPreview(MainActivity host) {
    a = host;
  }

  void submitted() {
    if (a.cropFactor == 1
        && !a.recording
        && a.vendor == null
        && a.mode != MainActivity.VIDEO
        && a.mode != MainActivity.XPAN
        && a.prefs.getBoolean("smoothPreview", true)
        && ValueAnimator.areAnimatorsEnabled()) {
      long now = SystemClock.uptimeMillis();
      if (now > until) frames.reset();
      until = now + 180;
    } else stop();
  }

  private boolean live(long now) {
    if (until == 0) return false;
    if (now <= until
        && a.resumed
        && a.ready
        && !a.busy
        && !a.roll.viewer.shown()
        && a.point == null
        && a.cropFactor == 1) return true;
    stop();
    return false;
  }

  void result(Long stamp, Float ratio) {
    long now = SystemClock.uptimeMillis();
    if (live(now) && stamp != null && ratio != null && frames.result(stamp, ratio, a.zoom, now))
      draw(now);
  }

  void texture(long stamp) {
    long now = SystemClock.uptimeMillis();
    if (!live(now)) return;
    frames.texture(stamp, a.zoom, now);
    draw(now);
  }

  private void scale(float value) {
    if (applied == value) return;
    applied = value;
    a.texture.setScaleX(value);
    a.texture.setScaleY(value);
  }

  private void draw(long now) {
    scale(frames.scale(now));
    if (!posted && (applied != 1 || frames.scale(now + 1) != 1)) {
      posted = true;
      a.texture.postOnAnimation(this);
    }
  }

  @Override
  public void run() {
    posted = false;
    long now = SystemClock.uptimeMillis();
    if (live(now)) draw(now);
  }

  void stop() {
    if (posted) a.texture.removeCallbacks(this);
    posted = false;
    until = 0;
    scale(1);
    frames.reset();
  }
}
