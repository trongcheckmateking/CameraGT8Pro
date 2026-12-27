package vn.netgt.camera;

import android.content.Context;
import java.io.*;
import java.nio.charset.StandardCharsets;
import org.json.*;

/** Preset and immutable settings shared between the preview and each capture. */
final class Look {
  static final class Library {
    final String[] groups, labels, codes;
    final double[][] coefficients;
    final int[][] bands;
    final String[] lights = new String[4];
    final int[] lightTone = new int[4], lightChroma = new int[4];

    Library(Context app) throws IOException, JSONException {
      ByteArrayOutputStream stream = new ByteArrayOutputStream();
      try (InputStream in = app.getAssets().open("presets.json")) {
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) != -1) stream.write(buf, 0, n);
      }
      JSONObject doc = new JSONObject(new String(stream.toByteArray(), StandardCharsets.UTF_8));
      JSONArray soft = doc.getJSONArray("lights");
      for (int i = 0; i < lights.length; i++) {
        JSONArray item = soft.getJSONArray(i);
        lights[i] = item.getString(0);
        lightTone[i] = item.getInt(1);
        lightChroma[i] = item.getInt(2);
      }
      JSONArray family = doc.getJSONArray("groups"), styles = doc.getJSONArray("styles");
      if (family.length() != Engine.values().length
          || styles.length() != family.length() * Engine.STYLES)
        throw new IOException("Incomplete styles");
      groups = new String[family.length()];
      for (int i = 0; i < groups.length; i++) groups[i] = family.getString(i);
      labels = new String[styles.length()];
      codes = new String[labels.length];
      coefficients = new double[labels.length][9];
      bands = new int[labels.length][5];
      for (int i = 0; i < labels.length; i++) {
        JSONArray entry = styles.getJSONArray(i);
        codes[i] = entry.getString(0);
        labels[i] = entry.getString(1);
        String[] stops = doc.getJSONObject("bands").getString(codes[i]).split(" ");
        if (stops.length != 5) throw new IOException("Incomplete color band");
        for (int k = 0; k < 5; k++) bands[i][k] = android.graphics.Color.parseColor("#" + stops[k]);
        for (int j = 0; j < 9; j++) coefficients[i][j] = entry.getDouble(j + 2);
      }
    }

    // Use an existing atlas at zero mix so the two axes work without selecting a film.
    Look standard(Engine engine, int tone, int chroma) {
      if (tone == 0 && chroma == 0) return null;
      return new Look(
          engine.first(), "STD", "Tiêu chuẩn", 0, tone, chroma, coefficients[engine.first()]);
    }

    // Bake the optional light adjustment into the capture, never into the editable style.
    Look illuminated(Look selected, Engine engine, int light) {
      if (light <= 0 || light >= lights.length) return selected;
      if (styleId(selected) < 0)
        return new Look(
            engine.first(),
            "SL" + light,
            lights[light],
            0,
            lightTone[light] + (selected == null ? 0 : selected.tone),
            lightChroma[light] + (selected == null ? 0 : selected.chroma),
            coefficients[engine.first()]);
      return get(
          selected.id,
          selected.amount,
          selected.tone + lightTone[light],
          selected.chroma + lightChroma[light]);
    }

    Look get(int i, int value, int tone, int chroma) {
      return new Look(i, codes[i], labels[i], value, tone, chroma, coefficients[i]);
    }
  }

  final int id, amount, tone, chroma;
  final String code, name;
  final double[] recipe;

  Look(int id, String code, String name, int value, int tone, int color, double[] recipe) {
    this.id = id;
    this.code = code;
    this.name = name;
    this.recipe = recipe;
    this.amount = Math.max(0, Math.min(100, value));
    this.tone = Math.max(-100, Math.min(100, tone));
    this.chroma = Math.max(-100, Math.min(100, color));
  }

  static int styleId(Look l) {
    return l == null || "STD".equals(l.code) ? -1 : l.id;
  }

  boolean active() {
    return amount > 0 || tone != 0 || chroma != 0;
  }

  String metadata() {
    return code + " A" + amount + " T" + tone + " C" + chroma;
  }
}
