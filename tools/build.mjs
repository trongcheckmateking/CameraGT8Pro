import { readFileSync, writeFileSync, mkdirSync } from "node:fs";
import { fileURLToPath } from "node:url";
process.chdir(fileURLToPath(new URL("..", import.meta.url)));
const read = (path) => readFileSync(path, "utf8"),
  asset = (name) => readFileSync("web/static/" + name).toString("base64");
const spec = read("app/src/main/assets/presets.json");
const { styles, groups, bands, lights } = JSON.parse(spec);
if (
  lights.length !== 4 ||
  lights.some(([label, t, c]) => !label || ![t, c].every(Number.isInteger)) ||
  styles.length !== groups.length * 5 ||
  styles.some(([code]) => !/^([0-9a-f]{6} ){4}[0-9a-f]{6}$/.test(bands[code])) ||
  styles.some((row) => row.length !== 11 || row.slice(2).some((x) => !Number.isFinite(x))) ||
  new Set(styles.map((r) => r[0])).size !== styles.length
)
  throw Error("Check presets.json");
const grade = read("web/grade.js");
const font =
  "/*\n" +
  read("web/static/OFL.txt") +
  "\n*/\n" +
  [400, 500, 600, 700]
    .map(
      (w) =>
        "@font-face{font-family:Be;font-weight:" +
        w +
        ";font-display:swap;src:url(data:font/ttf;base64," +
        asset(w + ".ttf") +
        ') format("truetype")}',
    )
    .join("\n");
const pics = ["coast", "smile", "night"].map((k) => "data:image/jpeg;base64," + asset(k + ".jpg"));
const code =
  "'use strict';\nconst {groups,styles,bands,lights}=" +
  spec +
  ";\n" +
  grade +
  "\n" +
  read("web/studio.js") +
  "\n" +
  read("web/strip.js") +
  "\n" +
  read("web/veil.js") +
  "\n" +
  read("web/control.js") +
  "\n" +
  read("web/main.js");
const html = read("web/template.html")
  .replace("%%FONT%%", () => font)
  .replace(
    "%%CSS%%",
    () =>
      read("web/base.css") +
      "\n" +
      read("web/camera.css") +
      "\n" +
      read("web/studio.css") +
      "\n" +
      read("web/strip.css") +
      "\n" +
      read("web/control.css"),
  )
  .replace("%%IMAGES%%", () => JSON.stringify(pics))
  .replace("%%JS%%", () => code);
mkdirSync("dist", { recursive: true });
writeFileSync("dist/index.html", html);
if (process.argv.includes("--lut")) {
  const { buildLut, N } = new Function("styles", grade + ";return {buildLut,N}")(styles);
  mkdirSync("dist/lut", { recursive: true });
  const meta = [];
  styles.forEach((s, i) => {
    if (!/^[A-Z]\d\d$/.test(s[0])) throw Error("Invalid code");
    const tab = buildLut(i),
      name = s[0] + " " + groups[Math.floor(i / 5)] + " " + s[1];
    const lines = [
      'TITLE "NetGT ' + name + '"',
      "# Nét GT | independent creative look, sRGB in and out",
      "LUT_3D_SIZE " + N,
      "DOMAIN_MIN 0.0 0.0 0.0",
      "DOMAIN_MAX 1.0 1.0 1.0",
    ];
    for (let j = 0; j < tab.length; j += 3)
      lines.push([tab[j], tab[j + 1], tab[j + 2]].map((x) => (x / 65535).toFixed(6)).join(" "));
    writeFileSync("dist/lut/" + s[0] + ".cube", lines.join("\n") + "\n");
    meta.push(name);
  });
  writeFileSync(
    "dist/lut/Bang-mau.txt",
    "NÉT GT · Tông màu tự phối theo phong cách tham khảo. Không phải LUT chính hãng.\nĐầu vào và đầu ra sRGB, 33³. Không áp trực tiếp lên RAW, log hay HDR.\n\n" +
      meta.join("\n") +
      "\n",
  );
}
