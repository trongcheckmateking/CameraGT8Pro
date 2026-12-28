package vn.netgt.camera;

import android.graphics.*;
import java.io.IOException;

/** Digital extension for a normal rear still. Never send this extra factor to Camera2. */
final class PhotoZoom {
  static float limit(float max, boolean eligible) {
    return eligible && max >= 20f ? Math.max(120f, max) : max;
  }

  static Rect center(int w, int h, float factor) {
    if (w <= 0 || h <= 0 || !Float.isFinite(factor) || factor < 1)
      throw new IllegalArgumentException("crop");
    int cw = Math.max(1, Math.round(w / factor)), ch = Math.max(1, Math.round(h / factor));
    int left = (w - cw) / 2, top = (h - ch) / 2;
    return new Rect(left, top, left + cw, top + ch);
  }

  // Keep the center of a tapped region in the visible field. Tiny regions are
  // unreliable for AF, so retain part of the surroundings at long distances.
  static Rect meter(Rect raw, Rect sensor, int x, int y, float factor) {
    if (factor <= 1) return raw;
    int side = Math.max(1, Math.round(raw.width() / (float) Math.sqrt(factor)));
    int l = Math.max(sensor.left, Math.min(sensor.right - side, x - side / 2));
    int t = Math.max(sensor.top, Math.min(sensor.bottom - side, y - side / 2));
    return new Rect(l, t, l + side, t + side);
  }

  static Bitmap decode(byte[] bytes, BitmapFactory.Options options, Rect crop) throws IOException {
    if (crop == null) return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
    // Decode just the selected JPEG region at source resolution. No enlargement.
    BitmapRegionDecoder region = BitmapRegionDecoder.newInstance(bytes, 0, bytes.length);
    if (region == null) throw new IOException("JPEG region unavailable");
    try {
      Bitmap result = region.decodeRegion(crop, options);
      if (result == null) throw new IOException("JPEG crop unavailable");
      // Some region decoders ignore inMutable. Only copy the selected region.
      if (options.inMutable && !result.isMutable()) {
        Bitmap writable = result.copy(Bitmap.Config.ARGB_8888, true);
        result.recycle();
        if (writable == null) throw new IOException("JPEG crop is read-only");
        return writable;
      }
      return result;
    } finally {
      region.recycle();
    }
  }
}
