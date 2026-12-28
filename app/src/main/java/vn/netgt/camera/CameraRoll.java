package vn.netgt.camera;

import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.net.Uri;
import android.provider.MediaStore;
import android.util.Size;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Oldest first. A shot gets a stable slot before Camera2 is called. Only the UI thread owns slots.
 * Workers return pixels for one specific slot and source.
 */
final class CameraRoll {
  static final int LIMIT = 60;

  static final class Item {
    final int ticket;
    final long taken;
    Uri uri;
    String name, error;
    boolean writing, thumbBusy, unavailable;
    Bitmap thumb, preview;
    int loaded, loading;

    Item(int ticket, long taken) {
      this.ticket = ticket;
      this.taken = taken;
    }

    boolean pending() {
      return uri == null && error == null;
    }

    boolean video() {
      return name != null && name.endsWith(".mp4");
    }

    boolean raw() {
      return name != null && name.endsWith(".dng");
    }

    Bitmap image() {
      return preview != null ? preview : thumb;
    }
  }

  private final MainActivity a;
  private final ExecutorService reads = Executors.newSingleThreadExecutor();
  // A disk read for an older image must not delay the first preview of a new capture.
  private final ExecutorService drafts = Executors.newSingleThreadExecutor();
  final ArrayList<Item> items = new ArrayList<>();
  final PhotoViewer viewer;
  private boolean closed;
  private volatile int newest;
  private volatile int navigation;

  CameraRoll(MainActivity host) {
    a = host;
    viewer = new PhotoViewer(a, this);
  }

  Item latest() {
    return items.isEmpty() ? null : items.get(items.size() - 1);
  }

  Item find(int ticket) {
    for (int i = items.size() - 1; i >= 0; i--) {
      Item item = items.get(i);
      if (item.ticket == ticket) return item;
    }
    return null;
  }

  void begin(int ticket) {
    if (closed) return;
    items.removeIf(i -> i.error != null);
    newest = ticket;
    Item item = new Item(ticket, System.currentTimeMillis());
    items.add(item);
    trim();
    update(item);
  }

  void processing(int ticket, byte[] bytes, Shot.Request shot) {
    Item item = find(ticket);
    if (item == null || closed || !item.pending()) return;
    item.writing = true;
    update(item);
    if (bytes == null || bytes.length > 16 * 1024 * 1024 || headroom() < 48L * 1024 * 1024) return;
    final boolean square = shot != null && shot.square, pan = shot != null && shot.xpan;
    final float crop = shot == null ? 1 : shot.cropFactor;
    final boolean mirror = shot != null && shot.mirror;
    drafts.execute(
        () -> {
          if (newest != ticket) return;
          try {
            Bitmap quick = decodeDraft(bytes, square, pan, crop, mirror);
            Bitmap small = small(quick);
            a.ui.post(() -> acceptDraft(item, quick, small));
          } catch (IOException | RuntimeException | OutOfMemoryError ignored) {
            // The full JPEG can still be written and opened normally.
          }
        });
  }

  void acceptDraft(Item item, Bitmap quick, Bitmap small) {
    if (closed
        || !items.contains(item)
        || item.error != null
        || item.loaded > 0
        || item.thumb != null) return;
    if (item.pending() || viewer.shown()) item.preview = quick;
    item.thumb = small;
    update(item);
  }

  void committed(int ticket, MediaFiles file) {
    if (closed) return;
    Item item = find(ticket);
    if (item == null) {
      if (latest() != null && latest().ticket > ticket) return;
      item = new Item(ticket, System.currentTimeMillis());
      items.add(item);
    }
    item.uri = file.uri;
    item.name = file.filename;
    item.writing = false;
    item.error = null;
    if (!viewer.shown()) item.preview = null;
    trim();
    update(item);
    if (viewer.shown()) loadWindow();
    else thumbnail(item, true);
  }

  void cancelPending(int ticket) {
    Item item = find(ticket);
    if (item == null || !item.pending() || item.writing) return;
    items.remove(item);
    newest = latest() == null ? -1 : latest().ticket;
    syncButton();
  }

  void interrupted(int ticket) {
    Item item = find(ticket);
    if (item != null && item.pending() && !item.writing) fail(ticket, "Lần chụp bị gián đoạn");
  }

  void fail(int ticket, String why) {
    Item item = find(ticket);
    if (closed || item == null || !item.pending()) return;
    item.error = why;
    item.writing = false;
    item.preview = item.thumb = null;
    update(item);
  }

