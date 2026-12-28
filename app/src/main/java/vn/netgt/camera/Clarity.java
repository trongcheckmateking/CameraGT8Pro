package vn.netgt.camera;

import static android.media.ExifInterface.*;

import android.content.Context;
import android.graphics.*;
import android.media.ExifInterface;
import java.io.*;
import java.nio.file.Files;

final class Clarity {
  static final class Saved {
    final MediaFiles file;
    final String status;

    Saved(MediaFiles f, String s) {
      file = f;
      status = s;
    }
  }

  static Saved original(Context context, byte[] data, String why) throws Exception {
    return new Saved(MediaFiles.save(context, "jpg", out -> out.write(data)), why);
  }

  static Saved save(Context context, byte[] data, boolean active, boolean portrait, boolean both)
      throws Exception {
    return save(context, data, active, portrait, both, null);
  }

  static Saved save(
      Context context, byte[] data, boolean active, boolean portrait, boolean both, Look look)
      throws Exception {
    return save(context, data, active, portrait, both, look, null);
  }

  static Saved save(
      Context context,
      byte[] data,
      boolean active,
      boolean portrait,
      boolean both,
      Look look,
      Shot shot)
      throws Exception {
    return save(context, data, active, portrait, both, look, shot, Engine.GT);
  }

  static Saved save(
      Context context,
      byte[] data,
      boolean active,
      boolean portrait,
      boolean both,
      Look look,
      Shot shot,
      Engine engine)
      throws Exception {
    return save(context, data, active, portrait, both, look, shot, engine, 1);
  }

  static Saved save(
      Context context,
      byte[] data,
      boolean active,
      boolean portrait,
      boolean both,
      Look look,
      Shot shot,
      Engine engine,
      float cropFactor)
      throws Exception {
    return save(context, data, active, portrait, both, look, shot, engine, cropFactor, false);
  }

