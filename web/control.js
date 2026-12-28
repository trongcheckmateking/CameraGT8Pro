// The simulator estimates framing from the visible sample, without webcam access.
let guideTimer = 0,
  activeSheet = "",
  sheetPage = 0;
const defaults = () => ({
  smart: true,
  smoothPreview: true,
  mirror: false,
  tapShot: false,
  holdBurst: false,
  clarity: true,
  texture: false,
  night: true,
  suggest: true,
  lock: false,
  wb: false,
  adaptive: false,
  eco: false,
  protect: false,
});
let options9 = defaults();
function stopSuggestion() {
  clearTimeout(guideTimer);
  guideTimer = 0;
  show($("composition"), false);
  if ($("compose")) active($("compose"), false);
  show(q(".guides"), grid);
}
function suggestAngle() {
  hideDial();
  if (guideTimer) return stopSuggestion();
  if (!source || busy()) return;
  const layer = $("composition"),
    txt = $("scanText");
  show(layer, true);
  show(q(".guides"), false);
  layer.className = "";
  active($("compose"), true);
  const picture = cropScene(true),
    mini = document.createElement("canvas");
  mini.width = 48;
  mini.height = 64;
  const ctx = mini.getContext("2d");
  ctx.drawImage(picture, 0, 0, 48, 64);
  const rgba = ctx.getImageData(0, 0, 48, 64).data;
  const luma = (i) => Math.round((54 * rgba[4 * i] + 183 * rgba[4 * i + 1] + 19 * rgba[4 * i + 2]) / 256);
  let sum = 0,
    sx = 0,
    sy = 0,
    n = 0,
    light = 0,
    band = 0;
  function sweep() {
    const top = 1 + Math.floor((band * 62) / 6),
      bottom = 1 + Math.floor((++band * 62) / 6);
    for (let y = top; y < bottom; y++)
      for (let x = 1; x < 47; x++) {
        const i = y * 48 + x;
        light += luma(i);
        const e =
          clamp(Math.abs(luma(i + 1) - luma(i - 1)) + Math.abs(luma(i + 48) - luma(i - 48)) - 14, 0, 160) **
          2;
        if (e) n++;
        sum += e;
        sx += (e * (x + 0.5)) / 48;
        sy += (e * (y + 0.5)) / 64;
      }
    const pct = Math.round((100 * band) / 6);
    layer.style.setProperty("--sweep", pct + "%");
    if (band < 6) {
      txt.textContent = "Đang phân tích bố cục · " + pct + "%\nGiữ yên điện thoại";
      guideTimer = setTimeout(sweep, 220);
      return;
    }
    layer.className = "result";
    if (light / (46 * 62) < 22) txt.textContent = "Thiếu sáng · Thử chế độ Đêm";
    else if (light / (46 * 62) > 238) txt.textContent = "Vùng sáng quá rộng · Thử giảm EV";
    else if (sum < 18000 || n < 25) txt.textContent = "Khó tìm điểm nhấn · Chạm để lấy nét";
    else {
      const x = sx / sum,
        y = sy / sum,
        anchor = (c) => (c < 0.42 ? 1 / 3 : c > 0.58 ? 2 / 3 : 0.5);
      const dx = x - anchor(x),
        dy = y - anchor(y);
      for (const [id, px, py] of [
        ["targetPoint", x, y],
        ["aimPoint", anchor(x), anchor(y)],
      ]) {
        $(id).style.left = 100 * px + "%";
        $(id).style.top = 100 * py + "%";
      }
      layer.classList.add("suggestion");
      txt.textContent =
        Math.max(Math.abs(dx), Math.abs(dy)) < 0.055
          ? n < 337
            ? "Chủ thể nhỏ · Thử tiến gần hơn"
            : "Bố cục cân bằng · Giữ máy và chụp"
          : "Dịch máy nhẹ " +
            (Math.abs(dx) > Math.abs(dy)
              ? dx > 0
                ? "sang phải →"
                : "sang trái ←"
              : dy > 0
                ? "xuống dưới ↓"
                : "lên trên ↑");
    }
    guideTimer = setTimeout(stopSuggestion, 6000);
  }
  sweep();
}
function closeSheet() {
  activeSheet = "";
  show($("cameraSheet"), false);
  $("screen").classList.remove("moreOpen", "shortcutOpen");
  $("cameraSheet").replaceChildren();
}
function sheet(kind, label) {
  stopSuggestion();
  closeSheet();
  activeSheet = kind;
  const el = $("cameraSheet");
  el.className = kind;
  el.setAttribute("aria-label", label);
  show(el, true);
  el.onclick = (e) => {
    if (e.target === el) closeSheet();
  };
  return el;
}
const glyphs = {
  light:
    '<circle cx="12" cy="12" r="5"/><path d="M12 1v3m0 16v3M1 12h3m16 0h3M4 4l2 2m12 12 2 2M4 20l2-2M18 6l2-2"/>',
  ratio: '<rect x="3" y="3" width="18" height="18"/>',
  clock: '<circle cx="12" cy="13" r="8.8"/><path d="M10 1h4M12 13V7m6-2 2-2"/>',
  stamp:
    '<path fill="currentColor" d="M9 12a5 5 0 1 1 6 0v2h3a3 3 0 0 1 3 3v1H3v-1a3 3 0 0 1 3-3h3z"/><path d="M4 21h16"/>',
  stack: '<path d="M6 5v13h13M3 9v12h12"/><rect x="9" y="2" width="13" height="13" rx="1.5"/>',
  gear: '<path d="m9 2 1-1h4l1 2 2 1 2-.5 2 3.5-1 2v4l1 2-2 4-2-.5-2 1-1 2.5h-4l-1-2.5-2-1-2 .5-2-4 1-2V9L3 7l2-3.5 2 .5z"/><circle cx="12" cy="11.5" r="4"/>',
  night: '<path d="M18 3A10 10 0 1 0 21 16a9 9 0 0 1-12-12 10 10 0 0 0-3 3"/><path d="M16 5h6m-3-3v6"/>',
  person: '<circle cx="12" cy="9" r="4"/><path d="M4 21c0-9 16-9 16 0M3 7V3h4m10 0h4v4"/>',
  video: '<rect x="2" y="5" width="14" height="14" rx="3"/><path d="m16 10 6-3v10l-6-3z"/>',
  land: '<circle cx="18" cy="5" r="2.5"/><path d="m1 20 7-14 6 10 3-5 6 9z"/>',
  xpan: '<rect x="1" y="7" width="22" height="10" rx="1"/><path d="M6 7v10M18 7v10"/>',
};
function shortcutTile(box, id, label, shape, on, run) {
  const b = button(
    box,
    label,
    () => {
      closeSheet();
      run();
    },
    { "data-control": id },
  );
  const mark = glyphs[shape] ? '<svg viewBox="0 0 24 24">' + glyphs[shape] + "</svg>" : icon(shape);
  b.innerHTML = "<i>" + mark + "</i><span>" + label + "</span>";
  active(b, on);
}
function cycleTimer() {
  delay = delay === 0 ? 3 : delay === 3 ? 10 : 0;
  tips(delay ? "Hẹn " + delay + " giây" : "Tắt hẹn giờ");
}
function quickMenu() {
  hideDial();
  const el = sheet("shortcuts", "Tùy chọn nhanh");
  $("screen").classList.add("shortcutOpen");
  const box = document.createElement("div");
  el.append(box);
  shortcutTile(box, "ratio", "Tỷ lệ khung", "ratio", ratio !== 0, () => {
    ratio = (ratio + 1) % 4;
    fit();
    tips(["Tự động", "4:3", "1:1", "16:9"][ratio]);
  });
  shortcutTile(box, "angle", "Góc chụp", "logo", false, suggestAngle);
  shortcutTile(box, "protect", "Giữ sáng", "light", options9.protect, () => {
    options9.protect = !options9.protect;
    transform();
    tips(options9.protect ? "Giữ vùng sáng · Mô phỏng giảm EV" : "Đã tắt giữ vùng sáng");
  });
  shortcutTile(box, "timer", delay ? delay + " giây" : "Hẹn giờ", "clock", delay > 0, cycleTimer);
  shortcutTile(box, "detail", "Chi tiết", "stack", options9.texture, () => {
    options9.texture = !options9.texture;
    transform();
    tips(options9.texture ? "Chi tiết · Mô phỏng" : "Tự nhiên");
  });
  shortcutTile(box, "matte", "Hình mờ", "stamp", printStyle().paper > 0, () => $("quickFrame").click());
  shortcutTile(box, "prefs", "Cài đặt", "gear", false, () => preferences(0));
  box.firstChild.focus({ preventScroll: true });
}
function more() {
  const el = sheet("moreSheet", "Thêm nữa");
  $("screen").classList.add("moreOpen");
  const box = document.createElement("div");
  el.append(box);
  for (const [id, label, shape] of [
    ["night", "Đêm", "night"],
    ["photo", "Ảnh", "album"],
    ["people", "Chân dung", "person"],
    ["gr", "RICOH GR", "pal"],
    ["land", "Phong cảnh", "land"],
    ["xpan", "XPan", "xpan"],
    ["video", "Video", "video"],
  ]) {
    shortcutTile(box, id, label, shape, id === mode, () => change(id));
  }
  button(el, "Thêm nữa", closeSheet);
  box.firstChild.focus({ preventScroll: true });
}
function preferences(page) {
  const oldTop = activeSheet === "preferences" && sheetPage === page ? $("prefScroll").scrollTop : 0;
  sheetPage = page;
  const el = sheet("preferences", "Cài đặt");
  el.innerHTML =
    '<div class="prefHead"><button id="prefBack" aria-label="Quay lại">' +
    icon("return") +
    '</button><b>Cài đặt</b></div><div id="prefTabs"></div><div id="prefScroll"></div>';
  listen("prefBack", () => (page === 3 ? preferences(0) : closeSheet()));
  ["Chung", "Ảnh", "Video"].forEach((title, i) =>
    active(
      button($("prefTabs"), title, () => preferences(i), { "data-tab": i }),
      (page === 3 ? 0 : page) === i,
    ),
  );
  const host = $("prefScroll");
  let box;
  function group(title) {
    if (title) {
      const h = document.createElement("h4");
      h.textContent = title;
      host.append(h);
    }
    box = document.createElement("section");
    host.append(box);
  }
  function item(id, title, note, value, action) {
    const b = button(box, title, action, { "data-option": id });
    const isToggle = typeof value === "boolean";
    b.innerHTML =
      "<span>" +
      title +
      (note ? "<small>" + note + "</small>" : "") +
      "</span>" +
      (isToggle ? "<i></i>" : "<em>" + value + " <b>›</b></em>");
    if (isToggle) {
      b.setAttribute("role", "switch");
      b.setAttribute("aria-checked", value);
    }
  }
  const flag = (id, title, desc = "") =>
    item(id, title, desc, options9[id], () => {
      options9[id] = !options9[id];
      transform();
      if (["smart", "night", "clarity"].includes(id)) {
        tiles.clear();
        swatches();
        paint();
      }
      preferences(page);
    });
  if (page === 0) {
    group("Chung");
    if (!["video", "high"].includes(mode))
      item("matte", "Hình mờ", "", printStyle().paper ? "Bật" : "Tắt", () => {
        closeSheet();
        $("quickFrame").click();
      });
    item("guides", "Trợ giúp về bố cục", "", grid ? "3 × 3" : "Tắt", () => preferences(3));
    flag("mirror", "Ảnh selfie chụp qua gương", "Lưu ảnh từ camera trước theo chiều của khung ngắm.");
    item("ratio", "Tỷ lệ khung", "", ["Tự động", "4:3", "1:1", "16:9"][ratio], () => {
      ratio = (ratio + 1) % 4;
      fit();
      preferences(0);
    });
    item("format", "Tùy chỉnh nâng cao", "", "", () => {
      closeSheet();
      advancedSettings();
    });
    group("Tính năng thuận tiện");
    item("sample", "Ảnh mô phỏng", "", "", () => {
      closeSheet();
      editor(true, true);
    });
    flag("suggest", "Đề xuất thông minh", "Gợi ý khi chạm lấy nét trong bản mô phỏng.");
    group();
    item("about", "Giới thiệu về Camera", "", "", () => {
      $("info").click();
    });
    item("reset", "Khôi phục mặc định", "", "", () => {
      closeSheet();
      pop("Khôi phục mặc định?");
      details("Đặt lại cài đặt, màu và khung ảnh. Các ảnh chụp thử vẫn còn cho đến khi tải lại trang.");
      line("Hủy", "", close);
      line("Khôi phục", "", () => {
        close();
        reset();
      });
    });
  } else if (page === 3) {
    group("Trợ giúp về bố cục");
    item("grid", "Lưới 3 × 3", "Ô vuông trên máy ảnh dùng để gợi ý góc chụp.", grid, () => {
      grid = !grid;
      show(q(".guides"), grid);
      preferences(3);
    });
  } else if (page === 1) {
    group();
    if (mode === "photo") {
      flag("holdBurst", "Giữ nút để chụp liên tiếp", "Tối đa 10 ảnh. Tắt hẹn giờ trước khi giữ.");
      flag("tapShot", "Chạm để chụp", "Chạm chủ thể trong chế độ Ảnh để chụp thử.");
    }
    item("timer", "Hẹn giờ", "", delay ? delay + " giây" : "Tắt", () => {
      delay = delay === 0 ? 3 : delay === 3 ? 10 : 0;
      preferences(page);
    });
    item("lens", "Tiêu cự ống kính", "", mode === "gr" ? zoom + " mm" : zoom + "×", () => {
      closeSheet();
      showDial(4400);
    });
    flag("smoothPreview", "Làm mượt khung ngắm", "Mô phỏng chuyển động trên ảnh mẫu.");
    if (options9.clarity)
      flag("smart", "Ước lượng màn trắng", "Ước lượng màn trắng trên ảnh. Xử lý ngay trên thiết bị.");
    flag("clarity", "Giảm màn trắng", "Bảo vệ vùng sáng và màu da.");
    flag("texture", "Chi tiết phong cảnh", "Giữ kết cấu, hạn chế quầng sáng.");
    flag("night", "Cảnh đêm tự động", "Điều chỉnh khử nhiễu theo ISO và thời gian phơi khi hồ sơ ở Tự động.");
    item("advanced", "Tùy chỉnh nâng cao", "", "", () => {
      closeSheet();
      advancedSettings();
    });
  } else {
    group();
    flag("lock", "Khóa mức zoom", "Giữ mức zoom trong khi quay video.");
    flag("wb", "Khóa cân bằng trắng", "Không tự động điều chỉnh cân bằng trắng trong khi quay video.");
    flag("adaptive", "Tốc độ khung hình thích ứng", "Dành cho video 30 fps.");
    item("rate", "Tốc độ bit", "", options9.eco ? "Tiết kiệm" : "Tiêu chuẩn", () => {
      options9.eco = !options9.eco;
      preferences(page);
    });
    group("Mô phỏng giao diện · Không ghi video thật");
    box.remove();
  }
  host.scrollTop = oldTop;
  $("prefBack").focus({ preventScroll: true });
}
function settings() {
  if (mode === "xpan") advancedSettings();
  else if (mode === "photo") quickMenu();
  else preferences(mode === "video" ? 2 : 1);
}
