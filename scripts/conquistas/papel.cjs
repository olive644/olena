/* Papel recortado plano do app: peça de frente, metade esquerda clara, metade direita escura e a espessura embaixo. Sem perspectiva, sombra ou degradê. */
const R = Math.PI / 180;
const HEX = {
  bronze: "F2B27A D98A4A A85F2B",
  silver: "F4F6FB C9CFDC 99A1B3",
  gold: "FFE27A FFC928 D99A00",
  emerald: "7BE0B4 2FB584 1B8460",
  sapphire: "8EB8FF 3F7BEA 2557B8",
  violet: "8B5CF6 6D28D9 4C1D95",
  ruby: "FF8E9E E23D55 A71F36",
  diamond: "C4F7FF 5FDDF5 1FA9D6",
  cream: "FFF7E8 EFDDC4 CDB391",
  cobalt: "5C93FF 1A5CF0 0D3CB4",
  teal: "3FB5B5 14868C 0B5F68",
  purple: "9A63F5 7430D8 511FA0",
  coal: "6C7385 474C5B 30343F",
  leaf: "8FD14B 4DA83D 2B7D35",
  pine: "3FA85A 257D48 155A36",
  water: "8DEBF2 3CC7DA 1799B8",
  wood: "DDA066 B9773D 8A5226",
  ink: "544A6B 2F2644 1B1428",
  white: "FFFFFF F1E8DC CFC0AE",
  red: "FF8573 E5443B B02A2A",
  turq: "7FDAD3 2AA9B0 168A90",
  rose: "FFB3CB F06A98 B93A6B",
  glow: "FFF3B0 FFE27A E0B030",
};
const M = Object.fromEntries(
  Object.entries(HEX).map(([k, v]) => [k, v.split(" ").map((h) => "#" + h)]),
);
let ids = 0;
const f1 = (v) => Math.round(v * 100) / 100;
// Coordenadas dos desenhos: x para a direita a partir do meio, y para cima a partir do chão da ilha (tela de 160).
const X = (x) => f1(80 + x),
  Y = (y) => f1(97 - y);
const isPts = (p) => typeof p[0][0] === "number";
const list = (p) => (isPts(p) ? [p] : p);
const d = (cs, dy = 0) =>
  cs.map((c) => "M" + c.map(([x, y]) => X(x) + " " + Y(y - dy)).join("L") + "Z").join("");
/** A peça do app: contorno(s) [p], material [m], espessura [t]. [o].cx muda onde fica a dobra; [o].hole recorta os contornos internos. */
function s(p, m, t = 4, o = {}) {
  const cs = list(p),
    mat = M[m];
  if (!mat) throw Error("material " + m);
  const xs = cs.flat().map((q) => q[0]),
    ys = cs.flat().map((q) => q[1]),
    x0 = Math.min(...xs),
    x1 = Math.max(...xs),
    cx = o.cx ?? (x0 + x1) / 2,
    id = "c" + ids++,
    fr = o.hole ? ' fill-rule="evenodd"' : "";
  const sweep = t
    ? cs
        .map((c) =>
          c
            .map((a, i) => {
              const b = c[(i + 1) % c.length];
              return b[0] < a[0]
                ? d([[a, b, [b[0], b[1] - t], [a[0], a[1] - t]]])
                : d([[b, a, [a[0], a[1] - t], [b[0], b[1] - t]]]);
            })
            .join(""),
        )
        .join("")
    : "";
  return (
    (t
      ? `<path d="${sweep}" fill="${mat[2]}"/><path d="${d(cs, t)}" fill="${mat[2]}"${fr}/>`
      : "") +
    `<path d="${d(cs)}" fill="${mat[1]}"${fr}/>` +
    (o.flat
      ? ""
      : `<clipPath id="${id}"><rect x="${X(x0 - 1)}" y="${Y(Math.max(...ys) + 1)}" width="${f1(cx - x0 + 1)}" height="${f1(Math.max(...ys) - Math.min(...ys) + 2)}"/></clipPath><path d="${d(cs)}" fill="${mat[0]}"${fr} clip-path="url(#${id})"/>`)
  );
}
/** Faceta chapada: só cor, sem espessura; [k] escolhe o tom do material. */
const p = (q, m, k = 1) => `<path d="${d(list(q))}" fill="${M[m][k]}"/>`;
const mv = (q, x, y) => (isPts(q) ? q.map(([a, b]) => [a + x, b + y]) : q.map((c) => mv(c, x, y)));
const sc = (q, a, b = a) =>
  isPts(q) ? q.map(([x, y]) => [x * a, y * b]) : q.map((c) => sc(c, a, b));
