"use strict";
const $ = (id) => document.getElementById(id),
  q = (s) => document.querySelector(s),
  all = (s) => Array.from(document.querySelectorAll(s));
const icon = (k) => '<svg aria-hidden="true"><use href="#i-' + k + '"/></svg>';
const show = (e, on) => {
    e.hidden = !on;
  },
  active = (b, on) => b.setAttribute("aria-pressed", String(!!on));
const listen = (id, f) => ($(id).onclick = f);
const button = (box, title, fn, props = {}) => {
  const b = document.createElement("button");
  b.type = "button";
  b.onclick = fn;
  b.title = title;
  b.setAttribute("aria-label", title);
  b.textContent = title;
  for (const k in props) b.setAttribute(k, props[k]);
  box.append(b);
  return b;
};
const compact = matchMedia("(max-width:1000px)"),
  edge = matchMedia("(max-width:520px) and (orientation:portrait)");
const nav = [
  ["night", "Đêm", "夜景"],
  ["land", "Phong cảnh", "风光"],
  ["video", "Video", "视频"],
  ["photo", "Ảnh", "照片"],
  ["gr", "RICOH GR", "理光GR"],
  ["people", "Chân dung", "人像"],
  ["more", "Thêm nữa", "更多"],
  ["xpan", "XPan", "XPan"],
  ["high", "Hi-Res", "高像素"],
];
const modeName = () => nav.find((x) => x[0] === mode)?.[cn ? 2 : 1] || "XPan";
const init = (bank = 0, id = -1) => ({ id, bank, amount: 100, tone: 0, chroma: 0, light: 0 });
let s = init(),
  mode = "photo",
  sc = 0,
  front = false,
  zoom = 1,
  visualZoom = 1,
  frameRequest = 0,
  lastDraw = 0,
  teleSample = false,
  ex = 0,
  cn = false,
  grid = false,
  live = false,
  sport = false,
  flash = 0,
  delay = 0,
  snap = 0,
  pro = false,
  raw = false,
  resolution = 200,
  ratio = 0,
  fps = 30,
  quality = "4K",
  pinned = false,
  video = 0,
  tick = 0,
  count = 0,
  saved = null,
  captures = [],
  hold = false,
  user = "",
  source = null,
  sourceNo = 0,
  refreshTimer,
  toastTimer,
  hintTimer,
  reticle;
const reduced = matchMedia("(prefers-reduced-motion:reduce)");
const animate = (el, frames, duration = 200) => el.animate(frames, reduced.matches ? 0 : duration);
const busy = () => !!(video || count),
  ed = () => document.body.classList.contains("editing");
const tips = (msg, ms = 1550) => {
  clearTimeout(hintTimer);
  $("hint").textContent = msg;
  show($("hint"), true);
  hintTimer = setTimeout(() => show($("hint"), false), ms);
};
function note(msg) {
  clearTimeout(toastTimer);
  $("toast").textContent = msg;
  show($("toast"), true);
  toastTimer = setTimeout(() => show($("toast"), false), 2400);
}
function dialog(title, str, txt) {
  $("dialog-title").textContent = title;
  $("body-text").textContent = str;
  if (txt) {
    const t = document.createElement("textarea");
    t.readOnly = true;
    t.value = txt;
    $("body-text").append(t);
  }
  $("dialog").showModal();
  if (txt) q("#dialog textarea").select();
}
listen("dialog-close", () => $("dialog").close());
listen("info", () =>
  dialog(
    "Nét GT Lab 0.15.0 · Mô phỏng màu",
    "Ảnh mẫu từ Unsplash. Ảnh bạn chọn được xử lý cục bộ. Tất cả bảng màu do Nét GT tự phối, lấy cảm hứng từ các phong cách được ghi tên. Thông số máy, lấy nét, tỉ lệ zoom, ảnh động và quay video đều được mô phỏng. Không sử dụng camera hay micro.",
  ),
);
function fit() {
  if (mode === "xpan") return fitPan();
  const box = q(".canvas").getBoundingClientRect(),
    m = edge.matches && !ed();
  const pad = m ? 0 : ed() ? 16 : 6;
  const w = m ? 390 : 412,
    h = m ? clamp((390 * box.height) / box.width, 490, 1030) : 871;
  const scale = Math.min((box.width - pad) / w, (box.height - pad) / h);
  const ph = $("phone"),
    sh = q(".shell"),
    scn = $("screen");
  ph.style.setProperty("--scale", scale);
  ph.style.width = w * scale + "px";
  ph.style.height = h * scale + "px";
  sh.style.width = w + "px";
  sh.style.height = h + "px";
  const H = m ? h : 849;
  scn.style.height = H + "px";
  const room = H - (m ? 0 : 22);
  const fixed = mode === "photo" && ratio === 0;
  const finderHeight = Math.min(390, room - 252);
  const spare = room - finderHeight;
  const below = fixed ? clamp(spare * 0.595, 190, 290) : clamp(room * 0.302, 190, 258);
  const above = fixed ? spare - below : clamp(room * 0.11, 62, 104);
  scn.style.setProperty("--upper", above + "px");
  scn.style.setProperty("--lower", below + "px");
  scn.style.setProperty("--aim", Math.max(32, above * 0.415) + "px");
  scn.style.setProperty("--trigger", clamp(below * 0.306, 62, 74) + "px");
  scn.style.setProperty("--tile", clamp((below - 94) * 0.69, 76, 108) + "px");
  const asp = mode === "video" ? 9 / 16 : mode === "gr" ? 2 / 3 : [0, 3 / 4, 1, 9 / 16][ratio];
  const fh = $("finder").clientHeight,
    hh = asp ? Math.min(fh, 390 / asp) : fh,
    ww = asp ? Math.min(390, asp * fh) : 390;
  $("view").style.inset = (fh - hh) * 0.5 + "px auto auto " + (390 - ww) * 0.5 + "px";
  $("view").style.width = ww + "px";
  $("view").style.height = hh + "px";
  scn.style.setProperty("--inset", Math.max(0, (fh - hh) * 0.5) + "px");
  center();
}
function editor(on, sample = false) {
  if (on && quickOpen()) quickPalette(false);
  if (!compact.matches && !document.body.classList.contains("solo")) {
    if (on) {
      if (!sample) $("filmStrip").scrollIntoView({ block: "nearest" });
      animate(sample ? $("samples") : $("swatches"), [{ opacity: 0.28 }, { opacity: 1 }], 260);
    }
    return;
  }
  if (document.body.classList.contains("solo")) solo(false);
  document.body.classList.toggle("editing", on && compact.matches);
  document.body.classList.toggle("samples", sample && ed());
  $("title").textContent = sample && ed() ? "Ảnh mẫu" : "Bảng màu";
  $("screen").inert = ed();
  $("open-editor").setAttribute("aria-expanded", String(ed()));
  q(".edit-scroll").scrollTop = 0;
  fit();
  requestAnimationFrame(fit);
}
function solo(on) {
  document.body.classList.toggle("solo", on);
  fit();
}
listen("expand", () => solo(true));
listen("leave", () => solo(false));
listen("mobileSamples", () => editor(true, true));
listen("open-editor", openPalette);
listen("close-editor", () => editor(false));
q(".canvas").addEventListener(
  "click",
  (e) => {
    if (ed()) {
      e.stopPropagation();
      editor(false);
    }
  },
  true,
);
window.addEventListener("resize", () => {
  if (!compact.matches && ed()) {
    document.body.classList.remove("editing", "samples");
    $("screen").inert = false;
    $("title").textContent = "Bảng màu";
  }
  fit();
});
new ResizeObserver(fit).observe(q(".canvas"));
// Color processing. Prepare only the visible group and the current input size.
const lut = new Map(),
  tiles = new Map();
