import {
  avatarForPerson,
  bustLayers,
  decodeAvatar,
  DEFAULT_AVATAR,
  headLayers,
  SKINS,
  type AvatarLayer,
} from "../domain/avatar.js";
import { CARD_GLYPHS } from "./account-card-glyphs.js";

export type Sharp = (typeof import("sharp"))["default"];
export type AccountEventKind = "created" | "deleted" | "inactive";
export type AccountCard = {
  kind: AccountEventKind;
  name: string;
  /** Nome de usuário, sem o @. Vazio quando a pessoa ainda não escolheu. */
  handle: string;
  /** Personagem no texto "av1". */
  avatar?: string;
  method: string;
  /** Uma linha curta com a data que interessa a este aviso. */
  detail: string;
  /** Só de quem tem perfil público. */
  stats?: { streak: number; elo: number; xp: number };
};

export const CARD_WIDTH = 1080;
export const CARD_HEIGHT = 374;
const PANEL = { left: 8, top: 8, right: 1072, bottom: 352 };
const TILE = { left: 36, top: 36, width: 262, height: 288 };
export type Box = { left: number; top: number; width: number; height: number };
const TEXT_LEFT = 330;
const TEXT_WIDTH = 446;
export const INK = "#292432";
export const MUTED = "#6b6078";

const LOOKS: Record<AccountEventKind, { label: string; face: string; base: string }> = {
  created: { label: "Conta criada", face: "#1f9d57", base: "#13713c" },
  deleted: { label: "Conta apagada", face: "#d7263d", base: "#94162a" },
  inactive: { label: "7 dias sem aparecer", face: "#7c3aed", base: "#51259b" },
};

const known = (text: string) =>
  [...text.normalize("NFC")].filter((char) => Object.hasOwn(CARD_GLYPHS, char)).join("");
export const widthOf = (text: string) =>
  [...known(text)].reduce((sum, char) => sum + CARD_GLYPHS[char]![0], 0) / 1000;

/** Diminui até [min]; se ainda não couber, corta com reticências. */
export function fitText(raw: string, size: number, min: number, width: number) {
  let text = known(raw).replace(/\s+/g, " ").trim();
  const fitted = Math.min(size, width / (widthOf(text) || 1));
  if (fitted >= min) return { text, size: fitted };
  while (text && widthOf(`${text}...`) * min > width) text = text.slice(0, -1);
  return { text: `${text.trim()}...`, size: min };
}

/** O texto vira contorno: nada do que a pessoa escreveu entra como marcação no SVG. */
export function write(text: string, x: number, baseline: number, size: number, fill: string) {
  let at = 0;
  let out = "";
  for (const char of known(text)) {
    const [advance, path] = CARD_GLYPHS[char]!;
    if (path) out += `<path transform="translate(${at} 0)" d="${path}"/>`;
    at += advance;
  }
  return `<g fill="${fill}" transform="translate(${x} ${baseline}) scale(${size / 1000})">${out}</g>`;
}

/** Peça do elo, com os mesmos começos de ChessRanks no app. */
export function eloPiece(elo: number) {
  const starts = [
    [1200, "k"],
    [950, "q"],
    [700, "r"],
    [500, "b"],
    [300, "n"],
  ] as const;
  return starts.find(([start]) => elo >= start)?.[1] ?? "p";
}

const shortNumber = (value: number) => value.toLocaleString("pt-BR");
const FLAME =
  '<path fill="#c2410c" d="M25 0 32 17 40 10 46 28 40 46 8 46 2 28 8 17 14 24Z"/><path fill="#fb7a29" d="M25 0 31 19 38 34 31 46 14 46 10 33 17 25Z"/><path fill="#ffe2a8" d="M24 21 32 37 26 46 17 45 15 36Z"/>';
const BOLT =
  '<path fill="#a85405" d="M28 5 8 30h12l-4 17 25-28H28l7-14Z"/><path fill="#ff8a1f" d="M27 1 7 26h13l-4 17 25-28H27l7-14Z"/><path fill="#ffc278" d="m27 1-7 19 0 6H7Z"/><path fill="#ffc278" d="m20 26-4 17 11-17Z"/>';
const MAIL =
  '<path fill="#7c3aed" d="M2 8h44v32H2Z"/><path fill="#a77bf3" d="M2 8 24 27 46 8Z"/><path fill="#51259b" d="M2 40 18 23 24 28 30 23 46 40Z"/>';

