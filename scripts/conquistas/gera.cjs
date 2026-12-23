/* node scripts/conquistas/gera.cjs saida [filtro]: desenha as artes de todas as conquistas do app a partir do catálogo. */
const fs = require("fs"),
  path = require("path"),
  sharp = require("sharp");
const { back, front } = require("./base.cjs"),
  MOTIFS = require("./motivos.cjs");
const ASSETS = path.join(__dirname, "../../android/app/src/main/assets");
const LADDER = ["bronze", "silver", "gold", "emerald", "sapphire", "ruby", "violet", "diamond"];
const ladder = (n) =>
  n === 1
    ? ["gold"]
    : n === 2
      ? ["silver", "gold"]
      : n <= 4
        ? LADDER.slice(0, n)
        : [...LADDER.slice(0, n - 1), "diamond"];
const list = JSON.parse(
  fs.readFileSync(path.join(ASSETS, "achievement-catalog.json"), "utf8"),
).achievements;
function svg(entry) {
  const fam = list.filter((e) => e.family === entry.family),
    i = fam.indexOf(entry),
    n = fam.length,
    m = ladder(n)[i],
    f = MOTIFS[entry.family];
  if (!f) throw Error("sem motivo: " + entry.family);
  const lvl = n === 1 ? 3 : Math.round((3 * i) / (n - 1));
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 160 160" width="512" height="512">${back(entry.tab, lvl)}${f(m, i, n, m === "gold" ? "violet" : "gold")}${front(entry.tab, lvl)}</svg>`;
}
const draw = (entry, px) => sharp(Buffer.from(svg(entry)), { density: 72 * 2 }).resize(px, px);
module.exports = { list, draw };
if (require.main === module)
  (async () => {
    const out = process.argv[2],
      filter = new RegExp(process.argv[3] || ".");
    for (const e of list.filter((x) => filter.test(x.id)))
      for (const [dir, px] of [
        ["ach-art", 512],
        ["ach-art-thumb", 256],
      ]) {
        const d = path.join(out, dir, e.tab);
        fs.mkdirSync(d, { recursive: true });
        await draw(e, px)
          .webp({ quality: 92, alphaQuality: 100 })
          .toFile(path.join(d, e.art + ".webp"));
      }
    console.log("ok");
  })();
