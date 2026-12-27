package vn.netgt.camera;

/**
 * Independent rendering choices, not OEM algorithms. The LUT stage precedes a separate film look.
 */
enum Engine {
  GT("GT", "Tự nhiên · theo ống kính", 1f, 1f, 1f),
  GR("RICOH GR", "Đường phố · nhấn vùng giữa", 1.08f, .91f, .97f),
  H("Hasselblad", "Mềm sáng · dịu màu da", .78f, 1.04f, 1.06f),
  V("vivo ZEISS", "Kết cấu · giữ màu trung tính", 1.22f, .88f, 1.03f),
  L("Leica", "Phong cảnh · bóng sâu", 1.07f, .96f, 1f);
  final String label, description;
  final float texture, lumaNoise, chromaNoise;

  Engine(String label, String description, float texture, float lumaNoise, float chromaNoise) {
    this.label = label;
    this.description = description;
    this.texture = texture;
    this.lumaNoise = lumaNoise;
    this.chromaNoise = chromaNoise;
  }

  static Engine at(int index) {
    return index >= 0 && index < values().length ? values()[index] : GT;
  }

  static final int STYLES = 5;

  int first() {
    return ordinal() * STYLES;
  }

  boolean owns(int id) {
    return id >= first() && id < first() + STYLES;
  }

  int step(int id, int direction) {
    int slot = owns(id) ? id - first() : direction > 0 ? -1 : 0;
    return first() + Math.floorMod(slot + direction, STYLES);
  }

  static double unit(double v) {
    return Math.max(0, Math.min(1, v));
  }

  // Evaluated only at the nodes of a 33^3 cube, not in the pixel loop.
  void node(char[] dst, int k, double r, double g, double b) {
    double y = .2126 * r + .7152 * g + .0722 * b, mid = 4 * y * (1 - y);
    double range = Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b));
    double skin = unit((r - g) * 8) * unit((g - b) * 10) * mid;
    double light = y, sat = 1, warm = 0;
    switch (this) {
      case GR:
        light += mid * (.18 * (y - .49) - .009);
        warm = mid * range * (y - .45) * .095;
        sat += .074 * (1 - range);
        break;
      case H:
        light += mid * (.022 + .013 * skin - .067 * unit((y - .55) / .45));
        sat -= .036 + .052 * skin;
        warm = mid * skin * .012;
        break;
      case V:
        light += mid * (.095 * (y - .45) + .004);
        sat += .115 * (1 - range) * (1 - skin);
        break;
      case L:
        light += mid * (.177 * (y - .55) - .017 * unit((y - .74) / .26));
        sat += .07 * unit((g - r) * 4) + .08 * unit((b - r) * 3) - .045 * skin;
        warm = mid * range * (y - .39) * .13;
        break;
      default:
        break;
    }
    // Ease outward contrast over the outer three LUT intervals so a dark
    // texture or bright lamp is less likely to collapse into one code value.
    if ((light - y) * (y - .5) > 0) {
      double t = unit((32 * Math.min(y, 1 - y) - 1) / 3);
      double blend = t * t * (3 - 2 * t);
      light = y + (light - y) * blend;
      sat = 1 + (sat - 1) * blend;
      warm *= blend;
    }
    light = unit(light);
    double red = (r - y) * sat + warm, green = (g - y) * sat, blue = (b - y) * sat - warm;
    double gain =
        Math.min(
            1,
            Math.min(
                (1 - light) / Math.max(.00001, Math.max(red, Math.max(green, blue))),
                light / Math.max(.00001, Math.max(-red, Math.max(-green, -blue)))));
    dst[k] = (char) Math.round(65535 * unit(light + red * gain));
    dst[k + 1] = (char) Math.round(65535 * unit(light + green * gain));
    dst[k + 2] = (char) Math.round(65535 * unit(light + blue * gain));
  }
}
