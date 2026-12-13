import { bustLayers, headLayers, type Avatar, type AvatarLayer } from "../domain/avatar";
import { skinMatrix } from "../domain/avatar-skin";
import type { ProfileCover } from "../domain/profile-covers";

/** Desenho em canvas compartilhado pelo cartão do perfil e pelo cartão de Práticas. */
export const CARD_WIDTH = 720;
export const CARD_CREAM = "#FFF9EF";
export const CARD_INK = "#292432";
export const CARD_MUTED = "#51465D";
export const CARD_PURPLE = "#7C3AED";

export async function loadImage(source: string): Promise<HTMLImageElement> {
  const image = new Image();
  image.src = source;
  await image.decode();
  return image;
}

function applySkin(context: CanvasRenderingContext2D, width: number, height: number, skin: number) {
  const matrix = skinMatrix(skin);
  const pixels = context.getImageData(0, 0, width, height);
  const data = pixels.data;
  for (let i = 0; i < data.length; i += 4) {
    const r = data[i]!;
    const g = data[i + 1]!;
    const b = data[i + 2]!;
    for (let c = 0; c < 3; c++)
      data[i + c] = matrix[c * 3]! * r + matrix[c * 3 + 1]! * g + matrix[c * 3 + 2]! * b;
  }
  context.putImageData(pixels, 0, 0);
}

/** Personagem de corpo (busto, 296 por 382) com o canto de cima em (left, top). */
export async function drawAvatarBust(
  target: CanvasRenderingContext2D,
  avatar: Avatar,
  left: number,
  top: number,
  height: number,
) {
  const width = (height * 296) / 382;
  const scale = height / 382;
  const layers: AvatarLayer[] = [...bustLayers(avatar), ...headLayers(avatar)];
  const images = await Promise.all(layers.map((layer) => loadImage(layer.src)));
  const sheet = document.createElement("canvas");
  sheet.width = Math.ceil(width);
  sheet.height = Math.ceil(height);
  const out = sheet.getContext("2d");
  const skinLayer = document.createElement("canvas");
  skinLayer.width = sheet.width;
  skinLayer.height = sheet.height;
  const skin = skinLayer.getContext("2d", { willReadFrequently: true });
  if (!out || !skin) throw new Error("canvas");
  let pending = false;
  const flush = () => {
    if (!pending) return;
    applySkin(skin, sheet.width, sheet.height, avatar.skin);
    out.drawImage(skinLayer, 0, 0);
    skin.clearRect(0, 0, sheet.width, sheet.height);
    pending = false;
  };
  layers.forEach((layer, index) => {
    const wide = layer.frame !== "whole";
    const full = /\/(pescoco|roupa)-/.test(layer.src) || layer.frame === "wide-back";
    const box = [
      (wide ? -32 : 0) * scale,
      0,
      (wide ? 360 : 296) * scale,
      (full ? 382 : 296) * scale,
    ] as const;
    if (layer.skin) {
      skin.drawImage(images[index]!, ...box);
      pending = true;
    } else {
      flush();
      out.drawImage(images[index]!, ...box);
    }
  });
  flush();
  target.drawImage(sheet, left, top, width, height);
}

/** Painel arredondado com o header recortado ao centro e o personagem subindo da borda de baixo. */
export async function drawCoverPanel(
  context: CanvasRenderingContext2D,
  cover: ProfileCover,
  avatar: Avatar,
  panel: { x: number; y: number; width: number; height: number },
  avatarHeight: number,
) {
  const art = await loadImage(`/profile-covers/${cover}.svg`);
  const natural = { width: art.naturalWidth || 1200, height: art.naturalHeight || 320 };
  context.save();
  context.beginPath();
  context.roundRect(panel.x, panel.y, panel.width, panel.height, 32);
  context.clip();
  const scale = Math.max(panel.width / natural.width, panel.height / natural.height);
  const width = natural.width * scale;
  const height = natural.height * scale;
  context.drawImage(
    art,
    panel.x + (panel.width - width) / 2,
    panel.y + (panel.height - height) / 2,
    width,
    height,
  );
  const avatarWidth = (avatarHeight * 296) / 382;
  await drawAvatarBust(
    context,
    avatar,
    panel.x + (panel.width - avatarWidth) / 2,
    panel.y + panel.height - avatarHeight,
    avatarHeight,
  );
  context.restore();
}

/** Letras de papel do site desenhadas no canvas. Devolve a largura usada. */
const LETTER_STEP = 0.57;
export function paperTextWidth(text: string, height: number) {
  return [...text].reduce((sum, char) => sum + height * (char === " " ? 0.3 : LETTER_STEP), 0);
}

export async function drawPaperText(
  context: CanvasRenderingContext2D,
  text: string,
  left: number,
  top: number,
  height: number,
  face: string,
  depth: string,
) {
  const source = await (await fetch("/paper-monochrome-alphabet.svg")).text();
  const parsed = new DOMParser().parseFromString(source, "image/svg+xml");
  let x = left;
  for (const char of text.toUpperCase()) {
    if (char === " ") {
      x += height * 0.3;
      continue;
    }
    const symbol = parsed.getElementById(`letter-${char.normalize("NFD")[0]}`);
    if (symbol) {
      const body = symbol.innerHTML
        .replaceAll("var(--digit-face)", face)
        .replaceAll("var(--digit-depth)", depth);
      const svg = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="${symbol.getAttribute("viewBox") ?? "0 0 66 98"}" width="66" height="98">${body}</svg>`;
      const image = await loadImage(`data:image/svg+xml;charset=utf-8,${encodeURIComponent(svg)}`);
      context.drawImage(image, x, top, (height * 66) / 122, (height * 98) / 122);
    }
    x += height * LETTER_STEP;
  }
}

/** A marca: favicon e OLENASTUDY nas letras de papel. */
export function brandWidth(height: number) {
  return height * 1.15 + height * 0.3 + paperTextWidth("OLENASTUDY", height);
}

export async function drawBrand(
  context: CanvasRenderingContext2D,
  left: number,
  top: number,
  height: number,
) {
  const icon = height * 0.9;
  const favicon = await loadImage("/olena-favicon-180.png");
  context.save();
  context.beginPath();
  context.roundRect(left, top, icon, icon, icon * 0.22);
  context.clip();
  context.drawImage(favicon, left, top, icon, icon);
  context.restore();
  await drawPaperText(
    context,
    "OLENASTUDY",
    left + icon + height * 0.3,
    top,
    height,
    CARD_PURPLE,
    "#17151C",
  );
}

export function canvasBlob(canvas: HTMLCanvasElement): Promise<Blob> {
  return new Promise((resolve, reject) =>
    canvas.toBlob((value) => (value ? resolve(value) : reject(new Error("png"))), "image/png"),
  );
}
