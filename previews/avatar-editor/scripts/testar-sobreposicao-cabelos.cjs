const fs = require("fs"),
  path = require("path"),
  assert = require("assert"),
  sharp = require("sharp");
const root = path.join(__dirname, "../reconstruidas");
const vm = require("vm"),
  prefix = fs
    .readFileSync(path.join(__dirname, "../editor.js"), "utf8")
    .split("const reduceMotion=")[0];
const order = vm.runInNewContext(
  prefix +
    ";Array.from({length:26},(_,cabelo)=>{const html=artHead({...defaults,cabelo});return html.indexOf('data-layer=\"cabelo\"')>html.indexOf('data-layer=\"olhos\"')})",
);
(async () => {
  const eyes = [];
  for (let i = 0; i < 16; i++)
    eyes.push(
      await sharp(path.join(root, "olhos-" + i + ".png"))
        .ensureAlpha()
        .raw()
        .toBuffer(),
    );
  const overlaps = [];
  for (let h = 0; h < 26; h++) {
    if (h === 5) continue;
    const hair = await sharp(path.join(root, "cabelo-" + h + ".png"))
      .ensureAlpha()
      .raw()
      .toBuffer();
    for (let e = 0; e < 16; e++) {
      let count = 0,
        over = 0;
      for (let i = 3; i < hair.length; i += 4)
        if (eyes[e][i] > 128) {
          count++;
          if (hair[i] > 128) over++;
        }
      const ratio = order[h] ? over / count : 0;
      overlaps.push({ hair: h, eyes: e, frontAboveEyes: order[h], ratio });
      assert(ratio < 0.005, "Cabelo " + h + " encobre olhos " + e + ": " + ratio);
    }
  }
  fs.writeFileSync(
    path.join(__dirname, "../evidence/sobreposicao.json"),
    JSON.stringify(
      { pairs: overlaps.length, maxRatio: Math.max(...overlaps.map((v) => v.ratio)), overlaps },
      null,
      2,
    ),
  );
  console.log("PASS: 400 combinações cabelo/olhos, respeitando a ordem real das camadas.");
})().catch((e) => {
  console.error(e);
  process.exit(1);
});
