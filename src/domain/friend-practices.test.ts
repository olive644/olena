import { expect, it } from "vitest";
import { friendPractices } from "./friend-practices";

it("conta rodadas pelas conquistas publicadas e deixa de fora matéria sem prática", () => {
  expect(friendPractices(["rounds-1", "rounds-25", "correct-100"])).toEqual([
    { subject: "mathematics", rounds: 25, days: 0 },
  ]);
  expect(friendPractices([], { english: 2 })).toEqual([{ subject: "english", rounds: 0, days: 2 }]);
  expect(friendPractices([])).toEqual([]);
});
