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
function chooseEngine(n) {
  engine = n;
  tiles.clear();
  sync();
  swatches();
  paint();
}
function enginePicker() {
  if (busy()) return;
  pop("Xử lý ảnh");
  engines.forEach(([title, desc], n) => {
    const b = line(title, engine === n ? "✓" : "", () => {
      close();
      chooseEngine(n);
    });
    b.dataset.engine = n;
    b.setAttribute("aria-pressed", String(n === engine));
    const t = document.createElement("div");
    const sub = document.createElement("small");
    sub.textContent = desc;
    t.textContent = title;
    b.firstChild.replaceWith(t);
    t.append(sub);
  });
  details("Nét GT tự phát triển các cách xử lý này. Màu đang chọn được giữ nguyên.");
}
// Keep Original between the last and first collections, with room for swipes in either direction.
const ids = styles.map((_, i) => i);
const order = [...ids.slice(-5), -1, ...ids.slice(0, -5)];
let stripTimer,
  grab = null,
  skipClick = false,
  autoCenter = false;
function alignCard(animated = false) {
  const row = $("swatches"),
    card = row.querySelector('[data-look="' + s.id + '"]');
  if (!card || !row.clientWidth) return;
  const x = card.offsetLeft + card.offsetWidth / 2 - row.clientWidth / 2;
  clearTimeout(stripTimer);
  autoCenter = true;
  row.scrollTo({ left: x, behavior: animated && !reduced.matches ? "smooth" : "instant" });
  stripTimer = setTimeout(() => (autoCenter = false), animated ? 450 : 60);
}
function moveColor(step) {
  const slot = order.indexOf(s.id);
  pick(order[(slot + step + order.length) % order.length]);
}
function setupStrip() {
  setupQuick();
  const row = $("swatches");
  listen("engine", enginePicker);
  listen("previousLook", () => moveColor(-1));
  listen("nextLook", () => moveColor(1));
  const settle = () => {
    if (grab || autoCenter || !row.clientWidth) return;
    const x = row.scrollLeft + row.clientWidth / 2;
    let best = null,
      delta = Infinity;
    for (const b of row.children) {
      const d = Math.abs(b.offsetLeft + b.offsetWidth / 2 - x);
      if (d < delta) {
        best = b;
        delta = d;
      }
    }
    if (best) pick(Number(best.dataset.look));
  };
  const after = () => {
    clearTimeout(stripTimer);
    stripTimer = setTimeout(settle, 100);
  };
  row.addEventListener(
    "scroll",
    () => {
      if (!autoCenter && !grab) after();
    },
    { passive: true },
  );
  // The simulator scales the phone to the viewport. Convert pointer motion to
  // carousel coordinates and select by distance, independent of fling velocity.
  row.addEventListener("pointerdown", (e) => {
    if (!e.isPrimary || e.button !== 0) return;
    autoCenter = false;
    skipClick = false;
    clearTimeout(stripTimer);
    grab = {
      id: e.pointerId,
      x: e.clientX,
      left: row.scrollLeft,
      scale: row.clientWidth / row.getBoundingClientRect().width,
    };
  });
  row.addEventListener("pointermove", (e) => {
    if (grab?.id !== e.pointerId) return;
    const dx = (e.clientX - grab.x) * grab.scale;
    if (Math.abs(dx) < 4 && !skipClick) return;
    skipClick = true;
    row.setPointerCapture(e.pointerId);
    row.classList.add("dragging");
    row.scrollLeft = grab.left - dx;
  });
  const release = (e) => {
    if (grab?.id !== e.pointerId) return;
    grab = null;
    if (skipClick) {
      if (e.type === "pointercancel") alignCard();
      else settle();
    }
    row.classList.remove("dragging");
  };
  row.addEventListener("pointerup", release);
  row.addEventListener("pointercancel", release);
  row.addEventListener("pointerleave", (e) => {
    if (!row.hasPointerCapture(e.pointerId)) release(e);
  });
  row.addEventListener(
    "click",
    (e) => {
      if (skipClick) {
        e.stopPropagation();
        skipClick = false;
      }
    },
    true,
  );
  row.addEventListener(
    "wheel",
    (e) => {
      if (Math.abs(e.deltaX) > Math.abs(e.deltaY)) {
        autoCenter = false;
        return;
      }
      if (e.deltaY) {
        e.preventDefault();
        moveColor(Math.sign(e.deltaY));
      }
    },
    { passive: false },
  );
  row.addEventListener("keydown", (e) => {
    if (e.key !== "ArrowLeft" && e.key !== "ArrowRight") return;
    e.stopPropagation();
    e.preventDefault();
    moveColor(e.key === "ArrowLeft" ? -1 : 1);
    row.querySelector("[aria-pressed=true]")?.focus({ preventScroll: true });
  });
  new ResizeObserver(() => alignCard()).observe(row);
}

// Move one carousel between the viewfinder and the detailed editor. This keeps
// the selected card, current sample and keyboard controls consistent.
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
  show($("collections"), on);
  show($("rail"), !on);
  $(on ? "quickCards" : "filmHome").append($("filmStrip"));
  $("looks").setAttribute("aria-expanded", String(on));
  $("open-editor").setAttribute("aria-expanded", String(on));
  q("#looks span").textContent = on ? "Xong" : "Màu";
  syncQuick();
  alignCard();
  if (on) {
    animate(
      $("quick"),
      [
        { opacity: 0, transform: "translateY(12px)" },
        { opacity: 1, transform: "translateY(0)" },
      ],
      175,
    );
  } else center();
}
function syncQuick() {
  if (!quickOpen()) return;
  $("quickLabel").textContent = s.id < 0 ? "Vuốt để chọn màu" : groups[s.bank] + "  ·  " + name();
  $("quickLabel").setAttribute("aria-label", "Chọn bộ màu, " + $("quickLabel").textContent);
  $("quickAmount").disabled = s.id < 0;
  $("quickAmount").value = s.id < 0 ? 0 : s.amount;
  $("quickValue").textContent = s.id < 0 ? "—" : s.amount + "%";
  $("quickAmount").style.setProperty("--pos", $("quickAmount").value + "%");
  all("#collections button").forEach((b, i) => active(b, s.id >= 0 && s.bank === i));
}
function setupQuick() {
  const chooseGroup = (i) => {
    if (s.id < 0 || s.bank !== i) pick(i * 5);
  };
  const range = (i) => styles[i * 5][0] + " – " + styles[i * 5 + 4][0];
  listen("quickLabel", () => {
    pop("Bộ màu");
    groups.forEach((title, i) => {
      const b = line(title, range(i), () => {
        close();
        chooseGroup(i);
      });
      b.dataset.group = i;
      active(b, s.id >= 0 && s.bank === i);
    });
  });
  listen("quickOriginal", () => pick(-1));
  listen("quickEdit", () => editor(true));
  $("quickAmount").oninput = (e) => {
    s.amount = Number(e.target.value);
    sync();
    paint(true);
  };
  $("quickAmount").onchange = () => paint();
  groups.forEach((title, i) => {
    const b = button($("collections"), title, () => chooseGroup(i));
    const label = document.createElement("small");
    label.textContent = range(i);
    b.append(label);
  });
}
