import { describe, expect, it } from "vitest";
import { decodeAchievements, encodeAchievements } from "./achievement-wire";
import { ALL_ACHIEVEMENTS, isAchievementId } from "./math-achievements";
import { TRAIL_ACHIEVEMENTS } from "./trail-achievement-catalog";

describe("conquistas do fogo e das estradas", () => {
  it("têm ids únicos e metas crescentes em cada família", () => {
    expect(TRAIL_ACHIEVEMENTS).toHaveLength(29);
    expect(new Set(TRAIL_ACHIEVEMENTS.map((item) => item.id)).size).toBe(29);
    for (const family of new Set(TRAIL_ACHIEVEMENTS.map((item) => item.family))) {
      const goals = TRAIL_ACHIEVEMENTS.filter((item) => item.family === family).map(
        (item) => item.target,
      );
      expect(goals).toEqual([...goals].sort((a, b) => a - b));
    }
  });
  it("o servidor reconhece os ids e o formato compacto os leva e traz", () => {
    expect(ALL_ACHIEVEMENTS).toHaveLength(264);
    const ids = TRAIL_ACHIEVEMENTS.map((item) => item.id);
    expect(ids.every(isAchievementId)).toBe(true);
    const dates = Object.fromEntries(ids.map((id) => [id, "2026-12-23T12:00:00.000Z"]));
    expect(decodeAchievements(encodeAchievements(ids, dates))).toEqual({ ids, dates });
  });
});