  void open() {
    if (closed || viewer.shown() || a.recording) return;
    Item item = latest();
    if (a.busy && (item == null || !item.pending())) return;
    if (item == null) {
      a.say("Chưa có ảnh trong DCIM/NetGT");
      return;
    }
    a.zoomRow.cancel();
    a.layout.framing.stop();
    viewer.show(item);
  }

  private void update(Item item) {
    if (item == latest()) syncButton();
    if (viewer.shown()) viewer.changed(item);
  }

  void syncButton() {
    Item item = latest();
    boolean waiting = item != null && item.pending();
    Bitmap thumb = item == null ? null : item.thumb;
    String label =
        waiting ? (item.writing ? "Xem ảnh đang lưu" : "Xem ảnh đang chụp") : "Xem ảnh và video";
    for (Glyph icon : new Glyph[] {a.album, a.layout.panAlbum}) {
      boolean arrived = thumb != null && icon.thumb != thumb;
      icon.thumb = thumb;
      icon.saving = (waiting && item.writing) || a.pendingJpegs > 0;
      icon.setContentDescription(label);
      icon.invalidate();
      if (arrived && icon.isShown() && !viewer.shown()) Motion.enter(icon, 0, a.dp(5));
    }
  }

  private void trim() {
    while (items.size() > LIMIT) items.remove(0);
  }

  static long headroom() {
    Runtime r = Runtime.getRuntime();
    return r.maxMemory() - r.totalMemory() + r.freeMemory();
  }

  private static Bitmap scaled(ImageDecoder.Source src, int bound) throws IOException {
    // ImageDecoder applies EXIF orientation, including mirrored images.
    return ImageDecoder.decodeBitmap(
        src,
        (decoder, info, source) -> {
          Size size = info.getSize();
          int w = size.getWidth(), h = size.getHeight();
          float scale = Math.min(1f, (float) bound / Math.max(w, h));
          decoder.setTargetSize(
              Math.max(1, Math.round(w * scale)), Math.max(1, Math.round(h * scale)));
          decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
        });
  }

  static Bitmap decodeDraft(byte[] data, boolean square, boolean pan) throws IOException {
    return decodeDraft(data, square, pan, 1);
  }

  static Bitmap decodeDraft(byte[] data, boolean square, boolean pan, float crop)
      throws IOException {
    return decodeDraft(data, square, pan, crop, false);
  }

  static Bitmap decodeDraft(byte[] data, boolean square, boolean pan, float crop, boolean mirror)
      throws IOException {
    Bitmap raw = scaled(ImageDecoder.createSource(ByteBuffer.wrap(data)), 960);
    if (mirror)
      raw =
          Bitmap.createBitmap(
              raw, 0, 0, raw.getWidth(), raw.getHeight(), FilmPrint.upright(2), false);
    if (crop > 1) {
      Rect c = PhotoZoom.center(raw.getWidth(), raw.getHeight(), crop);
      raw = Bitmap.createBitmap(raw, c.left, c.top, c.width(), c.height());
    }
    if (!square && !pan) return raw;
    int w = raw.getWidth(), h = raw.getHeight();
    float ratio = pan ? 65f / 24f : 1f;
    int cw = Math.min(w, Math.max(1, Math.round(h * ratio)));
    int ch = Math.min(h, Math.max(1, Math.round(w / ratio)));
    return Bitmap.createBitmap(raw, (w - cw) / 2, (h - ch) / 2, cw, ch);
  }

  static Bitmap small(Bitmap b) {
    int w = b.getWidth(), h = b.getHeight(), s = Math.min(w, h);
    Bitmap out = Bitmap.createBitmap(144, 144, Bitmap.Config.ARGB_8888);
    int x = (w - s) / 2, y = (h - s) / 2;
    new Canvas(out)
        .drawBitmap(
            b,
            new Rect(x, y, x + s, y + s),
            new Rect(0, 0, 144, 144),
            new Paint(Paint.FILTER_BITMAP_FLAG));
    return out;
  }

  // Keep one detailed image and the two neighbors. In-flight reads from an
  // earlier swipe may not overwrite the current page or retain an off-screen bitmap.
  void loadWindow() {
    if (closed || !viewer.shown()) return;
    int center = items.indexOf(viewer.current);
    if (center < 0) return;
    int token = ++navigation;
    for (int i = 0; i < items.size(); i++) {
      Item it = items.get(i);
      if (!it.pending() && (Math.abs(i - center) > 1 || i != center && it.loaded > 1200)) {
        it.preview = null;
        it.loaded = 0;
      }
      it.loading = 0;
    }
    int bound = headroom() < 80L * 1024 * 1024 ? 1360 : 2400;
    for (int offset : new int[] {0, -1, 1}) {
      int pos = center + offset;
      if (pos >= 0 && pos < items.size()) load(items.get(pos), offset == 0 ? bound : 1000, token);
    }
    for (int i = Math.max(0, center - 6); i <= Math.min(items.size() - 1, center + 6); i++)
      thumbnail(items.get(i));
  }

