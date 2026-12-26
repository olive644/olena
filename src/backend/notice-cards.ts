import { TAG_COLORS, type ProfileTag } from "../domain/profile-tags.js";
import { NOTICE_ACHIEVEMENTS } from "./achievement-notice-catalog.js";
import {
  CARD_WIDTH,
  fitText,
  INK,
  MUTED,
  panel,
  renderArt,
  renderPerson,
  ribbon,
  tile,
  widthOf,
  write,
  type Box,
  type CardAssets,
  type Layer,
} from "./account-card.js";

export type CardPerson = { name: string; handle: string; avatar?: string | undefined };

export const RARITIES = {
  common: { label: "Comum", face: "#1f9d57", base: "#13713c", color: 0x1f9d57 },
  uncommon: { label: "Incomum", face: "#2563eb", base: "#173f9c", color: 0x2563eb },
  rare: { label: "Rara", face: "#c2780a", base: "#8a5200", color: 0xfacc15 },
} as const;
const ORDER = ["common", "uncommon", "rare"] as const;

/** Quebra em até [max] linhas; a última termina em reticências quando sobra texto. */
export function wrapText(raw: string, size: number, width: number, max: number) {
  const lines: string[] = [];
  let cut = false;
  const fits = (text: string) => widthOf(text) * size <= width;
  for (const paragraph of raw.split(/\r?\n/)) {
    let line = "";
    for (let word of paragraph.split(/\s+/).filter(Boolean)) {
      if (line && !fits(`${line} ${word}`)) {
        lines.push(line);
        line = "";
      }
      // Palavra maior que a linha inteira (um endereço, por exemplo) é partida.
      while (!fits(word)) {
        let end = word.length - 1;
        while (end > 1 && !fits(word.slice(0, end))) end -= 1;
        lines.push(word.slice(0, end));
        word = word.slice(end);
      }
      line = line ? `${line} ${word}` : word;
    }
    if (line) lines.push(line);
    if (lines.length > max) {
      cut = true;
      break;
    }
  }
  if (cut || lines.length > max) {
    lines.length = max;
    lines[max - 1] = fitText(`${lines[max - 1]!} ${"\u00a0"}...`, size, size, width).text;
  }
  return lines;
}

const svgOf = (height: number, body: string) =>
  Buffer.from(
    `<svg xmlns="http://www.w3.org/2000/svg" width="${CARD_WIDTH}" height="${height}">${body}</svg>`,
  );
async function finish(height: number, body: string, layers: Layer[]) {
  const { default: sharp } = await import("sharp");
  return sharp(svgOf(height, body))
    .composite(layers)
    .png({ palette: true, quality: 90 })
    .toBuffer();
}

/** A etiqueta como o app desenha em ProfileAccountLabels: cantos cortados e a sombra embaixo. */
export function drawTag(tag: ProfileTag, x: number, y: number, size: number) {
  const { face, ink, shade } = TAG_COLORS[tag.color];
  const width = widthOf(tag.text) * size + size * 1.5;
  const height = size * 1.75;
  const id = `g${Math.round(x)}-${Math.round(y)}`;
  const shape = `M${x + width * 0.07} ${y}H${x + width}V${y + height * 0.75}L${x + width * 0.93} ${y + height}H${x}V${y + height * 0.25}Z`;
  return {
    width,
    svg: `<clipPath id="${id}"><path d="${shape}"/></clipPath><g clip-path="url(#${id})"><path fill="${face}" d="${shape}"/><path fill="${shade}" d="M${x} ${y + height * 0.85}h${width}v${height}h-${width}Z"/></g>${write(tag.text, x + size * 0.75, y + size * 1.13, size, ink)}`,
  };
}

export function achievementInfo(id: string) {
  if (!Object.hasOwn(NOTICE_ACHIEVEMENTS, id)) return undefined;
  const [name, description, rarity, place] = NOTICE_ACHIEVEMENTS[id]!;
  return { id, name, description, rarity, place };
}
/** A mais rara primeiro; o cartão mostra uma grande e até três pequenas. */
export function rankAchievements(ids: readonly string[]) {
  return ids
    .flatMap((id) => achievementInfo(id) ?? [])
    .sort((a, b) => ORDER.indexOf(b.rarity) - ORDER.indexOf(a.rarity));
}