  static Saved save(
      Context context,
      byte[] data,
      boolean active,
      boolean portrait,
      boolean both,
      Look look,
      Shot shot,
      Engine engine,
      float cropFactor,
      boolean mirror)
      throws Exception {
    boolean cropped = cropFactor > 1;
    String fallback = cropped ? "Chỉ lưu JPEG gốc, chưa cắt zoom · " : "Giữ gốc · ";
    boolean spatial = shot != null && shot.light != Optics.Light.OFF;
    boolean print = shot != null && (mirror || shot.square || shot.xpan || shot.frame.paper != 0);
    boolean colored = look != null && look.active();
    if (engine == Engine.GT && !active && !colored && !spatial && !print && !cropped)
      return original(context, data, "JPEG");
    Bitmap bmp = null;
    File temp = null;
    MediaFiles copy = null;
    try {
      BitmapFactory.Options opt = new BitmapFactory.Options();
      opt.inJustDecodeBounds = true;
      BitmapFactory.decodeByteArray(data, 0, data.length, opt);
      Rect roi = cropped ? PhotoZoom.center(opt.outWidth, opt.outHeight, cropFactor) : null;
      long pixels =
          roi == null ? (long) opt.outWidth * opt.outHeight : (long) roi.width() * roi.height();
      boolean wide =
          !Bitmap.Config.ARGB_8888.equals(opt.outConfig) && opt.outConfig != null
              || opt.outColorSpace != null && !opt.outColorSpace.isSrgb();
      if (pixels > 16500000 || pixels <= 0 || wide && !cropped && !mirror)
        return original(context, data, fallback + "kích thước / màu");
      if (wide) {
        opt.inPreferredColorSpace = ColorSpace.get(ColorSpace.Named.SRGB);
        opt.inPreferredConfig = Bitmap.Config.ARGB_8888;
        both = true;
      }
      Runtime runtime = Runtime.getRuntime();
      long headroom = runtime.maxMemory() - runtime.totalMemory() + runtime.freeMemory();
      if (!Optics.memoryFits(pixels, print, headroom))
        return original(context, data, fallback + "bộ nhớ thấp");
      opt.inJustDecodeBounds = false;
      ExifInterface src = new ExifInterface(new ByteArrayInputStream(data));
      if (shot != null) shot = shot.withExif(src);
      int strength = 0;
      Optics.Profile profile = null;
      Optics.Sky sky = spatial && shot.texture && !portrait ? new Optics.Sky() : null;
      Optics.Veil veil = active && spatial && shot.smart ? new Optics.Veil() : null;
      int skyShift = 0;
      if (active || spatial) {
        opt.inSampleSize = 8;
        bmp = PhotoZoom.decode(data, opt, roi);
        int[] hist = new int[256], row = new int[bmp.getWidth()];
        for (int y = 0; y < bmp.getHeight(); y++) {
          bmp.getPixels(row, 0, row.length, 0, y, row.length, 1);
          for (int p : row) {
            hist[Tone.luma(p)]++;
            if (sky != null) sky.sample(p);
            if (veil != null) veil.sample(p);
          }
        }
        int total = bmp.getWidth() * bmp.getHeight();
        if (active) strength = Tone.strength(hist, total, portrait);
        if (spatial) {
          float dark =
              Optics.darkness(
                  shot.light,
                  shot.night,
                  shot.iso,
                  shot.exposure,
                  Tone.percentile(hist, total, 50));
          profile =
              new Optics.Profile(
                  shot.lens, dark, portrait, shot.texture, engine, shot.zoom, shot.uncertain);
          strength = profile.veil(strength, Tone.percentile(hist, total, 50));
          if (veil != null) strength = veil.adjust(strength, hist, profile, engine, portrait);
          spatial = !profile.bypass();
          if (sky != null) skyShift = sky.correction(shot.lens, dark, total);
        }
        bmp.recycle();
        bmp = null;
      }
      if (engine == Engine.GT && strength == 0 && !colored && !spatial && !print && !cropped)
        return original(context, data, "Giữ gốc · không cần chỉnh");
      opt.inSampleSize = 1;
      boolean adjust = engine != Engine.GT || strength > 0 || colored || spatial || skyShift != 0;
      opt.inMutable = adjust;
      bmp = PhotoZoom.decode(data, opt, roi);
      if (android.os.Build.VERSION.SDK_INT >= 34 && bmp.hasGainmap()) {
        if (!print && !cropped) return original(context, data, "Giữ gốc · HDR");
        both = true;
        bmp.setGainmap(null);
      }
      int w = bmp.getWidth(), h = bmp.getHeight();
      if (adjust) {
        FilmCube render = engine == Engine.GT ? null : FilmCube.render(engine);
        FilmCube cube = colored ? FilmCube.forRecipe(look.recipe) : null;
        int[] block = new int[w * 64], map = Tone.offsets(strength);
        int[] strip = spatial ? new int[w * 66] : null, carry = spatial ? new int[w] : null;
        for (int y = 0; y < h; y += 64) {
          int count = Math.min(64, h - y);
          if (spatial) {
            bmp.getPixels(strip, w, w, 0, y, w, count);
            if (y == 0) System.arraycopy(strip, w, strip, 0, w);
            else System.arraycopy(carry, 0, strip, 0, w);
            if (y + count < h) bmp.getPixels(strip, (count + 1) * w, w, 0, y + count, w, 1);
            else System.arraycopy(strip, count * w, strip, (count + 1) * w, w);
            System.arraycopy(strip, count * w, carry, 0, w);
            profile.rows(strip, block, w, count);
          } else bmp.getPixels(block, 0, w, 0, y, w, count);
          if (skyShift != 0)
            for (int k = 0; k < w * count; k++) block[k] = Optics.Sky.adjust(block[k], skyShift);
          if (strength > 0)
            for (int k = 0; k < w * count; k++) block[k] = Tone.adjust(block[k], map);
          if (render != null) render.apply(block, w * count, 100, 0, 0);
          if (colored) cube.apply(block, w * count, look.amount, look.tone, look.chroma);
          bmp.setPixels(block, 0, w, 0, y, w, count);
        }
      }
      if (print) {
        int orientation = src.getAttributeInt(TAG_ORIENTATION, 1);
        if (mirror) orientation = FilmPrint.reflected(orientation);
        Bitmap paper = FilmPrint.compose(bmp, orientation, shot, look, android.os.Build.MODEL);
        bmp.recycle();
        bmp = paper;
      }
      temp = File.createTempFile("netgt", ".jpg", context.getCacheDir());
      try (FileOutputStream out = new FileOutputStream(temp)) {
        if (!bmp.compress(Bitmap.CompressFormat.JPEG, 98, out)) throw new IOException("JPEG");
      }
      bmp.recycle();
      bmp = null;
      ExifInterface dst = new ExifInterface(temp);
      String[] keys = {
        TAG_ORIENTATION,
        TAG_DATETIME,
        TAG_DATETIME_ORIGINAL,
        TAG_DATETIME_DIGITIZED,
        TAG_MAKE,
        TAG_MODEL,
        TAG_F_NUMBER,
        TAG_FOCAL_LENGTH,
        TAG_EXPOSURE_TIME,
        TAG_ISO_SPEED_RATINGS,
        TAG_FLASH,
        TAG_WHITE_BALANCE,
        TAG_EXPOSURE_BIAS_VALUE,
        TAG_FOCAL_LENGTH_IN_35MM_FILM
      };
      for (String key : keys)
        if (src.getAttribute(key) != null) dst.setAttribute(key, src.getAttribute(key));
      if (print) dst.setAttribute(TAG_ORIENTATION, "1");
      String profileTag =
          profile == null
              ? ""
              : " "
                  + profile.lens
                  + (shot.physical ? "" : "~")
                  + " N"
                  + Math.round(profile.dark * 100)
                  + " S"
                  + skyShift;
      String suffix =
          (shot != null && shot.xpan ? "_XPAN" : shot != null && shot.square ? "_SQ" : "")
              + (shot != null && shot.frame.paper > 0 ? "_FRAME" : "")
              + (colored ? "_" + look.code : "");
      if (mirror) suffix += "_MIRROR";
      if (cropped) suffix += "_Z" + Math.round(shot.zoom * 10);
      if (suffix.isEmpty())
        suffix = engine != Engine.GT ? "_" + engine.name() : profile != null ? "_GT" : "_TRONG";
      dst.setAttribute(
          TAG_SOFTWARE,
          "NetGT Lab "
              + MainActivity.VERSION
              + " "
              + engine.name()
              + " D"
              + strength
              + profileTag
              + (cropped ? " CROP" + cropFactor + "x" : "")
              + (colored ? " " + look.metadata() : "")
              + suffix);
      dst.saveAttributes();
      File image = temp;
      String base = "NET_" + MediaFiles.stamp();
      if (both) copy = MediaFiles.save(context, "jpg", base + "_GOC", out -> out.write(data));
      return new Saved(
          MediaFiles.save(context, "jpg", base + suffix, out -> Files.copy(image.toPath(), out)),
          (cropped ? "Zoom số " + Math.round(shot.zoom * 10) / 10f + "× · " : "")
              + (shot != null && shot.xpan ? "XPan · " : "")
              + (colored ? look.code + " · " : "")
              + (profile != null
                  ? (shot.physical ? "" : "≈")
                      + Shot.label(profile.lens)
                      + (profile.dark > .5f ? " · Đêm" : " · Ngày")
                  : mirror
                      ? "Ảnh qua gương"
                      : print ? "Khung" : colored ? look.name : "Trong · " + strength)
              + (both ? " + gốc" : ""));
    } catch (Exception | OutOfMemoryError error) {
      if (copy != null) return new Saved(copy, fallback + "bỏ qua xử lý");
      return original(context, data, fallback + "bỏ qua xử lý");
    } finally {
      if (bmp != null) bmp.recycle();
      if (temp != null) temp.delete();
    }
  }
}
