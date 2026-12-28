package vn.netgt.camera;

import android.media.MediaActionSound;
import android.os.Build;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/** One gesture owns each press. Bursts use the normal AF, JPEG and gallery path. */
final class ShutterActions implements View.OnTouchListener, Runnable {
  private final MainActivity a;
  private float x, y;
  private long until;
  private boolean armed, consumed;
  private int sequence;
  private MediaActionSound sound;
  private int sounded = -1;

  ShutterActions(MainActivity host) {
    a = host;
  }

  private boolean available() {
    return a.mode == MainActivity.PHOTO
        && a.ready
        && a.resumed
        && !a.highRes
        && a.vendor == null
        && a.delaySeconds() == 0
        && !a.layout.quick.open
        && !a.roll.viewer.shown()
        && a.prefs.getBoolean("holdBurst", false);
  }

  @Override
  public boolean onTouch(View v, MotionEvent e) {
    switch (e.getActionMasked()) {
      case MotionEvent.ACTION_DOWN:
        stop();
        armed = true;
        consumed = false;
        x = e.getRawX();
        y = e.getRawY();
        sequence = a.sequence;
        until = SystemClock.uptimeMillis() + 8000;
        v.setPressed(true);
        Motion.press(v, true);
        if (available() && !a.busy) a.ui.postDelayed(this, 380);
        break;
      case MotionEvent.ACTION_MOVE:
        if (!consumed
            && (Math.abs(e.getRawY() - y) > a.dp(16) || Math.abs(e.getRawX() - x) > a.dp(20)))
          a.ui.removeCallbacks(this);
        break;
      case MotionEvent.ACTION_UP:
        boolean tap = armed && !consumed;
        stop();
        if (tap) {
          if (e.getRawY() - y > a.dp(24) && !a.blocked())
            a.selectMode(a.mode == MainActivity.GR ? MainActivity.PHOTO : MainActivity.GR);
          else v.performClick();
        }
        break;
      case MotionEvent.ACTION_POINTER_DOWN:
      case MotionEvent.ACTION_CANCEL:
        stop();
        break;
    }
    return true;
  }

  @Override
  public void run() {
    if (!armed || sequence != a.sequence || !available() || SystemClock.uptimeMillis() >= until) {
      stop();
      return;
    }
    consumed = true;
    if (!a.busy && a.pendingJpegs < 2) {
      int ticket = a.captureIndex;
      a.shoot();
      if (!armed || a.captureIndex == ticket || sequence != a.sequence) {
        stop();
        return;
      }
      a.shutter.burst++;
      a.shutter.invalidate();
    }
    if (a.shutter.burst < 10) a.ui.postDelayed(this, 220);
  }

  void stop() {
    a.ui.removeCallbacks(this);
    if (!armed) return;
    armed = false;
    a.shutter.burst = 0;
    a.shutter.setPressed(false);
    a.shutter.invalidate();
    Motion.press(a.shutter, false);
  }

  static boolean required() {
    try {
      return Build.VERSION.SDK_INT >= 33 && MediaActionSound.mustPlayShutterSound();
    } catch (RuntimeException e) {
      return true;
    }
  }

  void prepareSound() {
    if (!a.resumed || !(a.prefs.getBoolean("clickSound", false) || required())) {
      releaseSound();
      return;
    }
    if (sound != null) return;
    try {
      sound = new MediaActionSound();
      sound.load(MediaActionSound.SHUTTER_CLICK);
    } catch (RuntimeException e) {
      releaseSound();
    }
  }

  void play(int ticket) {
    if (ticket == sounded || sound == null || !a.resumed) return;
    sounded = ticket;
    try {
      sound.play(MediaActionSound.SHUTTER_CLICK);
    } catch (RuntimeException ignored) {
      releaseSound();
    }
  }

  void releaseSound() {
    if (sound != null) sound.release();
    sound = null;
  }
}
