package vn.netgt.camera;

import static android.hardware.camera2.CameraCharacteristics.*;
import static android.hardware.camera2.CameraMetadata.*;
import static vn.netgt.camera.Optics.Lens;

import android.graphics.Rect;
import android.hardware.camera2.*;
import java.util.Map;

/** The focus motor position describes where the lens is set, not a depth measurement of a tap. */
final class FocusPolicy {
  enum Band {
    FIXED,
    UNKNOWN,
    NEAR,
    NORMAL,
    FAR
  }

  static final class Profile {
    final Lens lens;
    final Band band;
    final boolean dim;
    final boolean autofocus, afArea, aeArea;

    Profile(Lens lens, Band band, boolean dim, boolean auto, boolean afArea, boolean aeArea) {
      this.lens = lens;
      this.band = band;
      this.dim = dim;
      autofocus = auto && band != Band.FIXED;
      this.afArea = afArea && band != Band.FIXED;
      this.aeArea = aeArea;
    }

    int budgetMs() {
      if (!autofocus) return 0;
      int base = lens == Lens.TELE ? 480 : 360;
      return base + (band == Band.NEAR ? 80 : 0) + (dim ? 160 : 0);
    }

    int settleMs() {
      if (band == Band.FIXED) return 0;
      return (lens == Lens.TELE ? 75 : 48) + (dim ? 38 : 0) + (band == Band.NEAR ? 20 : 0);
    }

    Rect focus(Rect sensor, int x, int y, boolean retry) {
      boolean tele = lens == Lens.TELE;
      float side;
      if (band == Band.NEAR) side = tele ? .077f : .09f;
      else if (band == Band.FAR) side = tele ? .088f : .108f;
      else side = tele ? .098f : .122f;
      if (dim) side += .05f;
      if (retry) side = Math.min(.23f, side * 1.4f);
      return box(sensor, x, y, side);
    }

    Rect meter(Rect sensor, int x, int y) {
      float side = band == Band.FIXED ? .21f : lens == Lens.TELE ? .155f : .18f;
      return box(sensor, x, y, side + (dim ? .05f : 0f));
    }

    boolean retry(long left) {
      return autofocus && afArea && band != Band.NEAR && left >= (dim ? 200 : 145);
    }
  }

  static boolean close(Float distance, Float near) {
    return valid(distance) && valid(near) && near > 0 && distance >= near * .82f;
  }

  private static boolean valid(Float n) {
    return n != null && Float.isFinite(n) && n >= 0;
  }

  static Band band(Float position, Float limit, Float hyperfocal, Integer calibration) {
    if (valid(limit) && limit == 0) return Band.FIXED;
    if (!valid(limit) || !valid(position) || position > limit * 1.10f) return Band.UNKNOWN;
    if (close(position, limit)) return Band.NEAR;
    // Use the hyperfocal value only when the module publishes calibrated distances.
    boolean metric =
        calibration != null && calibration != LENS_INFO_FOCUS_DISTANCE_CALIBRATION_UNCALIBRATED;
    float far = limit * .04f;
    if (metric && valid(hyperfocal)) far = Math.max(far, Math.min(limit * .12f, hyperfocal));
    return position <= far ? Band.FAR : Band.NORMAL;
  }

  static boolean dim(int iso, long exposure) {
    return iso >= 640 || exposure >= 25000000;
  }

  static CaptureResult physical(CaptureResult result, String active) {
    if (result instanceof TotalCaptureResult && active != null) {
      try {
        Map<String, TotalCaptureResult> results =
            ((TotalCaptureResult) result).getPhysicalCameraTotalResults();
        return results == null ? null : results.get(active);
      } catch (RuntimeException ignored) {
      }
    }
    return null;
  }

  static <T> T read(CaptureResult local, CaptureResult logical, CaptureResult.Key<T> key) {
    T v = local == null ? null : local.get(key);
    return v != null ? v : logical == null ? null : logical.get(key);
  }

  private static boolean available(
      CameraCharacteristics c, CameraCharacteristics.Key<Integer> key) {
    Integer max = c.get(key);
    return max == null || max > 0;
  }

  static Profile profile(
      CameraCharacteristics logical,
      CameraCharacteristics physical,
      boolean multi,
      float zoom,
      Float position,
      boolean dim) {
    CameraCharacteristics source = physical != null ? physical : logical;
    float mm = physical != null || !multi ? Shot.focal(source, null) : 0;
    Lens kind = Optics.lens(Probe.back(logical), mm, zoom);
    Band band =
        band(
            position,
            source.get(LENS_INFO_MINIMUM_FOCUS_DISTANCE),
            source.get(LENS_INFO_HYPERFOCAL_DISTANCE),
            source.get(LENS_INFO_FOCUS_DISTANCE_CALIBRATION));
    int[] modes = source.get(CONTROL_AF_AVAILABLE_MODES);
    if (modes != null && modes.length == 1 && modes[0] == CONTROL_AF_MODE_OFF) band = Band.FIXED;
    boolean auto =
        Probe.has(logical.get(CONTROL_AF_AVAILABLE_MODES), CONTROL_AF_MODE_AUTO)
            && (modes == null || Probe.has(modes, CONTROL_AF_MODE_AUTO));
    return new Profile(
        kind,
        band,
        dim,
        auto,
        available(source, CONTROL_MAX_REGIONS_AF),
        available(source, CONTROL_MAX_REGIONS_AE));
  }

  static boolean scanning(Integer state, boolean moving) {
    return moving
        || Integer.valueOf(CONTROL_AF_STATE_PASSIVE_SCAN).equals(state)
        || Integer.valueOf(CONTROL_AF_STATE_ACTIVE_SCAN).equals(state);
  }

  static boolean uncertain(Integer state) {
    return scanning(state, false)
        || Integer.valueOf(CONTROL_AF_STATE_NOT_FOCUSED_LOCKED).equals(state)
        || Integer.valueOf(CONTROL_AF_STATE_PASSIVE_UNFOCUSED).equals(state);
  }

  static boolean locked(Integer state) {
    return Integer.valueOf(CONTROL_AF_STATE_FOCUSED_LOCKED).equals(state)
        || Integer.valueOf(CONTROL_AF_STATE_NOT_FOCUSED_LOCKED).equals(state);
  }

  static Rect box(Rect sensor, float x, float y, float fraction) {
    int size = Math.min(sensor.width(), sensor.height());
    int side = Math.max(1, Math.min(size, Math.round(size * fraction)));
    int l = Math.max(sensor.left, Math.min(sensor.right - side, Math.round(x - side / 2f)));
    int t = Math.max(sensor.top, Math.min(sensor.bottom - side, Math.round(y - side / 2f)));
    return new Rect(l, t, l + side, t + side);
  }

  // Only request a pre-buffered frame after a stable period on the same optical path.
  // A missing result, refocus or control change starts a new observation window.
  static final class Stability {
    long since = -1, last = -1;
    int frames;

    void reset() {
      since = last = -1;
      frames = 0;
    }

    void observe(long now, boolean settled) {
      if (!settled) {
        reset();
        return;
      }
      if (last < 0 || now < last || now - last > 160) {
        since = now;
        frames = 0;
      }
      last = now;
      frames++;
    }

    boolean eligible(long now) {
      return frames >= 8 && now >= last && now - last <= 120 && now - since >= 500;
    }
  }
}
