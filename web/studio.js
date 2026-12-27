// The simulator uses sample images. Never stamp made-up exposure data on a frame.
const papers = ["Tắt", "Trắng", "Đen", "Kem", "Theo ảnh"];
const badges = ["NÉT GT", "RICOH GR", "HASSELBLAD", "ZEISS", "LEICA"];
const inks = ["#927647", "#ba7700", "#ce6418", "#104bb4", "#b83136"];
const prints = new Map();
function printStyle() {
  if (!prints.has(engine))
    prints.set(engine, {
      paper: 0,
      layout: 0,
      accent: 0,
      margin: 22,
      brand: true,
      device: true,
      exposure: true,
      style: true,
      signature: "",
    });
  return prints.get(engine);
}
function hasFooter(f) {
  return f.paper !== 0 && f.layout !== 2 && (f.brand || f.device || f.exposure || f.style || f.signature);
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
  const f = printStyle(),
    paper = f.paper;
  show($("borderBox"), !["video", "high"].includes(mode));
  $("panFrame").textContent = paper ? papers[paper] : "Khung";
  $("quickFrame").title = paper ? "Khung · " + papers[paper] : "Khung ảnh";
  active($("quickFrame"), paper);
  const caption = [f.brand ? badges[engine] : "", f.style && s.id >= 0 ? key() : ""]
    .filter(Boolean)
    .join("  /  ");
  $("signature").textContent = paper ? (hasFooter(f) && caption ? caption : papers[paper]) : "Không khung";
  $("signature").style.color = paper && !f.accent && f.brand && hasFooter(f) ? inks[engine] : "";
  all("#papers button").forEach((b, i) => active(b, paper === i));
}
function setupStudio() {
  listen("panToggle", () => {
    close();
    change(mode === "xpan" ? "photo" : "xpan");
  });
  listen("closePan", () => change("photo"));
  listen("panOptions", settings);
  setupFrames();
  listen("stock", () => editor(true));
  papers.forEach((t, i) =>
    button($("papers"), t, () => {
      printStyle().paper = i;
      studioSync();
    }),
  );
  for (const pad of all(".tonePad")) setupPad(pad);
}
function setupPad(pad) {
  function choose(e) {
    const rect = pad.getBoundingClientRect();
    const inset = pad.id === "quickPad" ? 0.1 : 0;
    const axis = (ratio) => clamp(Math.round(((ratio - inset) * 200) / (1 - 2 * inset)) - 100, -100, 100);
    s.chroma = axis((e.clientX - rect.left) / rect.width);
    if (Math.abs(s.chroma) < 5) s.chroma = 0;
    s.tone = -axis((e.clientY - rect.top) / rect.height);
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
function matte(src, f = printStyle(), target = document.createElement("canvas")) {
  const { paper } = f;
  if ((!paper || ["video", "high"].includes(mode)) && target.id !== "frameSample") return src;
  const out = target,
    w = src.width,
    h = src.height;
  const pad = paper ? Math.max(1, Math.round((w * f.margin) / 1000)) : 0,
    foot = hasFooter(f) ? Math.round(w * 0.105) : pad;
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
  if (!hasFooter(f)) return out;
  c.translate(pad, h + pad);
  const ink = paper === 2 ? "#f8f8f7" : "#191917",
    y = foot * 0.48,
    sub = y + w * 0.029;
  const lightInks = ["#ecd199", "#ffba4c", "#ffa863", "#90b4ff", "#ff787a"];
  const color =
    f.accent === 1
      ? ink
      : f.accent === 2
        ? paper === 2
          ? "#f1bd73"
          : "#93630c"
        : paper === 2
          ? lightInks[engine]
          : inks[engine];
  const join = (...parts) => parts.filter(Boolean).join("   ·   ");
  const title = join(f.signature, f.device ? "realme GT 8 Pro" : "");
  const badge = f.brand ? badges[engine] : "";
  const code = f.style
    ? s.id < 0 || !(s.amount || s.tone || s.chroma)
      ? "Gốc"
      : key() + "  /  " + name()
    : "";
  const info = f.exposure
    ? "Mô phỏng    /    " +
      modeName() +
      "    " +
      (mode === "gr" ? zoom + " mm" : zoom + "×") +
      (mode === "xpan" ? "    65:24" : "")
    : "";
  function text(value, x, base, size, limit, col, bold = false) {
    if (!value) return;
    c.fillStyle = col;
    const weight = bold ? "700 " : "500 ";
    c.font = weight + w * size + "px Be";
    const k = Math.min(1, (limit * w) / c.measureText(value).width);
    if (k < 1) c.font = weight + w * size * k + "px Be";
    c.fillText(value, x, base);
  }
  if (f.layout === 1) {
    c.textAlign = "center";
    text(join(badge, title), w / 2, y, 0.027, 0.94, color, true);
    text(join(info, code), w / 2, sub, 0.018, 0.94, ink);
  } else {
    const max = badge || code ? 0.59 : 1;
    text(title, 0, y, 0.028, max, ink, true);
    text(info, 0, sub, 0.018, max, ink);
    c.textAlign = "right";
    if (badge && engine === 3 && !f.accent) {
      c.font = "700 " + w * 0.027 + "px Be";
      const size = c.measureText(badge).width + w * 0.018;
      c.fillStyle = inks[engine];
      c.fillRect(w - size, y - w * 0.026, size, w * 0.031);
      text(badge, w - w * 0.009, y, 0.027, 0.35, "#fff", true);
    } else text(badge, w, y, 0.027, 0.38, color, true);
    text(code, w, sub, 0.017, 0.38, ink);
  }
  return out;
}

// Edit a private copy. Dismissal, including Escape, discards the entire draft.
function setupFrames() {
  let draft, sourceCrop, owner;
  const modal = $("frameEditor");
  const fields = {
    brand: "frameBrand",
    device: "frameDevice",
    style: "frameStyle",
    exposure: "frameExposure",
  };
  const groups = [
    ["framePaper", "paper", papers],
    ["frameLayout", "layout", ["Hai bên", "Căn giữa", "Chỉ viền"]],
    ["frameInk", "accent", ["Theo hãng", "Đơn sắc", "Vàng"]],
  ];
  function refresh() {
    const text = draft.paper !== 0 && draft.layout !== 2;
    for (const [id, field] of groups) {
      all("#" + id + " button").forEach((b, i) => {
        active(b, i === draft[field]);
        b.disabled = field === "layout" ? !draft.paper : field === "accent" && !text;
      });
    }
    for (const id of [...Object.values(fields), "credit"]) $(id).disabled = !text;
    $("frameWidth").disabled = !draft.paper;
    $("frameWidth").style.setProperty("--pos", ((draft.margin - 5) / 45) * 100 + "%");
    $("frameWidthLabel").textContent = (draft.margin / 10).toFixed(1) + "%";
    const preview = matte(sourceCrop, draft, $("frameSample"));
    const detail = $("captionZoom");
    detail.style.visibility = hasFooter(draft) ? "visible" : "hidden";
    detail.width = preview.width;
    detail.height = Math.max(1, Math.round(sourceCrop.width * 0.105));
    if (hasFooter(draft)) detail.getContext("2d").drawImage(preview, 0, detail.height - preview.height);
  }
  for (const [id, field, choices] of groups)
    choices.forEach((name, i) =>
      button($(id), name, () => {
        draft[field] = i;
        refresh();
      }),
    );
  for (const [field, id] of Object.entries(fields))
    $(id).onchange = () => {
      draft[field] = $(id).checked;
      refresh();
    };
  $("credit").oninput = () => {
    draft.signature = $("credit").value.trim();
    refresh();
  };
  $("frameWidth").oninput = () => {
    draft.margin = Number($("frameWidth").value);
    refresh();
  };
  function open() {
    if (!source || busy() || ["video", "high"].includes(mode)) return;
    owner = engine;
    draft = { ...printStyle() };
    if (!draft.paper) draft.paper = 1;
    $("frameTitle").textContent = "Khung · " + engines[owner][0];
    $("frameWidth").value = draft.margin;
    $("credit").value = draft.signature;
    for (const [field, id] of Object.entries(fields)) $(id).checked = draft[field];
    sourceCrop = cropScene();
    refresh();
    modal.showModal();
    q(".frameScroll").scrollTop = 0;
  }
  for (const id of ["quickFrame", "customFrame", "panFrame"]) listen(id, open);
  listen("discardFrame", () => modal.close());
  modal.onclose = () => {
    if (!modal.open) {
      sourceCrop = draft = null;
      $("credit").value = "";
    }
  };
  listen("saveFrame", () => {
    prints.set(owner, draft);
    studioSync();
    modal.close();
  });
}
