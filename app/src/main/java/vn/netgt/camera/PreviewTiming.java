package vn.netgt.camera;

/** Arrival times of live TextureView updates only, not sensor FPS or display refresh. */
final class PreviewTiming {
  private long previous = -1, sum, longest;
  private int intervals, stalls;

  void breakStream() {
    previous = -1;
  }

  void frame(long now) {
    long delta = now - previous;
    if (previous >= 0 && delta > 0) {
      sum += delta;
      intervals++;
      longest = Math.max(delta, longest);
      if (delta >= 100) stalls++;
    }
    previous = now;
  }

  String summary() {
    return "intervals="
        + intervals
        + " | meanMs="
        + (intervals == 0 ? 0 : sum / intervals)
        + " | maxMs="
        + longest
        + " | gapsAtLeast100ms="
        + stalls;
  }
}
