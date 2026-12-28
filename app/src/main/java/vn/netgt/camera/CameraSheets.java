package vn.netgt.camera;

import static vn.netgt.camera.Glyph.*;
import static vn.netgt.camera.MainActivity.*;

import android.app.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.hardware.camera2.*;
import android.view.*;
import android.widget.*;

/** Camera shortcuts and settings. A feature is offered only if the app can perform it. */
final class CameraSheets {
  final MainActivity a;
  Dialog sheet;
  LinearLayout list;
  ScrollView scroll;
  final TextView[] tabs = new TextView[3];
  int page;

  CameraSheets(MainActivity host) {
    a = host;
  }

  static final int MUTED = 0xffa5a5a5;

  void close() {
    if (sheet != null) sheet.dismiss();
  }

  private void present(View view, boolean full) {
    close();
    sheet =
        new Dialog(a, android.R.style.Theme_Material_NoActionBar) {
          @Override
          public void onBackPressed() {
            if (full && page == 3) showTab(0);
            else super.onBackPressed();
          }
        };
    sheet.setContentView(view);
    Window w = sheet.getWindow();
    w.setBackgroundDrawableResource(android.R.color.transparent);
    w.setDimAmount(0);
    w.setStatusBarColor(Color.BLACK);
    w.setNavigationBarColor(Color.BLACK);
    sheet.show();
    w.setLayout(-1, -1);
    if (!full) {
      sheet.setOnDismissListener(
          d -> {
            a.tune.setSelected(false);
            a.tune.setBackground(a.bg(0xff0d0d0d, 24));
          });
    }
  }

  void quick() {
    if (a.blocked()) return;
    if (a.mode == XPAN) {
      a.options();
      return;
    }
    if (a.mode != PHOTO) {
      settings(a.mode == VIDEO ? 2 : 1);
      return;
    }
    menu(false);
  }

  void more() {
    if (!a.blocked()) menu(true);
  }

