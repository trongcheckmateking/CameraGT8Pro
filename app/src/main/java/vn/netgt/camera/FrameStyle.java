package vn.netgt.camera;

import android.content.SharedPreferences;

/** Immutable so an in-flight JPEG cannot pick up edits meant for the next photo. */
final class FrameStyle {
  static final String[] LAYOUTS = {"Hai bên", "Căn giữa", "Chỉ viền"};
  static final String[] ACCENTS = {"Theo hãng", "Đơn sắc", "Vàng"};
  static final int LIMIT = 28;
  final Engine engine;
  final int paper, layout, margin, accent;
  final boolean brand, device, exposure, style;
  final String signature;

  FrameStyle(
      Engine engine,
      int paper,
      int layout,
      int margin,
      int accent,
      boolean brand,
      boolean device,
      boolean exposure,
      boolean style,
      String signature) {
    this.engine = engine;
    this.paper = valid(paper, FilmPrint.PAPERS);
    this.layout = valid(layout, LAYOUTS);
    this.margin = Math.max(5, Math.min(50, margin));
    this.accent = valid(accent, ACCENTS);
    this.brand = brand;
    this.device = device;
    this.exposure = exposure;
    this.style = style;
    this.signature = signature.trim();
  }

  private static int valid(int index, String[] choices) {
    return index >= 0 && index < choices.length ? index : 0;
  }

  FrameStyle paper(int value) {
    return new FrameStyle(
        engine, value, layout, margin, accent, brand, device, exposure, style, signature);
  }

  boolean hasFooter() {
    return paper != 0
        && layout != 2
        && (brand || device || exposure || style || !signature.isEmpty());
  }

  static FrameStyle read(SharedPreferences prefs, Engine engine) {
    String k = "frame." + engine.name() + ".";
    return new FrameStyle(
        engine,
        prefs.getInt(k + "paper", prefs.getInt("border", 0)),
        prefs.getInt(k + "layout", 0),
        prefs.getInt(k + "margin", 22),
        prefs.getInt(k + "accent", 0),
        prefs.getBoolean(k + "brand", true),
        prefs.getBoolean(k + "device", true),
        prefs.getBoolean(k + "exposure", true),
        prefs.getBoolean(k + "style", true),
        prefs.getString(k + "signature", ""));
  }

  void save(SharedPreferences prefs) {
    String k = "frame." + engine.name() + ".";
    prefs
        .edit()
        .putInt(k + "paper", paper)
        .putInt(k + "layout", layout)
        .putInt(k + "margin", margin)
        .putInt(k + "accent", accent)
        .putBoolean(k + "brand", brand)
        .putBoolean(k + "device", device)
        .putBoolean(k + "exposure", exposure)
        .putBoolean(k + "style", style)
        .putString(k + "signature", signature)
        .apply();
  }
}
