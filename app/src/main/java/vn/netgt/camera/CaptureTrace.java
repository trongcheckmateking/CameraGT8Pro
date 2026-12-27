package vn.netgt.camera;

import java.util.*;

/** Small, in-memory Camera2 diagnostics. All updates and snapshots run on the UI thread. */
final class CaptureTrace {
  static final int LIMIT = 16;

  static final class Event {
    final long at;
    final Map<String, Object> data = new LinkedHashMap<>();

    Event(long at) {
      this.at = at;
    }

    void time(String name, long now) {
      data.put(name, now - at);
    }

    void value(String key, Object v) {
      if (v instanceof Float && !Float.isFinite((Float) v)) return;
      if (v != null) data.put(key, v);
    }
  }

  private final LinkedHashMap<Integer, Event> shots = new LinkedHashMap<>();
  private final ArrayList<Event> taps = new ArrayList<>();
  private Event tap;
  private int tapNumber;

  void focus(long now, String id, FocusPolicy.Profile profile, boolean trigger) {
    endFocus(now, "replaced");
    tap = new Event(now);
    tap.value("tapId", ++tapNumber);
    tap.value("physicalId", id);
    tap.value("profile", profile.lens.name());
    tap.value("initialLensPosition", profile.band.name());
    tap.value("dim", profile.dim);
    tap.value("action", trigger ? "af" : "meter");
    tap.value("budgetMs", trigger ? profile.budgetMs() : 0);
    if (taps.size() == LIMIT) taps.remove(0);
    taps.add(tap);
  }

  void linkTap(int ticket) {
    if (tapNumber > 0) note(ticket, "tapId", tapNumber);
  }

  void retried(long now) {
    if (tap != null) tap.time("retryMs", now);
  }

  void endFocus(long now, String reason) {
    if (tap == null) return;
    tap.time("endMs", now);
    tap.value("outcome", reason);
    tap = null;
  }

  void begin(int ticket, long now, String mode, float zoom, int timer) {
    Event e = new Event(now);
    e.value("mode", mode);
    e.value("zoom", zoom);
    e.value("timerSeconds", timer);
    shots.put(ticket, e);
    if (shots.size() > LIMIT) shots.remove(shots.keySet().iterator().next());
  }

  void phase(int ticket, String key, long now) {
    Event e = shots.get(ticket);
    if (e != null) e.time(key, now);
  }

  void note(int ticket, String key, Object value) {
    Event e = shots.get(ticket);
    if (e != null) e.value(key, value);
  }

  void started(int ticket, long callbackMs, long sensorNs, boolean realtime) {
    phase(ticket, "startCallbackMs", callbackMs);
    if (realtime && sensorNs > 0) phase(ticket, "sensorStartMs", sensorNs / 1000000L);
  }

  private static List<Map<String, Object>> copy(Collection<Event> events) {
    List<Map<String, Object>> rows = new ArrayList<>();
    for (Event e : events) rows.add(new LinkedHashMap<>(e.data));
    return rows;
  }

  Map<String, Object> snapshot() {
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("focusTiming", copy(taps));
    out.put("captureTiming", copy(shots.values()));
    return out;
  }
}
