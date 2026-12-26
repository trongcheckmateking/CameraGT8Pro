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
    boolean colored = look != null && look.active();
    if (!active && !colored) return original(context, data, "JPEG");
    Bitmap bmp = null;
    File temp = null;
    MediaFiles copy = null;
    try {
      BitmapFactory.Options opt = new BitmapFactory.Options();
      opt.inJustDecodeBounds = true;
      BitmapFactory.decodeByteArray(data, 0, data.length, opt);
      long pixels = (long) opt.outWidth * opt.outHeight;
      if (pixels > 16500000
          || pixels <= 0
          || !Bitmap.Config.ARGB_8888.equals(opt.outConfig) && opt.outConfig != null
          || opt.outColorSpace != null && !opt.outColorSpace.isSrgb())
        return original(context, data, "Giữ gốc · kích thước / màu");
      opt.inJustDecodeBounds = false;
      int strength = 0;
      if (active) {
        opt.inSampleSize = 8;
        bmp = BitmapFactory.decodeByteArray(data, 0, data.length, opt);
        int[] hist = new int[256], row = new int[bmp.getWidth()];
        for (int y = 0; y < bmp.getHeight(); y++) {
          bmp.getPixels(row, 0, row.length, 0, y, row.length, 1);
          for (int p : row) hist[Tone.luma(p)]++;
        }
        strength = Tone.strength(hist, bmp.getWidth() * bmp.getHeight(), portrait);
        bmp.recycle();
        bmp = null;
      }
      if (strength == 0 && !colored) return original(context, data, "Giữ gốc · không cần chỉnh");
      opt.inSampleSize = 1;
      opt.inMutable = true;
      bmp = BitmapFactory.decodeByteArray(data, 0, data.length, opt);
      if (android.os.Build.VERSION.SDK_INT >= 34 && bmp.hasGainmap())
        return original(context, data, "Giữ gốc · HDR");
      int w = bmp.getWidth(), h = bmp.getHeight();
      FilmCube cube = colored ? new FilmCube(look.recipe) : null;
      int[] block = new int[w * 64], map = Tone.offsets(strength);
      for (int y = 0; y < h; y += 64) {
        int count = Math.min(64, h - y);
        bmp.getPixels(block, 0, w, 0, y, w, count);
        if (strength > 0) for (int k = 0; k < w * count; k++) block[k] = Tone.adjust(block[k], map);
        if (colored) cube.apply(block, w * count, look.amount, look.tone, look.chroma);
        bmp.setPixels(block, 0, w, 0, y, w, count);
      }
      temp = File.createTempFile("netgt", ".jpg", context.getCacheDir());
      try (FileOutputStream out = new FileOutputStream(temp)) {
        if (!bmp.compress(Bitmap.CompressFormat.JPEG, 98, out)) throw new IOException("JPEG");
      }
      bmp.recycle();
      bmp = null;
      ExifInterface src = new ExifInterface(new ByteArrayInputStream(data)),
          dst = new ExifInterface(temp);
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
      dst.setAttribute(
          TAG_SOFTWARE, "NetGT Lab 0.2.0 D" + strength + (colored ? " " + look.metadata() : ""));
      dst.saveAttributes();
      File image = temp;
      String base = "NET_" + MediaFiles.stamp();
      if (both) copy = MediaFiles.save(context, "jpg", base + "_GOC", out -> out.write(data));
      return new Saved(
          MediaFiles.save(
              context,
              "jpg",
              base + (colored ? "_" + look.code : "_TRONG"),
              out -> Files.copy(image.toPath(), out)),
          (colored ? look.code + " · " + look.name : "Trong · " + strength)
              + (both ? " + gốc" : ""));
    } catch (Exception | OutOfMemoryError error) {
      if (copy != null) return new Saved(copy, "Giữ gốc · bỏ qua xử lý");
      return original(context, data, "Giữ gốc · bỏ qua xử lý");
    } finally {
      if (bmp != null) bmp.recycle();
      if (temp != null) temp.delete();
    }
  }
}
