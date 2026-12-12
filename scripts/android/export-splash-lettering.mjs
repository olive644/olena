// Desenha o lettering "OLENA / STUDY" da abertura do app Android.
// Uso: node scripts/android/export-splash-lettering.mjs [previa.png]
//
// Letras próprias em papel recortado: cada uma é um polígono de cantos facetados, em preto,
// com espessura de papel embaixo e uma leve inclinação. Gera o vetor
// android/app/src/main/res/drawable/splash_lettering.xml e, com um caminho, uma prévia em PNG.
import { writeFileSync } from "node:fs";

const INK = "#111111";
const SHADE = "#B88A00";
// Amarelo base do ícone da Olena; as facetas variam em volta dele.
const YELLOW = "#FBCD16";

// Fundo facetado num quadro de 360 x 800, recortado para preencher a tela. O meio fica liso para o
// lettering.
const FACET_POINTS = {
  A: [0, 0],
  B: [250, 0],
  C: [360, 0],
  D: [0, 150],
  E: [135, 100],
  F: [360, 118],
  G: [360, 300],
  H: [0, 365],
  I: [78, 252],
  J: [292, 212],
  K: [0, 548],
  L: [92, 640],
  M: [360, 505],
  N: [238, 688],
  O: [0, 800],
  P: [138, 800],
  Q: [360, 800],
  R: [360, 668],
  S: [278, 590],
};
const FACETS = [
  ["ABED", "#FEDB3A"],
  ["BCF", "#FDD42A"],
  ["BFJE", "#FCCF1B"],
  ["DEI", "#FDD32A"],
  ["DIH", "#F8C70F"],
  ["FGJ", "#FDD732"],
  ["EJI", "#FCD01E"],
  ["HKL", "#F9C910"],
  ["KOL", "#F4C008"],
  ["LOP", "#FBCD18"],
  ["LPN", "#F7C50D"],
  ["GMS", "#FDD52C"],
  ["MRS", "#F9CA12"],
  ["SRN", "#FEDA36"],
  ["NRQ", "#F3BE06"],
  ["NQP", "#FCD01E"],
  ["LNS", "#FCD222"],
].map(([keys, fill]) => ({
  fill,
  d: [...keys].map((k, i) => `${i ? "L" : "M"}${FACET_POINTS[k].join(",")}`).join("") + "Z",
}));

// O Android 12+ só mostra o que cabe no círculo central de raio 96 deste quadro de 288.
const SIZE = 288;
const SCALE = 1.34;
const GAP = 3;
const HEIGHT = 32;
const LINE_GAP = 11;
const DEPTH = 5;

// Cada letra é uma lista de contornos (o primeiro é o de fora, os demais são os vazados).
const poly = (text) => text.split(" ").map((p) => p.split(",").map(Number));
const LETTERS = {
  O: [22, "6,0 16,0 22,6 22,26 16,32 6,32 0,26 0,6", "9,7 13,7 15,9 15,23 13,25 9,25 7,23 7,9"],
  L: [18, "0,1 7.5,0 7.5,24.5 18,23.5 17,32 1,32"],
  E: [19, "1,0 19,1 18,8 7.5,7.5 7.5,12.5 16,12 16,19.5 7.5,20 7.5,24.5 19,23.5 18,32 0,31"],
  N: [22, "0,0 8,0 15,15 15,1 22,0 21.5,32 14,32 7,17 7,31 0,32"],
  A: [24, "7.5,0 16.5,0 24,32 17,32 15.5,26 8.5,26 7,32 0,32", "12,8 15,20 9,20"],
  S: [
    20,
    "5,0 19,1 19,9 8,7.5 7,10 8,12 15,13 20,18 20,27 15,32 1,31 1,23 12,24.5 13,22 12,20.5 5,19.5 0,14 0,5",
  ],
  T: [20, "0,0 20,1 19,9 13.8,8.5 13.2,32 6,32 6.6,8.5 1,9"],
  U: [22, "0,0 7.5,1 7.5,23 9.5,25 12.5,25 14.5,23 14.5,1 22,0 22,26 16,32 6,32 0,26"],
  D: [21, "0,0 14,0 21,7 21,25 14,32 0,32", "7,7.5 12,7.5 14,9.5 14,22.5 12,24.5 7,24.5"],
  Y: [22, "0,0 8,0 11,10 14,0 22,0 14.5,19 14.5,32 7.5,32 7.5,19"],
};

const LINES = [
  { word: "OLENA", face: INK, tilt: [-5, 3, -2, 4, -3], lift: [1, -1, 0.5, -1.5, 0.5] },
  { word: "STUDY", face: INK, tilt: [4, -3, 2, -4, 5], lift: [-1, 1, -0.5, 1, -1] },
];

const blockHeight = LINES.length * HEIGHT * SCALE + (LINES.length - 1) * LINE_GAP + DEPTH;
const letters = [];
LINES.forEach((line, row) => {
  const chars = [...line.word];
  const width = chars.reduce((sum, c) => sum + LETTERS[c][0], 0) + GAP * (chars.length - 1);
  let x = (SIZE - width * SCALE) / 2;
  const top = (SIZE - blockHeight) / 2 + row * (HEIGHT * SCALE + LINE_GAP);
  chars.forEach((c, i) => {
    const [w, ...contours] = LETTERS[c];
    const angle = (line.tilt[i] * Math.PI) / 180;
    const cx = x + (w * SCALE) / 2;
    const cy = top + (HEIGHT * SCALE) / 2 + line.lift[i] * SCALE;
    const place = ([px, py]) => {
      const dx = (px - w / 2) * SCALE;
      const dy = (py - HEIGHT / 2) * SCALE;
      return [
        cx + dx * Math.cos(angle) - dy * Math.sin(angle),
        cy + dx * Math.sin(angle) + dy * Math.cos(angle),
      ];
    };
    letters.push({ row, face: line.face, contours: contours.map((p) => poly(p).map(place)) });
    x += (w + GAP) * SCALE;
  });
});

