import { expect, it } from "vitest";
import { ALL_ACHIEVEMENTS } from "./math-achievements";
import {
  compactAchievementAction,
  decodeAchievements,
  encodeAchievements,
  SHARE_BODY_LIMIT,
} from "./achievement-wire";
it("fits all known IDs and precise dates inside the public request budget", () => {
  const ids = ALL_ACHIEVEMENTS.map(({ id }) => id);
  const dates = Object.fromEntries(
    ids.map((id, i) => [id, new Date(1793520000123 + i * 86400000).toISOString()]),
  );
  const action = {
    action: "share" as const,
    enabled: true,
    name: "Pessoa de teste",
    photoUrl: "/profile-avatars/olena.webp",
    achievements: ids,
    achievementDates: dates,
    achievementFavorites: ["english-part-0"],
  };
  expect(new TextEncoder().encode(JSON.stringify(action)).length).toBeGreaterThan(4096);
  const compressed = compactAchievementAction(action);
  expect(new TextEncoder().encode(JSON.stringify(compressed)).length).toBeLessThanOrEqual(
    SHARE_BODY_LIMIT,
  );
  expect("achievementWire" in compressed).toBe(true);
  if (!("achievementWire" in compressed)) throw Error("Missing compact representation");
  expect(decodeAchievements(compressed.achievementWire)).toEqual({ ids, dates });
});
it("leaves small legacy actions unchanged and never invents missing dates", () => {
  const action = { action: "share" as const, enabled: true, achievements: ["english-correct-1"] };
  expect(compactAchievementAction(action)).toBe(action);
  expect(decodeAchievements(encodeAchievements(action.achievements, {}))).toEqual({
    ids: action.achievements,
    dates: {},
  });
});
it("rejects unknown tokens, duplicate IDs, unsafe dates, schema changes and oversize collections", () => {
  const good = encodeAchievements(["english-correct-1"], {});
  for (const value of [
    null,
    { ...good, v: 2 },
    { ...good, at: -1 },
    { ...good, at: Infinity },
    { ...good, items: [["unknown", null]] },
    { ...good, items: [...good.items, ...good.items] },
    { ...good, items: [[good.items[0]![0], -1]] },
    { ...good, items: [[good.items[0]![0], Number.MAX_SAFE_INTEGER]] },
    { ...good, other: true },
    { ...good, items: Array(ALL_ACHIEVEMENTS.length + 1).fill(good.items[0]) },
  ])
    expect(decodeAchievements(value)).toBeUndefined();
});

it("uses v3 when even v2 exceeds the budget and keeps exact millisecond offsets", () => {
  const ids = ALL_ACHIEVEMENTS.map(({ id }) => id);
  const dates = Object.fromEntries(
    ids.slice(1).map((id, i) => [id, new Date(1793520000123 + i * 86400123).toISOString()]),
  );
  const compact = compactAchievementAction({
    action: "share",
    enabled: true,
    achievements: ids,
    achievementDates: dates,
  });
  expect("achievementWire" in compact && compact.achievementWire?.v).toBe(3);
  expect(
    decodeAchievements("achievementWire" in compact ? compact.achievementWire : undefined),
  ).toEqual({ ids, dates });
  expect(decodeAchievements(encodeAchievements(ids, dates))).toEqual({ ids, dates });
  const token = encodeAchievements([ids[0]!], {}).items[0]![0];
  for (const items of [
    ["unknown.0"],
    [`${token}.00`],
    [`${token}.-1`],
    [`${token}.0.0`],
    [`${token}.zzzzzzzzzzzzzz`],
    [`${token}.0`, `${token}.0`],
    [[token, 0]],
    [null],
  ]) {
    expect(decodeAchievements({ v: 2, at: 0, items })).toBeUndefined();
  }
});

it("v3 aceita só itens bem formados numa string e rejeita o resto", () => {
  const token = encodeAchievements(["english-correct-1"], {}).items[0]![0];
  expect(decodeAchievements({ v: 3, at: 5, items: `${token}.1,` })).toBeUndefined();
  expect(decodeAchievements({ v: 3, at: 5, items: `${token}.1` })).toEqual({
    ids: ["english-correct-1"],
    dates: { "english-correct-1": new Date(6).toISOString() },
  });
  expect(decodeAchievements({ v: 3, at: 5, items: [`${token}.1`] })).toBeUndefined();
  expect(decodeAchievements({ v: 3, at: 5, items: "unknown.0" })).toBeUndefined();
  expect(decodeAchievements({ v: 3, at: 5, items: `${token}.0,${token}.0` })).toBeUndefined();
});