/** Painel de papel do cartão "Tudo pronto" do app: cantos desiguais, base deslocada e duas facetas. */
export function panel(base: string, bottom = PANEL.bottom) {
  const { left: l, top: t, right: r } = PANEL;
  const b = bottom;
  const shape = (dy: number) =>
    `M${l + 30} ${t + dy}H${r - 64}Q${r} ${t + dy} ${r} ${t + 64 + dy}V${b - 30 + dy}Q${r} ${b + dy} ${r - 30} ${b + dy}H${l + 54}Q${l} ${b + dy} ${l} ${b - 54 + dy}V${t + 30 + dy}Q${l} ${t + dy} ${l + 30} ${t + dy}Z`;
  return `<clipPath id="p"><path d="${shape(0)}"/></clipPath><path d="${shape(14)}" fill="${base}"/><path d="${shape(0)}" fill="#fff9ef"/><g clip-path="url(#p)"><path fill="#fbf2e2" d="M${l} ${t}h150L${l} ${t + 150}Z"/><path fill="#f1e6d0" d="M${r} ${b}h-300L${r} ${b - 230}Z"/><path fill="#e8dabd" d="M${r} ${b}h-150L${r} ${b - 110}Z"/></g>`;
}

/** A fita do alto do cartão, com o texto branco. */
export function ribbon(text: string, x: number, y: number, face: string, base: string) {
  const label = fitText(text, 27, 20, 420);
  const width = widthOf(label.text) * label.size + 52;
  const cut = (dy: number) => `M${x} ${y + dy}h${width}l-14 24 14 24H${x}Z`;
  return `<path fill="${base}" d="${cut(6)}"/><path fill="${face}" d="${cut(0)}"/>${write(label.text, x + 18, y + 33, label.size, "#ffffff")}`;
}

/** O recorte do quadro do personagem, com os cantos desiguais dos botões do app. */
const tileShape = (fill: string, box: Box) => {
  const { left: l, top: t, width: w, height: h } = box;
  return `<path fill="${fill}" d="M${l + 20} ${t}h${w - 64}q44 0 44 44v${h - 64}q0 20 -20 20h${76 - w}q-56 0 -56 -56V${t + 20}q0 -20 20 -20Z"/>`;
};

export function tile(box: Box = TILE) {
  const { left, top, width: w, height: h } = box;
  const cut = (fill: string, ...p: number[]) =>
    `<path fill="${fill}" d="M${p.map((v, i) => left * (i % 2 ? 0 : 1) + (i % 2 ? top + v * h : v * w)).join(" ")}Z"/>`;
  return `<clipPath id="t">${tileShape("#000", box)}</clipPath><g clip-path="url(#t)">${cut("#d9c8f8", 0, 0, 1, 0, 1, 1, 0, 1)}${cut("#e9dffc", 0, 0, 0.62, 0, 0.24, 0.7, 0, 0.52)}${cut("#c9b1f4", 1, 0.2, 1, 1, 0.58, 1)}${cut("#b797ef", 1, 0.68, 1, 1, 0.78, 1)}${cut("#e1d3fa", 0.62, 0, 1, 0, 1, 0.2, 0.7, 0.7)}</g>`;
}

export type CardAssets = (path: string) => Promise<Buffer>;
export type Layer = { input: Buffer; left: number; top: number };

