package vn.netgt.camera;

/** Low-resolution, on-device framing suggestions. No face or object identification. */
final class Framing {
  static final int W = 48, H = 64, COUNT = 6;
  final int[] previous = new int[W * H];
  int samples, attempts;
  float x, y, aimX, aimY;
  double total, cx, cy, broad, brightness;
  boolean finished, target;
  String message;

  static float anchor(float c) {
    return c < .42f ? 1f / 3 : c > .58f ? 2f / 3 : .5f;
  }

  void add(int[] frame) {
    if (finished) return;
    double sum = 0, sx = 0, sy = 0, change = 0, lit = 0, spread = 0;
    for (int i = 0; i < frame.length; i++) {
      int v = Tone.luma(frame[i]);
      change += Math.abs(previous[i] - v);
      previous[i] = v;
      lit += v;
    }
    for (int j = 1; j < H - 1; j++)
      for (int i = 1; i < W - 1; i++) {
        int k = j * W + i;
        int edge =
            Math.abs(previous[k + 1] - previous[k - 1])
                + Math.abs(previous[k + W] - previous[k - W]);
        double value = Math.min(160, Math.max(0, edge - 14));
        value *= value;
        if (value > 0) spread++;
        sum += value;
        sx += value * (i + .5) / W;
        sy += value * (j + .5) / H;
      }
    attempts++;
    if (samples > 0 && change / frame.length > 19) {
      samples = 0;
      total = cx = cy = broad = brightness = 0;
    }
    total += sum;
    cx += sx;
    cy += sy;
    broad += spread / frame.length;
    brightness += lit / frame.length;
    samples++;
    finished = samples >= COUNT || attempts >= 16;
    if (!finished) {
      message =
          "Đang phân tích bố cục · " + Math.round(samples * 100f / COUNT) + "%\nGiữ yên điện thoại";
      return;
    }
    if (samples < COUNT) message = "Máy đang di chuyển · Chạm để thử lại";
    else if (brightness / samples < 22) message = "Thiếu sáng · Thử thêm ánh sáng hoặc chế độ Đêm";
    else if (brightness / samples > 238) message = "Vùng sáng quá rộng · Thử giảm EV";
    else if (total / samples < 18000 || broad / samples < .008)
      message = "Khó tìm điểm nhấn · Chạm vào chủ thể để lấy nét";
    else {
      target = true;
      x = (float) (cx / total);
      y = (float) (cy / total);
      aimX = anchor(x);
      aimY = anchor(y);
      float dx = x - aimX, dy = y - aimY;
      if (Math.max(Math.abs(dx), Math.abs(dy)) < .055)
        message =
            broad / samples < .11
                ? "Chủ thể nhỏ · Thử tiến gần hơn"
                : "Bố cục cân bằng · Giữ máy và chụp";
      else
        message =
            "Dịch máy nhẹ "
                + (Math.abs(dx) > Math.abs(dy)
                    ? dx > 0 ? "sang phải →" : "sang trái ←"
                    : dy > 0 ? "xuống dưới ↓" : "lên trên ↑");
    }
  }
}
