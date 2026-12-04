const path = require("path"),
  sharp = require("sharp");
const root = path.join(__dirname, "../reconstruidas");
(async () => {
  const source = path.join(__dirname, "../sources/rabo-alto-original.png");
  const moved = await sharp(source)
    .extract({ left: 0, top: 14, width: 288, height: 282 })
    .png()
    .toBuffer();
  await sharp({ create: { width: 296, height: 296, channels: 4, background: "#00000000" } })
    .composite([{ input: moved, left: 8, top: 0 }])
    .png()
    .toFile(path.join(root, "cabelo-completo-16.png"));
  console.log(
    "Rabo alto: crânio reposicionado 14 px para cima e 8 px para a direita; cauda preservada.",
  );
})().catch((e) => {
  console.error(e);
  process.exit(1);
});
