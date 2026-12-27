const engines = [
  ["GT", "Tự nhiên · theo ống kính"],
  ["RICOH GR", "Đường phố · nhấn vùng giữa"],
  ["Hasselblad", "Mềm sáng · dịu màu da"],
  ["vivo ZEISS", "Kết cấu · giữ màu trung tính"],
  ["Leica", "Phong cảnh · bóng sâu"],
];
let engine = 0;
let cacheSource, cacheEngine, cacheLevel;
const inputs = new Map();
function basePixels(from) {
  const level = correctionLevel();
  if (!engine && !level) return from;
  if (cacheSource !== source || cacheEngine !== engine || cacheLevel !== level) {
    cacheLevel = level;
    inputs.clear();
    cacheSource = source;
    cacheEngine = engine;
  }
  if (!inputs.has(from)) {
    const corrected = clearVeil(from, level);
    const out = engine ? new ImageData(from.width, from.height) : corrected;
    if (engine) colorPixels(corrected.data, out.data, table(styles.length + engine), 100, 0, 0);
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
  if (s.id < 0 && !s.tone && !s.chroma) s = { ...init(engine, engine * 5), light: s.light };
  swatches();
  sync();
  paint();
}
function enginePicker() {
  if (busy() || ["video", "high"].includes(mode)) return;
  stopSuggestion();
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
  stopSuggestion();
  closeSheet();
  if (ed()) editor(false);
  if (on) show($("evbox"), false);
  $("screen").classList.toggle("choosing", on);
  show($("quick"), on);
  show($("styleInfo"), on);
  for (const id of ["looks", "open-editor"]) $(id).setAttribute("aria-expanded", String(on));
  $("view").setAttribute(
    "aria-label",
    on ? "Vuốt ngang đổi màu, chạm lấy nét" : "Chạm lấy nét, vuốt ngang đổi chế độ, chụm để zoom",
  );
  openLights(false);
  syncQuick();
  if (on) {
    drawSides();
    animate(
      $("quick"),
      [
        { opacity: 0, transform: "translateY(8px)" },
        { opacity: 1, transform: "translateY(0)" },
      ],
      185,
    );
  }
}
function backPalette() {
  if (!$("softPanel").hidden) openLights(false);
  else quickPalette(false);
}
// The outer slivers are the neighboring colors, evaluated on the small sample only.
function drawSides() {
  if (!source) return;
  const ids = styleIds();
  for (const [id, n] of [
    ["leftPeek", -1],
    ["rightPeek", 1],
  ]) {
    const el = $(id);
    const style = ids[(ids.indexOf(s.id) + n + ids.length) % ids.length];
    const k = [sourceNo, style, s.light, correctionLevel()].join("/");
    show(el, n > 0 || s.id >= 0);
    if (el.hidden || el.dataset.generation === k) continue;
    el.dataset.generation = k;
    const [, t, c] = lights[s.light];
    draw(el, source.small, style, 100, t, c);
  }
}
function syncQuick() {
  if (!quickOpen()) return;
  const ids = styleIds();
  $("engineName").textContent = engines[engine][0];
  $("engineDesc").textContent = engines[engine][1];
  $("engineRange").textContent = styles[ids[0]][0] + " – " + styles[ids[4]][0];
  const standard = s.id < 0;
  const label = standard ? "Tiêu chuẩn" : name();
  if ($("quickLabel").textContent !== label) {
    $("quickLabel").textContent = label;
    $("quickLabel").setAttribute("aria-label", label + ", chọn hãng xử lý");
    animate($("quickLabel"), [{ opacity: 0.25 }, { opacity: 1 }], 160);
  }
  $("quickAmount").value = s.amount;
  $("quickAmount").style.visibility = standard ? "hidden" : "visible";
  show($("amountStat"), !standard);
  $("quickValue").textContent = s.amount;
  $("lightValue").textContent = lights[s.light][0];
  const signed = (n) => (n === 0 ? "00" : n > 0 ? "+" + n : String(n));
  $("quickTone").textContent = signed(s.tone);
  $("quickChroma").textContent = signed(s.chroma);
  active($("softToggle"), s.light !== 0);
  $("quickOriginal").disabled = standard && !s.light && !s.tone && !s.chroma;
  $("quickPad").style.setProperty("--tint", standard ? "#595450" : "#" + bands[key()].split(" ")[1]);
  for (const [i, b] of all("#indicators button").entries()) {
    const id = i === 0 ? -1 : ids[i - 1];
    b.dataset.look = id;
    b.title = id < 0 ? "Tiêu chuẩn" : styles[id][0] + " · " + styles[id][1];
    b.setAttribute("aria-label", b.title);
    active(b, id === s.id);
  }
  all("#softList button").forEach((b, i) => active(b, i === s.light));
}
function openLights(open) {
  show($("softPanel"), open);
  show($("quickTones"), !open);
  $("softToggle").setAttribute("aria-expanded", String(open));
  if (open) {
    lightSamples();
    const row = $("softList");
    row.scrollLeft = s.light * row.children[0].offsetWidth;
  }
}
function lightSamples() {
  if (!source || $("softPanel").hidden) return;
  const stamp = [sourceNo, engine, s.id, s.amount, s.tone, s.chroma].join("/");
  if ($("softList").dataset.stamp === stamp) return;
  $("softList").dataset.stamp = stamp;
  all("#softList button").forEach((b, i) => {
    if (!i) return;
    const [, t, c] = lights[i];
    draw(
      b.querySelector("canvas"),
      source.tile,
      s.id,
      s.amount,
      clamp(s.tone + t, -100, 100),
      clamp(s.chroma + c, -100, 100),
    );
  });
}
function setupQuick() {
  listen("quickOriginal", () => {
    if (!busy()) {
      s.light = 0;
      pick(-1);
    }
  });
  listen("quickEdit", () => editor(true));
  listen("colorBack", backPalette);
  listen("quickLabel", () => {
    openLights(false);
    enginePicker();
  });
  listen("softToggle", () => openLights(true));
  listen("softTitle", () => openLights(false));
  for (let slot = 0; slot < 6; slot++)
    button($("indicators"), "", () => {
      if (!busy()) pick(slot === 0 ? -1 : styleIds()[slot - 1]);
    });
  const row = $("softList");
  function applyLight(index) {
    if (index === s.light || busy() || $("softPanel").hidden || !lights[index]) return;
    s.light = index;
    sync();
    paint();
  }
  lights.forEach(([title], i) => {
    const b = button(row, title, () => {
      applyLight(i);
      row.scrollTo({ left: i * b.offsetWidth, behavior: reduced.matches ? "instant" : "smooth" });
    });
    const sample = document.createElement("i");
    if (i) sample.append(document.createElement("canvas"));
    else sample.innerHTML = icon("none");
    b.prepend(sample);
  });
  let snap;
  row.onscroll = () => {
    clearTimeout(snap);
    snap = setTimeout(() => {
      if (!$("softPanel").hidden) applyLight(Math.round(row.scrollLeft / row.children[0].offsetWidth));
    }, 135);
  };
  $("quickAmount").oninput = (e) => {
    if (s.id < 0 || busy()) return;
    s.amount = Number(e.target.value);
    sync();
    paint(true);
  };
  $("quickAmount").onchange = () => paint();
}
