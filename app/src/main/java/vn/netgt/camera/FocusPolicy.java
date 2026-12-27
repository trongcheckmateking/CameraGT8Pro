package vn.netgt.camera;

import android.graphics.Rect;

/** Select a bounded focus window and a shutter wait from the current stream. */
final class FocusPolicy {
  static boolean close(Float distance, Float near) {
    return distance != null
        && near != null
        && Float.isFinite(distance)
        && Float.isFinite(near)
        && near > 0
        && distance >= near * .82f;
  }

  static boolean dim(int iso, long exposure) {
    return iso >= 640 || exposure >= 25000000;
  }

  static int waitMs(float zoom, boolean close, boolean dim) {
    return 360 + (zoom >= 2.9f ? 120 : 0) + (close ? 80 : 0) + (dim ? 160 : 0);
  }

  static Rect box(Rect sensor, float x, float y, boolean tele, boolean close, boolean dim) {
    int size = Math.min(sensor.width(), sensor.height());
    float fraction = dim ? .17f : close ? .09f : tele ? .098f : .122f;
    int side = Math.max(1, Math.min(size, Math.round(size * fraction)));
    int l = Math.max(sensor.left, Math.min(sensor.right - side, Math.round(x - side / 2f)));
    int t = Math.max(sensor.top, Math.min(sensor.bottom - side, Math.round(y - side / 2f)));
    return new Rect(l, t, l + side, t + side);
  }
}