  void menu(boolean modes) {
    a.zoomRow.cancel();
    a.layout.framing.stop();
    FrameLayout veil = new FrameLayout(a);
    veil.setOnClickListener(v -> close());
    LinearLayout card = a.line(true);
    card.setPadding(a.dp(8), a.dp(14), a.dp(8), a.dp(16));
    GradientDrawable bg =
        new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM, new int[] {0xf7232323, 0xfc161616});
    bg.setCornerRadius(a.dp(32));
    bg.setStroke(a.dp(1), 0xff343434);
    card.setBackground(bg);
    FrameLayout.LayoutParams pos = a.overlay(-1, -2, Gravity.BOTTOM, 13);
    pos.bottomMargin = a.dp(32);
    veil.addView(card, pos);
    String[] names =
        modes
            ? new String[] {
              "Đêm", "Ảnh", "Chân dung", "RICOH GR", "Pro", "XPan", "Video", "Độ phân giải"
            }
            : new String[] {
              "Tỷ lệ khung", "Góc chụp", "HDR", "Hẹn giờ", "Chi tiết", "Hình mờ", "Cài đặt"
            };
    boolean hdr = a.hasExtension(PHOTO);
    if (!modes && !hdr) names[2] = "Giữ sáng";
    int[] kinds =
        modes
            ? new int[] {LENS, SHUTTER, SOFT, PALETTE, TUNE, FRAME, OPEN, GRID}
            : new int[] {FORMAT, MARK, hdr ? HDR : SUN, CLOCK, STACK, STAMP, GEAR};
    int[] modesBySlot = {NIGHT, PHOTO, PEOPLE, GR, PRO, XPAN, VIDEO, PHOTO};
    for (int row = 0; row < 2; row++) {
      LinearLayout line = a.line(false);
      for (int col = 0; col < 4; col++) {
        int i = row * 4 + col;
        if (i >= names.length
            || (modes && i == 7 && !a.largerJpeg())
            || (!modes
                && ((i == 2 && !hdr && !a.canProtect())
                    || (i == 4 && a.adapt == Optics.Light.OFF)
                    || (a.vendor != null && i != 2 && i != 3 && i != 6)
                    || (!a.canColor() && (i == 0 || i == 4 || i == 5))))) {
          line.addView(new View(a), a.lp(0, 1, 1));
          continue;
        }
        final int key = i;
        String label = names[i];
        boolean on =
            modes
                ? i == 7 ? a.highRes : modesBySlot[i] == a.mode
                : i == 0
                    ? a.square()
                    : i == 2
                        ? (hdr ? a.vendor != null : a.protect)
                        : i == 3
                            ? a.timerSeconds > 0
                            : i == 4 ? a.detail : i == 5 && a.printStyle.paper != 0;
        if (!modes && i == 3 && on) label = a.timerSeconds + " giây";
        LinearLayout tile = a.line(true);
        tile.setContentDescription(label);
        Glyph icon = new Glyph(a, kinds[i], label);
        icon.dark = on;
        GradientDrawable circle = a.bg(on ? LIME : 0xff303030, 34);
        circle.setStroke(a.dp(1), on ? 0xffffcf55 : 0xff505050);
        if (!modes || on) icon.setBackground(circle);
        int diameter = modes ? 46 : 56;
        tile.addView(icon, a.lp(diameter, diameter, 0));
        tile.addView(a.label(label, 11, INK), a.lp(-1, 28, 0));
        tile.setOnClickListener(
            v -> {
              close();
              if (a.cc == null || a.blocked()) return;
              if (modes) {
                if (key == 7) {
                  if (a.vendor != null && a.mode == PHOTO) {
                    a.say("Tắt HDR từ ROM để đổi độ phân giải");
                    return;
                  }
                  a.selectMode(PHOTO, a.mode != PHOTO || !a.highRes);
                } else a.selectMode(modesBySlot[key]);
              } else if (key == 2 && !hdr) a.toggleProtect();
              else shortcut(key);
            });
        line.addView(tile, a.lp(0, modes ? 92 : 104, 1));
      }
      card.addView(line, a.lp(-1, -2, 0));
    }
    present(veil, false);
    Motion.enter(card, 0, a.dp(52));
    if (!modes) {
      a.tune.setSelected(true);
      a.tune.setBackground(a.bg(Color.WHITE, 24));
    }
  }

  void shortcut(int i) {
    switch (i) {
      case 0:
        if (!a.canColor()) {
          a.say("Chọn JPEG thường để đổi tỉ lệ");
          return;
        }
        a.squarePhoto = !a.squarePhoto;
        save("square", a.squarePhoto);
        a.fit();
        a.say(a.square() ? "Khung 1:1 · Cắt giữa ảnh" : "Khung gốc");
        break;
      case 1:
        a.layout.framing.toggle();
        break;
      case 2:
        a.toggleExtension();
        break;
      case 3:
        timer();
        break;
      case 4:
        if (!a.canColor()) {
          a.say("Chọn JPEG thường để chỉnh chi tiết");
          return;
        }
        a.detail = !a.detail;
        save("detail", a.detail);
        a.say(a.detail ? "Chi tiết phong cảnh" : "Chi tiết tự nhiên");
        break;
      case 5:
        if (a.canColor()) a.chooseBorder();
        else a.say("Chọn JPEG thường để dùng khung");
        break;
      case 6:
        settings(0);
        break;
    }
  }

  void timer() {
    boolean night = a.mode == NIGHT;
    int[] durations = night ? new int[] {0, 2, 3, 10} : new int[] {0, 3, 10};
    new AlertDialog.Builder(a)
        .setTitle("Hẹn giờ")
        .setItems(
            night
                ? new String[] {"Tắt", "2 giây", "3 giây", "10 giây"}
                : new String[] {"Tắt", "3 giây", "10 giây"},
            (d, i) -> {
              int seconds = durations[i];
              if (night) a.nightTimer = seconds == 2;
              a.timerSeconds = seconds == 2 ? 0 : seconds;
              a.refresh();
              a.say(seconds == 0 ? "Đã tắt hẹn giờ" : seconds + " giây");
            })
        .show();
  }

  void save(String k, boolean b) {
    a.prefs.edit().putBoolean(k, b).apply();
  }

  void settings(int tab) {
    if (a.blocked()) return;
    a.zoomRow.cancel();
    a.layout.framing.stop();
    LinearLayout root = a.line(true);
    root.setBackgroundColor(Color.BLACK);
    root.setPadding(a.dp(17), a.dp(20), a.dp(17), a.dp(16));
    LinearLayout head = a.line(false);
    Glyph back = new Glyph(a, BACK, "Quay lại");
    back.setBackground(a.bg(0xff202020, 24));
    back.setOnClickListener(
        v -> {
          if (page == 3) showTab(0);
          else close();
        });
    head.addView(back, a.lp(44, 44, 0));
    TextView title = a.label("Cài đặt", 20, INK);
    title.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
    title.setPadding(a.dp(12), 0, 0, 0);
    head.addView(title, a.lp(0, -1, 1));
    root.addView(head, a.lp(-1, 64, 0));
    LinearLayout rail = a.line(false);
    rail.setPadding(a.dp(4), a.dp(4), a.dp(4), a.dp(4));
    rail.setBackground(a.bg(0xff191919, 25));
    for (int k = 0; k < 3; k++) {
      final int id = k;
      TextView item = tabs[k] = a.label(new String[] {"Chung", "Ảnh", "Video"}[k], 17, INK);
      item.setOnClickListener(v -> showTab(id));
      rail.addView(item, a.lp(0, -1, 1));
    }
    root.addView(rail, a.lp(-1, 46, 0));
    scroll = new ScrollView(a);
    scroll.setVerticalScrollBarEnabled(false);
    list = a.line(true);
    list.setGravity(Gravity.TOP);
    list.setPadding(0, a.dp(16), 0, a.dp(32));
    scroll.addView(list);
    root.addView(scroll, a.lp(-1, 0, 1));
    showTab(tab);
    present(root, true);
    Motion.enter(root, a.dp(28), 0);
  }

  LinearLayout group(String label) {
    if (!label.isEmpty()) {
      TextView header = a.label(label, 13, 0xff979797);
      header.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
      header.setPadding(a.dp(16), 0, 0, 0);
      list.addView(header, a.lp(-1, 36, 0));
    }
    LinearLayout group = a.line(true);
    group.setBackground(a.bg(0xff1d1d1d, 24));
    group.setPadding(a.dp(17), a.dp(4), a.dp(17), a.dp(4));
    LinearLayout.LayoutParams lp = a.lp(-1, -2, 0);
    lp.bottomMargin = a.dp(16);
    list.addView(group, lp);
    return group;
  }

  void row(
      LinearLayout g,
      String label,
      String description,
      String value,
      Boolean state,
      Runnable action) {
    if (g.getChildCount() > 0) {
      View divider = new View(a);
      divider.setBackgroundColor(0xff363636);
      g.addView(divider, new LinearLayout.LayoutParams(-1, 1));
    }
    LinearLayout r = a.line(false), text = a.line(true);
    r.setPadding(0, a.dp(12), 0, a.dp(12));
    r.setMinimumHeight(a.dp(54));
    TextView name = a.label(label, 17, INK);
    name.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
    text.addView(name, a.lp(-1, -2, 0));
    if (!description.isEmpty()) {
      TextView sub = a.label(description, 14, MUTED);
      sub.setPadding(0, a.dp(3), 0, 0);
      sub.setGravity(Gravity.START);
      text.addView(sub, a.lp(-1, -2, 0));
    }
    r.addView(text, a.lp(0, -2, 1));
    if (state == null) {
      TextView right = a.label(value + "  ›", 15, MUTED);
      right.setMaxWidth(a.dp(124));
      right.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
      r.addView(right, a.lp(-2, -2, 0));
    } else {
      FrameLayout track = new FrameLayout(a);
      track.setBackground(a.bg(state ? LIME : 0xff545454, 18));
      View dot = new View(a);
      dot.setBackground(a.bg(Color.WHITE, 14));
      track.addView(
          dot,
          a.overlay(22, 22, Gravity.CENTER_VERTICAL | (state ? Gravity.END : Gravity.START), 3));
      r.addView(track, a.lp(48, 28, 0));
    }
    r.setContentDescription(
        label
            + ", "
            + (state == null ? value : state ? "Bật" : "Tắt")
            + (description.isEmpty() ? "" : ", " + description));
    r.setOnClickListener(v -> action.run());
    g.addView(r, a.lp(-1, -2, 0));
  }

  void pick(LinearLayout g, String label, String value, Runnable action) {
    row(g, label, "", value, null, action);
  }

  void toggle(LinearLayout g, String label, String desc, boolean value, Runnable action) {
    row(
        g,
        label,
        desc,
        "",
        value,
        () -> {
          int y = scroll.getScrollY();
          action.run();
          showTab(page);
          scroll.post(() -> scroll.scrollTo(0, y));
        });
  }

  void showTab(int which) {
    if (which != page && list.isShown()) Motion.enter(list, (which > page ? 1 : -1) * a.dp(25), 0);
    page = which;
    for (int i = 0; i < 3; i++) {
      tabs[i].setSelected(i == (which == 3 ? 0 : which));
      tabs[i].setBackground(i == (which == 3 ? 0 : which) ? a.bg(0xff444444, 22) : null);
    }
    list.removeAllViews();
    scroll.scrollTo(0, 0);
    if (which == 0) {
      LinearLayout g = group("Chung");
      if (a.canColor())
        pick(
            g,
            "Hình mờ",
            a.printStyle.paper > 0 ? "Bật" : "Tắt",
            () -> {
              close();
              a.chooseBorder();
            });
      pick(
          g,
          "Trợ giúp về bố cục",
          a.prefs.getBoolean("grid", true) ? "3 × 3" : "Tắt",
          () -> showTab(3));
      if (!ShutterActions.required())
        toggle(
            g,
            "Âm thanh chụp",
            "Phát khi camera bắt đầu phơi sáng.",
            a.prefs.getBoolean("clickSound", false),
            () -> {
              save("clickSound", !a.prefs.getBoolean("clickSound", false));
              a.layout.actions.prepareSound();
            });
      toggle(
          g,
          "Ảnh selfie chụp qua gương",
          "Lật ảnh JPEG thường từ camera trước. Giữ chữ trên khung ảnh đọc được.",
          a.prefs.getBoolean("mirror", false),
          () -> save("mirror", !a.prefs.getBoolean("mirror", false)));
      toggle(
          g,
          "Lưu thêm JPEG gốc",
          "Khi có chỉnh sửa",
          a.keepBoth,
          () -> save("both", a.keepBoth = !a.keepBoth));
      pick(g, "Tùy chỉnh nâng cao", MODES[a.mode], this::advanced);
      LinearLayout h = group("Tính năng thuận tiện");
      int action = a.prefs.getInt("volume", 0);
      pick(
          h,
          "Hành động bằng nút âm lượng",
          new String[] {"Chụp", "Zoom", "Hệ thống"}[action],
          () -> {
            a.prefs.edit().putInt("volume", (action + 1) % 3).apply();
            showTab(0);
          });
      toggle(
          h,
          "Đề xuất thông minh",
          "Gợi ý khi chưa lấy được nét",
          a.tipEnabled,
          () -> save("suggest", a.tipEnabled = !a.tipEnabled));
      LinearLayout info = group("");
      pick(
          info,
          "Giới thiệu về Camera",
          "Nét GT Lab " + MainActivity.VERSION,
          () -> {
            new AlertDialog.Builder(a)
                .setTitle("Nét GT Lab " + MainActivity.VERSION)
                .setMessage(
                    "Camera2 · "
                        + android.os.Build.MODEL
                        + "\n"
                        + "Ảnh và video lưu trong DCIM/NetGT. Tất cả xử lý diễn ra trên máy. Báo"
                        + " cáo Camera2 chỉ được xuất khi bạn chọn. Các phong cách màu do Nét GT tự"
                        + " phối.")
                .setPositiveButton("Đóng", null)
                .show();
          });
      pick(
          info,
          "Thông số camera đang dùng",
          "",
          () -> {
            close();
            if (a.cc != null) a.details();
          });
      pick(
          info,
          "Xuất báo cáo Camera2",
          "",
          () -> {
            close();
            if (a.cc != null) a.report();
          });
      pick(
          info,
          "GT tự nhiên",
          "1× · EV 0",
          () -> {
            close();
            a.naturalBaseline();
          });
      pick(group(""), "Khôi phục mặc định", "", this::confirmReset);
    } else if (which == 3) {
      LinearLayout g = group("Trợ giúp về bố cục");
      toggle(
          g,
          "Lưới 3 × 3",
          "Nút ô vuông trên máy ảnh dùng để gợi ý góc chụp.",
          a.prefs.getBoolean("grid", true),
          () -> {
            boolean enabled = !a.prefs.getBoolean("grid", true);
            save("grid", enabled);
            a.guide.setSelected(enabled);
          });
      if (a.orientation.canDetectOrientation())
        toggle(
            g,
            "Đường cân bằng",
            "Đường giữa chuyển vàng khi máy thẳng.",
            a.prefs.getBoolean("level", false),
            () -> {
              save("level", !a.prefs.getBoolean("level", false));
              a.guide.level(-1);
            });
      pick(g, "Quay lại cài đặt chung", "", () -> showTab(0));
    } else if (which == 1) {
      LinearLayout g = group("");
      if (a.mode == VIDEO) {
        pick(g, "Mở tùy chỉnh Ảnh", "Chuyển sang Ảnh", () -> advanced(PHOTO));
        return;
      }
      if (a.mode == PHOTO && a.vendor == null) {
        if (!a.highRes)
          toggle(
              g,
              "Giữ nút để chụp liên tiếp",
              "Tối đa 10 ảnh. Tắt hẹn giờ trước khi giữ.",
              a.prefs.getBoolean("holdBurst", false),
              () -> save("holdBurst", !a.prefs.getBoolean("holdBurst", false)));
        toggle(
            g,
            "Chạm để chụp",
            "Chạm chủ thể để đo sáng, lấy nét nếu có và chụp.",
            a.prefs.getBoolean("tapShot", false),
            () -> save("tapShot", !a.prefs.getBoolean("tapShot", false)));
      }
      pick(
          g,
          "Hẹn giờ",
          a.delaySeconds() > 0 ? a.delaySeconds() + " giây" : "Tắt",
          () -> {
            close();
            timer();
          });
      if (a.mode != PHOTO && a.hasExtension(a.mode))
        pick(
            g,
            Vendor.title(a.mode) + " từ ROM",
            a.vendor != null ? "Bật" : "Tắt",
            () -> {
              close();
              a.toggleExtension();
            });
      if (a.vendor == null && a.zoomRange.getUpper() > a.zoomRange.getLower())
        pick(
            g,
            "Tiêu cự ống kính",
            a.ratio(a.viewZoom()),
            () -> {
              close();
              a.zoomRow.openDial();
            });
      if (a.vendor == null && a.mode != XPAN && a.zoomRange.getUpper() > a.zoomRange.getLower()) {
        toggle(
            g,
            "Làm mượt khung ngắm",
            "Nối chuyển động khi ảnh xem trước khớp với dữ liệu Camera2.",
            a.prefs.getBoolean("smoothPreview", true),
            () -> {
              save("smoothPreview", !a.prefs.getBoolean("smoothPreview", true));
              a.zoomPreview.stop();
            });
        if (a.modules.size() > 1)
          toggle(
              g,
              "Rung khi đổi ống kính",
              "Chỉ khi Camera2 báo đổi cảm biến trong lúc zoom.",
              a.prefs.getBoolean("lensTick", false),
              () -> save("lensTick", !a.prefs.getBoolean("lensTick", false)));
      }
      if (a.process() && a.adapt != Optics.Light.OFF)
        toggle(
            g,
            "Ước lượng màn trắng",
            "Tự điều chỉnh mức giảm màn trắng trên JPEG ở Ảnh và Chân dung.",
            a.automaticEdit,
            () -> save("smartEdit", a.automaticEdit = !a.automaticEdit));
      if (a.canColor() && (a.mode == PHOTO || a.mode == PEOPLE))
        toggle(
            g,
            "Giảm màn trắng",
            "Bảo vệ vùng sáng và màu da.",
            a.clarity,
            () -> save("tone", a.clarity = !a.clarity));
      if (a.canColor() && a.adapt != Optics.Light.OFF)
        toggle(
            g,
            "Chi tiết phong cảnh",
            "Giữ kết cấu, hạn chế quầng sáng.",
            a.detail,
            () -> save("detail", a.detail = !a.detail));
      if (a.canColor() && a.adapt == Optics.Light.AUTO && a.mode != NIGHT)
        toggle(
            g,
            "Cảnh đêm tự động",
            "Điều chỉnh khử nhiễu theo ISO và thời gian phơi khi hồ sơ ở Tự động.",
            a.autoNight,
            () -> save("autoNight", a.autoNight = !a.autoNight));
      pick(g, "Tùy chỉnh nâng cao", MODES[a.mode], this::advanced);
    } else {
      LinearLayout g = group("");
      if (a.zoomRange.getUpper() > a.zoomRange.getLower())
        toggle(
            g,
            "Khóa mức zoom",
            "Giữ mức zoom khi quay. ROM vẫn có thể đổi ống kính.",
            a.lockZoom,
            () -> save("lockZoom", a.lockZoom = !a.lockZoom));
      if (a.cc != null
          && a.can(CaptureRequest.CONTROL_AWB_LOCK)
          && Boolean.TRUE.equals(a.cc.get(CameraCharacteristics.CONTROL_AWB_LOCK_AVAILABLE)))
        toggle(
            g,
            "Khóa cân bằng trắng",
            "Giữ màu khi quay video.",
            a.awbLock,
            () -> save("wbLock", a.awbLock = !a.awbLock));
      if (a.cc != null && !a.fps60 && a.flexibleRate() != null)
        toggle(
            g,
            "Tốc độ khung hình thích ứng",
            "Dùng dải FPS do ROM công bố cho video 30 fps.",
            a.flexible,
            () -> {
              a.flexible = !a.flexible;
              if (a.mode == VIDEO && !a.applyControl(() -> a.flexible = !a.flexible)) return;
              save("adaptiveFps", a.flexible);
            });
      pick(
          g,
          "Tốc độ bit",
          a.bitrate == 1 ? "Tiết kiệm" : "Tiêu chuẩn",
          () -> {
            a.bitrate = 1 - a.bitrate;
            a.prefs.edit().putInt("bitrate", a.bitrate).apply();
            showTab(2);
          });
      pick(
          g,
          "Tùy chỉnh nâng cao",
          a.mode == VIDEO ? "Video" : "Chuyển sang Video",
          () -> advanced(VIDEO));
    }
  }

  void confirmReset() {
    new AlertDialog.Builder(a)
        .setTitle("Khôi phục mặc định?")
        .setMessage(
            "Đặt lại cài đặt, màu và khung ảnh rồi mở lại camera. Ảnh, video và báo cáo đã lưu vẫn"
                + " được giữ.")
        .setNegativeButton("Hủy", null)
        .setPositiveButton(
            "Khôi phục",
            (dialog, which) -> {
              if (a.blocked() || a.pendingJpegs > 0) {
                a.say("Chờ camera lưu xong rồi thử lại");
                return;
              }
              close();
              a.prefs.edit().clear().apply();
              a.recreate();
            })
        .show();
  }

  void advanced(int target) {
    close();
    if (a.blocked() || a.cc == null) return;
    a.selectMode(target);
    if (a.mode == target) a.options();
  }

  void advanced() {
    close();
    a.options();
  }
}
