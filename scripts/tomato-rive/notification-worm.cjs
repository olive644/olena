// Exporta a arte original e o movimento do rig para o ImageView da notificação.
// NODE_PATH pode apontar para uma instalação de sharp fora do checkout.
const sharp = require("sharp");
const { mkdirSync } = require("node:fs");
const { join } = require("node:path");
const { wormParts } = require("./worm.cjs");

const width = 168;
const height = Math.floor((width * 430) / 454);
const wormWidth = Math.floor(width * 0.84);
const wormHeight = Math.floor((wormWidth * 120) / 320);
const left = Math.floor((width - wormWidth) / 2);
const top = Math.floor((height - wormHeight) / 2 + width * 0.076);
const parts = wormParts();
const tau = Math.PI * 2;
const wave = (t, i) => Math.sin(tau * (t / 2.4 - i * 0.11));
const blink = (t, at) => Math.max(0, 1 - Math.abs(t - at) / 0.09);
const shapes = (entries) =>
  entries
    .map((s) =>
      s.kind === "poly"
        ? `<polygon points="${s.points.map((p) => p.join(",")).join(" ")}" fill="${s.fill}"/>`
        : `<ellipse cx="${s.cx}" cy="${s.cy}" rx="${s.rx}" ry="${s.ry}" fill="${s.fill}"/>`,
    )
    .join("");
function transform(t, i) {
  const pivot = parts.body[i];
  const delta = Math.cos(tau * (t / 2.4 - i * 0.11)) - Math.cos(tau * -i * 0.11);
  return `translate(${pivot.x} ${pivot.y + 7 * (wave(t, i) - wave(0, i))}) rotate(${(0.07 * delta * 180) / Math.PI}) scale(${1 + 0.045 * delta} ${1 - 0.045 * delta}) translate(${-pivot.x} ${-pivot.y})`;
}
function svg(t) {
  const eyes = Math.max(0.08, 1 - 0.92 * Math.max(blink(t, 3.1), blink(t, 8.6), blink(t, 9.1)));
  const chew = Math.max(0, Math.sin((tau * t) / 2.4));
  const head = parts.body[6];
  const body = parts.segments
    .map((s, i) => `<g transform="${transform(t, i)}">${shapes(s)}</g>`)
    .join("");
  const face = `<g transform="${transform(t, 6)}"><g transform="translate(0 ${head.y}) scale(1 ${eyes}) translate(0 ${-head.y})">${shapes(parts.eyes)}</g><g transform="translate(0 ${head.y + 1.5 * chew}) scale(1 ${1 + 0.35 * chew}) translate(0 ${-head.y})">${shapes(parts.mouth)}</g></g>`;
  return Buffer.from(
    `<svg xmlns="http://www.w3.org/2000/svg" width="${width}" height="${height}"><g transform="translate(${left} ${top}) scale(${wormWidth / 320} ${wormHeight / 120})">${body}${face}</g></svg>`,
  );
}
(async () => {
  const out = join(__dirname, "../../android/app/src/main/res/drawable-nodpi");
  mkdirSync(out, { recursive: true });
  const frames = [];
  for (let i = 0; i < 180; i++)
    frames.push(
      await sharp(svg(i / 15))
        .ensureAlpha()
        .raw()
        .toBuffer(),
    );
  await sharp(svg(0)).png().toFile(join(out, "notification_worm_still.png"));
  await sharp(Buffer.concat(frames), {
    raw: { width, height: height * frames.length, channels: 4, pageHeight: height },
  })
    .webp({ lossless: true, loop: 0, delay: frames.map((_, i) => (i % 3 === 2 ? 66 : 67)) })
    .toFile(join(out, "notification_worm_frames.webp"));
  const meta = await sharp(join(out, "notification_worm_frames.webp"), {
    animated: true,
  }).metadata();
  console.log(
    JSON.stringify({
      width: meta.width,
      frameHeight: meta.pageHeight,
      frames: meta.pages,
      durationMs: meta.delay.reduce((a, b) => a + b, 0),
    }),
  );
})();
