package vn.netgt.camera;

import static android.hardware.camera2.CameraCharacteristics.*;

import android.graphics.*;
import android.hardware.camera2.*;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.MediaRecorder;
import android.os.Build;
import android.util.Size;
import java.lang.reflect.Array;
import java.util.*;
import org.json.*;

final class Probe {
  static boolean has(int[] values, int value) {
    if (values != null) for (int v : values) if (v == value) return true;
    return false;
  }

  static boolean back(CameraCharacteristics c) {
    return Integer.valueOf(LENS_FACING_BACK).equals(c.get(LENS_FACING));
  }

  static boolean raw(CameraCharacteristics c) {
    StreamConfigurationMap m = c.get(SCALER_STREAM_CONFIGURATION_MAP);
    return has(c.get(REQUEST_AVAILABLE_CAPABILITIES), REQUEST_AVAILABLE_CAPABILITIES_RAW)
        && m != null
        && m.getOutputSizes(ImageFormat.RAW_SENSOR) != null
        && m.getOutputSizes(ImageFormat.RAW_SENSOR).length > 0;
  }

  static String idName(CameraCharacteristics c, String id) {
    return (back(c)
            ? "Sau"
            : Integer.valueOf(LENS_FACING_FRONT).equals(c.get(LENS_FACING)) ? "Trước" : "Ngoài")
        + "  ·  "
        + id;
  }

  static String name(CameraCharacteristics c, String id) {
    float[] f = c.get(LENS_INFO_AVAILABLE_FOCAL_LENGTHS);
    return idName(c, id)
        + "    "
        + (f == null ? "" : Arrays.toString(f) + " mm")
        + (raw(c) ? "   RAW" : "");
  }

  static Object value(Object v) throws JSONException {
    if (v == null) return JSONObject.NULL;
    if (v.getClass().isArray()) {
      JSONArray a = new JSONArray();
      for (int i = 0; i < Array.getLength(v); i++) a.put(value(Array.get(v, i)));
      return a;
    }
    if (v instanceof Boolean || v instanceof Integer || v instanceof Long || v instanceof Byte)
      return v;
    if (v instanceof Float && Float.isFinite((Float) v)) return v;
    return v.toString();
  }

  static void streams(JSONObject dst, StreamConfigurationMap m) throws JSONException {
    if (m == null) return;
    JSONObject formats = new JSONObject();
    int[] available;
    try {
      available = m.getOutputFormats();
    } catch (RuntimeException sparse) {
      available =
          new int[] {
            ImageFormat.JPEG,
            ImageFormat.RAW_SENSOR,
            ImageFormat.YUV_420_888,
            ImageFormat.HEIC,
            ImageFormat.PRIVATE
          };
      dst.put("formatListFallback", true);
    }
    for (int fmt : available) {
      String name =
          fmt == ImageFormat.JPEG
              ? "JPEG"
              : fmt == ImageFormat.RAW_SENSOR
                  ? "RAW_SENSOR"
                  : fmt == ImageFormat.HEIC
                      ? "HEIC"
                      : fmt == ImageFormat.YUV_420_888
                          ? "YUV_420_888"
                          : fmt == ImageFormat.PRIVATE ? "PRIVATE" : "format_" + fmt;
      try {
        Size[] normal = m.getOutputSizes(fmt);
        if (normal == null) continue;
        JSONObject list = new JSONObject().put("normal", value(normal));
        try {
          list.put("highRes", value(m.getHighResolutionOutputSizes(fmt)));
        } catch (RuntimeException ignored) {
        }
        formats.put(name, list);
      } catch (RuntimeException ignored) {
      }
    }
    dst.put("outputs", formats);
    try {
      dst.put("preview", value(m.getOutputSizes(SurfaceTexture.class)));
    } catch (RuntimeException ignored) {
    }
    JSONObject record = new JSONObject();
    Size[] video = null;
    try {
      video = m.getOutputSizes(MediaRecorder.class);
    } catch (RuntimeException ignored) {
    }
    if (video != null)
      for (Size s : video) {
        try {
          record.put(s.toString(), m.getOutputMinFrameDuration(MediaRecorder.class, s));
        } catch (Exception ignored) {
          record.put(s.toString(), JSONObject.NULL);
        }
      }
    dst.put("recorderMinFrameNs", record);
    JSONObject highSpeed = new JSONObject();
    try {
      for (Size s : m.getHighSpeedVideoSizes())
        highSpeed.put(s.toString(), value(m.getHighSpeedVideoFpsRangesFor(s)));
    } catch (Exception ignored) {
    }
    dst.put("highSpeedFps", highSpeed);
  }

