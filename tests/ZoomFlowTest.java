package vn.netgt.camera;

/** Deterministic timing inputs. These checks cannot simulate optical or ISP transitions. */
public final class ZoomFlowTest {
  static void check(boolean pass, String message) {
    if (!pass) throw new AssertionError(message);
  }

  static void run(int display, int fps) {
    ZoomFlow flow = new ZoomFlow();
    long frame = 0;
    float zoom = .67f;
    for (int n = 0; n < 25; n++) flow.sensorPeriod(1000000000L / fps);
    for (float to : new float[] {1f, 3f, 20f, .67f, 3f, 1f}) {
      long start = frame;
      int steps = 0;
      while (zoom != to) {
        long now = Math.round(frame++ * 1000.0 / display);
        check(frame - start < 2 * display, "ramp stalled");
        if (!flow.ready(now)) continue;
        float old = zoom;
        zoom = flow.next(zoom, to, now);
        check(zoom >= Math.min(old, to) && zoom <= Math.max(old, to), "overshoot");
        check(Math.abs(Math.log(zoom / old)) <= .15001, "large jump");
        check(!flow.ready(now), "multiple updates in one frame");
        steps++;
      }
      check(steps >= 3 && steps <= fps * 1.5, "cadence");
      flow.resetMotion();
    }
    float mid = flow.next(1f, 3f, 50000);
    check(flow.dialRatio(mid, 50000) == 1f, "dial initial position");
    float displayed = flow.dialRatio(mid, 50008);
    check(displayed > 1 && displayed < mid && flow.dialRatio(mid, 50060) == mid, "continuous dial");
    check(mid > 1f && mid < 3f, "tap must progress gradually");
    check(flow.next(mid, .67f, 50001) == mid, "coalesce");
    check(flow.next(mid, .67f, 50080) < mid, "reverse direction");
  }

  // Synthetic 120 Hz input, occasional 120 ms stalls and changing exposure.
  // Every step must stay inside both the requested range and the log step cap.
  static void changingCadence() {
    ZoomFlow flow = new ZoomFlow();
    long now = 0;
    float current = 1f;
    int[] commands = new int[3];
    int[] fps = {60, 24, 30};
    for (int i = 0; i < 12000; i++) {
      int phase = i / 4000;
      now += i % 317 == 0 ? 120 : (i % 3 == 0 ? 9 : 8);
      if (i % 4 == 0) flow.sensorPeriod(1000000000L / fps[phase]);
      float target = i % 160 < 80 ? 20f : .67f;
      float next = flow.next(current, target, now);
      if (next != current) commands[phase]++;
      check(
          next >= .67f && next <= 20f && Math.abs(Math.log(next / current)) < .15001,
          "step after stall");
      check(Math.abs(next - target) <= Math.abs(current - target), "obsolete target");
      current = next;
    }
    check(commands[0] > commands[2] && commands[2] > commands[1], "sensor cadence changed");
    for (int i = 0; i < 50 && current != 1f; i++) current = flow.next(current, 1f, now += 35);
    check(current == 1f, "failed to settle");
    System.out.println("ZoomFlow variable rate OK: 12000 inputs with intermittent stalls");
  }

  static void previewFrames() {
    ZoomFrames f = new ZoomFrames();
    long stamp = 500000000L;
    check(!f.result(stamp,1,1,0) && !f.texture(stamp,1,1), "single sample");
    stamp += 33000000;
    check(!f.texture(stamp,1.25f,34), "no prediction with missing metadata");
    check(!f.result(stamp-1000,1.1f,1.25f,35), "near is not an exact match");
    check(f.result(stamp,1.1f,1.25f,36), "texture first");
    check(f.scale(36)==1 && f.scale(52)>1 && f.scale(69)<=1.06501f, "bounded push");
    check(f.scale(130)==1, "stalled camera settles");
    stamp += 33000000;
    f.result(stamp,1f,.9f,61);
    check(f.texture(stamp,.9f,68) && f.scale(68)>1, "result first");
    check(f.scale(84)<f.scale(68) && f.scale(101)==1, "reveal wider field");
    stamp += 33000000;
    f.result(stamp,1.09f,.8f,100);
    check(!f.texture(stamp,.8f,101) && f.scale(110)==1, "reversal");
    check(!f.result(stamp,1.1f,1.25f,103), "duplicate result");
    check(!f.result(stamp+1,Float.NaN,1f,104), "bad metadata");
    f.reset();
    check(f.scale(201)==1 && !f.texture(90000000,1,201), "stream change");
    System.out.println("Preview interpolation OK: exact pairing, reversal, gaps, settling");
  }

  public static void main(String[] args) {
    previewFrames();
    changingCadence();
    for (int display : new int[] {60, 90, 120, 144})
      for (int fps : new int[] {24, 30, 60}) run(display, fps);
    ZoomFlow flow = new ZoomFlow();
    ZoomFlow.Command a = flow.command(0, .67f);
    flow.sent();
    ZoomFlow.Command b = flow.command(45, 3f);
    flow.sent();
    check(flow.observe(1, 70, a, "0", "3", .67f, 33000000L), "first module");
    check(!flow.physicalSwitch(), "first frame should not tick");
    check(!flow.current(a) && flow.current(b), "ignore old target");
    check(flow.observe(2, 105, b, "0", "2", 1f, null), "intermediate switch");
    check(flow.physicalSwitch(), "tick after confirmed ID change");
    check(!flow.observe(1, 110, a, "0", "3", .67f, null), "discard stale frame");
    check(flow.fallback(2) == 1f, "last valid ratio");
    check(
        flow.summary().contains("observedCommands=2")
            && flow.summary().contains("maxFirstResultMs=70"),
        "first result timings");
    check(
        flow.transitions().get(0).contains("3 -> 2")
            && flow.transitions().get(0).contains("resultGapMs=35"),
        "switch metadata");
    for (int i = 3; i <= 6; i++) flow.observe(i, i * 40, b, "0", "2", (float) i / 3, null);
    check(!flow.clamped(b), "converging ratio");
    for (int i = 7; i <= 10; i++) flow.observe(i, i * 40, b, "0", "2", 1.01f, null);
    check(!flow.clamped(b), "short delay");
    flow.observe(11, 440, b, "0", "2", 1.01f, null);
    check(flow.clamped(b), "detect stuck zoom");
    flow.observe(12, 480, b, "0", "4", 3f, null);
    check(!flow.clamped(b), "confirmed ratio");
    for (int i = 13; i < 50; i++) flow.observe(i, i * 40, b, "0", "" + (i % 2), 3f, null);
    check(flow.transitions().size() == 16, "bounded trace");
    flow.supersede();
    check(!flow.current(b), "stale request");
    flow.newStream();
    check(flow.fallback(1) == 1 && flow.ready(0), "reset");
    check(flow.observe(1, 3000, null, "1", "1", null, Long.MAX_VALUE), "new stream");
    check(flow.next(1f, Float.NaN, 3000) == 1f, "invalid input");
    System.out.println(
        "ZoomFlow OK: 12 display/sensor combinations, 72 ramps, reversals, delayed results and"
            + " clamp recovery");
  }
}
