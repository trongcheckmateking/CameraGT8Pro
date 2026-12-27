package vn.netgt.camera;

import android.graphics.ImageFormat;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.*;
import android.hardware.camera2.params.*;
import android.util.Size;
import java.util.*;
import java.util.concurrent.*;

// Optional Camera2 Extensions. These are public OEM implementations, not private stock-camera
// filters.
final class Vendor {
  // The optional vendor binder must not block saving pictures or the basic report.
  private static final ExecutorService extensions =
      Executors.newSingleThreadExecutor(
          r -> {
            Thread t = new Thread(r, "NetGT-extensions");
            t.setDaemon(true);
            return t;
          });

  static <T> T timed(Callable<T> read, int millis) throws Exception {
    Future<T> job = extensions.submit(read);
    try {
      return job.get(millis, TimeUnit.MILLISECONDS);
    } finally {
      if (!job.isDone()) job.cancel(true);
    }
  }

  final int code;
  final String label;
  final Size preview, photo;
  CameraExtensionSession session;

  Vendor(int code, String label, Size preview, Size photo) {
    this.code = code;
    this.label = label;
    this.preview = preview;
    this.photo = photo;
  }

  static String title(int mode) {
    return mode == MainActivity.PEOPLE
        ? "Xóa phông"
        : mode == MainActivity.NIGHT ? "Chụp đêm" : "HDR";
  }

  static int type(int mode) {
    return mode == MainActivity.PEOPLE
        ? CameraExtensionCharacteristics.EXTENSION_BOKEH
        : mode == MainActivity.NIGHT
            ? CameraExtensionCharacteristics.EXTENSION_NIGHT
            : CameraExtensionCharacteristics.EXTENSION_HDR;
  }

  static Vendor query(CameraManager manager, String id, int mode) throws Exception {
    return query(manager.getCameraExtensionCharacteristics(id), mode);
  }

  static Vendor query(CameraExtensionCharacteristics ext, int mode) throws Exception {
    int kind = type(mode);
    if (!ext.getSupportedExtensions().contains(kind)) return null;
    return pair(
        mode,
        ext.getExtensionSupportedSizes(kind, SurfaceTexture.class),
        ext.getExtensionSupportedSizes(kind, ImageFormat.JPEG));
  }

  static Vendor pair(int mode, List<Size> previews, List<Size> photos) {
    if (photos == null || previews == null) return null;
    Size picked = null, viewer = null;
    for (Size s : photos) {
      if (picked != null && MainActivity.area(s) <= MainActivity.area(picked)) continue;
      Size nearest = null;
      for (Size v : previews) {
        if (Math.abs(MainActivity.aspect(v) - MainActivity.aspect(s)) > .015) continue;
        if (nearest == null || Math.abs(v.getWidth() - 1280) < Math.abs(nearest.getWidth() - 1280))
          nearest = v;
      }
      if (nearest != null) {
        viewer = nearest;
        picked = s;
      }
    }
    return viewer == null ? null : new Vendor(type(mode), title(mode), viewer, picked);
  }

  void open(
      CameraDevice device,
      List<OutputConfiguration> outputs,
      Executor executor,
      CameraExtensionSession.StateCallback listener)
      throws Exception {
    device.createExtensionSession(
        new ExtensionSessionConfiguration(code, outputs, executor, listener));
  }

  static void close(CameraExtensionSession s) {
    if (s != null)
      try {
        s.close();
      } catch (Exception ignored) {
      }
  }

  void close() {
    close(session);
    session = null;
  }
}