  private static JSONObject describe(CameraManager cm, String id, boolean openable)
      throws JSONException {
    JSONObject cam = new JSONObject().put("id", id).put("listedCamera", openable);
    try {
      CameraCharacteristics c = cm.getCameraCharacteristics(id);
      cam.put("facing", idName(c, id)).put("physicalIds", new JSONArray(c.getPhysicalCameraIds()));
      cam.put("rawNormal", raw(c))
          .put(
              "manual",
              has(
                  c.get(REQUEST_AVAILABLE_CAPABILITIES),
                  REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR));
      JSONObject info = new JSONObject();
      List<Key<?>> standard = Collections.emptyList();
      try {
        standard = c.getKeys();
      } catch (RuntimeException ignored) {
      }
      for (Key<?> key : standard) {
        String k = key.getName();
        if (!k.startsWith("android.")
            || k.contains("streamConfigurationMap")
            || k.contains("lens.pose")
            || k.contains("lens.intrinsic")
            || k.contains("lens.distortion")) continue;
        try {
          Object v = c.get(key);
          if (v == null || v instanceof StreamConfigurationMap) continue;
          info.put(k, value(v));
        } catch (Exception ignored) {
        }
      }
      cam.put("characteristics", info);
      ArrayList<String> keys = new ArrayList<>();
      try {
        for (CaptureRequest.Key<?> key : c.getAvailableCaptureRequestKeys())
          if (key.getName().startsWith("android.")) keys.add(key.getName());
      } catch (RuntimeException ignored) {
      }
      cam.put("requestKeys", new JSONArray(keys));
      streams(cam, c.get(SCALER_STREAM_CONFIGURATION_MAP));
      StreamConfigurationMap full = c.get(SCALER_STREAM_CONFIGURATION_MAP_MAXIMUM_RESOLUTION);
      if (full != null) {
        JSONObject mx = new JSONObject();
        streams(mx, full);
        cam.put("maximumResolutionMode", mx);
      }
      if (openable) {
        try {
          JSONObject catalog =
              Vendor.timed(
                  () -> {
                    CameraExtensionCharacteristics ex = cm.getCameraExtensionCharacteristics(id);
                    JSONObject extras = new JSONObject();
                    for (int n : ex.getSupportedExtensions()) {
                      String[] labels = {"AUTO", "FACE_RETOUCH", "BOKEH", "HDR", "NIGHT"};
                      extras.put(
                          n >= 0 && n < labels.length ? labels[n] : "extension_" + n,
                          value(ex.getExtensionSupportedSizes(n, ImageFormat.JPEG).toArray()));
                    }
                    return extras;
                  },
                  2500);
          cam.put("extensionJpeg", catalog);
        } catch (Exception e) {
          cam.put("extensionQuery", e.getClass().getSimpleName());
        }
      }
    } catch (Exception e) {
      cam.put("readError", e.getClass().getSimpleName());
    }
    return cam;
  }

  static String read(CameraManager cm, String preview, String note) throws Exception {
    return read(
        cm,
        preview,
        note,
        java.util.Collections.emptyMap(),
        "",
        "",
        java.util.Collections.emptyList());
  }

  static String read(
      CameraManager cm,
      String preview,
      String note,
      java.util.Map<String, String> seen,
      String timing,
      String zoomTiming,
      java.util.List<String> switches)
      throws Exception {
    return read(cm, preview, note, seen, timing, zoomTiming, switches, Collections.emptyMap());
  }

  static String read(
      CameraManager cm,
      String preview,
      String note,
      Map<String, String> seen,
      String timing,
      String zoomTiming,
      List<String> switches,
      Map<String, Object> capture)
      throws Exception {
    JSONObject root =
        new JSONObject()
            .put("app", "Nét GT Lab " + MainActivity.VERSION)
            .put("model", Build.MODEL)
            .put("brand", Build.BRAND)
            .put("displayBuild", Build.DISPLAY)
            .put("android", Build.VERSION.RELEASE)
            .put("sdk", Build.VERSION.SDK_INT)
            .put("incremental", Build.VERSION.INCREMENTAL)
            .put("preview", preview)
            .put("observedLenses", new JSONObject(seen))
            .put("previewTiming", timing)
            .put("zoomTiming", zoomTiming)
            .put("zoomTransitions", new JSONArray(switches))
            .put("lastEvent", note);
    for (Map.Entry<String, Object> e : capture.entrySet())
      root.put(e.getKey(), JSONObject.wrap(e.getValue()));
    Set<String> visible = new LinkedHashSet<>(Arrays.asList(cm.getCameraIdList()));
    Set<String> ids = new LinkedHashSet<>(visible);
    for (String id : visible)
      try {
        ids.addAll(cm.getCameraCharacteristics(id).getPhysicalCameraIds());
      } catch (Exception ignored) {
      }
    JSONArray list = new JSONArray();
    for (String id : ids) list.put(describe(cm, id, visible.contains(id)));
    return root.put("cameras", list).toString(2);
  }
}
