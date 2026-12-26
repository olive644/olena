import { existsSync } from "node:fs";
import { readFile } from "node:fs/promises";
import sharp from "sharp";
import { expect, it } from "vitest";
import { ALL_ACHIEVEMENTS } from "../domain/math-achievements";
import { NOTICE_ACHIEVEMENTS } from "./achievement-notice-catalog";
import {
  drawTag,
  rankAchievements,
  renderAchievementCard,
  renderSuggestionCard,
  renderTagCard,
  renderTagPanel,
  wrapText,
} from "./notice-cards";
import { widthOf } from "./account-card";

const asset = (path: string) => readFile(`public${path}`);
const person = { name: "Caio", handle: "caio", avatar: "av1.r24.p7.c36.o0.s3.n1.b1.a3" };

it("toda conquista que o app publica tem texto, raridade e placa", () => {
  expect(Object.keys(NOTICE_ACHIEVEMENTS).sort()).toEqual(
    ALL_ACHIEVEMENTS.map(({ id }) => id).sort(),
  );
  for (const { id, rarity } of ALL_ACHIEVEMENTS) {
    expect(NOTICE_ACHIEVEMENTS[id]![2], id).toBe(rarity);
    expect(NOTICE_ACHIEVEMENTS[id]![1], id).not.toContain("{0}");
    expect(existsSync(`public/discord-card/ach/${id}.webp`), id).toBe(true);
  }
});
it("a mais rara vem primeiro e id desconhecido é ignorado", () => {
  const ranked = rankAchievements(["rounds-1", "toString", "rounds-100", "rounds-10"]);
  expect(ranked.map(({ id }) => id)).toEqual(["rounds-100", "rounds-10", "rounds-1"]);
});
it("desenha os cartões; o de sugestão cresce com o texto", async () => {
  const size = async (image: Promise<Buffer>) => {
    const { width, height } = await sharp(await image).metadata();
    return [width, height];
  };
  const suggestion = (text: string) =>
    size(renderSuggestionCard({ person, reason: "Sugestão", text }, asset));
  const [achievement, tag, panel, short, long] = await Promise.all([
    size(renderAchievementCard({ person, ids: ["rounds-1", "rounds-100"], total: 2 }, asset)),
    size(renderTagCard({ kind: "saved", person, tags: [{ text: "DEV", color: "roxo" }] }, asset)),
    size(renderTagPanel(asset)),
    suggestion("Curta"),
    suggestion("palavra ".repeat(75)),
  ]);
  expect([achievement, tag, panel]).toEqual(Array(3).fill([1080, 374]));
  expect(short![0]).toBe(1080);
  expect(short![1]).toBeLessThan(400);
  expect(long![1]).toBeGreaterThan(500);
});
it("quebra o texto dentro da largura e corta com reticências", () => {
  const lines = wrapText(`${"a".repeat(200)} ${"palavra ".repeat(60)}`, 29, 900, 5);
  expect(lines).toHaveLength(5);
  expect(lines.at(-1)).toMatch(/\.\.\.$/);
  for (const line of lines) expect(widthOf(line) * 29).toBeLessThanOrEqual(901);
  expect(wrapText("", 29, 900, 5)).toEqual([]);
});
it("o texto da etiqueta vira contorno, nunca marcação", () => {
  const { svg } = drawTag({ text: "<IMAGE", color: "roxo" }, 0, 0, 20);
  expect(svg).not.toContain("<IMAGE");
});
