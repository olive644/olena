import { readFile } from "node:fs/promises";
import sharp from "sharp";
import { expect, it } from "vitest";
import { SKINS } from "../domain/avatar";
import {
  CARD_HEIGHT,
  CARD_WIDTH,
  cardMarkup,
  eloPiece,
  fitText,
  renderAccountCard,
  skinMatrix,
  type AccountCard,
} from "./account-card";

const card: AccountCard = {
  kind: "deleted",
  name: "Caio",
  handle: "caio",
  avatar: "av1.r24.p7.c36.o0.s3.n1.b1.a3",
  method: "Google",
  detail: "Estava aqui desde 12/11/2026",
  stats: { streak: 1, elo: 740, xp: 12840 },
};
const asset = (path: string) => readFile(`public${path}`);

it.each(["created", "deleted", "inactive"] as const)(
  "desenha o cartão inteiro: %s",
  async (kind) => {
    const image = await renderAccountCard({ ...card, kind }, asset);
    const info = await sharp(image).metadata();
    expect([info.format, info.width, info.height]).toEqual(["png", CARD_WIDTH, CARD_HEIGHT]);
    // O personagem ocupa o quadro da esquerda: o meio dele não é a cor do papel.
    const { data } = await sharp(image)
      .extract({ left: 160, top: 180, width: 1, height: 1 })
      .removeAlpha()
      .raw()
      .toBuffer({ resolveWithObject: true });
    expect([...data]).not.toEqual([255, 249, 239]);
  },
);
it("nada do que a pessoa escreveu vira marcação", () => {
  const { svg } = cardMarkup({ ...card, name: '<image href="https://evil.test"/>', handle: "a" });
  expect(svg).not.toContain("evil");
  expect(svg).not.toContain("<image");
});
it("nome longo diminui e depois é cortado; letra sem contorno é ignorada", () => {
  expect(fitText("Caio", 62, 34, 446)).toEqual({ text: "Caio", size: 62 });
  expect(fitText("Leonardo Bizzocchi de Albuquerque", 62, 34, 446).text).toMatch(/\.\.\.$/);
  expect(fitText("Ana 🌟", 62, 34, 446).text).toBe("Ana");
});
it("os inícios de cada peça do elo são os do app", async () => {
  const ranks = await readFile(
    "android/app/src/main/java/olenastudy/app/domain/chess/Ranks.kt",
    "utf8",
  );
  const pieces = { PAWN: "p", KNIGHT: "n", BISHOP: "b", ROOK: "r", QUEEN: "q", KING: "k" };
  const found = [...ranks.matchAll(/ChessRank\(\d, "[^"]+", (\d+), Piece\.(\w+)\)/g)];
  expect(found).toHaveLength(7);
  for (const [, start, piece] of found)
    expect(eloPiece(Number(start))).toBe(pieces[piece as keyof typeof pieces]);
});
it("todo tom de pele tem filtro reconhecido e preserva o cinza neutro do sem filtro", () => {
  expect(skinMatrix("none")).toEqual([1, 0, 0, 0, 1, 0, 0, 0, 1]);
  for (const [, , filter] of SKINS)
    expect(skinMatrix(filter).every((value) => Number.isFinite(value))).toBe(true);
  const [r, g, b] = skinMatrix("grayscale(1)");
  expect(r! + g! + b!).toBeCloseTo(1);
});
