// Exporta apenas SVGs originais, preservando paths, máscaras, opacidade e transformações.
// OLENA_SHARP_MODULE pode apontar para o sharp já disponível, sem instalar dependências.
const fs = require("node:fs/promises");
const path = require("node:path");
const sharp = require(process.env.OLENA_SHARP_MODULE || "sharp");

const root = path.resolve(__dirname, "../..");
const networks = ["instagram", "tiktok", "facebook", "github", "linkedin", "discord", "google"];

async function main() {
  const target = path.join(root, "android/app/src/main/res/drawable-nodpi");
  await fs.mkdir(target, { recursive: true });
  for (const name of networks) {
    const source = path.join(root, `public/navigation-icons/paper/profile-${name}.svg`);
    await sharp(await fs.readFile(source), { density: 216 })
      .resize(144, 144, { fit: "contain", background: { r: 0, g: 0, b: 0, alpha: 0 } })
      .png()
      .toFile(path.join(target, `art_profile_network_${name}.png`));
    console.log(`profile-${name}.svg: PNG original 144x144`);
  }
}

main().catch((error) => {
  console.error(error.message);
  process.exitCode = 1;
});
