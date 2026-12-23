import { expect, it } from "vitest";
import { actStreak, endStreak, sharedCount, syncDays, type StreakOwner } from "./friend-streak";

const now = Date.parse("2026-12-14T12:00:00Z");
const today = "2026-12-14";
function pair() {
  const a: StreakOwner = {};
  const b: StreakOwner = {};
  expect(actStreak("streak-invite", a, b, "a", "b", today, now)).toBeUndefined();
  expect(actStreak("streak-accept", b, a, "b", "a", today, now)).toBeUndefined();
  return { a, b };
}

it("só soma o dia em que os dois estudaram", () => {
  const { a, b } = pair();
  syncDays(a, [today], [], today);
  expect(sharedCount(a, b, today, today)).toBe(0);
  syncDays(b, [today], [], today);
  expect(sharedCount(a, b, today, today)).toBe(1);
});

it("congelamento segura a dupla sem somar e falta recomeça", () => {
  const { a, b } = pair();
  syncDays(a, ["2026-12-10", "2026-12-12", "2026-12-13"], ["2026-12-11"], today);
  syncDays(b, ["2026-12-10", "2026-12-11", "2026-12-12", "2026-12-13"], [], today);
  expect(sharedCount(a, b, "2026-12-10", today)).toBe(3);
  delete b.streakDays!["2026-12-12"];
  expect(sharedCount(a, b, "2026-12-10", today)).toBe(1);
});

it("limita a cinco e encerrar apaga os dias de quem ficou sem dupla", () => {
  const me: StreakOwner = {};
  for (let i = 0; i < 5; i++)
    expect(actStreak("streak-invite", me, {}, "a", `f${i}`, today, now)).toBeUndefined();
  expect(actStreak("streak-invite", me, {}, "a", "f5", today, now)).toContain("5");
  const { a, b } = pair();
  syncDays(a, [today], [], today);
  endStreak(a, b, "a", "b");
  expect(a.streakDays).toBeUndefined();
  expect(b.friendStreaks).toEqual({});
});
