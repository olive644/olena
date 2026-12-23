import { expect, it } from "vitest";
import { createInitialWorkspace } from "./workspace";
import { practiceHeroPriority } from "./practice-hero-priority";

const record = { days: ["2026-11-05", "2026-11-06"], frozen: [] };

it("mostra a sequência única e abre na última matéria praticada", () => {
  const workspace = createInitialWorkspace();
  const now = new Date("2026-11-07T12:00:00Z");
  expect(practiceHeroPriority(workspace, record, now, "UTC")).toMatchObject({
    preferred: "math",
    streak: 2,
    expiring: false,
  });
  workspace.practiceActivities = [
    {
      id: "m",
      islandId: "mathematics:foundations",
      islandName: "Matemática",
      answers: 1,
      correct: 1,
      completedAt: "2026-11-06T13:00:00Z",
    },
  ];
  expect(practiceHeroPriority(workspace, record, now, "UTC").preferred).toBe("math");
});

it("avisa na última hora antes da meia-noite do fuso da pessoa", () => {
  expect(
    practiceHeroPriority(
      createInitialWorkspace(),
      record,
      new Date("2026-11-08T02:30:00Z"),
      "America/Sao_Paulo",
    ),
  ).toMatchObject({ minutesLeft: 30, expiring: true, streak: 2 });
});
