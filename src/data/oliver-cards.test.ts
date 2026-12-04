import { expect, it } from "vitest";
import { cardBoost, drawOliverCards, OLIVER_CARDS } from "./oliver-cards";
import ARCANA_CARDS from "../../public/arcana/catalog.json";
import { activeArcanaId } from "./arcana-ids";
import source from "../../public/arcana/tarot-ptbr.json";
it("defines 78 unique arcana with four suits, 22 majors, no combat stats and matched API identities", () => {
  expect(new Set(ARCANA_CARDS.map((c) => c.id)).size).toBe(78);
  expect(ARCANA_CARDS.filter((c) => c.group === "major")).toHaveLength(22);
  for (const c of ARCANA_CARDS) {
    expect(c).not.toHaveProperty("power");
    expect(source).toHaveProperty(c.apiId);
    expect(c.asset).toMatch(/^\/arcana\//);
  }
  expect(activeArcanaId("oliver-star-tarot")).toBe("major-17");
  expect(activeArcanaId("first-star")).toBeUndefined();
});
it("draws all 77 non-Star arcana without rerolling or invalid random values", () => {
  expect(OLIVER_CARDS).toHaveLength(77);
  OLIVER_CARDS.forEach((c, i) => {
    const rolls = [0, (i + 0.5) / 77];
    expect(drawOliverCards(() => rolls.shift()!)).toEqual([c.id]);
  });
  expect(drawOliverCards(() => 0.99999)).toHaveLength(2);
  for (const n of [-1, 1, NaN, Infinity]) expect(() => drawOliverCards(() => n)).toThrow();
});
it("scales the boost from 100 to 700 points and keeps the old draw without a boost", () => {
  expect([0, 100, 400, 700, 5000, NaN].map(cardBoost)).toEqual([0, 0, 0.5, 1, 1, 0]);
  OLIVER_CARDS.forEach((c, i) => {
    const rolls = [0, (i + 0.5) / 77];
    expect(drawOliverCards(() => rolls.shift()!, 0)).toEqual([c.id]);
  });
});
it("gives a full boost half Epic cards and two cards in forty percent of chests", () => {
  expect(drawOliverCards(() => 0.59, 1)).toHaveLength(1);
  expect(drawOliverCards(() => 0.61, 1)).toHaveLength(2);
  const card = (value: number) => {
    const rolls = [0, value];
    return drawOliverCards(() => rolls.shift()!, 1)[0]!;
  };
  expect(card(0.49)).toMatch(/^major-/);
  expect(card(0.51)).not.toMatch(/^major-/);
  expect(card(0.999999)).toBe("pentacles-14");
  expect(card(0)).toBe("major-00");
  const epics = Array.from({ length: 1000 }, (_, i) => card((i + 0.5) / 1000)).filter((id) =>
    id.startsWith("major-"),
  );
  expect(epics).toHaveLength(500);
  expect(epics).not.toContain("major-17");
});
