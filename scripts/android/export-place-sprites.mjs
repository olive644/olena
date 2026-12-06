// Exporta as camadas animadas dos seis lugares da Ilha de Matemática e da ilha do carrossel de Praticar para o app Android.
// Uso: node scripts/android/export-place-sprites.mjs
//
// Roda o mesmo buildIslandSprites da web (src/components/island-sprites.ts) sobre a mesma arte
// (public/math-islands/places/*.webp), com um canvas de Node no lugar do canvas do navegador. Assim
// o recorte das partes, o preenchimento do que elas deixam, o brilho do ouro e a máscara da água
// saem iguais aos da web, e o app só precisa desenhar os quadros (MathAnimatedPlace.kt).
//
// Gera android/app/src/main/assets/math/places/<lugar>/ com model.json e as camadas em PNG.
import { runnerImport } from "vite";
import { mkdirSync, rmSync, writeFileSync } from "node:fs";
import { createCanvas, ImageData, loadImage } from "@napi-rs/canvas";

// O código da web cria canvas e ImageData pelo DOM: aqui eles vêm do canvas de Node.
globalThis.document = { createElement: () => createCanvas(1, 1) };
globalThis.ImageData = ImageData;

const load = async (path) =>
  (await runnerImport(path, { root: process.cwd(), configFile: false, logLevel: "error" })).module;
const { buildIslandSprites } = await load("/src/components/island-sprites.ts");
const { analyzeIsland } = await load("/src/domain/island-motion.ts");
const { PLACE_RIGS } = await load("/src/data/place-rigs.ts");

const ART_SIZE = 800;
const out = "android/app/src/main/assets/math/places";
rmSync(out, { recursive: true, force: true });

const box = (b) => [b.x, b.y, b.w, b.h];
const png = (dir, name, canvas) => writeFileSync(`${dir}/${name}.png`, canvas.encodeSync("png"));

// Os seis lugares (com as partes móveis) e a ilha do carrossel de Praticar, inteira (sem rig: a ilha toda balança).
const entries = [
  ...Object.entries(PLACE_RIGS).map(([course, rig]) => [
    course,
    `public/math-islands/places/${course}.webp`,
    rig,
  ]),
  ["carousel-mathematics", "public/practice-islands/mathematics.webp", undefined],
];
for (const [course, source, rig] of entries) {
  const image = await loadImage(source);
  const sprites = await buildIslandSprites(
    image,
    ART_SIZE,
    async (rgba, size, placeRig) => analyzeIsland(rgba, size, placeRig),
    rig,
  );
  if (!sprites) throw new Error(`Sem canvas para ${course}`);
  const { model } = sprites;
  if (model.place?.missing.length)
    throw new Error(`${course}: partes sem recorte ${model.place.missing}`);
  const dir = `${out}/${course}`;
  mkdirSync(dir, { recursive: true });
  png(dir, "main", sprites.main);
  png(dir, "gold", sprites.gold);
  png(dir, "glow", sprites.glow);
  // O reflexo de luz usa a arte parada só como máscara (destination-in): basta a transparência.
  if (sprites.outline) {
    const context = sprites.outline.getContext("2d");
    const data = context.getImageData(0, 0, ART_SIZE, ART_SIZE);
    for (let i = 0; i < data.data.length; i += 4)
      data.data[i] = data.data[i + 1] = data.data[i + 2] = 0;
    context.putImageData(data, 0, 0);
    png(dir, "outline", sprites.outline);
  }
  if (sprites.water) png(dir, "water", sprites.water);
  sprites.parts.forEach(({ canvas }, index) => png(dir, `part-${index}`, canvas));
  sprites.pieces.forEach(({ canvas }, index) => png(dir, `piece-${index}`, canvas));
  const json = {
    size: sprites.size,
    padding: sprites.padding,
    logicalSize: sprites.logicalSize,
    glowPadding: sprites.glowPadding,
    group: model.group,
    outline: sprites.outline !== null,
    water: sprites.water ? box(sprites.waterBox) : null,
    parts: sprites.parts.map(({ part }) => ({
      id: part.id,
      box: box(part.box),
      pivot: [part.pivot.x, part.pivot.y],
      glow: part.glow,
      area: part.area,
      motion: part.motion,
    })),
    pieces: sprites.pieces.map(({ piece }) => ({
      box: box(piece.box),
      period: piece.period,
      phase: piece.phase,
      offsetX: piece.offsetX,
      amplitudeX: piece.amplitudeX,
      offsetY: piece.offsetY,
      amplitudeY: piece.amplitudeY,
      scale: piece.scale,
    })),
    sparks: model.sparks,
    motes: model.motes,
  };
  writeFileSync(`${dir}/model.json`, JSON.stringify(json));
  console.log(
    `${course}: ${json.parts.length} partes, ${json.pieces.length} peças soltas, ${json.sparks.length} faíscas, água ${json.water ? "sim" : "não"}`,
  );
}

// Amostras das funções de movimento, para o teste de paridade do Kotlin (PlaceMotionParityTest).
const motion = await load("/src/domain/island-motion.ts");
const { partPose, movePoint } = await load("/src/domain/place-rig.ts");
const times = [0, 0.37, 1.25, 2.5, 3.9, 5.2, 7.77, 13.1];
const envelopes = [1, 0.6];
const motions = Object.values(PLACE_RIGS).flatMap((rig) =>
  rig.parts.slice(0, 6).map((part) => part.motion),
);
const pieceSample = {
  period: 3,
  phase: 1.1,
  offsetX: 1.5,
  amplitudeX: 2.5,
  offsetY: -2,
  amplitudeY: 6,
  scale: 0.8,
};
const sparkSample = { x: 10, y: 20, radius: 12, phase: 0.173, period: 3, part: -1 };
const moteSample = { x: 300, y: 400, size: 6, phase: 0.42, sway: 9, rise: 150 };
const samples = {
  times,
  envelopes,
  motions,
  poses: motions.map((m) => times.flatMap((t) => envelopes.map((k) => partPose(m, t, k)))),
  moved: movePoint({ dx: 3, dy: -2, rot: 0.2, sx: 1.1, sy: 0.9 }, { x: 100, y: 200 }, 130, 170),
  piece: pieceSample,
  pieceOffsets: times.map((t) => motion.pieceOffset(pieceSample, t, 0.75)),
  glow: times.map((t) => motion.glowPulse(t)),
  sweep: [...times, 3.3, 3.9, 4.4].map((t) => motion.sweepProgress(t)),
  spark: sparkSample,
  sparks: times.map((t) => motion.sparkIntensity(sparkSample, t)),
  mote: moteSample,
  motes: times.map((t) => motion.moteState(moteSample, t)),
  envelope: [
    motion.stepEnvelope(0, true, 0.1),
    motion.stepEnvelope(0.95, true, 0.1),
    motion.stepEnvelope(0.5, false, 0.1),
    motion.stepEnvelope(0.02, false, 0.1),
  ],
  group: times.map((t) => motion.groupPose(t, 0.8)),
};
mkdirSync("android/app/src/test/resources/math", { recursive: true });
writeFileSync("android/app/src/test/resources/math/place-motion.json", JSON.stringify(samples));
console.log("amostras de movimento gravadas");