const rt = (q, g, x = 0, y = 0) =>
  isPts(q)
    ? q.map(([a, b]) => [
        x + (a - x) * Math.cos(g * R) - (b - y) * Math.sin(g * R),
        y + (a - x) * Math.sin(g * R) + (b - y) * Math.cos(g * R),
      ])
    : q.map((c) => rt(c, g, x, y));
/** Retângulo chanfrado, centrado em x, com a base em y. */
const box = (x, y, w, h, c = 2) => {
  const a = x - w / 2,
    b = x + w / 2,
    t = y + h;
  return c
    ? [
        [a + c, y],
        [b - c, y],
        [b, y + c],
        [b, t - c],
        [b - c, t],
        [a + c, t],
        [a, t - c],
        [a, y + c],
      ]
    : [
        [a, y],
        [b, y],
        [b, t],
        [a, t],
      ];
};
const reg = (n, x, y, r, g = 90 + 180 / n) =>
  Array.from({ length: n }, (_, i) => [
    x + r * Math.cos((g + (i * 360) / n) * R),
    y + r * Math.sin((g + (i * 360) / n) * R),
  ]);
const starP = (x, y, r, k = 0.46) =>
  Array.from({ length: 10 }, (_, i) => {
    const a = (90 + i * 36) * R,
      q = i % 2 ? r * k : r;
    return [x + q * Math.cos(a), y + q * Math.sin(a)];
  });
const star = (x, y, r, m = "gold", t = 0) => s(starP(x, y, r), m, t);
const gemP = (x, y, r) => [
  [x, y + r],
  [x + r * 0.72, y],
  [x, y - r],
  [x - r * 0.72, y],
];
const gem = (x, y, r, m = "turq") =>
  s(gemP(x, y, r), m, 0) +
  p(
    [
      [x, y - r],
      [x + r * 0.72, y],
      [x - r * 0.72, y],
    ],
    m,
    2,
  ).replace("<path", '<path opacity=".35"');
/** Arco grosso entre os raios [a] e [b]. */
const band = (x, y, a, b, g0, g1, n = 8) => {
  const q = (r, i) => {
    const t = (g0 + ((g1 - g0) * i) / n) * R;
    return [x + r * Math.cos(t), y + r * Math.sin(t)];
  };
  return [
    ...Array.from({ length: n + 1 }, (_, i) => q(b, i)),
    ...Array.from({ length: n + 1 }, (_, i) => q(a, n - i)),
  ];
};
/** Traço grosso que passa pelos pontos (junta em esquadro). */
const line = (P, w) => {
  const n = P.length,
    N = (i) => {
      const a = P[Math.max(0, i - 1)],
        b = P[Math.min(n - 1, i + 1)],
        c = P[i],
        u = [c[0] - a[0], c[1] - a[1]],
        v = [b[0] - c[0], b[1] - c[1]],
        nu = Math.hypot(...u) || 1,
        nv = Math.hypot(...v) || 1;
      let x = u[0] / nu + v[0] / nv,
        y = u[1] / nu + v[1] / nv;
      const l = Math.hypot(x, y) || 1;
      x /= l;
      y /= l;
      const h = i && i < n - 1 ? (u[0] * x + u[1] * y) / nu : 1;
      return [-y / Math.max(0.5, h), x / Math.max(0.5, h)];
    };
  const L = P.map((q, i) => {
      const m = N(i);
      return [q[0] + (m[0] * w) / 2, q[1] + (m[1] * w) / 2];
    }),
    Q = P.map((q, i) => {
      const m = N(i);
      return [q[0] - (m[0] * w) / 2, q[1] - (m[1] * w) / 2];
    });
  return [...L, ...Q.reverse()];
};
const g = (x, y, k, body) =>
  `<g transform="translate(${f1(80 + x - 80 * k)} ${f1(97 - y - 97 * k)}) scale(${k})">${body}</g>`;
const rep = (n, f) => Array.from({ length: n }, (_, i) => f(i)).join("");
module.exports = { M, s, p, mv, sc, rt, box, reg, starP, star, gemP, gem, band, line, g, rep, R };