function table(i) {
  if (i < 0) return null;
  if (!lut.has(i)) lut.set(i, buildLut(i));
  return lut.get(i);
}
const name = () => (s.id < 0 ? "Ảnh gốc" : styles[s.id][1]),
  key = () => (s.id < 0 ? "OFF" : styles[s.id][0]);
function scratch(image, max) {
  const sc = Math.min(1, max / Math.max(image.naturalWidth, image.naturalHeight));
  const c = document.createElement("canvas");
  c.width = Math.round(image.naturalWidth * sc) || 1;
  c.height = Math.round(image.naturalHeight * sc) || 1;
  const ctx = c.getContext("2d", { willReadFrequently: true });
  ctx.imageSmoothingQuality = "high";
  ctx.drawImage(image, 0, 0, c.width, c.height);
  return ctx.getImageData(0, 0, c.width, c.height);
}
function draw(c, from, id, amt, tone, chroma) {
  if (c !== $("plain")) from = basePixels(from);
  if (c.width !== from.width) c.width = from.width;
  if (c.height !== from.height) c.height = from.height;
  const ctx = c.getContext("2d");
  if ((id < 0 || amt === 0) && !tone && !chroma) ctx.putImageData(from, 0, 0);
  else {
    const d = ctx.createImageData(from.width, from.height);
    colorPixels(from.data, d.data, table(id), amt, tone, chroma);
    ctx.putImageData(d, 0, 0);
  }
}
function paint(low = false) {
  if (!source) return;
  clearTimeout(refreshTimer);
  const [, t, c] = lights[s.light];
  draw(
    $("scene"),
    low ? source.small : source.big,
    s.id,
    s.amount,
    clamp(s.tone + t, -100, 100),
    clamp(s.chroma + c, -100, 100),
  );
  if (!low && quickOpen()) drawSides();
  if (!low) lightSamples();
  if (low) refreshTimer = setTimeout(() => paint(), 102);
}
function tile(i) {
  if (!tiles.has(i)) {
    const c = document.createElement("canvas");
    draw(c, source.tile, i, 100, 0, 0);
    tiles.set(i, c.toDataURL("image/jpeg", 0.93));
  }
  return tiles.get(i);
}
function swatches() {
  const wrap = $("swatches");
  if (!source) return;
  const order = styleIds();
  if (wrap.childElementCount === order.length && wrap.dataset.generation === sourceNo + "/" + engine) {
    return;
  }
  wrap.dataset.generation = sourceNo + "/" + engine;
  wrap.replaceChildren();
  for (const id of order) {
    const b = button(
      wrap,
      id < 0 ? "Không phủ màu" : groups[Math.floor(id / 5)] + " · " + styles[id][1],
      () => pick(id),
      { "data-look": id },
    );
    const img = new Image();
    img.src = tile(id);
    img.alt = "";
    img.draggable = false;
    const name = document.createElement("span");
    name.textContent = id < 0 ? "Gốc" : styles[id][0];
    b.replaceChildren(name);
    const band = document.createElement("i");
    band.className = "band";
    const stops = bands[styles[id][0]]
      .split(" ")
      .map((hex, k) => "#" + hex + " " + k * 20 + "% " + (k + 1) * 20 + "%");
    band.style.background = "linear-gradient(90deg," + stops.join(",") + ")";
    b.prepend(img, band);
    active(b, id === s.id);
  }
}
function pick(id) {
  if (id !== -1 && !styleIds().includes(id)) return;
  if (id !== s.id || id < 0) {
    s.amount = 100;
    s.tone = 0;
    s.chroma = 0;
  }
  s.id = id;
  s.bank = engine;
  sync();
  paint();
}
function sync() {
  studioSync();
  syncQuick();
  $("lookname").textContent = name();
  $("code").textContent = s.id < 0 ? "Gốc" : groups[Math.floor(s.id / 5)] + " · " + key();
  all("#swatches button").forEach((b) => active(b, Number(b.dataset.look) === s.id));
  for (const [id, out] of [
    ["amount", "pct"],
    ["tone", "toneval"],
    ["chroma", "chromaval"],
  ]) {
    $(id).value = s[id];
    $(out).textContent = (s[id] > 0 && id !== "amount" ? "+" : "") + s[id] + (id === "amount" ? "%" : "");
    $(id).style.setProperty("--pos", (id === "amount" ? s[id] : 50 + s[id] / 2) + "%");
  }
  const on = (s.id >= 0 && s.amount > 0) || s.tone || s.chroma || s.light;
  $("lookTag").textContent = engines[engine][0] + " · " + (s.id >= 0 ? key() : "Gốc");
  show($("lookTag"), !!on && mode !== "gr");
  $("looks").classList.toggle("active", !!on);
  if (mode === "gr") $("flip").innerHTML = '<span class="grlook">' + (s.id === 5 ? "Std" : key()) + "</span>";
}
for (let id of ["amount", "tone", "chroma"]) {
  $(id).oninput = (e) => {
    if (s.id < 0 && id === "amount") {
      s.id = s.bank * 5;
    }
    s[id] = Number(e.target.value);
    sync();
    paint(true);
  };
  $(id).onchange = () => paint();
}
function original(on) {
  hold = on;
  show($("plain"), on);
  $("ab").classList.toggle("on", on);
  $("ab").lastChild.textContent = on ? "Ảnh gốc" : "Giữ xem gốc";
}
$("ab").onpointerdown = (e) => {
  e.currentTarget.setPointerCapture(e.pointerId);
  original(true);
};
$("ab").onlostpointercapture = () => original(false);
$("ab").oncontextmenu = (e) => e.preventDefault();
$("ab").onkeydown = (e) => {
  if (e.key === " " || e.key === "Enter") original(true);
};
$("ab").onkeyup = () => original(false);
window.addEventListener("blur", () => original(false));
listen("copy", async () => {
  const code =
    "Nét GT · realme GT 8 Pro · " +
    engines[engine][0] +
    " · " +
    modeName() +
    " · " +
    (s.id < 0 ? "Gốc" : groups[s.bank] + " " + key() + " " + name()) +
    " · Cường độ " +
    s.amount +
    "% · Độ sáng " +
    s.tone +
    " · Độ đậm " +
    s.chroma +
    " · Ánh sáng " +
    lights[s.light][0] +
    " · " +
    (mode === "gr" ? zoom + " mm" : zoom + "×") +
    " · EV " +
    (ex / 3).toFixed(1) +
    " · Khung " +
    papers[printStyle().paper];
  try {
    await navigator.clipboard.writeText(code);
    note("Đã sao chép thiết lập màu");
  } catch {
    dialog("Mã màu", "Sao chép dòng dưới đây để gửi lại.", code);
  }
});
const sampleUrl = () => (sc === 3 ? user : photos[sc]);
function load(n, pin = false) {
  if (pin) pinned = true;
  stopSuggestion();
  const id = ++sourceNo,
    img = new Image(),
    url = n === 3 ? user : photos[n];
  img.onload = () => {
    if (id !== sourceNo) return;
    sc = n;
    const big = scratch(img, 1500);
    source = { big, small: scratch(img, 520), tile: scratch(img, 148) };
    source.veil = measureVeil(source.small.data);
    tiles.clear();
    draw($("plain"), big, -1, 0, 0, 0);
    swatches();
    paint();
    transform();
    if (!saved) $("thumb").src = url;
    all(".sample").forEach((b, i) => active(b, i === n));
    $("upload").classList.toggle("mine", n === 3);
    $("upload").style.backgroundImage = n === 3 ? "url(" + url + ")" : "";
  };
  img.onerror = () => note("Không đọc được ảnh này");
  img.src = url;
}
photos.forEach((url, i) => {
  const b = button($("samplelist"), ["Bờ biển", "Chân dung", "Phố đêm"][i], () => load(i, true), {
    class: "sample",
    "data-n": i,
  });
  b.innerHTML = '<img alt="">' + icon("check");
  b.querySelector("img").src = url;
});
button($("samplelist"), "Chọn ảnh trên máy", () => $("file").click(), { id: "upload" }).innerHTML =
  icon("add");
