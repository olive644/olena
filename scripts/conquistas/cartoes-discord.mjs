// Gera o que o aviso de conquista do Discord usa, a partir do catálogo do app: a placa com o número da
// meta (public/discord-card/ach/<id>.webp) e os textos (src/backend/achievement-notice-catalog.ts).
// Uso: node scripts/conquistas/cartoes-discord.mjs (depois de mudar a arte ou o catálogo).
import { mkdir, readFile, writeFile } from "node:fs/promises";
import sharp from "sharp";

const SIZE = 280;
const assets = "android/app/src/main/assets";
const { achievements } = JSON.parse(await readFile(`${assets}/achievement-catalog.json`, "utf8"));
const colors = { depth: "#17131d", face: "#292432", fold: "#51465d", edge: "#211b29" };
const symbols = (await readFile("public/paper-digits.svg", "utf8")).replace(
  /var\(--digit-(\w+)\)/g,
  (_, name) => colors[name],
);
const defs = symbols.replace(/^<svg[^>]*>|<\/svg>\s*$/g, "");
await mkdir("public/discord-card/ach", { recursive: true });
async function plate(entry) {
  const digits = String(entry.target);
  const height = (14 * 98) / 66;
  // Mesma conta de drawAchievementPlate (AchievementArtView.kt).
  const uses = [...digits]
    .map(
      (digit, i) =>
        `<use href="#digit-${digit}" x="${80 - (digits.length * 14) / 2 + i * 14}" y="${entry.numberY}" width="14" height="${height}"/>`,
    )
    .join("");
  const number = Buffer.from(
    `<svg xmlns="http://www.w3.org/2000/svg" width="${SIZE}" height="${SIZE}" viewBox="0 0 160 160">${defs}${uses}</svg>`,
  );
  await sharp(
    await sharp(`${assets}/ach-art/${entry.tab}/${entry.art}.webp`).resize(SIZE, SIZE).toBuffer(),
  )
    .composite([{ input: number }])
    .webp({ quality: 84, alphaQuality: 90, effort: 6 })
    .toFile(`public/discord-card/ach/${entry.id}.webp`);
}
for (let i = 0; i < achievements.length; i += 4)
  await Promise.all(achievements.slice(i, i + 4).map(plate));

const tabs = { math: "Matemática", general: "Geral", english: "Inglês", chess: "Xadrez" };
const rows = achievements.map((entry) => {
  const description = entry.description.replace("{0}", entry.target.toLocaleString("pt-BR"));
  const row = [entry.name, description, entry.rarity, entry.courseTitle ?? tabs[entry.tab]];
  return `  ${JSON.stringify(entry.id)}: ${JSON.stringify(row)},`;
});
await writeFile(
  "src/backend/achievement-notice-catalog.ts",
  `// Gerado por scripts/conquistas/cartoes-discord.mjs a partir do catálogo do app. Não editar à mão.
export type NoticeAchievement = readonly [
  name: string,
  description: string,
  rarity: "common" | "uncommon" | "rare",
  place: string,
];
export const NOTICE_ACHIEVEMENTS: Readonly<Record<string, NoticeAchievement>> = {
${rows.join("\n")}
};
`,
);
console.log(`${achievements.length} placas`);
