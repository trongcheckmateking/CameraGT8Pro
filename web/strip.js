const engines = [
  ["GT", "Tự nhiên · theo ống kính"],
  ["RICOH GR", "Đường phố · nhấn vùng giữa"],
  ["Hasselblad", "Mềm sáng · dịu màu da"],
  ["vivo ZEISS", "Kết cấu · giữ màu trung tính"],
  ["Leica", "Phong cảnh · bóng sâu"],
];
let engine = 0;
let cacheSource, cacheEngine;
const inputs = new Map();
function basePixels(from) {
  if (!engine) return from;
  if (cacheSource !== source || cacheEngine !== engine) {
    inputs.clear();
    cacheSource = source;
    cacheEngine = engine;
  }
  if (!inputs.has(from)) {
    const out = new ImageData(from.width, from.height);
    colorPixels(from.data, out.data, table(styles.length + engine), 100, 0, 0);
    inputs.set(from, out);
  }
  return inputs.get(from);
}
// Profiles are session-local in the simulator. Dedicated modes have their own defaults.
const profiles = new Map(),
  selections = new Map();
const profileName = () => (["gr", "xpan"].includes(mode) ? mode : "photo");
const styleIds = () => Array.from({ length: 5 }, (_, i) => engine * 5 + i);
function saveProfile() {
  profiles.set(profileName(), engine);
  selections.set(profileName() + "/" + engine, { ...s });
}
function restoreProfile() {
  const next = profiles.get(profileName()) ?? (mode === "gr" ? 1 : mode === "xpan" ? 2 : 0);
  if (next !== engine) tiles.clear();
  engine = next;
  s = { ...(selections.get(profileName() + "/" + engine) ?? init(engine, engine === 0 ? -1 : engine * 5)) };
}
function chooseEngine(n) {
  if (busy() || !engines[n]) return;
  saveProfile();
  profiles.set(profileName(), n);
  restoreProfile();
  if (s.id < 0) s = init(engine, engine * 5);
  swatches();
  sync();
  paint();
}
function enginePicker() {
  if (busy() || ["video", "high"].includes(mode)) return;
  pop("Xử lý ảnh");
  engines.forEach(([title, desc], n) => {
    const b = line(title, engine === n ? "✓" : "", () => {
      close();
      chooseEngine(n);
      if (mode === "photo" && !quickOpen()) quickPalette(true);
    });
    b.dataset.engine = n;
    active(b, n === engine);
    const t = document.createElement("div"),
      sub = document.createElement("small");
    sub.textContent = desc;
    t.textContent = title;
    b.firstChild.replaceWith(t);
    t.append(sub);
  });
  details("Mỗi hãng có 5 phong cách do Nét GT tự phối. Vuốt ngang để thử lần lượt trong bộ đã chọn.");
}
function bindPhotoHold(tab) {
  let timer,
    x,
    y,
    held = false;
  const cancel = () => clearTimeout(timer);
  const open = () => {
    cancel();
    if (!tab.isConnected || busy()) return;
    held = true;
    if (mode !== "photo") change("photo");
    enginePicker();
  };
  tab.setAttribute("aria-haspopup", "dialog");
  tab.title = "Nhấn giữ Ảnh để chọn cách xử lý";
  tab.onpointerdown = (e) => {
    if (!e.isPrimary || e.button !== 0) return;
    x = e.clientX;
    y = e.clientY;
    held = false;
    cancel();
    timer = setTimeout(open, 480);
  };
  tab.onpointermove = (e) => {
    if (Math.hypot(x - e.clientX, y - e.clientY) > 10) cancel();
  };
  tab.onpointerleave = tab.onpointerup = tab.onpointercancel = cancel;
  // Suppress the compatibility click sent to the engine row under the finger
  // when a long press reveals the menu before the finger is lifted.
  tab.addEventListener(
    "touchend",
    (e) => {
      if (held && e.cancelable) e.preventDefault();
    },
    { passive: false },
  );
  tab.oncontextmenu = (e) => e.preventDefault();
  tab.onkeydown = (e) => {
    if (e.key === "Enter" || e.key === " ") {
      e.preventDefault();
      if (!e.repeat) open();
    }
  };
  tab.onclick = () => {
    if (held) {
      held = false;
      return;
    }
    if (mode === "photo") tips("Nhấn giữ Ảnh để đổi cách xử lý");
    else change("photo");
  };
}
function moveColor(step) {
  const ids = styleIds();
  const slot = s.id < 0 ? (step > 0 ? -1 : 0) : ids.indexOf(s.id);
  pick(ids[(slot + step + ids.length) % ids.length]);
}
function setupStrip() {
  setupQuick();
  const row = $("swatches");
  listen("previousLook", () => moveColor(-1));
  listen("nextLook", () => moveColor(1));
  let drag,
    skip = false;
  row.onpointerdown = (e) => {
    if (!e.isPrimary || e.button !== 0) return;
    skip = false;
    drag = { x: e.clientX, y: e.clientY, id: e.pointerId };
  };
  row.onpointermove = (e) => {
    if (drag?.id !== e.pointerId || Math.abs(e.clientX - drag.x) < 7) return;
    skip = true;
    row.setPointerCapture(e.pointerId);
  };
  row.onpointerup = (e) => {
    if (drag?.id !== e.pointerId) return;
    const dx = e.clientX - drag.x;
    if (Math.abs(dx) > 20 && Math.abs(dx) > Math.abs(e.clientY - drag.y)) {
      skip = true;
      moveColor(dx < 0 ? 1 : -1);
    }
    drag = null;
  };
  row.onpointercancel = () => {
    drag = null;
    skip = false;
  };
  row.addEventListener(
    "click",
    (e) => {
      if (skip && e.detail) {
        e.stopPropagation();
        skip = false;
      }
    },
    true,
  );
  row.onwheel = (e) => {
    const d = Math.abs(e.deltaX) > Math.abs(e.deltaY) ? e.deltaX : e.deltaY;
    if (!d) return;
    e.preventDefault();
    moveColor(Math.sign(d));
  };
  row.onkeydown = (e) => {
    if (!["ArrowLeft", "ArrowRight"].includes(e.key)) return;
    e.stopPropagation();
    e.preventDefault();
    moveColor(e.key === "ArrowLeft" ? -1 : 1);
    row.querySelector("[aria-pressed=true]")?.focus({ preventScroll: true });
  };
}
function quickOpen() {
  return !$("quick").hidden;
}
function openPalette() {
  if (busy()) return;
  if (mode === "xpan") return editor(true);
  if (["video", "high"].includes(mode)) return tips("Chọn chế độ Ảnh để dùng màu");
  quickPalette(!quickOpen());
}
function quickPalette(on) {
  if (ed()) editor(false);
  $("screen").classList.toggle("choosing", on);
  show($("quick"), on);
  show($("styleInfo"), on);
  $(on ? "quickCards" : "filmHome").append($("filmStrip"));
  for (const id of ["looks", "open-editor"]) $(id).setAttribute("aria-expanded", String(on));
  q("#looks span").textContent = on ? "Xong" : "Màu";
  syncQuick();
  if (on)
    animate(
      $("quick"),
      [
        { opacity: 0, transform: "translateY(9px)" },
        { opacity: 1, transform: "translateY(0)" },
      ],
      175,
    );
}
function syncQuick() {
  if (!quickOpen()) return;
  const ids = styleIds();
  $("engineName").textContent = engines[engine][0];
  $("engineRange").textContent = styles[ids[0]][0] + " – " + styles[ids[4]][0];
  $("engineDesc").textContent = engines[engine][1];
  $("quickLabel").textContent = engines[engine][0] + " · " + (s.id < 0 ? "Gốc" : name());
  $("quickAmount").value = s.id < 0 ? 0 : s.amount;
  $("quickValue").textContent = s.id < 0 ? "—" : s.amount + "%";
  $("quickTone").textContent = s.tone;
  $("quickChroma").textContent = s.chroma;
  $("quickAmount").style.setProperty("--pos", $("quickAmount").value + "%");
}
function setupQuick() {
  listen("quickOriginal", () => pick(-1));
  listen("quickEdit", () => editor(true));
  $("quickAmount").oninput = (e) => {
    if (s.id < 0) s.id = engine * 5;
    s.amount = Number(e.target.value);
    sync();
    paint(true);
  };
  $("quickAmount").onchange = () => paint();
}