$("file").onchange = (e) => {
  const f = e.target.files[0];
  e.target.value = "";
  if (!f) return;
  if (!["image/jpeg", "image/png", "image/webp", "image/avif"].includes(f.type))
    return note("Chọn JPEG, PNG, WebP hoặc AVIF");
  const im = new Image(),
    url = URL.createObjectURL(f);
  im.onerror = () => {
    URL.revokeObjectURL(url);
    note("Không đọc được ảnh này");
  };
  im.onload = () => {
    if (user) URL.revokeObjectURL(user);
    user = url;
    load(3, true);
  };
  im.src = url;
};
function transform() {
  const v = zoomScale(visualZoom);
  for (let c of [$("scene"), $("plain"), $("leftPeek"), $("rightPeek")]) {
    c.style.transformOrigin = sc === 1 ? "50% 17%" : "50% 50%";
    c.style.transform = "scale(" + (front ? -v : v) + "," + v + ")";
    const gain = options9.texture ? 0.045 : 0;
    c.style.filter =
      "brightness(" +
      Math.pow(2, ex / 4.5) * (options9.protect ? 0.82 : 1) +
      ") contrast(" +
      (1 + gain) +
      ")";
  }
  $("ev").value = ex;
  $("ev").style.setProperty("--pos", ((ex + 6) / 12) * 100 + "%");
  $("evval").textContent = (ex > 0 ? "+" : "") + (ex / 3).toFixed(1);
}
// Simulate the reported Camera2 range on a local image. No webcam is opened.
const rearMin = 0.67,
  grBase = 21.13;
function maxZoom() {
  return front ? 10 : mode === "photo" ? 120 : 20;
}
// The normal demo input represents the wide field. In the optional tele demo
// the same source represents a 20x JPEG so the user can inspect the extra crop.
function zoomScale(value = zoom) {
  if (teleSample && maxZoom() === 120 && value >= 20) return value / 20;
  return mode === "gr" ? value / 14 : front ? value : value / rearMin;
}
// Keep one animation alive across drag events. The shutter resolves to the
// requested crop immediately, regardless of the display refresh rate.
function settleZoom() {
  cancelAnimationFrame(frameRequest);
  frameRequest = 0;
  visualZoom = zoom;
  paintZoom();
}
function zoomFrame(now) {
  const dt = clamp(now - lastDraw, 4, 42);
  lastDraw = now;
  const delta = Math.log(zoom / visualZoom);
  if (Math.abs(delta) < .003 || reduced.matches || !options9.smoothPreview) return settleZoom();
  const near = Math.min(Math.abs(Math.log(visualZoom)), Math.abs(Math.log(visualZoom / 3)));
  const speed = (.56 + .44 * Math.min(1, near / .3)) * dt * .006;
  visualZoom *= Math.exp(clamp(delta * (1 - Math.exp(-dt / 40)), -speed, speed));
  paintZoom();
  frameRequest = requestAnimationFrame(zoomFrame);
}
listen("cropInfo", () => {
  teleSample = !teleSample;
  zoomDraw();
  showDial(2600);
});
let railSteps = [];
function zoomDraw(smooth = false) {
  show($("farStops"), maxZoom() === 120);
  const far = maxZoom() === 120 && zoom >= 20;
  if (!far && teleSample) {
    teleSample = false;
    smooth = false;
  }
  const hint = $("cropInfo");
  show(hint, far);
  if (far) {
    active(hint, teleSample);
    hint.textContent = teleSample
      ? "Ảnh mẫu 20× · Cắt " + +(zoom / 20).toFixed(2) + "×  ⇄"
      : "Ảnh mẫu 0,67× · Thử mẫu 20×  ⇄";
    hint.title = teleSample ? "Dùng ảnh này làm mẫu 0,67×" : "Dùng ảnh này làm mẫu 20×";
  }
  for (const b of all("#farStops button")) active(b, Number(b.dataset.far) === zoom);
  const gr = mode === "gr",
    steps = gr ? [28, 40] : front ? [1, 2, 3, 6] : [rearMin, 1, 2, 3, 6];
  const wrap = $("zoom");
  const signature = steps.join("|");
  if (wrap.dataset.steps !== signature) {
    wrap.replaceChildren();
    wrap.dataset.steps = signature;
    for (const n of steps) {
      const alt = n === 28 ? 35 : 50;
      button(
        wrap,
        n + (gr ? " mm" : "×"),
        () => {
          if (gr) grTap(n, alt);
          else setZ(n);
          if (!video || !options9.lock) showDial(maxZoom() === 120 ? 2400 : 950);
        },
        { "data-z": n },
      );
    }
  }
  railSteps = steps;
  if (!smooth || reduced.matches || !options9.smoothPreview || mode === "gr" || visualZoom === zoom)
    return settleZoom();
  if (!frameRequest) {
    lastDraw = performance.now();
    frameRequest = requestAnimationFrame(zoomFrame);
  }
}
function paintZoom() {
  const wrap = $("zoom"), steps = railSteps, gr = mode === "gr";
  const shown = +visualZoom.toFixed(visualZoom < 1 ? 2 : 1);
  let activeIndex = steps.reduce(
    (best, n, i) => (Math.abs(Math.log(n / visualZoom)) < Math.abs(Math.log(steps[best] / visualZoom)) ? i : best),
    0,
  );
  if (gr && zoom === 35) activeIndex = 0;
  if (!gr && mode !== "xpan") {
    let at = 0;
    while (at + 1 < steps.length && steps[at + 1] <= visualZoom) at++;
    if (at + 1 < steps.length)
      at += clamp(Math.log(visualZoom / steps[at]) / Math.log(steps[at + 1] / steps[at]), 0, 1);
    wrap.style.setProperty("--at", frameRequest ? at : activeIndex);
  }
  steps.forEach((n, i) => {
    const b = wrap.children[i],
      picked = i === activeIndex,
      value = picked ? shown : n;
    const display = gr
      ? "<span>" + value + '<small class="mm">mm</small></span>'
      : (value >= 20 ? Math.round(value) : value) + (picked ? "×" : "");
    if (b.dataset.display !== display) {
      b.dataset.display = display;
      b.innerHTML = display;
    }
    active(b, picked);
  });
  transform();
  if (!$("zoomDial").hidden) drawDial();
}
let lastFocal = 0,
  lastTime = -1000;