export async function renderAchievementCard(
  card: { person: CardPerson; ids: readonly string[]; total: number },
  asset: CardAssets,
) {
  const { default: sharp } = await import("sharp");
  const [main, ...others] = rankAchievements(card.ids);
  if (!main) throw new Error("achievement-card-empty");
  const look = RARITIES[main.rarity];
  const x = 344;
  const small = others.slice(0, 3);
  const name = fitText(main.name, 52, 30, 420);
  const lines = wrapText(main.description, 25, 420, 2);
  const seat: Box = { left: 806, top: 36, width: 230, height: 206 };
  const personName = fitText(card.person.name, 34, 22, 230);
  const personHandle = fitText(`@${card.person.handle}`, 24, 16, 230);
  const footer = others.length
    ? `e mais ${others.length}`
    : `${main.place}, ${card.total} de ${Object.keys(NOTICE_ACHIEVEMENTS).length} conquistas`;
  const body = [
    panel(look.base),
    tile(seat),
    ribbon(`Conquista ${look.label.toLowerCase()}`, x, 36, look.face, look.base),
    write(name.text, x, 148, name.size, INK),
    ...lines.map((line, i) => write(line, x, 190 + i * 32, 25, MUTED)),
    write(
      footer,
      x + small.length * 72 + (small.length ? 8 : 0),
      small.length ? 296 : 300,
      24,
      "#7c3aed",
    ),
    write(personName.text, seat.left, 284, personName.size, INK),
    write(personHandle.text, seat.left, 318, personHandle.size, "#7c3aed"),
  ].join("");
  const plate = async (id: string, box: Box) =>
    renderArt(sharp, await asset(`/discord-card/ach/${id}.webp`), box);
  return finish(
    374,
    body,
    await Promise.all([
      plate(main.id, { left: 34, top: 36, width: 288, height: 288 }),
      renderPerson(sharp, card.person, asset, seat),
      ...small.map(({ id }, i) => plate(id, { left: x + i * 72, top: 252, width: 68, height: 68 })),
    ]),
  );
}

const TAG_LOOKS = {
  preview: { label: "Prévia da tag", face: "#7c3aed", base: "#51259b", olena: "created" },
  saved: { label: "Tag nova", face: "#1f9d57", base: "#13713c", olena: "created" },
  removed: { label: "Tag removida", face: "#d7263d", base: "#94162a", olena: "deleted" },
  list: { label: "Tags da pessoa", face: "#7c3aed", base: "#51259b", olena: "created" },
} as const;
export type TagCardKind = keyof typeof TAG_LOOKS;

export async function renderTagCard(
  card: { kind: TagCardKind; person: CardPerson; tags: readonly ProfileTag[] },
  asset: CardAssets,
) {
  const { default: sharp } = await import("sharp");
  const look = TAG_LOOKS[card.kind];
  const x = 330;
  const name = fitText(card.person.name, 52, 30, 446);
  const handle = fitText(`@${card.person.handle}`, 32, 20, 446);
  let size = card.tags.length > 1 ? 24 : 42;
  const single = card.tags[0];
  if (card.tags.length === 1 && single) size = Math.min(size, 446 / (widthOf(single.text) + 1.5));
  let left = x;
  let top = card.tags.length > 1 ? 222 : 236;
  const tags = card.tags.map((tag) => {
    if (left > x && left + drawTag(tag, 0, 0, size).width > x + 456) {
      left = x;
      top += size * 1.75 + 10;
    }
    const drawn = drawTag(tag, left, top, size);
    left += drawn.width + 10;
    return drawn.svg;
  });
  const body = [
    panel(look.base),
    tile(),
    ribbon(look.label, x, 36, look.face, look.base),
    write(name.text, x, 150, name.size, INK),
    write(handle.text, x, 194, handle.size, "#7c3aed"),
    ...tags,
  ].join("");
  return finish(
    374,
    body,
    await Promise.all([
      renderPerson(sharp, card.person, asset),
      asset(`/discord-card/olena-${look.olena}.webp`).then((file) =>
        renderArt(sharp, file, { left: 814, top: 34, width: 244, height: 296 }, true),
      ),
    ]),
  );
}

