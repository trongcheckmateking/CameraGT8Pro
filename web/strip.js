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
const order = [20, 21, 22, 23, 24, -1, ...Array.from({ length: 20 }, (_, i) => i)];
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
  row.addEventListener("pointerdown", (e) => {
    if (e.button !== 0) return;
    autoCenter = false;
    skipClick = false;
    clearTimeout(stripTimer);
    if (e.pointerType === "mouse") grab = { x: e.clientX, left: row.scrollLeft };
  });
  row.addEventListener("pointermove", (e) => {
    if (!grab) return;
    const dx = e.clientX - grab.x;
    if (Math.abs(dx) < 4 && !skipClick) return;
    skipClick = true;
    row.setPointerCapture(e.pointerId);
    row.classList.add("dragging");
    row.scrollLeft = grab.left - dx;
  });
  const release = () => {
    if (!grab) return;
    grab = null;
    row.classList.remove("dragging");
    if (skipClick) after();
  };
  row.addEventListener("pointerup", release);
  row.addEventListener("pointercancel", release);
  row.addEventListener("pointerleave", (e) => {
    if (!row.hasPointerCapture(e.pointerId)) release();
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
