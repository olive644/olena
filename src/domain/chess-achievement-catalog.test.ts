import { describe, expect, it } from "vitest";
import { CHESS_ACHIEVEMENTS } from "./chess-achievement-catalog";
import { ALL_ACHIEVEMENTS, isAchievementId } from "./math-achievements";
import { decodeAchievements, encodeAchievements } from "./achievement-wire";

describe("conquistas de xadrez", () => {
  it("são doze famílias de quatro etapas, com ids únicos e metas crescentes", () => {
    expect(CHESS_ACHIEVEMENTS).toHaveLength(48);
    expect(new Set(CHESS_ACHIEVEMENTS.map((item) => item.id)).size).toBe(48);
    for (const family of new Set(CHESS_ACHIEVEMENTS.map((item) => item.family))) {
      const steps = CHESS_ACHIEVEMENTS.filter((item) => item.family === family);
      expect(steps).toHaveLength(4);
      expect(steps.map((item) => item.target)).toEqual(
        [...steps.map((item) => item.target)].sort((a, b) => a - b),
      );
      expect(steps.at(-1)?.rarity).toBe("rare");
    }
  });
  it("o servidor reconhece os ids e o formato compacto os leva e traz", () => {
    expect(CHESS_ACHIEVEMENTS.every((item) => isAchievementId(item.id))).toBe(true);
    expect(ALL_ACHIEVEMENTS.length).toBe(264);
    const ids = CHESS_ACHIEVEMENTS.map((item) => item.id);
    const dates = Object.fromEntries(ids.map((id) => [id, "2026-12-21T12:00:00.000Z"]));
    const decoded = decodeAchievements(encodeAchievements(ids, dates));
    expect(decoded && "ids" in decoded ? decoded.ids : null).toEqual(ids);
  });
});
