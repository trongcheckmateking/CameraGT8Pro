package vn.netgt.camera;

import static vn.netgt.camera.Glyph.*;

import android.animation.ValueAnimator;
import android.app.AlertDialog;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import vn.netgt.camera.CameraRoll.Item;

/** Full-screen review lives above the camera, so opening it doesn't pause a pending capture. */
final class PhotoViewer extends FrameLayout {
  final MainActivity a;
  final CameraRoll roll;
  final PhotoPager pager;
  final LinearLayout header, footer, strip;
  final TextView title, time, count, state;
  final View share, info, external, play;
  final ImageView[] tiles = new ImageView[7];
  Item current;
  private boolean chrome = true, closing;
  private ValueAnimator reveal;
  private Runnable unregister;

  @android.annotation.TargetApi(33)
  private void registerBack() {
    android.window.OnBackInvokedCallback callback = this::back;
    android.window.OnBackInvokedDispatcher dispatcher = a.getOnBackInvokedDispatcher();
    dispatcher.registerOnBackInvokedCallback(
        android.window.OnBackInvokedDispatcher.PRIORITY_OVERLAY, callback);
    unregister = () -> dispatcher.unregisterOnBackInvokedCallback(callback);
  }

  private void releaseBack() {
    if (unregister != null) unregister.run();
    unregister = null;
  }

  private int topInset, bottomInset;
  private final Runnable rest = () -> parkIfIdle();

  PhotoViewer(MainActivity host, CameraRoll model) {
    super(host);
    a = host;
    roll = model;
    setVisibility(GONE);
    setClickable(true);
    setAccessibilityPaneTitle("Xem ảnh");
    pager = new PhotoPager(this);
    addView(pager, new FrameLayout.LayoutParams(-1, -1));
    header = a.line(false);
    header.setPadding(a.dp(10), 0, a.dp(10), 0);
    header.setBackground(
        new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM, new int[] {0xf0000000, 0x00000000}));
    Glyph back = new Glyph(a, BACK, "Quay lại máy ảnh");
    back.setOnClickListener(v -> dismiss());
    header.addView(back, a.lp(64, 54, 0));
    LinearLayout date = a.line(true);
    title = a.label("", 16, INK);
    time = a.label("", 12, 0xffbdbdbd);
    date.addView(title, a.lp(-1, 26, 0));
    date.addView(time, a.lp(-1, 20, 0));
    header.addView(date, a.lp(0, 56, 1));
    count = a.label("", 13, INK);
    header.addView(count, a.lp(64, 48, 0));
    addView(header, a.overlay(-1, 74, Gravity.TOP, 0));
    footer = a.line(true);
    footer.setBackground(
        new GradientDrawable(
            GradientDrawable.Orientation.BOTTOM_TOP,
            new int[] {0xff000000, 0xf0000000, 0x00000000}));
    strip = a.line(false);
    for (int k = 0; k < tiles.length; k++) {
      ImageView tile = new ImageView(a);
      tiles[k] = tile;
      tile.setScaleType(ImageView.ScaleType.CENTER_CROP);
      tile.setClipToOutline(true);
      tile.setPadding(a.dp(2), a.dp(2), a.dp(2), a.dp(2));
      tile.setCropToPadding(true);
      tile.setOnClickListener(
          v -> {
            Item item = (Item) v.getTag();
            if (item != null && !closing) select(item);
          });
      LinearLayout.LayoutParams p = a.lp(36, 44, 0);
      p.setMargins(a.dp(2), 0, a.dp(2), 0);
      strip.addView(tile, p);
    }
    footer.addView(strip, a.lp(-1, 60, 0));
    LinearLayout actions = a.line(false);
    share = action(actions, SHARE, "Chia sẻ", () -> send(true));
    info = action(actions, INFO, "Chi tiết", this::details);
    external = action(actions, EXTERNAL, "Mở bằng", () -> send(false));
    footer.addView(actions, a.lp(-1, 70, 0));
    addView(footer, a.overlay(-1, 136, Gravity.BOTTOM, 0));

    state = a.chip("", INK, 0xd5202020);
    state.setSingleLine(false);
    state.setPadding(a.dp(14), a.dp(9), a.dp(14), a.dp(9));
    addView(state, a.overlay(-2, -2, Gravity.CENTER, 0));
    play = new Glyph(a, PLAY, "Phát video");
    play.setBackground(a.bg(0xb0000000, 32));
    play.setOnClickListener(v -> send(false));
    addView(play, a.overlay(60, 60, Gravity.CENTER, 0));

