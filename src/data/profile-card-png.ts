import qrcode from "qrcode-generator";
import type { Avatar } from "../domain/avatar";
import type { ProfileCover } from "../domain/profile-covers";
import {
  CARD_CREAM,
  CARD_INK,
  CARD_MUTED,
  CARD_WIDTH,
  canvasBlob,
  drawBrand,
  drawCoverPanel,
  loadImage,
} from "./profile-card-art";

// Fundo, texto e sombra de cada etiqueta, no papel creme.
const LABEL_COLORS: Record<string, [string, string, string]> = {
  CREKS: ["#19171E", "#FFFDF7", "#514B5B"],
  DEV: ["#7C3AED", "#FFF9EF", "#51259B"],
  "BETA TESTER": ["#FACC15", "#292432", "#B88C13"],
  GALAXIA: ["#25416C", "#FFF9EF", "#172A48"],
};

const QR = { x: 456, y: 556, size: 224 } as const;

/** Arte que não pode derrubar o cartão: se não carregar neste aparelho, o resto sai sem ela. */
async function optional(what: string, step: () => Promise<void>) {
  try {
    await step();
  } catch (cause) {
    console.warn(`Cartão: ${what} indisponível`, cause);
  }
}

async function levelBadge(context: CanvasRenderingContext2D, level: number, label: string) {
  const scale = 360 / 140;
  const digits = [...String(level)];
  const digitHeight = 22 * scale;
  const digitWidth = (digitHeight * 66) / 98;
  context.font = `900 ${0.55 * 16 * scale}px Manrope, sans-serif`;
  const labelWidth = context.measureText(label).width;
  const content = labelWidth + 3 * scale + digits.length * digitWidth;
  const width = Math.max(44 * scale, content + 16 * scale);
  const height = 42 * scale;
  const left = 688 - 24 - width;
  const top = 528 - 24 - height;
  const pentagon = (shift: number, color: string) => {
    context.beginPath();
    context.moveTo(left + width * 0.12, top + shift);
    context.lineTo(left + width * 0.9, top + shift);
    context.lineTo(left + width, top + height * 0.7 + shift);
    context.lineTo(left + width * 0.5, top + height + shift);
    context.lineTo(left, top + height * 0.7 + shift);
    context.closePath();
    context.fillStyle = color;
    context.fill();
  };
  pentagon(3 * scale, "#B88C13");
  pentagon(0, "#FACC15");
  const start = left + (width - content) / 2;
  context.fillStyle = CARD_INK;
  context.textBaseline = "middle";
  context.fillText(label, start, top + height / 2);
  context.textBaseline = "alphabetic";
  await optional("número do nível", async () => {
    const paper = await (await fetch("/paper-digits.svg")).text();
    const parsed = new DOMParser().parseFromString(paper, "image/svg+xml");
    for (const [index, digit] of digits.entries()) {
      const symbol = parsed.getElementById(`digit-${digit}`);
      if (!symbol) throw new Error(digit);
      const body = symbol.innerHTML
        .replace(/var\(--digit-face[^)]*\)/g, CARD_INK)
        .replace(/var\(--digit-depth[^)]*\)/g, "#17131D")
        .replace(/var\(--digit-fold[^)]*\)/g, "#51465D")
        .replace(/var\(--digit-edge[^)]*\)/g, "#211B29");
      const svg = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 66 98" width="66" height="98">${body}</svg>`;
      const image = await loadImage(`data:image/svg+xml;charset=utf-8,${encodeURIComponent(svg)}`);
      context.drawImage(
        image,
        start + labelWidth + 3 * scale + index * digitWidth,
        top + (height - digitHeight) / 2,
        digitWidth,
        digitHeight,
      );
    }
  });
}

/** Etiquetas pequenas de papel recortado logo à direita do nome. */
function labelsBesideName(
  context: CanvasRenderingContext2D,
  labels: readonly string[],
  startX: number,
  textRight: number,
) {
  const unit = 2.2;
  const font = 7 * unit;
  context.font = `900 ${font}px Manrope, sans-serif`;
  const height = font * 1.2 + 4 * unit;
  const widths = labels.map((label) => context.measureText(label).width + 10 * unit);
  // As linhas sobem quando são muitas, para a última terminar antes da marca (y 676).
  let rows = labels.length ? 1 : 0;
  widths.reduce((x, width) => {
    if (x + width <= textRight || x === startX) return x + width + 3 * unit;
    rows += 1;
    return startX + width + 3 * unit;
  }, startX);
  let x = startX;
  let top = Math.min(574, 670 - rows * height - (rows - 1) * 3 * unit);
  for (const [index, label] of labels.entries()) {
    const [background, color, shade] = LABEL_COLORS[label] ?? LABEL_COLORS["CREKS"]!;
    const width = widths[index]!;
    if (x + width > textRight && x > startX) {
      x = startX;
      top += height + 3 * unit;
    }
    context.save();
    context.beginPath();
    context.moveTo(x + width * 0.07, top);
    context.lineTo(x + width, top);
    context.lineTo(x + width, top + height * 0.75);
    context.lineTo(x + width * 0.93, top + height);
    context.lineTo(x, top + height);
    context.lineTo(x, top + height * 0.25);
    context.closePath();
    context.clip();
    context.fillStyle = background;
    context.fillRect(x, top, width, height);
    context.fillStyle = shade;
    context.fillRect(x, top + height - 2 * unit, width, 2 * unit);
    context.restore();
    context.fillStyle = color;
    context.textBaseline = "middle";
    context.fillText(label, x + 5 * unit, top + (height - 2 * unit) / 2 + 1);
    context.textBaseline = "alphabetic";
    x += width + 3 * unit;
  }
}

