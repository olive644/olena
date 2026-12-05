const path = require("path"),
  sharp = require("sharp");
const root = path.join(__dirname, "../reconstruidas");
(async () => {
  const skin = await sharp(path.join(root, "rosto-0.png")).ensureAlpha().raw().toBuffer(),
    rows = [];
  for (let id = 0; id < 26; id++) {
    if (id === 5) continue;
    const hair = await sharp(path.join(root, "cabelo-" + id + ".png"))
      .ensureAlpha()
      .raw()
      .toBuffer();
    let pixels = 0;
    for (let x = 40; x < 256; x++) {
      let top = -1;
      for (let y = 0; y < 135; y++)
        if (hair[(y * 296 + x) * 4 + 3] > 128) {
          top = y;
          break;
        }
      if (top < 0) continue;
      for (let y = 0; y < Math.min(top, 90); y++) if (skin[(y * 296 + x) * 4 + 3] > 180) pixels++;
    }
    if (pixels) rows.push({ hair: id, skinAboveHair: pixels });
  }
  console.log(JSON.stringify(rows));
})().catch((e) => {
  console.error(e);
  process.exit(1);
});
