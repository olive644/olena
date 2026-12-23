/* node prancha.cjs saida.png lado colunas todas|ultima começo-da-família [fundo]: folha de conferência. */
const sharp = require("sharp"),
  { list, draw } = require("./gera.cjs");
(async () => {
  const [, , out, S, C, mode, prefix, bg] = process.argv,
    s = +S,
    c = +C,
    comp = [];
  let es = list.filter((e) => e.family.startsWith(prefix || ""));
  if (mode === "ultima") es = es.filter((e, i) => es[i + 1]?.family !== e.family);
  for (const [i, e] of es.entries())
    try {
      comp.push({
        input: await draw(e, s).png().toBuffer(),
        left: (i % c) * s,
        top: Math.floor(i / c) * s,
      });
    } catch (x) {
      console.log(e.id, x.message);
    }
  await sharp({
    create: {
      width: s * c,
      height: Math.ceil(es.length / c) * s,
      channels: 3,
      background: bg || "#FFF8EB",
    },
  })
    .composite(comp)
    .png()
    .toFile(out);
  console.log(es.length);
})();