/** QR com células arredondadas, três olhos de papel e a estrela no centro. */
async function drawQr(context: CanvasRenderingContext2D, link: string) {
  const qr = qrcode(0, "H");
  qr.addData(link);
  qr.make();
  const count = qr.getModuleCount();
  const quiet = (QR.size * 4) / (count + 8);
  const cell = (QR.size - quiet * 2) / count;
  const block = (x: number, y: number, side: number, color: string, radius: number) => {
    context.fillStyle = color;
    context.beginPath();
    context.roundRect(x, y, side, side, radius);
    context.fill();
  };
  context.fillStyle = CARD_CREAM;
  context.fillRect(QR.x, QR.y, QR.size, QR.size);
  for (let row = 0; row < count; row++)
    for (let column = 0; column < count; column++) {
      const finder =
        (row < 7 && (column < 7 || column >= count - 7)) || (row >= count - 7 && column < 7);
      if (finder || !qr.isDark(row, column)) continue;
      block(QR.x + quiet + column * cell, QR.y + quiet + row * cell, cell, CARD_INK, cell * 0.18);
    }
  for (const [column, row] of [
    [0, 0],
    [count - 7, 0],
    [0, count - 7],
  ] as const) {
    const x = QR.x + quiet + column * cell;
    const y = QR.y + quiet + row * cell;
    block(x, y, cell * 7, "#0B5C66", cell * 0.12);
    block(x + cell, y + cell, cell * 5, CARD_CREAM, cell * 0.1);
    block(x + cell * 2, y + cell * 2, cell * 3, CARD_INK, cell * 0.08);
  }
  const logoSize = QR.size * (1 - 8 / (count + 8)) * 0.24;
  await optional("logo do QR", async () => {
    const logo = await loadImage("/favicon-star.svg");
    context.drawImage(
      logo,
      QR.x + (QR.size - logoSize) / 2,
      QR.y + (QR.size - logoSize) / 2,
      logoSize,
      logoSize,
    );
  });
}

export type ProfileCardInput = {
  name: string;
  username: string;
  cover: ProfileCover;
  avatar: Avatar;
  link: string;
  level: number;
  levelLabel: string;
  labels: readonly string[];
  /** SVGs das conquistas destacadas, já montados na página. */
  achievements: readonly SVGSVGElement[];
  /** Miniaturas dos Arcanos destacados, já montadas na página. */
  cards: readonly HTMLElement[];
};

/** Cartão do perfil, 720 por 960 (1160 com cartas), no mesmo desenho do app. */
export async function renderProfileCard(input: ProfileCardInput): Promise<Blob> {
  await document.fonts.ready;
  const canvas = document.createElement("canvas");
  canvas.width = CARD_WIDTH;
  canvas.height = input.cards.length ? 1160 : 960;
  const context = canvas.getContext("2d");
  if (!context) throw new Error("canvas");
  context.imageSmoothingQuality = "high";
  context.fillStyle = CARD_CREAM;
  context.fillRect(0, 0, CARD_WIDTH, canvas.height);
  await drawCoverPanel(
    context,
    input.cover,
    input.avatar,
    { x: 32, y: 32, width: 656, height: 496 },
    440,
  );
  if (input.level > 0) await levelBadge(context, input.level, input.levelLabel);

  const textRight = QR.x - 28;
  context.font = `900 ${7 * 2.2}px Manrope, sans-serif`;
  const firstLabel = input.labels[0]
    ? context.measureText(input.labels[0]).width + 10 * 2.2 + 14
    : 0;
  context.fillStyle = CARD_INK;
  let size = 48;
  do {
    context.font = `800 ${size--}px Manrope, sans-serif`;
  } while (context.measureText(input.name).width > textRight - 40 - firstLabel && size > 18);
  context.fillText(input.name, 40, 604);
  const nameWidth = context.measureText(input.name).width;
  if (input.username) {
    context.fillStyle = CARD_MUTED;
    context.font = "600 24px Manrope, sans-serif";
    context.fillText(`@${input.username}`, 40, 642);
  }
  labelsBesideName(context, input.labels, 40 + nameWidth + 14, textRight);
  await optional("marca", () => drawBrand(context, 40, 676, 56));
  await drawQr(context, input.link);

  for (const [index, art] of input.achievements.entries())
    await optional("conquista", async () => {
      const { inlineAchievementArt } = await import("./achievement-png");
      const clone = art.cloneNode(true) as SVGSVGElement;
      for (const image of clone.querySelectorAll("image"))
        image.setAttribute("href", (image.getAttribute("href") ?? "").replace("/thumb/", "/"));
      await inlineAchievementArt(clone, (path) =>
        /^\/achievement-badges\/(math|general)\/[a-z0-9-]+\.webp$/.test(path),
      );
      clone.setAttribute("xmlns", "http://www.w3.org/2000/svg");
      const badge = await loadImage(
        `data:image/svg+xml;charset=utf-8,${encodeURIComponent(new XMLSerializer().serializeToString(clone))}`,
      );
      context.drawImage(badge, 40 + index * 98, 806, 88, 88);
    });
  if (input.cards.length)
    await optional("cartas", async () => {
      const { arcanaThumbnailPng } = await import("./arcana-png");
      const top = input.achievements.length ? 906 : 806;
      for (const [index, source] of input.cards.entries()) {
        const image = await arcanaThumbnailPng(source);
        const x = 40 + index * 108;
        const height = (90 * 598) / 348;
        context.fillStyle = "#6D28D9";
        context.fillRect(x + 1, top + 4, 90, height);
        context.drawImage(image, x, top, 90, height);
      }
    });
  return canvasBlob(canvas);
}