  private void load(Item item, int bound, int token) {
    if (item.uri == null || item.unavailable || item.loaded >= bound || item.loading >= bound)
      return;
    Uri source = item.uri;
    boolean poster = item.video() || item.raw();
    item.loading = bound;
    reads.execute(
        () -> {
          if (token != navigation) return;
          Bitmap result = null, thumb = null;
          try {
            result =
                poster
                    ? a.getContentResolver().loadThumbnail(source, new Size(bound, bound), null)
                    : scaled(ImageDecoder.createSource(a.getContentResolver(), source), bound);
            if (result != null) thumb = small(result);
          } catch (IOException | RuntimeException | OutOfMemoryError unreadable) {
            // A DNG thumbnail can be unavailable. Keep the option to open in another app.
          }
          Bitmap full = result, small = thumb;
          a.ui.post(
              () -> {
                if (closed || token != navigation || !viewer.shown() || !source.equals(item.uri))
                  return;
                item.loading = 0;
                if (full == null) item.unavailable = true;
                else {
                  item.preview = full;
                  item.loaded = bound;
                  if (small != null) item.thumb = small;
                }
                update(item);
              });
        });
  }

  private void thumbnail(Item item) {
    thumbnail(item, false);
  }

  private void thumbnail(Item item, boolean replaceDraft) {
    if ((!replaceDraft && item.thumb != null)
        || item.thumbBusy
        || item.uri == null
        || item.unavailable
        || item.loading > 0) return;
    Uri source = item.uri;
    item.thumbBusy = true;
    reads.execute(
        () -> {
          Bitmap result = null;
          try {
            result = a.getContentResolver().loadThumbnail(source, new Size(160, 160), null);
          } catch (IOException | RuntimeException | OutOfMemoryError ignored) {
          }
          Bitmap value = result;
          a.ui.post(
              () -> {
                item.thumbBusy = false;
                if (closed
                    || value == null
                    || item.loaded > 0
                    || (!replaceDraft && item.thumb != null)
                    || !items.contains(item)) return;
                item.thumb = value;
                update(item);
              });
        });
  }

  void leave() {
    navigation++;
    for (Item item : items) {
      if (!item.pending()) item.preview = null;
      item.loaded = item.loading = 0;
      item.unavailable = false;
    }
    items.removeIf(i -> i.error != null);
    syncButton();
    if (latest() != null) thumbnail(latest());
  }

  void restore() {
    reads.execute(
        () -> {
          ArrayList<Item> found = new ArrayList<>();
          try (Cursor c =
              a.getContentResolver()
                  .query(
                      MediaStore.Files.getContentUri("external"),
                      new String[] {"_id", "_display_name", "date_added", "media_type"},
                      "relative_path = ? AND owner_package_name = ? AND is_pending = 0 AND"
                          + " media_type IN (1,3)",
                      new String[] {"DCIM/NetGT/", a.getPackageName()},
                      "date_added DESC, _id DESC")) {
            while (c != null && found.size() < LIMIT && c.moveToNext()) {
              String n = c.getString(1);
              if (n == null || !n.startsWith("NET_") || n.endsWith("_GOC.jpg")) continue;
              Item item = new Item(-found.size() - 1, c.getLong(2) * 1000L);
              item.name = n;
              Uri collection =
                  c.getInt(3) == 3
                      ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                      : MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
              item.uri = ContentUris.withAppendedId(collection, c.getLong(0));
              found.add(item);
            }
          } catch (RuntimeException ignored) {
            return;
          }
          if (found.isEmpty()) return;
          a.ui.post(
              () -> {
                if (closed) return;
                for (Item old : found) {
                  boolean duplicate = false;
                  for (Item item : items)
                    if (old.uri.equals(item.uri)) {
                      duplicate = true;
                      break;
                    }
                  if (!duplicate) items.add(0, old);
                }
                trim();
                syncButton();
                if (viewer.shown()) {
                  viewer.changed(viewer.current);
                  loadWindow();
                } else thumbnail(latest());
              });
        });
  }

  void destroy() {
    closed = true;
    navigation++;
    newest = -1;
    viewer.dispose();
    items.clear();
    drafts.shutdownNow();
    reads.shutdownNow();
  }
}
