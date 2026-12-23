/* A base de cada ilha em papel plano: pedra, chão do tema, plantas e a placa do número. */
const { s, p, box, reg, gem, gemP, mv, rep } = require("./papel.cjs");
const T = {
  math: ["cobalt", "coal"],
  english: ["teal", "coal"],
  chess: ["purple", "violet"],
  general: ["pine", "wood"],
};
const bush = (x, y, r, m = "leaf") =>
  s(
    [
      [x - r, y],
      [x + r, y],
      [x + r * 1.05, y + r * 0.6],
      [x + r * 0.5, y + r * 1.25],
      [x - r * 0.5, y + r * 1.25],
      [x - r * 1.05, y + r * 0.6],
    ],
    m,
    0,
  );
const pine = (x, y, h) =>
  s(box(x, y - 2, 4, 8, 0), "wood", 0) +
  s(
    [
      [x - h * 0.3, y + h * 0.16],
      [x + h * 0.3, y + h * 0.16],
      [x + h * 0.13, y + h * 0.5],
      [x + h * 0.2, y + h * 0.5],
      [x, y + h],
      [x - h * 0.2, y + h * 0.5],
      [x - h * 0.13, y + h * 0.5],
    ],
    "pine",
    0,
  );
const post = (x, y, h, trim) =>
  s(box(x, y, 9, h, 1), "cream", 0) +
  s(box(x, y + h - 1, 12, 4, 1), trim, 2) +
  gem(x, y + h + 9, 6, "gold");
const lamp = (x, y) =>
  s(box(x, y, 3.4, 22, 0), "wood", 0) +
  s(box(x, y + 21, 10, 11, 1.5), "ink", 0) +
  p(box(x, y + 23, 5.4, 7, 0), "glow", 1) +
  s(
    [
      [x - 7, y + 32],
      [x + 7, y + 32],
      [x, y + 38],
    ],
    "ink",
    0,
  );
const flower = (x, y, h, m) =>
  s(box(x, y, 2.4, h, 0), "pine", 0) +
  s(
    [
      [x, y + h * 0.3],
      [x + 7, y + h * 0.62],
      [x + 1, y + h * 0.6],
    ],
    "leaf",
    0,
  ) +
  s(
    [
      [x - 5.5, y + h + 7],
      [x - 5.5, y + h],
      [x, y + h - 4],
      [x + 5.5, y + h],
      [x + 5.5, y + h + 7],
      [x + 2.6, y + h + 3.6],
      [x, y + h + 8],
      [x - 2.6, y + h + 3.6],
    ],
    m,
    0,
  );
const pawnlet = (x, y, k, m) =>
  s(
    [
      [x - 6 * k, y],
      [x + 6 * k, y],
      [x + 6 * k, y + 3 * k],
      [x + 2.6 * k, y + 6 * k],
      [x + 2 * k, y + 12 * k],
      [x + 4.6 * k, y + 15 * k],
      [x + 4.6 * k, y + 20 * k],
      [x + 2 * k, y + 23 * k],
      [x - 2 * k, y + 23 * k],
      [x - 4.6 * k, y + 20 * k],
      [x - 4.6 * k, y + 15 * k],
      [x - 2 * k, y + 12 * k],
      [x - 2.6 * k, y + 6 * k],
      [x - 6 * k, y + 3 * k],
    ],
    m,
    2,
  );

function back(tab, lvl) {
  const [a, b] = T[tab];
  let o = "";
  if (lvl >= 3)
    o +=
      gem(-68, 62, 6.5, tab === "english" ? "gold" : "turq") +
      gem(69, 52, 6.5, tab === "english" ? "gold" : "turq") +
      gem(-62, 82, 4.5, tab === "english" ? "gold" : "turq");
  // pedras penduradas, em bicos largos como as facetas do app
  for (const [x, w, h, m] of [
    [-44, 15, 17, a],
    [44, 15, 16, a],
    [-22, 15, 25, b],
    [23, 14, 23, b],
    [0, 17, 31, a],
  ])
    o += s(
      [
        [x - w, -26],
        [x + w, -26],
        [x + w * 0.62, -28 - h * 0.5],
        [x + w * 0.1, -28 - h],
        [x - w * 0.55, -28 - h * 0.55],
      ],
      m,
      0,
    );
  // o corpo da ilha
  const B = [
    [-68, -6],
    [-60, 0],
    [60, 0],
    [68, -6],
    [63, -22],
    [48, -35],
    [-48, -35],
    [-63, -22],
  ];
  o +=
    s(B, a, 3) +
    p(
      [
        [-68, -6],
        [-63, -22],
        [-50, -12],
      ],
      a,
      1,
    ) +
    p(
      [
        [68, -6],
        [63, -22],
        [50, -14],
      ],
      a,
      2,
    );
  // o chão: piso creme, água do porto, tabuleiro ou horta
  const top = [
    [-64, -3],
    [-57, 4],
    [57, 4],
    [64, -3],
  ];
  if (tab === "math")
    o +=
      s(top, "cream", 0) +
      p(
        [
          [-52, -3],
          [-49, 0.4],
          [49, 0.4],
          [52, -3],
        ],
        "cobalt",
        1,
      );
  if (tab === "english")
    o +=
      s(top, "water", 0) +
      p(
        [
          [-46, 0],
          [-26, 0],
          [-28, 1.8],
          [-44, 1.8],
        ],
        "white",
        0,
      ) +
      p(
        [
          [24, -2],
          [42, -2],
          [40, 0],
          [26, 0],
        ],
        "white",
        0,
      );
  if (tab === "chess") {
    o += s(top, "white", 0);
    for (let i = 0; i < 6; i++) {
      const x = -57 + i * 19;
      o +=
        p(
          [
            [x, 0.5],
            [x + 9.5, 0.5],
            [x + 9.5, 4],
            [x + 0.6, 4],
          ],
          "purple",
          1,
        ) +
        p(
          [
            [x + 9.5, -3],
            [x + 19, -3],
            [x + 19, 0.5],
            [x + 9.5, 0.5],
          ],
          "purple",
          1,
        );
    }
  }
  if (tab === "general")
    o +=
      s(top, "leaf", 0) +
      p(
        [
          [-50, -3],
          [-47, 0.6],
          [47, 0.6],
          [50, -3],
        ],
        "wood",
        1,
      );
  // enfeites laterais que chegam com as etapas
  if (lvl >= 1)
    o +=
      tab === "english"
        ? lamp(-57, 2)
        : tab === "math"
          ? post(-57, 2, 14, "cobalt")
          : tab === "chess"
            ? pawnlet(-57, 2, 1.05, "gold")
            : flower(-57, 2, 17, "red");
  if (lvl >= 1) o += pine(58, 2, 29);
  return o;
}
function front(tab, lvl) {
  const [a] = T[tab];
  let o = bush(-60, -4, 7) + bush(-49, -5, 5, "pine") + bush(60, -4, 7) + bush(50, -5, 5, "pine");
  // placa: o centro fica 25,6 abaixo do chão, onde o catálogo põe o número
  o +=
    s(box(0, -40.5, 90, 30, 7), a, 4) +
    s(box(0, -38.2, 83.5, 25.4, 5.4), lvl >= 2 ? "gold" : "white", 0) +
    p(box(0, -36.6, 80, 22.2, 4.4), "cream", 0);
  if (lvl >= 2) o += gem(-45, -25.5, 6, "gold") + gem(45, -25.5, 6, "gold");
  return o;
}
module.exports = { back, front, bush, pine, flower, gemP, mv, reg, rep };
