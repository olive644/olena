// Exporta a arte do onboarding da web para o app: ícones do sprite "journey" e as imagens grandes da Olena.
// OLENA_SHARP_MODULE pode apontar para o sharp já disponível, sem instalar dependências.
const fs = require("node:fs/promises");
const path = require("node:path");
const sharp = require(process.env.OLENA_SHARP_MODULE || "sharp");

const root = path.resolve(__dirname, "../..");
const target = path.join(root, "android/app/src/main/res/drawable-nodpi");

const pictures = [
  ["art_onb_olena.webp", "helena-onboarding-step-1-cutout.webp", 640],
  ["art_onb_cover.webp", "olena-cover-hires.webp", 900],
  ["art_onb_footer.webp", "olena-footer-front.webp", 700],
  ["art_onb_login_peeking.webp", "helena-login-peeking.png", 640],
  ["art_onb_welcome_back.webp", "helena-welcome-back.webp", 640],
];

async function main() {
  await fs.mkdir(target, { recursive: true });
  const sprite = await fs.readFile(
    path.join(root, "public/navigation-icons/paper/onboarding-journey.svg"),
    "utf8",
  );
  for (const match of sprite.matchAll(
    /<symbol id="([^"]+)" viewBox="([^"]+)">([\s\S]*?)<\/symbol>/g,
  )) {
    const [, id, viewBox, body] = match;
    const svg = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="${viewBox}">${body}</svg>`;
    await sharp(Buffer.from(svg), { density: 288 })
      .resize(144, 144, { fit: "contain", background: { r: 0, g: 0, b: 0, alpha: 0 } })
      .png()
      .toFile(path.join(target, `art_onb_${id.replaceAll("-", "_")}.png`));
  }
  for (const [name, file, size] of pictures) {
    await sharp(await fs.readFile(path.join(root, "public", file)))
      .resize(size, size, { fit: "inside", withoutEnlargement: true })
      .webp({ quality: 86 })
      .toFile(path.join(target, name));
  }
  await sharp(await fs.readFile(path.join(root, "public/room-icons/check.svg")), { density: 288 })
    .resize(96, 96, { fit: "contain", background: { r: 0, g: 0, b: 0, alpha: 0 } })
    .png()
    .toFile(path.join(target, "art_onb_check.png"));
  await sharp(await fs.readFile(path.join(root, "public/galeria-oli-icon.svg")), { density: 288 })
    .resize(96, 96, { fit: "contain", background: { r: 0, g: 0, b: 0, alpha: 0 } })
    .png()
    .toFile(path.join(target, "art_onb_galeria.png"));
  for (const icon of [
    "profile-instagram",
    "profile-linkedin",
    "footer-tiktok",
    "discord-access",
    "settings-account",
    "profile-friend",
    "profile-discord",
    "profile-search",
  ]) {
    await sharp(await fs.readFile(path.join(root, `public/navigation-icons/paper/${icon}.svg`)), {
      density: 288,
    })
      .resize(144, 144, { fit: "contain", background: { r: 0, g: 0, b: 0, alpha: 0 } })
      .png()
      .toFile(path.join(target, `art_onb_icon_${icon.replaceAll("-", "_")}.png`));
  }
  console.log("arte do onboarding exportada");
}

main().catch((error) => {
  console.error(error.message);
  process.exitCode = 1;
});
