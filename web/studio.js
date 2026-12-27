// The simulator uses sample images. Never stamp made-up exposure data on a frame.
const papers = ["Tắt", "Trắng", "Đen", "Kem", "Theo ảnh"];
const badges = ["NÉT GT", "RICOH GR", "HASSELBLAD", "ZEISS", "LEICA"];
const inks = ["#927647", "#ba7700", "#ce6418", "#104bb4", "#b83136"];
let paper = 0;
function family() {
  return s.id < 0 || !(s.amount || s.tone || s.chroma) ? 0 : Math.floor(s.id / 5);
}
function fitPan() {
  const box = q(".canvas").getBoundingClientRect();
  const w = 871,
    h = 412;
  const scale = Math.min((box.width - 6) / w, (box.height - 6) / h);
  const phone = $("phone"),
    shell = q(".shell");
  phone.style.setProperty("--scale", scale);
  phone.style.width = w * scale + "px";
  phone.style.height = h * scale + "px";
  shell.style.width = w + "px";
  shell.style.height = h + "px";
  $("screen").style.height = "390px";
  const v = $("view"),
    width = 704,
    height = (width * 24) / 65;
  v.style.inset = (390 - height) / 2 + "px auto auto 0px";
  v.style.width = width + "px";
  v.style.height = height + "px";
}
function studioSync() {
  for (const pad of all(".tonePad")) {
    pad.style.setProperty("--x", 50 + s.chroma / 2 + "%");
    pad.style.setProperty("--y", 50 - s.tone / 2 + "%");
  }
  $("stock").textContent = s.id < 0 ? "Gốc" : key() + "   /   " + name();
  $("panToggle").textContent = mode === "xpan" ? "Ảnh" : "XPan";
  $("panFrame").textContent = paper ? papers[paper] : "Khung";
  $("signature").textContent = paper ? badges[family()] + (s.id >= 0 ? "  /  " + key() : "") : "Không khung";
  $("signature").style.color = paper ? inks[family()] : "";
  all("#papers button").forEach((b, i) => active(b, paper === i));
}
function setupStudio() {
  listen("panToggle", () => {
    close();
    change(mode === "xpan" ? "photo" : "xpan");
  });
  listen("closePan", () => change("photo"));
  listen("panOptions", settings);
  listen("panFrame", () => {
    paper = (paper + 1) % papers.length;
    studioSync();
    tips(paper ? "Khung " + papers[paper] + " · " + badges[family()] : "Không khung");
  });
  listen("stock", () => editor(true));
  papers.forEach((t, i) =>
    button($("papers"), t, () => {
      paper = i;
      studioSync();
    }),
  );
  for (const pad of all(".tonePad")) setupPad(pad);
}
function setupPad(pad) {
  function choose(e) {
    const rect = pad.getBoundingClientRect();
    if (s.id < 0) s.id = engine * 5;
    s.chroma = clamp(Math.round(((e.clientX - rect.left) / rect.width) * 200) - 100, -100, 100);
    if (Math.abs(s.chroma) < 5) s.chroma = 0;
    s.tone = clamp(100 - Math.round(((e.clientY - rect.top) / rect.height) * 200), -100, 100);
    if (Math.abs(s.tone) < 5) s.tone = 0;
    sync();
    paint(true);
  }
  let lastTap, start;
  pad.onpointerup = (e) => {
    if (!e.isPrimary || !start) return;
    if (Math.hypot(start.x - e.clientX, start.y - e.clientY) > 10) {
      lastTap = null;
      return;
    }
    if (
      lastTap &&
      e.timeStamp - lastTap.time < 300 &&
      Math.hypot(e.clientX - lastTap.x, e.clientY - lastTap.y) < 24
    ) {
      s.tone = s.chroma = 0;
      sync();
      paint();
      lastTap = null;
    } else lastTap = { time: e.timeStamp, x: e.clientX, y: e.clientY };
  };
  pad.onpointerdown = (e) => {
    if (!e.isPrimary) return;
    start = { x: e.clientX, y: e.clientY };
    pad.setPointerCapture(e.pointerId);
    choose(e);
  };
  pad.onpointermove = (e) => {
    if (pad.hasPointerCapture(e.pointerId)) choose(e);
  };
  pad.onlostpointercapture = () => paint();
}
function matte(src) {
  if (!paper || mode === "video") return src;
  const out = document.createElement("canvas"),
    w = src.width,
    h = src.height;
  const pad = Math.round(w * 0.022),
    foot = Math.round(w * 0.105);
  out.width = w + 2 * pad;
  out.height = h + pad + foot;
  const c = out.getContext("2d");
  let bg = ["", "#fff", "#161715", "#f4ebda"][paper];
  if (paper === 4) {
    c.drawImage(src, 0, 0, 8, 8);
    const rgb = c.getImageData(0, 0, 8, 8).data;
    const sums = [0, 0, 0];
    for (let i = 0; i < rgb.length; i += 4) for (let j = 0; j < 3; j++) sums[j] += rgb[i + j];
    bg = "rgb(" + sums.map((v) => 170 + Math.floor(v / 192)).join(",") + ")";
  }
  c.fillStyle = bg;
  c.fillRect(0, 0, out.width, out.height);
  c.drawImage(src, pad, pad);
  c.translate(pad, h + pad);
  const ink = paper === 2 ? "#f8f8f7" : "#191917",
    y = foot * 0.48;
  c.fillStyle = ink;
  c.font = "700 " + w * 0.028 + "px Be";
  c.fillText("realme GT 8 Pro", 0, y);
  c.font = "500 " + w * 0.017 + "px Be";
  c.fillText(
    "Mô phỏng    /    " +
      modeName() +
      "    " +
      (mode === "gr" ? zoom + " mm" : zoom + "×") +
      (mode === "xpan" ? "    65:24" : ""),
    0,
    y + w * 0.027,
  );
  const i = family(),
    badge = badges[i];
  c.textAlign = "right";
  c.font = "700 " + w * 0.027 + "px Be";
  c.fillStyle = inks[i];
  if (i === 3) {
    const size = c.measureText(badge).width + w * 0.018;
    c.fillRect(w - size, y - w * 0.026, size, w * 0.031);
    c.fillStyle = "#fff";
    c.fillText(badge, w - w * 0.009, y);
  } else {
    if (paper === 2) c.fillStyle = "#f1bd73";
    c.fillText(badge, w, y);
  }
  c.fillStyle = ink;
  c.font = "500 " + w * 0.016 + "px Be";
  c.fillText(s.id < 0 ? "NÉT GT LAB" : "NÉT GT   /   STYLE " + key(), w, y + w * 0.028);
  return out;
}