function grTap(base, alt) {
  const now = performance.now(),
    cropped = zoom === alt;
  const twice = lastFocal === base && now - lastTime <= 350 && zoom === base;
  lastTime = twice || cropped ? -1000 : now;
  lastFocal = base;
  zoom = twice ? alt : base;
  zoomDraw();
}
function setZ(n) {
  if ((video && options9.lock) || !Number.isFinite(n)) return;
  stopSuggestion();
  const prevLevel = correctionLevel();
  reticle?.cancel();
  zoom =
    mode === "gr"
      ? clamp(Math.round(n), 14, Math.round(20 * grBase))
      : clamp(Math.round(n * (n < 1 ? 100 : 10)) / (n < 1 ? 100 : 10), front ? 1 : rearMin, maxZoom());
  zoomDraw(true);
  if (prevLevel !== correctionLevel()) {
    swatches();
    paint();
  }
}
let dialTimer = 0;
const dial = $("zoomDial");
for (const b of all("#farStops button")) {
  b.onpointerdown = () => clearTimeout(dialTimer);
  b.onclick = () => {
    if (maxZoom() !== 120) return;
    setZ(Number(b.dataset.far));
    showDial(2600);
  };
}
function hideDial() {
  clearTimeout(dialTimer);
  dial.hidden = true;
}
function showDial(delay = 1450) {
  clearTimeout(dialTimer);
  const opening = dial.hidden;
  dial.hidden = false;
  drawDial();
  if (opening)
    animate(
      dial,
      [
        { opacity: 0.45, transform: "translateY(10px)" },
        { opacity: 1, transform: "translateY(0)" },
      ],
      165,
    );
  if (delay) dialTimer = setTimeout(hideDial, delay);
}
function drawDial() {
  const w = dial.clientWidth;
  if (!w) return;
  if (dial.width !== w * 2) {
    dial.width = w * 2;
    dial.height = 236;
  }
  const ctx = dial.getContext("2d"),
    cx = w / 2,
    r = w * 0.72,
    cy = r + 49;
  const z = mode === "gr" ? visualZoom / grBase : visualZoom;
  const low = front ? 1 : rearMin,
    high = maxZoom();
  ctx.setTransform(2, 0, 0, 2, 0, 0);
  ctx.clearRect(0, 0, w, 118);
  ctx.fillStyle = "#101113dd";
  ctx.beginPath();
  ctx.arc(cx, cy, r, 0, 2 * Math.PI);
  ctx.fill();
  ctx.fillStyle = "#111214eb";
  ctx.beginPath();
  ctx.roundRect(cx - 44, 3, 88, 35, 18);
  ctx.fill();
  ctx.fillStyle = "#ffb500";
  ctx.font = "600 18px sans-serif";
  ctx.textAlign = "center";
  ctx.fillText(mode === "gr" ? "≈" + zoom + " mm" : +z.toFixed(z < 1 ? 2 : 1) + "×", cx, 27);
  if (mode === "photo") {
    ctx.fillStyle = "#dedede";
    ctx.font = "12px sans-serif";
    const field = front ? "Trước" : z < .91 ? "Siêu rộng" : z < 3 ? "Chính" : z > 20 ? "Zoom số" : "Tele";
    ctx.fillText("Mô phỏng · " + field, cx, 110);
  }
  ctx.lineWidth = 1;
  for (let k = -12; k <= Math.ceil(Math.log2(high) * 12); k++) {
    const f = 2 ** (k / 12),
      angle = (Math.log2(f / z) * 94) / r;
    if (f < low || f > high || Math.abs(angle) > 0.9) continue;
    const sin = Math.sin(angle),
      cos = Math.cos(angle),
      end = r - (k % 6 === 0 ? 17 : 11);
    ctx.strokeStyle = k % 6 === 0 ? "#efefef" : "#858588";
    ctx.beginPath();
    ctx.moveTo(cx + sin * (r - 4), cy - cos * (r - 4));
    ctx.lineTo(cx + sin * end, cy - cos * end);
    ctx.stroke();
  }
  ctx.font = "12px sans-serif";
  ctx.fillStyle = "white";
  for (const f of [rearMin, 1, 2, 3, 4, 6, 10, 15, 20, 30, 60, 90, 120]) {
    const a = (Math.log2(f / z) * 94) / r;
    if (f < low || f > high || Math.abs(a) > 0.82) continue;
    ctx.fillText(f, cx + (r - 31) * Math.sin(a), cy - (r - 31) * Math.cos(a) + 4);
  }
  ctx.fillStyle = "#ffb500";
  ctx.fillRect(cx - 1.25, 45, 2.5, 22);
  dial.setAttribute("aria-valuemin", mode === "gr" ? 14 : low);
  dial.setAttribute("aria-valuemax", mode === "gr" ? Math.round(20 * grBase) : high);
  dial.setAttribute("aria-valuenow", zoom);
}
function bindZoomDrag(el, arc) {
  let state = null,
    hold = 0,
    suppress = false;
  el.addEventListener("pointerdown", (e) => {
    if (!e.isPrimary || e.button !== 0 || (video && options9.lock)) return;
    suppress = false;
    clearTimeout(dialTimer);
    e.target.setPointerCapture(e.pointerId);
    const rect = el.getBoundingClientRect(),
      scale = el.clientWidth / rect.width;
    state = { id: e.pointerId, x: e.clientX, y: e.clientY, zoom, rect, scale };
    if (!arc)
      hold = setTimeout(() => {
        if (state) {
          suppress = true;
          showDial(0);
        }
      }, 310);
  });
  el.addEventListener("pointermove", (e) => {
    if (!state || state.id !== e.pointerId) return;
    const dx = (e.clientX - state.x) * state.scale,
      dy = (e.clientY - state.y) * state.scale;
    if (!state.axis) {
      if (Math.hypot(dx, dy) < 6) return;
      state.axis = !arc && Math.abs(dy) > Math.abs(dx) ? "y" : "x";
      el.setPointerCapture(e.pointerId);
      clearTimeout(hold);
      suppress = true;
      lastTime = -1000;
      showDial(0);
    }
    let step = (state.axis === "y" ? -dy : dx) / 94;
    if (arc) {
      const r = el.clientWidth * 0.72;
      const turn = (x, y) =>
        (Math.atan2(
          (x - state.rect.left) * state.scale - el.clientWidth / 2,
          r + 49 - (y - state.rect.top) * state.scale,
        ) *
          r) /
        94;
      step = turn(e.clientX, e.clientY) - turn(state.x, state.y);
    }
    setZ(state.zoom * 2 ** step);
  });
  function end(e) {
    if (!state || e.pointerId !== state.id) return;
    clearTimeout(hold);
    state = null;
    if (!dial.hidden) showDial();
  }
  window.addEventListener("pointerup", end);
  window.addEventListener("pointercancel", end);
  el.addEventListener(
    "click",
    (e) => {
      if (suppress && e.detail) {
        e.stopImmediatePropagation();
        suppress = false;
      }
    },
    true,
  );
  el.addEventListener(
    "wheel",
    (e) => {
      e.preventDefault();
      setZ(zoom * 2 ** (-Math.sign(e.deltaY) / 6));
      showDial();
    },
    { passive: false },
  );
}
bindZoomDrag($("zoom"), false);
bindZoomDrag(dial, true);
dial.onkeydown = (e) => {
  if (e.key === "Escape") return hideDial();
  if (!["ArrowLeft", "ArrowRight", "ArrowDown", "ArrowUp"].includes(e.key)) return;
  e.preventDefault();
  setZ(zoom * 2 ** (["ArrowLeft", "ArrowDown"].includes(e.key) ? -1 / 6 : 1 / 6));
  showDial();
};
function center() {
  const b = q("#modes [aria-pressed=true]");
  if (!b) return;
  $("modes").style.transform = "translateX(" + (-b.offsetLeft - b.offsetWidth * 0.5) + "px)";
}
function tabs() {
  $("modes").replaceChildren();
  const items = nav;
  for (const [key, vi, zh] of items) {
    const b = button($("modes"), cn ? zh : vi, () => change(key), { "data-mode": key });
    b.disabled = busy();
    active(b, key === mode);
    if (key === "photo" && mode === "photo") {
      b.title = cn ? "再点一次选择影调" : "Chạm lại Ảnh để chọn cách xử lý";
      b.setAttribute("aria-haspopup", "dialog");
      b.onclick = enginePicker;
    }
  }
  center();
}
// Only GR and XPan keep their own selections. Return to the last everyday look when leaving.
function change(k) {
  hideDial();
  stopSuggestion();
  closeSheet();
  if (busy()) return;
  if (k === "more") return more();
  tiles.clear();
  if (k === mode) return;
  if (quickOpen()) quickPalette(false);
  reticle?.cancel();
  show($("hint"), false);
  show($("evbox"), false);
  $("screen").classList.remove("clean");
  saveProfile();
  lastTime = -1000;
  mode = k;
  restoreProfile();
  ex = 0;
  zoom = k === "people" ? 2 : k === "gr" ? 28 : 1;
  if (["gr", "high", "xpan", "land"].includes(k)) front = false;
  if (!pinned) load(front || mode === "people" ? 1 : mode === "night" ? 2 : 0);
  swatches();
  render();
  paint();
  animate($("view"), [{ opacity: 0.52 }, { opacity: 1 }], 250);
}
function toggleEV() {
  show($("evbox"), $("evbox").hidden);
}
$("ev").oninput = (e) => {
  ex = +e.target.value;
  transform();
  tools();
};
listen("evreset", () => {
  ex = 0;
  transform();
  tools();
});
function tools() {
  const w = $("tools");
  w.replaceChildren();
  const act = (k, title, html, f, on = false) => {
    const b = button(
      w,
      title,
      () => {
        if (!busy()) {
          if (k !== "evbtn") show($("evbox"), false);
          f();
        }
      },
      { id: k },
    );
    b.innerHTML = html;
    active(b, on);
    b.disabled = busy();
    return b;
  };
  const bolt = () =>
    act(
      "bolt",
      "Đèn flash",
      icon("bolt") + (flash === 2 ? "<small>A</small>" : ""),
      () => {
        flash = (flash + 1) % 3;
        tools();
        tips(["Tắt flash", "Bật flash", "Flash tự động"][flash]);
      },
      flash !== 0,
    ).classList.toggle("off", !flash);
  const ev = () =>
    act(
      "evbtn",
      "Bù sáng",
      mode === "photo" ? "<small>EV</small> " + (ex / 3).toFixed(1) : '<span class="frameicon">EV</span>',
      toggleEV,
      ex !== 0,
    );
  const menu = () => act("menu", "Tùy chọn", icon("menu"), settings);
  if (mode === "high") {
    act("mp", "Độ phân giải", '<span class="mp">' + resolution + "<small>MP</small></span>", () => {
      resolution = resolution === 200 ? 50 : 200;
      tools();
      tips(resolution + " MP · Mô phỏng");
    });
    return;
  }
  bolt();
  if (mode === "photo") {
    act(
      "livePhoto",
      "Ảnh động mô phỏng",
      icon("live"),
      () => {
        live = !live;
        tools();
        tips((live ? "Bật" : "Tắt") + " ảnh động · Mô phỏng");
      },
      live,
    ).classList.toggle("off", !live);
    ev();
    act("compose", "Gợi ý góc chụp", icon("grid"), suggestAngle, !!guideTimer);
    act("menu", "Tùy chọn", icon("dots"), settings);
    return;
  }
  if (mode === "gr")
    act(
      "raw",
      "Định dạng",
      '<span class="ring">' + (raw ? "RAW" : "JPG") + "</span>",
      () => {
        raw = !raw;
        tools();
        tips("Mô phỏng " + (raw ? "RAW" : "JPG"));
      },
      raw,
    );
  ev();
  if (mode === "gr")
    act(
      "snap",
      "Snap Focus",
      '<span class="snap">Snap</span>',
      () => {
        snap = (snap + 1) % 6;
        tools();
        tips("Snap · " + ["Tắt", "1 m", "1,5 m", "2 m", "3,5 m", "∞"][snap]);
      },
      snap > 0,
    );
  else if (mode === "video") {
    act("videoSize", "Độ phân giải", quality, () => {
      quality = quality === "4K" ? "1080P" : "4K";
      tools();
    });
    act("fps", "Tốc độ khung hình", fps + " fps", () => {
      fps = fps === 30 ? 60 : 30;
      tools();
    });
  } else {
    act(
      "sport",
      "Chụp chuyển động",
      icon("sport"),
      () => {
        sport = !sport;
        tips(sport ? "Bật chụp chuyển động" : "Tắt chụp chuyển động");
        tools();
      },
      sport,
    );
  }
  menu();
}
function render() {
  document.body.classList.toggle("pan", mode === "xpan");
  const gr = mode === "gr",
    vid = mode === "video";
  $("screen").dataset.mode = mode;
  $("shutter").className = vid ? "video" + (video ? " record" : "") : "";
  $("shutter").setAttribute("aria-label", video ? "Dừng quay" : vid ? "Quay thử" : "Chụp thử");
  $("flip").setAttribute("aria-label", gr ? "Tông phim" : "Đổi camera");
  if (!gr) $("flip").innerHTML = icon("flip");
  show($("flip"), mode !== "high" && mode !== "land" && mode !== "xpan");
  $("flip").disabled = busy();
  $("album").disabled = busy();
  show($("looks"), !vid && mode !== "high");
  show($("quickFrame"), mode === "photo");
  show($("full"), gr);
  show($("grpro"), gr);
  all("#grpro span").forEach((b, i) => b.classList.toggle("selected", i === Number(pro)));
  show(q(".guides"), grid);
  show($("recording"), !!video);
  tabs();
  tools();
  sync();
  zoomDraw();
  fit();
}
function pop(t) {
  $("ptitle").textContent = t;
  $("content").replaceChildren();
  show($("popup"), true);
  q("#popup section").scrollTop = 0;
  $("shutpop").focus({ preventScroll: true });
}
function close() {
  show($("popup"), false);
  $("popup").classList.remove("review");
}
function line(title, value, fn) {
  const b = button($("content"), title, fn);
  const text = document.createElement("span");
  text.textContent = value;
  b.appendChild(text);
  return b;
}
function details(text) {
  const p = document.createElement("p");
  p.textContent = text;
  $("content").appendChild(p);
}
function advancedSettings() {
  pop("Tùy chọn");
  if (!["video", "high"].includes(mode)) line("Xử lý ảnh", engines[engine][0] + "  ›", enginePicker);
  if (!["video", "high"].includes(mode))
    line("Bảng màu", key() + "  ›", () => {
      close();
      if (!quickOpen()) openPalette();
    });
  if (!["video", "high", "gr", "xpan"].includes(mode))
    line("Ảnh động", live ? "Bật" : "Tắt", () => {
      live = !live;
      tools();
      advancedSettings();
    });
  line("Lưới 3 × 3", grid ? "Bật" : "Tắt", () => {
    grid = !grid;
    show(q(".guides"), grid);
    tools();
    advancedSettings();
  });
  line("Hẹn giờ", delay ? delay + " giây" : "Tắt", () => {
    delay = delay === 0 ? 3 : delay === 3 ? 10 : 0;
    advancedSettings();
  });
  if (!["video", "xpan", "gr"].includes(mode))
    line("Tỉ lệ khung ngắm", ["Tự động", "4:3", "1:1", "16:9"][ratio], () => {
      ratio = (ratio + 1) % 4;
      fit();
      advancedSettings();
    });
  line("Nhãn chế độ", cn ? "中文" : "Tiếng Việt", () => {
    cn = !cn;
    tabs();
    advancedSettings();
  });
  line("Tất cả chế độ", "›", () => {
    close();
    more();
  });
  line("Đặt lại mô phỏng", "↺", () => {
    close();
    reset();
  });
  details(
    "Mô phỏng camera realme GT 8 Pro. Các tông màu do Nét GT tự phối. Trang chỉ dùng ảnh mẫu hoặc ảnh bạn chọn.",
  );
}
listen("shutpop", close);
$("popup").onclick = (e) => {
  if (e.target === $("popup")) close();
};
listen("grpro", () => {
  pro = !pro;
  render();
  if (pro) {
    show($("evbox"), true);
    tips("Pro · Chỉnh EV");
  } else show($("evbox"), false);
});
listen("full", () => {
  if (quickOpen()) quickPalette(false);
  $("screen").classList.add("clean");
  tips("Chạm khung ngắm để hiện lại");
});
listen("flip", () => {
  if (mode === "gr") return openPalette();
  if (busy()) return;
  if (quickOpen()) quickPalette(false);
  hideDial();
  front = !front;
  zoom = 1;
  ex = 0;
  if (!pinned) load(front || mode === "people" ? 1 : mode === "night" ? 2 : 0);
  zoomDraw();
  tools();
  animate($("view"), [{ opacity: 0.3 }, { opacity: 1 }]);
});
listen("looks", openPalette);
listen("lookTag", openPalette);
function cropScene(preview = false) {
  clearTimeout(refreshTimer);
  paint();
  const v = $("view"),
    img = $("scene"),
    r = mode === "xpan" ? 65 / 24 : v.clientWidth / v.clientHeight;
  const out = document.createElement("canvas"),
    scale = zoomScale();
  const w = Math.min(img.width, img.height * r) / scale,
    h = w / r;
  out.width = Math.round(w);
  out.height = Math.round(h);
  if (mode === "xpan") {
    const blocks = Math.max(1, Math.floor(w / 65));
    out.width = 65 * blocks;
    out.height = 24 * blocks;
  }
  const g = out.getContext("2d");
  g.filter = img.style.filter;
  if (front && (preview || options9.mirror || mode === "video")) {
    g.translate(out.width, 0);
    g.scale(-1, 1);
  }
  const y0 = (img.height - h * scale) / 2 + (h * scale - h) * (sc === 1 ? 0.17 : 0.5);
  g.drawImage(img, (img.width - w) / 2, y0, w, h, 0, 0, out.width, out.height);
  return out;
}
function capture(sec) {
  if (!source) return;
  reticle?.cancel();
  hideDial();
  const img = matte(cropScene()).toDataURL("image/jpeg", 0.97),
    desc =
      modeName() +
      " · " +
      engines[engine][0] +
      " · " +
      name() +
      (s.light ? " · " + lights[s.light][0] : "") +
      " · " +
      (mode === "gr" ? zoom + " mm" : zoom + "×") +
      (teleSample ? " · Mẫu 20×" : "") +
      (sec ? " · " + sec : "");
  saved = { img, desc, frame: mode === "video" };
  captures.push(saved);
  if (captures.length > 12) captures.shift();
  $("thumb").src = img;
  if (mode === "xpan")
    animate(
      $("scene"),
      [{ filter: "invert(1)" }, { filter: "grayscale(1)" }, { filter: $("scene").style.filter }],
      490,
    );
  else animate($("lights"), [{ opacity: flash === 1 ? 0.9 : 0.36 }, { opacity: 0 }], 230);
  animate($("album"), [{ transform: "scale(.67)" }, { transform: "scale(1)" }], 290);
}
function timer() {
  const sec = Math.floor((Date.now() - video) / 1000);
  $("recording").textContent =
    String(Math.floor(sec / 60)).padStart(2, "0") + ":" + String(sec % 60).padStart(2, "0");
}
function shoot() {
  settleZoom();
  stopSuggestion();
  if (mode === "video") {
    if (video) {
      timer();
      capture($("recording").textContent);
      clearInterval(tick);
      video = 0;
      tips("Đã lưu khung hình mô phỏng");
    } else {
      video = Date.now();
      timer();
      tick = setInterval(timer, 220);
      show($("evbox"), false);
    }
    render();
    return;
  }
  if (count) {
    clearInterval(count);
    count = 0;
    show($("hint"), false);
    render();
    return;
  }
  if (!delay) return capture("");
  let n = delay;
  tips(n);
  count = setInterval(() => {
    if (--n) {
      tips(n);
      return;
    }
    clearInterval(count);
    count = 0;
    show($("hint"), false);
    capture("");
    render();
  }, 1000);
  render();
}
let reviewAt = 0;
function browseCapture(index) {
  const item=captures[index];
  if (!item) return;
  const direction = Math.sign(index - reviewAt);
  reviewAt = index;
  pop((item.frame ? "Khung hình" : "Ảnh chụp thử") + "  ·  " + (index+1) + "/" + captures.length);
  $("popup").classList.add("review");
  const img = new Image();
  img.src = item.img;
  img.alt = item.desc;
  img.draggable=false;
  img.id="reviewImage";
  const box=$("content");
  box.append(img);
  if (direction) animate(img, [
    { transform: "translateX(" + direction * 42 + "%)", opacity: .45 },
    { transform: "none", opacity: 1 },
  ], 200);
  let start=null;
  img.onpointerdown=e=>{
    img.setPointerCapture(e.pointerId);
    start=[e.clientX,e.clientY];
  };
  img.onpointerup=e=>{
    if(!start)return;
    const dx=e.clientX-start[0],dy=e.clientY-start[1];
    start=null;
    if(dy>55&&dy>Math.abs(dx))return close();
    if(Math.abs(dx)>36&&Math.abs(dx)>Math.abs(dy))return browseCapture(index+(dx>0?-1:1));
  };
  const strip=document.createElement("div");
  strip.id="recentStrip";
  captures.forEach((entry,i)=>{
    const pick=button(strip,"Ảnh "+(i+1),()=>browseCapture(i));
    active(pick,i===index);
    const tiny=new Image();
    tiny.src=entry.img;
    tiny.alt="";
    pick.replaceChildren(tiny);
  });
  box.append(strip);
  strip.scrollLeft=strip.children[index].offsetLeft - strip.clientWidth/2 + 20;
  details(item.desc);
  const a = document.createElement("a");
  a.href = item.img;
  a.download = "NetGT-demo-"+(index+1)+".jpg";
  a.innerHTML = icon("download") + "Lưu ảnh mô phỏng";
  box.append(a);
}
listen("album", () => {
  if (!saved) return tips("Chụp thử để xem ảnh ở đây");
  reviewAt=captures.length-1;
  browseCapture(reviewAt);
});
let down = null,
  span = 0,
  base = 1,
  multi = false,
  drag,
  dragged = false,
  railDrag = 0,
  cancelTap = false;
