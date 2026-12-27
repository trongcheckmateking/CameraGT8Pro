package vn.netgt.camera;

import static android.hardware.camera2.CameraCharacteristics.*;
import static vn.netgt.camera.Optics.*;

import android.hardware.camera2.*;
import android.util.SizeF;
import java.util.*;
import java.util.concurrent.*;

/** Preferences and metadata bound to one JPEG, independent of future changes in the UI. */
final class Shot {
  final Lens lens;
  final Light light;
  final boolean night, texture, xpan, physical;
  final int iso;
  final FrameStyle frame;
  final long exposure;
  final float zoom, mm;
  final boolean square, smart, uncertain;

  Shot(
      Lens lens,
      Light light,
      boolean night,
      boolean texture,
      boolean xpan,
      boolean physical,
      int iso,
      long exposure,
      FrameStyle frame,
      float zoom,
      float mm) {
    this(
        lens, light, night, texture, xpan, physical, iso, exposure, frame, zoom, mm, false, false,
        false);
  }

  Shot(
      Lens lens,
      Light light,
      boolean night,
      boolean texture,
      boolean xpan,
      boolean physical,
      int iso,
      long exposure,
      FrameStyle frame,
      float zoom,
      float mm,
      boolean square,
      boolean smart,
      boolean uncertain) {
    this.square = square;
    this.smart = smart;
    this.uncertain = uncertain;
    this.lens = lens;
    this.light = light;
    this.night = night;
    this.texture = texture;
    this.xpan = xpan;
    this.physical = physical;
    this.iso = iso;
    this.exposure = exposure;
    this.frame = frame;
    this.zoom = zoom;
    this.mm = mm;
  }

  Shot withExif(android.media.ExifInterface src) {
    int sensitivity = src.getAttributeInt(android.media.ExifInterface.TAG_ISO_SPEED_RATINGS, 0);
    long time =
        Math.round(1e9 * src.getAttributeDouble(android.media.ExifInterface.TAG_EXPOSURE_TIME, 0));
    Lens observed = null;
    if (!physical && lens != Lens.FRONT && "RMX5200".equalsIgnoreCase(android.os.Build.MODEL)) {
      observed =
          Optics.gtLens(
              (float) src.getAttributeDouble(android.media.ExifInterface.TAG_FOCAL_LENGTH, 0),
              (float) src.getAttributeDouble(android.media.ExifInterface.TAG_F_NUMBER, 0));
    }
    if (observed == null && sensitivity <= 0 && time <= 0) return this;
    return new Shot(
        observed == null ? lens : observed,
        light,
        night,
        texture,
        xpan,
        physical,
        sensitivity > 0 ? sensitivity : iso,
        time > 0 ? time : exposure,
        frame,
        zoom,
        mm,
        square,
        smart,
        uncertain);
  }

  static float focal(CameraCharacteristics c, Float actual) {
    if (c == null) return 0;
    SizeF size = c.get(SENSOR_INFO_PHYSICAL_SIZE);
    float[] values = c.get(LENS_INFO_AVAILABLE_FOCAL_LENGTHS);
    float f =
        actual != null && actual > 0
            ? actual
            : values != null && values.length == 1 ? values[0] : 0;
    return size == null ? 0 : equivalent(f, size.getWidth(), size.getHeight());
  }

  static String label(Lens lens) {
    switch (lens) {
      case ULTRA:
        return "Siêu rộng";
      case TELE:
        return "Tele";
      case FRONT:
        return "Trước";
      default:
        return "Chính";
    }
  }

  static final class Request {
    final CompletableFuture<TotalCaptureResult> result = new CompletableFuture<>();
    final CameraCharacteristics main;
    final float zoom;
    final Engine engine;
    final Look look;
    final Map<String, CameraCharacteristics> modules;
    final Light light;
    final boolean night, texture, xpan, square, smart;
    final FrameStyle frame;
    final CaptureResult previous;

    Request(MainActivity a) {
      engine = a.engine;
      look = a.applied();
      main = a.cc;
      zoom = a.zoom;
      previous = a.lastStats;
      modules = new HashMap<>(a.modules);
      smart = a.automaticEdit;
      square = a.square();
      light =
          a.adapt == Light.AUTO && !a.autoNight && a.mode != MainActivity.NIGHT
              ? Light.DAY
              : a.adapt;
      night = a.mode == MainActivity.NIGHT;
      texture = a.detail;
      xpan = a.mode == MainActivity.XPAN;
      frame = a.printStyle;
    }

    // Camera2 can deliver ImageReader bytes before the matching result. Never block UI.
    Shot resolve() {
      CaptureResult r = null;
      try {
        r = result.get(180, TimeUnit.MILLISECONDS);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      } catch (Exception ignored) {
      }
      if (r == null && previous != null) {
        try {
          Float z = previous.get(CaptureResult.CONTROL_ZOOM_RATIO);
          if (z != null && Math.abs(z - zoom) < .03f) r = previous;
        } catch (RuntimeException ignored) {
        }
      }
      try {
        return read(r);
      } catch (RuntimeException vendorError) {
        // Missing vendor metadata must not prevent a JPEG from being saved.
        return new Shot(
            lens(Probe.back(main), 0, zoom),
            light,
            night,
            texture,
            xpan,
            false,
            0,
            0,
            frame,
            zoom,
            0,
            square,
            smart,
            false);
      }
    }

    private Shot read(CaptureResult r) {
      String active =
          r == null ? null : r.get(CaptureResult.LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID);
      Integer iso = r == null ? null : r.get(CaptureResult.SENSOR_SENSITIVITY);
      Long t = r == null ? null : r.get(CaptureResult.SENSOR_EXPOSURE_TIME);
      Float f = r == null ? null : r.get(CaptureResult.LENS_FOCAL_LENGTH);
      CameraCharacteristics physical = active == null ? null : modules.get(active);
      if (physical == null && main.getPhysicalCameraIds().isEmpty()) {
        android.util.Range<Float> range = main.get(CONTROL_ZOOM_RATIO_RANGE);
        if (range == null || range.getLower() >= 1) physical = main;
      }
      float equiv = focal(physical, null);
      if (equiv <= 0) equiv = focal(physical, f);
      boolean identified = equiv > 0;
      if (physical != null && r instanceof TotalCaptureResult && active != null) {
        // Logical-camera exposure metadata may differ from the active module.
        CaptureResult local = ((TotalCaptureResult) r).getPhysicalCameraTotalResults().get(active);
        if (local != null) {
          Integer localIso = local.get(CaptureResult.SENSOR_SENSITIVITY);
          Long localTime = local.get(CaptureResult.SENSOR_EXPOSURE_TIME);
          if (localIso != null) iso = localIso;
          if (localTime != null) t = localTime;
        }
      }
      Integer af = r == null ? null : r.get(CaptureResult.CONTROL_AF_STATE);
      boolean uncertain =
          af != null
              && (af == CaptureResult.CONTROL_AF_STATE_NOT_FOCUSED_LOCKED
                  || af == CaptureResult.CONTROL_AF_STATE_PASSIVE_UNFOCUSED
                  || af == CaptureResult.CONTROL_AF_STATE_ACTIVE_SCAN);
      return new Shot(
          lens(Probe.back(main), equiv, zoom),
          light,
          night,
          texture,
          xpan,
          identified,
          iso == null ? 0 : iso,
          t == null ? 0 : t,
          frame,
          zoom,
          equiv,
          square,
          smart,
          uncertain);
    }
  }
}
