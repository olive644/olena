const path = require("path"),
  sharp = require("sharp");
const root = path.join(__dirname, "../reconstruidas");
(async () => {
  const data = await sharp(path.join(root, "cabelo-completo-16.png"))
    .ensureAlpha()
    .raw()
    .toBuffer();
  const cheekMask = await sharp(
    Buffer.from(
      '<svg xmlns="http://www.w3.org/2000/svg" width="296" height="296"><path d="M70 172L88 190 114 205 148 215 183 205 210 190 232 172V296H70Z" fill="white"/></svg>',
    ),
  )
    .ensureAlpha()
    .raw()
    .toBuffer();
  for (let i = 3; i < data.length; i += 4) data[i] = Math.round(data[i] * (1 - cheekMask[i] / 255));
  await sharp(data, { raw: { width: 296, height: 296, channels: 4 } })
    .png()
    .toFile(path.join(root, "cabelo-16.png"));
  const mask = Buffer.from(
    '<svg xmlns="http://www.w3.org/2000/svg" width="296" height="296"><path d="M63 154L78 162V193L84 215 66 224 37 205 33 178Z M231 154L253 155 266 177 260 204 242 222 224 215V176Z" fill="white"/></svg>',
  );
  await sharp(path.join(root, "rosto-0.png"))
    .composite([{ input: mask, blend: "dest-in" }])
    .png()
    .toFile(path.join(root, "orelhas-0.png"));
  console.log("Franja original recuperada sem cortes retos; orelhas e traços em camadas próprias.");
})().catch((e) => {
  console.error(e);
  process.exit(1);
});