const activePointers = new Map();
function distance() {
  const [p, q] = activePointers.values();
  return Math.hypot(q.x - p.x, q.y - p.y);
}
function shift(dir) {
  if (quickOpen()) {
    moveColor(dir);
    animate(
      $("imageCard"),
      [
        { transform: "translateX(" + dir * 13 + "px)", opacity: 0.76 },
        { transform: "translateX(0)", opacity: 1 },
      ],
      160,
    );
    return;
  }
  const i = nav.findIndex((x) => mode === x[0]);
  if (mode === "xpan") return;
  if (i < 0) return change("photo");
  if (nav[i + dir]) change(nav[i + dir][0]);
}
const view = $("view");
view.onpointerdown = (e) => {
  const p = { x: e.clientX, y: e.clientY, ev: ex,
    focused: reticle?.playState === "running" && !quickOpen() };
  view.setPointerCapture(e.pointerId);
  activePointers.set(e.pointerId, p);
  if (activePointers.size === 1) {
    multi = false;
    down = p;
  }
  if (activePointers.size === 2) {
    multi = true;
    span = distance();
    base = zoom;
  }
};
view.onpointermove = (e) => {
  if (!activePointers.has(e.pointerId)) return;
  activePointers.set(e.pointerId, { x: e.clientX, y: e.clientY });
  if (activePointers.size === 1 && !multi && down?.focused && !busy()) {
    const dx=e.clientX-down.x, dy=e.clientY-down.y;
    if (down.adjust || Math.abs(dy)>15 && Math.abs(dy)>Math.abs(dx)*1.6) {
      down.adjust=true;
      ex=clamp(down.ev-Math.round(dy/28), -6, 6);
      transform();
      tools();
      return;
    }
  }
  if (activePointers.size === 2 && span) {
    setZ((base * distance()) / span);
    showDial();
  }
};
view.onpointercancel = (e) => activePointers.delete(e.pointerId);
view.onpointerup = (e) => {
  activePointers.delete(e.pointerId);
  if (multi || !down || down.adjust) return;
  if ($("screen").classList.contains("clean")) {
    $("screen").classList.remove("clean");
    return;
  }
  const dx = e.clientX - down.x,
    dy = e.clientY - down.y;
  down = null;
  if (Math.abs(dx) > 36 && Math.abs(dx) > Math.abs(dy)) return shift(dx > 0 ? -1 : 1);
  if (dy > 52 && Math.abs(dx) < 40 && !busy()) return settings();
  if (Math.abs(dx) + Math.abs(dy) > 19) return;
  settleZoom();
  show($("evbox"), false);
  const f = $("reticle"),
    r = view.getBoundingClientRect();
  f.style.left = ((e.clientX - r.left) * 100) / r.width + "%";
  f.style.top = ((e.clientY - r.top) * 100) / r.height + "%";
  if (options9.suggest && mode === "night") tips("Giữ máy ổn định khi chụp đêm");
  reticle?.cancel();
  const fixed = front || mode !== "gr" && zoom < .91;
  if (fixed && options9.suggest) tips("Ống nét cố định · Đo sáng mô phỏng");
  reticle = animate(
    f,
    [
      { transform: "scale(1.4)", opacity: 1 },
      { transform: "scale(1)", opacity: 1, offset: 0.09, borderColor: "#ffb500" },
      { opacity: 1, offset: 0.11, borderColor: fixed ? "#ffb500" : "#71e2a4" },
      { opacity: 1, offset: 0.9, borderColor: fixed ? "#ffb500" : "#71e2a4" },
      { opacity: 0 },
    ],
    3000,
  );
  if (options9.tapShot && mode === "photo" && !quickOpen() && !busy()) shoot();
};
view.onwheel = (e) => {
  e.preventDefault();
  setZ(zoom + (e.deltaY < 0 ? 1 : -1) * (mode === "gr" ? 12 : 0.2));
};
$("rail").onpointerdown = (e) => {
  railDrag = e.clientX;
  cancelTap = false;
};
$("rail").onpointerup = (e) => {
  if (!$("popup").hidden) return;
  if (Math.abs(e.clientX - railDrag) > 36) {
    cancelTap = true;
    shift(e.clientX > railDrag ? -1 : 1);
  }
};
$("rail").addEventListener(
  "click",
  (e) => {
    if (cancelTap) {
      e.stopPropagation();
      cancelTap = false;
    }
  },
  true,
);
const shutter = $("shutter");
let burstTimer = 0, burstCount = 0;
function releaseBurst() {
  clearTimeout(burstTimer);
  burstCount = 0;
  delete shutter.dataset.burst;
}
function shootNext() {
  if (drag == null || busy() || mode !== "photo" || activeSheet || quickOpen() || document.hidden)
    return releaseBurst();
  dragged = true;
  shutter.dataset.burst = String(++burstCount);
  shoot();
  if (burstCount < 10) burstTimer = setTimeout(shootNext, 220);
}
window.addEventListener("blur", releaseBurst);
shutter.onpointerdown = (e) => {
  if (mode === "xpan") return;
  drag = e.clientY;
  dragged = false;
  shutter.setPointerCapture(e.pointerId);
  if (options9.holdBurst && mode === "photo" && !delay && !quickOpen())
    burstTimer = setTimeout(shootNext, 380);
};
shutter.onpointermove = (e) => {
  if (drag == null || busy() || burstCount) return;
  const dy = e.clientY - drag;
  if (Math.abs(dy) > 16) clearTimeout(burstTimer);
  dragged = dy > 24;
  shutter.firstElementChild.style.transform = "translateY(" + clamp(dy, 0, 17) + "px)";
};
shutter.onpointercancel = () => {
  releaseBurst();
  drag = null;
  shutter.firstElementChild.style.transform = "";
};
shutter.onpointerup = (e) => {
  const wasBurst = burstCount > 0;
  releaseBurst();
  if (!wasBurst && !busy() && drag != null && (dragged || e.clientY - drag > 24)) {
    dragged = true;
    change(mode === "gr" ? "photo" : "gr");
  }
  drag = null;
  shutter.firstElementChild.style.transform = "";
};
listen("shutter", (e) => {
  if (!dragged || e.detail === 0) shoot();
  dragged = false;
});
function reset() {
  closeSheet();
  stopSuggestion();
  options9 = defaults();
  if (quickOpen()) quickPalette(false);
  clearInterval(tick);
  clearInterval(count);
  count = video = 0;
  prints.clear();
  profiles.clear();
  selections.clear();
  engine = 0;
  s = init();
  tiles.clear();
  mode = "photo";
  pinned = front = cn = live = sport = pro = raw = false;
  grid = true;
  flash = delay = ex = ratio = snap = 0;
  zoom = 1;
  quality = "4K";
  resolution = 200;
  fps = 30;
  show($("evbox"), false);
  show($("hint"), false);
  $("screen").classList.remove("clean");
  if (user) {
    URL.revokeObjectURL(user);
    user = "";
  }
  load(0);
  render();
}
listen("reset", () => {
  s = init(engine);
  sync();
  swatches();
  paint();
  note("Đã đặt lại màu");
});
window.addEventListener("keydown", (e) => {
  if ($("dialog").open || $("frameEditor").open) return;
  if ($("popup").classList.contains("review") && ["ArrowLeft","ArrowRight"].includes(e.key)) {
    browseCapture(reviewAt+(e.key==="ArrowRight"?1:-1));
    return;
  }
  if (e.key === "Escape" && count) return shoot();
  if (e.key === "Escape" && activeSheet) {
    if (sheetPage === 3 && activeSheet === "preferences") preferences(0);
    else closeSheet();
    return;
  }
  if (e.key === "Escape" && guideTimer) {
    stopSuggestion();
    return;
  }
  if (activeSheet) return;
  if (e.key === "Escape") {
    if (ed()) editor(false);
    else if (!$("popup").hidden) close();
    else if (!$("evbox").hidden) show($("evbox"), false);
    else if (quickOpen()) backPalette();
    else solo(false);
    return;
  }
  if (ed() || !$("popup").hidden || e.target.tagName === "INPUT") return;
  if (e.key === "ArrowLeft" || e.key === "ArrowRight") shift(e.key === "ArrowRight" ? 1 : -1);
  if (e.key === " " && e.target === document.body) {
    e.preventDefault();
    shoot();
  }
});
setupStudio();
setupStrip();
reset();
const query = new URLSearchParams(location.search);
if (query.get("camera") === "1") document.body.classList.add("cameraOnly");
if (query.get("mode") === "xpan") change("xpan");
if (query.get("mode") === "gr") change("gr");
const selectedEngine = Number(query.get("engine"));
if (
  query.has("engine") &&
  Number.isInteger(selectedEngine) &&
  selectedEngine >= 0 &&
  selectedEngine < engines.length
)
  chooseEngine(selectedEngine);
