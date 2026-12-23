import { describe, expect, it } from "vitest";
import {
  dailyStreakStatus,
  mergeDailyStreaks,
  parseDailyStreak,
  settleDailyStreak,
  workspaceActivityDays,
} from "./daily-streak";
import { createInitialWorkspace } from "./workspace";

const record = (days: string[], frozen: string[] = []) => ({ days, frozen });

describe("sequência única", () => {
  it("conta um por dia do calendário e segue viva até o fim do dia seguinte", () => {
    const state = record(["2026-12-10", "2026-12-11"]);
    expect(dailyStreakStatus(state, "2026-12-11")).toMatchObject({ count: 2, activeToday: true });
    expect(dailyStreakStatus(state, "2026-12-12")).toMatchObject({ count: 2, activeToday: false });
    expect(dailyStreakStatus(state, "2026-12-13").count).toBe(0);
  });

  it("gasta o gelo sozinho, sem somar o dia congelado", () => {
    const settled = settleDailyStreak(record(["2026-12-10", "2026-12-11"]), "2026-12-13");
    expect(settled.frozen).toEqual(["2026-12-12"]);
    expect(dailyStreakStatus(settled, "2026-12-13")).toEqual({
      count: 2,
      activeToday: false,
      freezes: 1,
    });
    expect(settleDailyStreak(settled, "2026-12-13")).toEqual(settled);
  });

  it("não gasta gelo quando faltam mais dias do que o saldo", () => {
    const state = record(["2026-12-01"]);
    expect(settleDailyStreak(state, "2026-12-05")).toEqual(state);
    expect(dailyStreakStatus(state, "2026-12-05")).toMatchObject({ count: 0, freezes: 2 });
  });

  it("une aparelhos e devolve o gelo de um dia que teve atividade", () => {
    const merged = mergeDailyStreaks(
      record(["2026-12-10"], ["2026-12-11"]),
      record(["2026-12-11"]),
    );
    expect(merged).toEqual(record(["2026-12-10", "2026-12-11"]));
    expect(parseDailyStreak({ days: ["2026-02-31", 3], frozen: "x" })).toEqual(record([]));
  });

  it("reúne os dias de qualquer avanço no fuso da pessoa", () => {
    const workspace = createInitialWorkspace();
    workspace.focusSessions = [
      { id: "f", subjectId: "", durationMinutes: 5, completedAt: "2026-12-12T02:00:00Z" },
    ];
    workspace.notes = [
      {
        id: "n",
        title: "",
        content: "resumo",
        subjectId: "",
        updatedAt: "2026-12-13T12:00:00Z",
        assets: [],
      },
      {
        id: "vazia",
        title: "",
        content: " ",
        subjectId: "",
        updatedAt: "2026-12-14T12:00:00Z",
        assets: [],
      },
    ];
    expect(
      workspaceActivityDays(workspace, new Date("2026-12-14T15:00:00Z"), "America/Sao_Paulo"),
    ).toEqual(["2026-12-11", "2026-12-13"]);
  });
});