    setOnApplyWindowInsetsListener(
        (v, insets) -> {
          Insets in =
              insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
          topInset = in.top;
          bottomInset = in.bottom;
          setPadding(in.left, 0, in.right, 0);
          fitBars();
          return insets;
        });
  }

  private View action(LinearLayout row, int icon, String label, Runnable handler) {
    LinearLayout button = a.line(true);
    button.setContentDescription(label);
    button.addView(new Glyph(a, icon, label), a.lp(32, 34, 0));
    button.addView(a.label(label, 12, INK), a.lp(-1, 21, 0));
    button.setOnClickListener(v -> handler.run());
    row.addView(button, a.lp(0, 66, 1));
    return button;
  }

  @Override
  protected void onSizeChanged(int w, int h, int oldW, int oldH) {
    super.onSizeChanged(w, h, oldW, oldH);
    fitBars();
  }

  private void fitBars() {
    boolean wide = getWidth() > getHeight();
    int top = Math.max(a.dp(wide ? 0 : 16), topInset);
    if (header.getLayoutParams().height == top + a.dp(wide ? 58 : 74)
        && footer.getLayoutParams().height == bottomInset + a.dp(wide ? 76 : 136)
        && header.getPaddingTop() == top
        && footer.getPaddingBottom() == bottomInset) return;
    header.setPadding(a.dp(10), top, a.dp(10), 0);
    header.getLayoutParams().height = top + a.dp(wide ? 58 : 74);
    footer.setPadding(0, 0, 0, bottomInset);
    footer.getLayoutParams().height = bottomInset + a.dp(wide ? 76 : 136);
    strip.setVisibility(wide ? GONE : VISIBLE);
    requestLayout();
  }

  boolean shown() {
    return getVisibility() == VISIBLE;
  }

  void show(Item item) {
    if (shown()) return;
    current = item;
    closing = false;
    chrome = true;
    setVisibility(VISIBLE);
    if (android.os.Build.VERSION.SDK_INT >= 33) registerBack();
    requestApplyInsets();
    cameraRoot().setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    pager.reset();
    render();
    roll.loadWindow();
    transition(true);
    postDelayed(rest, a.torch ? 0 : 8000);
  }

  View cameraRoot() {
    return ((ViewGroup) getParent()).getChildAt(0);
  }

  private void parkIfIdle() {
    if (!shown() || closing || !a.resumed) return;
    if (a.busy || a.recording) {
      postDelayed(rest, 600);
      return;
    }
    if (a.device != null) a.closeDevice();
  }

  void changed(Item item) {
    if (!shown()) return;
    if (item == current) {
      pager.replace(item.image());
      render();
    } else {
      for (ImageView tile : tiles) if (tile.getTag() == item) tile.setImageBitmap(item.thumb);
    }
    pager.invalidate();
    if (!a.busy && a.torch) {
      removeCallbacks(rest);
      post(rest);
    }
  }

  void select(Item item) {
    if (!shown() || closing || !roll.items.contains(item)) return;
    current = item;
    pager.reset();
    render();
    roll.loadWindow();
  }

  Item neighbor(int step) {
    int i = roll.items.indexOf(current);
    int n = i + step;
    return i < 0 || n < 0 || n >= roll.items.size() ? null : roll.items.get(n);
  }

  private void render() {
    if (current == null) return;
    int index = roll.items.indexOf(current);
    Date shot = new Date(current.taken);
    title.setText(
        android.text.format.DateUtils.isToday(current.taken)
            ? "Hôm nay"
            : new SimpleDateFormat("dd/MM/yyyy", Locale.US).format(shot));
    time.setText(new SimpleDateFormat("HH:mm:ss", Locale.US).format(shot));
    count.setText((index + 1) + " / " + roll.items.size());
    String text = null;
    if (current.error != null) text = current.error;
    else if (current.pending()) text = current.writing ? "Đang xử lý ảnh…" : "Đang chụp…";
    else if (current.unavailable && !current.video())
      text = current.raw() ? "DNG · Chọn Mở bằng" : "Không đọc được ảnh đã lưu";
    else if (current.image() == null && !current.video()) text = "Đang mở ảnh…";
    else if (current.raw()) text = "Bản xem trước DNG";
    state.setVisibility(text == null ? GONE : VISIBLE);
    state.setText(text);
    LayoutParams pos = (LayoutParams) state.getLayoutParams();
    boolean picture = current.image() != null;
    pos.gravity = picture ? Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL : Gravity.CENTER;
    pos.bottomMargin = picture ? bottomInset + a.dp(getWidth() > getHeight() ? 83 : 146) : 0;
    state.setLayoutParams(pos);
    play.setVisibility(current.video() ? VISIBLE : GONE);
    for (View v : new View[] {share, info, external}) {
      v.setEnabled(current.uri != null);
      v.setAlpha(v.isEnabled() ? 1f : .35f);
    }
    int start = Math.max(0, Math.min(index - 3, roll.items.size() - tiles.length));
    for (int j = 0; j < tiles.length; j++) {
      int at = start + j;
      ImageView tile = tiles[j];
      if (at >= roll.items.size()) {
        tile.setVisibility(GONE);
        tile.setTag(null);
        tile.setImageDrawable(null);
        continue;
      }
      Item item = roll.items.get(at);
      tile.setVisibility(VISIBLE);
      tile.setTag(item);
      tile.setContentDescription((item.video() ? "Video " : "Ảnh ") + (at + 1));
      tile.setImageBitmap(item.thumb);
      boolean active = item == current;
      tile.setSelected(active);
      tile.setAlpha(active ? 1f : .72f);
      GradientDrawable frame = a.bg(0xff252525, 6);
      if (active) frame.setStroke(a.dp(2), LIME);
      tile.setBackground(frame);
    }
    pager.setContentDescription(
        (current.video() ? "Video " : "Ảnh ") + (index + 1) + " trên " + roll.items.size());
  }

  void toggleChrome() {
    if (closing) return;
    chrome = !chrome;
    for (View v : new View[] {header, footer}) {
      v.animate().cancel();
      if (chrome) v.setVisibility(VISIBLE);
      v.animate()
          .alpha(chrome ? 1 : 0)
          .setDuration(155)
          .withEndAction(
              () -> {
                if (!chrome) v.setVisibility(INVISIBLE);
              })
          .start();
    }
  }

  void back() {
    if (pager.zoom > 1.01f) pager.zoomAt(1, 0, 0);
    else dismiss();
  }

  void dismiss() {
    if (!shown() || closing) return;
    closing = true;
    removeCallbacks(rest);
    pager.stopMotion();
    transition(false);
  }

  private void transition(boolean opening) {
    if (reveal != null) reveal.cancel();
    header.animate().cancel();
    footer.animate().cancel();
    header.setVisibility(VISIBLE);
    footer.setVisibility(VISIBLE);
    View target = a.mode == MainActivity.XPAN ? a.layout.panAlbum : a.album;
    int[] from = new int[2], root = new int[2];
    target.getLocationInWindow(from);
    getLocationInWindow(root);
    pager.anchorX = from[0] + target.getWidth() * .5f - root[0] - getPaddingLeft();
    pager.anchorY = from[1] + target.getHeight() * .5f - root[1];
    float end = opening ? 1f : 0f;
    float start = opening ? 0 : pager.open;
    if (!ValueAnimator.areAnimatorsEnabled()) {
      progress(end);
      if (!opening) hide();
      return;
    }
    progress(start);
    reveal = ValueAnimator.ofFloat(start, end);
    reveal.setDuration(opening ? 235 : 190);
    reveal.setInterpolator(new DecelerateInterpolator(1.65f));
    reveal.addUpdateListener(
        v -> {
          progress((float) v.getAnimatedValue());
          if (!opening && v.getAnimatedFraction() >= 1f) hide();
        });
    reveal.start();
  }

  private void progress(float progress) {
    pager.open = progress;
    pager.invalidate();
    bars(progress);
  }

  void bars(float opacity) {
    header.setAlpha(chrome ? opacity : 0f);
    footer.setAlpha(chrome ? opacity : 0f);
    state.setAlpha(opacity);
    play.setAlpha(opacity);
  }

  private void hide() {
    if (!shown()) return;
    setVisibility(GONE);
    releaseBack();
    cameraRoot().setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_AUTO);
    current = null;
    pager.reset();
    for (ImageView tile : tiles) {
      tile.setImageDrawable(null);
      tile.setTag(null);
    }
    roll.leave();
    if (a.resumed && a.device == null) a.open();
  }

  void dispose() {
    releaseBack();
    removeCallbacks(rest);
    if (reveal != null) reveal.cancel();
    pager.stopMotion();
  }

  void send(boolean sharing) {
    if (current == null || current.uri == null) return;
    String type =
        current.video() ? "video/mp4" : current.raw() ? "image/x-adobe-dng" : "image/jpeg";
    Intent intent = new Intent(sharing ? Intent.ACTION_SEND : Intent.ACTION_VIEW);
    if (sharing) {
      intent.setType(type).putExtra(Intent.EXTRA_STREAM, current.uri);
      intent.setClipData(ClipData.newRawUri("Nét GT", current.uri));
    } else intent.setDataAndType(current.uri, type);
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    try {
      a.startActivity(Intent.createChooser(intent, sharing ? "Chia sẻ" : "Mở bằng"));
    } catch (RuntimeException e) {
      a.say("Không tìm thấy ứng dụng phù hợp");
    }
  }

  void details() {
    if (current == null || current.uri == null) return;
    new AlertDialog.Builder(a)
        .setTitle("Chi tiết")
        .setMessage(
            current.name
                + "\n\n"
                + new SimpleDateFormat("dd/MM/yyyy   HH:mm:ss", Locale.US)
                    .format(new Date(current.taken))
                + "\n\nDCIM/NetGT")
        .setPositiveButton("Đóng", null)
        .show();
  }
}