/** O cartão fixo do canal de tags, com os botões embaixo dele. */
export async function renderTagPanel(asset: CardAssets) {
  const { default: sharp } = await import("sharp");
  const x = 48;
  const samples: ProfileTag[][] = [
    [
      { text: "BETA TESTER", color: "amarelo" },
      { text: "DEV", color: "roxo" },
      { text: "GALAXIA", color: "marinho" },
    ],
    [
      { text: "CREKS", color: "preto" },
      { text: "MODERAÇÃO", color: "verde" },
      { text: "PARCEIRO", color: "laranja" },
    ],
  ];
  const tags = samples.flatMap((row, i) => {
    let left = x;
    return row.map((tag) => {
      const drawn = drawTag(tag, left, 216 + i * 58, 25);
      left += drawn.width + 12;
      return drawn.svg;
    });
  });
  const body = [
    panel("#51259b"),
    ribbon("Tags do app", x, 36, "#7c3aed", "#51259b"),
    write("Quem ganha uma tag?", x, 148, 50, INK),
    write("Escolha a pessoa, o texto e a cor. Ela aparece no perfil do app.", x, 188, 23, MUTED),
    ...tags,
  ].join("");
  return finish(374, body, [
    await renderArt(
      sharp,
      await asset("/discord-card/olena-created.webp"),
      { left: 800, top: 34, width: 250, height: 296 },
      true,
    ),
  ]);
}

export type SuggestionCard = {
  person: CardPerson;
  /** O assunto escolhido no app. */
  reason: string;
  text: string;
  question?: { subject: string; text: string; answer: string } | undefined;
};
export async function renderSuggestionCard(card: SuggestionCard, asset: CardAssets) {
  const { default: sharp } = await import("sharp");
  const seat: Box = { left: 36, top: 36, width: 190, height: 206 };
  const x = 256;
  const idea = !card.question;
  const look = idea ? { face: "#7c3aed", base: "#51259b" } : { face: "#c2410c", base: "#8a2c06" };
  const name = fitText(card.person.name, 44, 28, 560);
  const handle = fitText(`@${card.person.handle}`, 28, 18, 560);
  let y = 272;
  const parts: string[] = [];
  const paragraph = (text: string, size: number, fill: string, max: number, left: number) => {
    for (const line of wrapText(text, size, 1036 - left - (left > 48 ? 24 : 0), max)) {
      y += Math.round(size * 1.4);
      parts.push(write(line, left, y, size, fill));
    }
  };
  if (card.text) {
    paragraph(card.text, 29, INK, 14, 48);
    y += 20;
  }
  if (card.question) {
    const top = y + 8;
    const mark = parts.length;
    y = top + 6;
    paragraph(card.question.subject, 22, "#c2410c", 1, 72);
    paragraph(card.question.text, 26, INK, 8, 72);
    y += 6;
    paragraph(`Resposta no app: ${card.question.answer}`, 24, "#15803d", 3, 72);
    y += 26;
    parts.splice(
      mark,
      0,
      `<path fill="#e3d3b2" d="M48 ${top + 6}H1016L1036 ${top + 26}V${y + 6}H68L48 ${y - 14}Z"/><path fill="#fffdf8" d="M48 ${top}H1016L1036 ${top + 20}V${y}H68L48 ${y - 20}Z"/>`,
    );
    y += 12;
  }
  const bottom = Math.max(352, y + 26);
  const body = [
    panel(look.base, bottom),
    tile(seat),
    ribbon(card.reason, x, 40, look.face, look.base),
    write(name.text, x, 154, name.size, INK),
    write(handle.text, x, 196, handle.size, "#7c3aed"),
    ...parts,
  ].join("");
  return finish(
    bottom + 22,
    body,
    await Promise.all([
      renderPerson(sharp, card.person, asset, seat),
      asset("/discord-card/olena-created.webp").then((file) =>
        renderArt(sharp, file, { left: 836, top: 30, width: 200, height: 216 }, true),
      ),
    ]),
  );
}
