package vn.netgt.camera;

import java.util.ArrayList;
import java.util.List;

/** Frame-paced motion in log focal length. No assumed physical switch points. */
final class ZoomFlow {
  private static final double MAX_LOG_STEP = .15;
  private long lastStep = -1, due;
  private float dialFrom, dialTo;

  // Interpolate the tick marks between submitted commands on faster screens.
  // This never transforms the TextureView or feeds an interpolated value back to Camera2.
  float dialRatio(float sent, long now) {
    if (lastStep < 0 || sent != dialTo || now >= due || dialFrom == dialTo) return sent;
    double t = (double) Math.max(0, now - lastStep) / (due - lastStep);
    return (float) (dialFrom * Math.pow(dialTo / dialFrom, t));
  }

  private double period = 1000.0 / 30;
  private long serial, acknowledged = -1, lastFrame = -1;
  private float confirmed = Float.NaN;
  private String physical;
  private boolean physicalSwitch;
  private long switchMotionTime = -1;

  boolean physicalSwitch() {
    return physicalSwitch;
  }

  private int wrongResults;
  private long wrongSerial;
  private float lastWrong;

  // Some ROMs accept the request but clamp/ignore it. Never correct the dial
  // on a single transient frame, a stale tag, or a changing reported ratio.
  boolean clamped(Command cmd) {
    return current(cmd) && wrongSerial == cmd.serial && wrongResults >= 5;
  }

  private void checkReported(Command cmd, Float actual) {
    if (!current(cmd)) return;
    if (actual == null
        || !Float.isFinite(actual)
        || actual <= 0
        || Math.abs(actual - cmd.ratio) <= .04f) {
      wrongResults = 0;
      return;
    }
    if (wrongSerial != cmd.serial || Math.abs(actual - lastWrong) > .002f) {
      wrongSerial = cmd.serial;
      lastWrong = actual;
      wrongResults = 0;
    }
    wrongResults++;
  }

  private long lastResultAt = -1, maxLatency;
  private int submitted, responses, refused, changes;
  private final ArrayList<String> transitions = new ArrayList<>();

  static final class Command {
    final long serial, time;
    final float ratio;

    Command(long n, long at, float value) {
      serial = n;
      time = at;
      ratio = value;
    }
  }

  // Keep a short fractional clock so a 90/120/144 Hz screen does not
  // quantize a 30 fps camera to one update every 4/5/6 display frames.
  private double fractionalDue;

  void sensorPeriod(Long ns) {
    if (ns == null || ns < 8000000 || ns > 250000000) return;
    double sample = Math.max(1000.0 / 60, Math.min(50, ns / 1000000.0));
    period += (sample - period) * .35;
  }

  void resetMotion() {
    switchMotionTime = -1;
    lastStep = -1;
    due = 0;
    fractionalDue = 0;
  }

  void newStream() {
    resetMotion();
    period = 1000.0 / 30;
    lastFrame = -1;
    lastResultAt = -1;
    confirmed = Float.NaN;
    physical = null;
    physicalSwitch = false;
    serial++;
  }

  boolean ready(long now) {
    return now >= due;
  }

  float next(float current, float target, long now) {
    if (!Float.isFinite(current) || !Float.isFinite(target) || current <= 0 || target <= 0)
      return current;
    if (!ready(now)) return current;
    long delta = lastStep < 0 ? Math.round(period) : now - lastStep;
    lastStep = now;
    fractionalDue =
        fractionalDue == 0 || now - fractionalDue > period * .75
            ? now + period
            : fractionalDue + period;
    due = Math.max(now + 1, Math.round(fractionalDue) - 1);
    double difference = Math.log((double) target / current);
    dialFrom = current;
    if (Math.abs(difference) < .006) return dialTo = target;
    double dt = Math.max(8, Math.min(40, delta));
    // Ease through the two frequently crossed focal marks. These are UI
    // landmarks, not a claim about which physical sensor the ROM selected.
    double distance = Math.min(Math.abs(Math.log(current)), Math.abs(Math.log(current / 3.0)));
    double blend = Math.min(1, distance / .30);
    double limit = Math.min(MAX_LOG_STEP, dt * .0046) * (.56 + .44 * blend);
    if (switchMotionTime >= 0 && now - switchMotionTime < 110) limit *= .80;
    double move = difference * (1 - Math.exp(-dt / 32));
    move = Math.max(-limit, Math.min(limit, move));
    float result = (float) (current * Math.exp(move));
    dialTo = difference > 0 ? Math.min(result, target) : Math.max(result, target);
    return dialTo;
  }

  Command command(long now, float ratio) {
    return new Command(++serial, now, ratio);
  }

  void sent() {
    submitted++;
  }

  void rejected() {
    refused++;
  }

  void supersede() {
    serial++;
  }

  boolean current(Command command) {
    return command != null && command.serial == serial;
  }

  float fallback(float last) {
    return Float.isFinite(confirmed) ? confirmed : last;
  }

  // A delayed result is useful for measuring the switch even when the UI
  // is already aiming at a later ratio. It must never overwrite that target.
  boolean observe(
      long frame, long now, Command cmd, String id, String lens, Float actual, Long ns) {
    if (frame <= lastFrame) return false;
    lastFrame = frame;
    sensorPeriod(ns);
    checkReported(cmd, actual);
    if (cmd != null && cmd.serial > acknowledged) {
      acknowledged = cmd.serial;
      responses++;
      maxLatency = Math.max(maxLatency, now - cmd.time);
    }
    if (actual != null && Float.isFinite(actual) && actual > 0) confirmed = actual;
    long gap = lastResultAt < 0 ? 0 : now - lastResultAt;
    lastResultAt = now;
    physicalSwitch = false;
    if (lens == null || lens.equals(physical)) return false;
    if (physical != null) {
      if (transitions.size() >= 16) transitions.remove(0);
      transitions.add(
          "camera="
              + id
              + " | "
              + physical
              + " -> "
              + lens
              + " | requested="
              + (cmd == null ? "?" : cmd.ratio)
              + " | reported="
              + actual
              + " | resultGapMs="
              + gap);
      switchMotionTime = lastStep;
      physicalSwitch = true;
      changes++;
    }
    physical = lens;
    return true;
  }

  List<String> transitions() {
    return new ArrayList<>(transitions);
  }

  String summary() {
    return "sent="
        + submitted
        + " | observedCommands="
        + responses
        + " | rejected="
        + refused
        + " | maxFirstResultMs="
        + maxLatency
        + " | physicalChanges="
        + changes;
  }
}