/** O fundo e os textos do cartão. Separado das imagens para ser conferido sem desenhar. */
export function cardMarkup(card: AccountCard) {
  const look = LOOKS[card.kind];
  const name = fitText(card.name, 62, 34, TEXT_WIDTH);
  const handle = card.handle ? fitText(`@${card.handle}`, 36, 22, TEXT_WIDTH) : undefined;
  const detail = fitText(card.detail, 25, 18, TEXT_WIDTH);
  const icons: { asset: string; left: number; top: number; size: number }[] = [];
  let at = TEXT_LEFT;
  let chips = "";
  const chip = (text: string, drawing: string, asset?: string) => {
    const width = widthOf(known(text)) * 27 + 48;
    if (asset) icons.push({ asset, left: at, top: 273, size: 42 });
    else chips += `<g transform="translate(${at} 274) scale(.84)">${drawing}</g>`;
    chips += write(text, at + 50, 305, 27, INK);
    at += width + 26;
  };
  if (card.stats) {
    chip(`${card.stats.streak} ${card.stats.streak === 1 ? "dia" : "dias"}`, FLAME);
    if (card.stats.elo > 0)
      chip(shortNumber(card.stats.elo), "", `piece-${eloPiece(card.stats.elo)}`);
    chip(`${shortNumber(card.stats.xp)} XP`, BOLT);
  } else if (card.method === "Google") chip("Google", "", "google");
  else if (card.method === "Discord") chip("Discord", "", "discord");
  else chip(card.method, MAIL);
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="${CARD_WIDTH}" height="${CARD_HEIGHT}">${panel(look.base)}${tile()}${ribbon(look.label, TEXT_LEFT, 36, look.face, look.base)}${write(name.text, TEXT_LEFT, 158, name.size, INK)}${handle ? write(handle.text, TEXT_LEFT, 205, handle.size, "#7c3aed") : ""}${write(detail.text, TEXT_LEFT, handle ? 248 : 210, detail.size, MUTED)}${chips}</svg>`;
  return { svg, icons };
}

/** O busto da pessoa recortado no quadro [box], pronto para compor sobre o cartão. */
export async function renderPerson(
  sharp: Sharp,
  person: { avatar?: string | undefined; handle: string },
  asset: CardAssets,
  box: Box = TILE,
): Promise<Layer> {
  const avatar =
    decodeAvatar(person.avatar) ??
    (person.handle ? avatarForPerson(person.handle) : DEFAULT_AVATAR);
  const load = async (layers: AvatarLayer[]) =>
    Promise.all(layers.map(async (layer) => ({ layer, file: await asset(layer.src) })));
  const [bust, head] = await Promise.all([load(bustLayers(avatar)), load(headLayers(avatar))]);
  // O busto usa o quadro do app (296 por 382) e a cabeça ocupa os 296 de cima.
  const scale = (box.height * 0.94) / 382;
  const px = (value: number) => Math.round(value * scale);
  const width = px(296);
  const height = px(382);
  const left = box.left + Math.round((box.width - width) / 2);
  const top = box.top + box.height - height;
  const filter = SKINS[avatar.skin]![2];
  const piece = async (file: Buffer, w: number, h: number, skin: boolean) => {
    const image = await sharp(file).resize(w, h, { fit: "fill" }).png().toBuffer();
    if (!skin || filter === "none") return image;
    return skinTone(sharp, image, filter);
  };
  const layers: Layer[] = [];
  for (const { layer, file } of bust)
    layers.push({ input: await piece(file, width, height, layer.skin), left: 0, top: 0 });
  // Cabelos largos passam 32 de 296 para cada lado: a sobra é cortada, como no app.
  const margin = px(32);
  for (const { layer, file } of head) {
    const wide = layer.frame !== "whole";
    const w = wide ? width + margin * 2 : width;
    const h = layer.frame === "wide-back" ? height : px(296);
    const drawn = await piece(file, w, h, layer.skin);
    layers.push({
      input: wide
        ? await sharp(drawn).extract({ left: margin, top: 0, width, height: h }).toBuffer()
        : drawn,
      left: 0,
      top: 0,
    });
  }
  const mask = Buffer.from(
    `<svg xmlns="http://www.w3.org/2000/svg" width="${width}" height="${height}"><g transform="translate(${-left} ${-top})">${tileShape("#fff", box)}</g></svg>`,
  );
  const input = await sharp({
    create: { width, height, channels: 4, background: { r: 0, g: 0, b: 0, alpha: 0 } },
  })
    .composite([...layers, { input: mask, left: 0, top: 0, blend: "dest-in" as const }])
    .png()
    .toBuffer();
  return { input, left, top };
}

/** Uma arte de public/ encaixada em [box]: centrada na largura e, com [floor], apoiada embaixo. */
export async function renderArt(
  sharp: Sharp,
  file: Buffer,
  box: Box,
  floor = false,
): Promise<Layer> {
  const { data, info } = await sharp(file)
    .resize({ width: box.width, height: box.height, fit: "inside" })
    .toBuffer({ resolveWithObject: true });
  return {
    input: data,
    left: Math.round(box.left + (box.width - info.width) / 2),
    top: Math.round(box.top + (box.height - info.height) / (floor ? 1 : 2)),
  };
}

/** Desenha o cartão em PNG. [asset] devolve os arquivos de public/ pelo caminho do site. */
export async function renderAccountCard(card: AccountCard, asset: CardAssets): Promise<Buffer> {
  const { default: sharp } = await import("sharp");
  const { svg, icons } = cardMarkup(card);
  const olena = { left: 814, top: PANEL.bottom - 318, width: 244, height: 296 };
  const layers = await Promise.all([
    renderPerson(sharp, card, asset),
    asset(`/discord-card/olena-${card.kind}.webp`).then((file) =>
      renderArt(sharp, file, olena, true),
    ),
    ...icons.map(async ({ asset: name, size, left, top }) =>
      renderArt(sharp, await asset(`/discord-card/${name}.webp`), {
        left,
        top,
        width: size,
        height: size,
      }),
    ),
  ]);
  return sharp(Buffer.from(svg)).composite(layers).png({ palette: true, quality: 90 }).toBuffer();
}

type Matrix = [number, number, number, number, number, number, number, number, number];

/** A cadeia de filtros CSS do tom de pele numa matriz só, com as fórmulas de SkinFilter do app. */
export function skinMatrix(filter: string): Matrix {
  let result: Matrix = [1, 0, 0, 0, 1, 0, 0, 0, 1];
  for (const [, name, raw] of filter.matchAll(/([a-z-]+)\((-?[\d.]+)(?:deg)?\)/g)) {
    const v = Number(raw);
    const next = filterStep(name!, v);
    result = Array.from({ length: 9 }, (_, i) => {
      const row = Math.floor(i / 3) * 3;
      const col = i % 3;
      return (
        next[row]! * result[col]! +
        next[row + 1]! * result[col + 3]! +
        next[row + 2]! * result[col + 6]!
      );
    }) as Matrix;
  }
  return result;
}

function filterStep(name: string, v: number): Matrix {
  if (name === "brightness") return [v, 0, 0, 0, v, 0, 0, 0, v];
  if (name === "sepia") {
    const k = 1 - v;
    return [
      0.393 + 0.607 * k,
      0.769 - 0.769 * k,
      0.189 - 0.189 * k,
      0.349 - 0.349 * k,
      0.686 + 0.314 * k,
      0.168 - 0.168 * k,
      0.272 - 0.272 * k,
      0.534 - 0.534 * k,
      0.131 + 0.869 * k,
    ];
  }
  if (name === "hue-rotate") {
    const c = Math.cos((v * Math.PI) / 180);
    const s = Math.sin((v * Math.PI) / 180);
    return [
      0.213 + c * 0.787 - s * 0.213,
      0.715 - c * 0.715 - s * 0.715,
      0.072 - c * 0.072 + s * 0.928,
      0.213 - c * 0.213 + s * 0.143,
      0.715 + c * 0.285 + s * 0.14,
      0.072 - c * 0.072 - s * 0.283,
      0.213 - c * 0.213 - s * 0.787,
      0.715 - c * 0.715 + s * 0.715,
      0.072 + c * 0.928 + s * 0.072,
    ];
  }
  // saturate e grayscale(1), que é o mesmo que saturar em zero.
  const s = name === "grayscale" ? 1 - v : v;
  return [
    0.213 + 0.787 * s,
    0.715 - 0.715 * s,
    0.072 - 0.072 * s,
    0.213 - 0.213 * s,
    0.715 + 0.285 * s,
    0.072 - 0.072 * s,
    0.213 - 0.213 * s,
    0.715 - 0.715 * s,
    0.072 + 0.928 * s,
  ];
}

async function skinTone(sharp: Sharp, image: Buffer, filter: string) {
  const { data, info } = await sharp(image)
    .ensureAlpha()
    .raw()
    .toBuffer({ resolveWithObject: true });
  const m = skinMatrix(filter);
  for (let i = 0; i < data.length; i += 4) {
    const [r, g, b] = [data[i]!, data[i + 1]!, data[i + 2]!];
    for (let c = 0; c < 3; c += 1)
      data[i + c] = Math.max(
        0,
        Math.min(255, Math.round(m[c * 3]! * r + m[c * 3 + 1]! * g + m[c * 3 + 2]! * b)),
      );
  }
  return sharp(data, { raw: { width: info.width, height: info.height, channels: 4 } })
    .png()
    .toBuffer();
}
