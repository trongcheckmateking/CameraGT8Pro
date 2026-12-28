package vn.netgt.camera;

/**
 * Short display-only interpolation between matched camera frames. A result can arrive before or
 * after its texture. Never pair different sensor timestamps.
 */
final class ZoomFrames {
  private static final int SIZE = 12;
  private static final float MAX = 1.065f;
  private final long[] stamps = new long[SIZE];
  private final float[] levels = new float[SIZE];
  private int cursor;
  private long displayed, matched, start, last, period;
  private float previous, from = 1, to = 1;
  private int pairs, blends;

  void reset() {
    java.util.Arrays.fill(stamps, 0);
    cursor = 0;
    displayed = matched = start = last = period = 0;
    previous = 0;
    from = to = 1;
  }

  boolean result(long stamp, float ratio, float sent, long now) {
    if (stamp <= 0 || stamp <= matched || !Float.isFinite(ratio) || ratio <= 0) return false;
    stamps[cursor] = stamp;
    levels[cursor] = ratio;
    cursor = (cursor + 1) % SIZE;
    return stamp == displayed && pair(stamp, ratio, sent, now);
  }

  boolean texture(long stamp, float sent, long now) {
    if (stamp <= displayed) return false;
    displayed = stamp;
    // Discard the previous transform as soon as a new, unknown image arrives.
    from = to = 1;
    for (int i = 0; i < SIZE; i++) if (stamps[i] == stamp) return pair(stamp, levels[i], sent, now);
    return false;
  }

  private boolean pair(long stamp, float actual, float sent, long now) {
    pairs++;
    long gap = (stamp - matched) / 1000000L;
    matched = stamp;
    float before = previous;
    previous = actual;
    from = to = 1;
    if (before <= 0 || gap < 8 || gap > 75 || now - last > 90 || !(sent > 0)) {
      last = now;
      return false;
    }
    start = last = now;
    period = Math.max(15, Math.min(48, gap));
    if (actual < before && sent <= actual) {
      // Reveal the new wider frame starting close to the prior field of view.
      from = Math.min(MAX, before / actual);
    } else if (actual > before && sent > actual) {
      // Never exceed either the last observed step or the submitted request.
      to = Math.min(MAX, Math.min(actual / before, sent / actual));
    }
    if (Math.abs(to - from) < .002f) {
      from = to = 1;
      return false;
    }
    blends++;
    return true;
  }

  float scale(long now) {
    if (from == to || period <= 0) return 1;
    long age = Math.max(0, now - start);
    if (age <= period) return from + (to - from) * age / period;
    // If the camera stalls or refuses a command, release all residual crop.
    return 1 + (to - 1) * Math.max(0f, 1 - (age - period) / 48f);
  }

  String summary() {
    return "matchedFrames=" + pairs + " | interpolatedFrames=" + blends;
  }
}