const d = (contours, dy = 0) =>
  contours
    .map(
      (points) =>
        points
          .map(([x, y], i) => `${i ? "L" : "M"}${x.toFixed(2)},${(y + dy).toFixed(2)}`)
          .join("") + "Z",
    )
    .join("");

// Ordem de pintura: espessura amarelo escuro embaixo, depois a face com contorno.
const paths = letters.flatMap(({ face, contours }) => [
  { d: d(contours, DEPTH), fill: SHADE, stroke: SHADE, width: 1.8 },
  { d: d(contours), fill: face, stroke: INK, width: 1.8 },
]);

const xml = `<?xml version="1.0" encoding="utf-8"?>
<!-- Gerado por scripts/android/export-splash-lettering.mjs. Não editar à mão. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="${SIZE}dp"
    android:height="${SIZE}dp"
    android:viewportWidth="${SIZE}"
    android:viewportHeight="${SIZE}">
${paths
  .map(
    (p) => `    <path
        android:fillColor="${p.fill}"
        android:fillType="evenOdd"
        android:strokeColor="${p.stroke}"
        android:strokeWidth="${p.width}"
        android:strokeLineJoin="round"
        android:pathData="${p.d}" />`,
  )
  .join("\n")}
</vector>
`;
writeFileSync("android/app/src/main/res/drawable/splash_lettering.xml", xml);

// Cada palavra num vetor justo, para a abertura levar as duas até o topo da tela de entrada. As
// medidas impressas vão para WordBox em ui/OpeningLettering.kt.
LINES.forEach(({ word }, row) => {
  const mine = letters.filter((l) => l.row === row);
  const points = mine.flatMap((l) => l.contours.flat());
  const x = Math.floor(Math.min(...points.map((q) => q[0])) - 1);
  const y = Math.floor(Math.min(...points.map((q) => q[1])) - 1);
  const w = Math.ceil(Math.max(...points.map((q) => q[0])) + 1) - x;
  const h = Math.ceil(Math.max(...points.map((q) => q[1])) + DEPTH + 1) - y;
  const body = mine
    .flatMap(({ face, contours }) => [
      { d: d(contours, DEPTH), fill: SHADE },
      { d: d(contours), fill: face },
    ])
    .map(
      (q) => `        <path
            android:fillColor="${q.fill}"
            android:fillType="evenOdd"
            android:strokeColor="${q.fill}"
            android:strokeWidth="1.8"
            android:strokeLineJoin="round"
            android:pathData="${q.d}" />`,
    )
    .join("\n");
  writeFileSync(
    `android/app/src/main/res/drawable/splash_word_${word.toLowerCase()}.xml`,
    `<?xml version="1.0" encoding="utf-8"?>
<!-- Gerado por scripts/android/export-splash-lettering.mjs. Não editar à mão. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="${w}dp"
    android:height="${h}dp"
    android:viewportWidth="${w}"
    android:viewportHeight="${h}">
    <group
        android:translateX="${-x}"
        android:translateY="${-y}">
${body}
    </group>
</vector>
`,
  );
  console.log(`${word}: x=${x} y=${y} w=${w} h=${h}`);
});

const facetsXml = `<?xml version="1.0" encoding="utf-8"?>
<!-- Gerado por scripts/android/export-splash-lettering.mjs. Não editar à mão. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="360dp"
    android:height="800dp"
    android:viewportWidth="360"
    android:viewportHeight="800">
    <path
        android:fillColor="${YELLOW}"
        android:pathData="M0,0L360,0L360,800L0,800Z" />
${FACETS.map(
  (f) => `    <path
        android:fillColor="${f.fill}"
        android:pathData="${f.d}" />`,
).join("\n")}
</vector>
`;
writeFileSync("android/app/src/main/res/drawable/splash_facets.xml", facetsXml);

const radius = Math.max(
  ...letters.flatMap((l) =>
    l.contours.flat().map(([x, y]) => Math.hypot(x - SIZE / 2, y + DEPTH - SIZE / 2)),
  ),
);
console.log(`raio ocupado: ${radius.toFixed(1)} de 96`);

if (process.argv[2]) {
  const { createCanvas, Path2D } = await import("@napi-rs/canvas");
  // Prévia na proporção de um celular de 360 x 800 dp, em 3x.
  const canvas = createCanvas(1080, 2400);
  const ctx = canvas.getContext("2d");
  ctx.fillStyle = YELLOW;
  ctx.fillRect(0, 0, 1080, 2400);
  ctx.save();
  ctx.scale(3, 3);
  for (const f of FACETS) {
    ctx.fillStyle = f.fill;
    ctx.fill(new Path2D(f.d));
  }
  ctx.restore();
  ctx.translate((1080 - SIZE * 3) / 2, (2400 - SIZE * 3) / 2);
  ctx.scale(3, 3);
  ctx.lineJoin = "round";
  for (const p of paths) {
    const path = new Path2D(p.d);
    ctx.fillStyle = p.fill;
    ctx.fill(path, "evenodd");
    ctx.strokeStyle = p.stroke;
    ctx.lineWidth = p.width;
    ctx.stroke(path);
  }
  writeFileSync(process.argv[2], canvas.toBuffer("image/png"));
}
