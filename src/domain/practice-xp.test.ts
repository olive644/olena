import { expect, it } from "vitest";
import { practiceXp } from "./practice-xp";

it("soma XP e rodadas por matéria e ordena pela de mais XP", () => {
  const entries = practiceXp({ a: 10, b: 30, "math:soma:1": 5, outro: 99 }, [
    { id: "a", islandId: "mathematics:soma" },
    { id: "a", islandId: "mathematics:soma" },
    { id: "b", islandId: "english" },
    { id: "c", islandId: "biology" },
  ]);
  expect(entries).toEqual([
    { subject: "english", xp: 30, rounds: 1 },
    { subject: "mathematics", xp: 15, rounds: 1 },
    { subject: "chess", xp: 0, rounds: 0 },
  ]);
});
