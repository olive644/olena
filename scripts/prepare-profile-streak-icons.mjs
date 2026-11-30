import { createRequire } from "node:module";
import { fileURLToPath } from "node:url";

const require = createRequire(import.meta.url);
const sharp = require(process.env.OLENA_SHARP_MODULE || "sharp");

// Original web artwork, 28 CSS px at 3x. No new interpretation of brand art.
for (const [source, name] of [
  ["public/math-islands/flame.svg", "math"],
  ["public/languages/english-streak-flame.svg", "english"],
  ["public/navigation-icons/paper/streak-flower-active.svg", "timer"],
]) {
  const input = fileURLToPath(new URL(`../${source}`, import.meta.url));
  const output = fileURLToPath(
    new URL(
      `../android/app/src/main/res/drawable-nodpi/art_profile_streak_${name}.png`,
      import.meta.url,
    ),
  );
  await sharp(input, { density: 216 })
    .resize(84, 84, { fit: "contain", background: "#0000" })
    .png()
    .toFile(output);
}