const selectedLook = styles.findIndex((r) => r[0] === query.get("look"));
if (selectedLook >= 0) pick(selectedLook);
if (query.get("palette") === "1" && mode !== "xpan") quickPalette(true);
if (query.get("soft") === "1" && quickOpen()) openLights(true);
document.fonts.ready.then(fit);
if (mode === "photo" && !quickOpen()) {
  if (query.get("settings") === "general") preferences(0);
  if (query.get("settings") === "photo") preferences(1);
  if (query.get("settings") === "video") preferences(2);
  if (query.get("menu") === "1") quickMenu();
}

if (query.get("tele") === "1" && mode === "photo" && !quickOpen()) {
  load(2, true);
  teleSample = true;
  setZ(20);
  settleZoom();
  showDial(12000);
} else if (query.get("dial") === "1" && !quickOpen()) showDial(7500);

// Optional walkthrough. The first touch or key hands the camera back to the user.
if (query.get("tour") === "1" && mode === "photo" && !quickOpen() && !activeSheet) {
  const stops = [rearMin, 1, 3, 6, 3, 1];
  let automatic = true;
  let next;
  function stopTour() {
    automatic = false;
    clearTimeout(next);
    for (const event of ["pointerdown", "keydown", "wheel"]) window.removeEventListener(event, stopTour, true);
  }
  function visit() {
    if (!automatic || !stops.length || document.hidden) return stopTour();
    setZ(stops.shift());
    showDial(4400);
    next = setTimeout(visit, 930);
  }
  for (const event of ["pointerdown", "keydown", "wheel"]) window.addEventListener(event, stopTour, true);
  showDial(7500);
  if (!reduced.matches) next = setTimeout(visit, 620);
  else stopTour();
}
