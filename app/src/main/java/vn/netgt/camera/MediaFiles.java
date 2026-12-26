package vn.netgt.camera;

import android.content.*;
import android.net.Uri;
import android.provider.MediaStore;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

final class MediaFiles {
  interface Encoder {
    void write(OutputStream stream) throws Exception;
  }

  private final ContentResolver resolver;
  final Uri uri;
  final String filename;

  MediaFiles(Context ctx, String suffix) throws IOException {
    this(ctx, suffix, null);
  }

  static String stamp() {
    return new SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(new Date());
  }

  MediaFiles(Context ctx, String suffix, String base) throws IOException {
    resolver = ctx.getContentResolver();
    boolean video = suffix.equals("mp4"), report = suffix.equals("json");
    String prefix = report ? "NetGT-Camera2-" : "NET_";
    filename = (base == null ? prefix + stamp() : base) + "." + suffix;
    String mime =
        report
            ? "application/json"
            : video ? "video/mp4" : suffix.equals("dng") ? "image/x-adobe-dng" : "image/jpeg";
    ContentValues values = new ContentValues();
    values.put(MediaStore.MediaColumns.DISPLAY_NAME, filename);
    values.put(MediaStore.MediaColumns.MIME_TYPE, mime);
    values.put(MediaStore.MediaColumns.RELATIVE_PATH, report ? "Download/NetGT" : "DCIM/NetGT");
    values.put(MediaStore.MediaColumns.IS_PENDING, 1);
    uri =
        resolver.insert(
            report
                ? MediaStore.Downloads.EXTERNAL_CONTENT_URI
                : video
                    ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                    : MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            values);
    if (uri == null) throw new IOException("MediaStore không tạo được tệp");
  }

  void commit() throws IOException {
    ContentValues values = new ContentValues();
    values.put(MediaStore.MediaColumns.IS_PENDING, 0);
    if (resolver.update(uri, values, null, null) < 1)
      throw new IOException("Không thể hoàn tất tệp");
  }

  void discard() {
    try {
      resolver.delete(uri, null, null);
    } catch (RuntimeException ignored) {
    }
  }

  static MediaFiles save(Context ctx, String suffix, Encoder encoder) throws Exception {
    return save(ctx, suffix, null, encoder);
  }

  static MediaFiles save(Context ctx, String suffix, String base, Encoder encoder)
      throws Exception {
    MediaFiles item = new MediaFiles(ctx, suffix, base);
    try {
      try (OutputStream out =
          new BufferedOutputStream(
              Objects.requireNonNull(ctx.getContentResolver().openOutputStream(item.uri)))) {
        encoder.write(out);
      }
      item.commit();
      return item;
    } catch (Exception e) {
      item.discard();
      throw e;
    }
  }
}
