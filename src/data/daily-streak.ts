import {
  DAILY_STREAK_KEY,
  dayFormatter,
  mergeDailyStreaks,
  parseDailyStreak,
  settleDailyStreak,
  workspaceActivityDays,
  type DailyStreak,
} from "../domain/daily-streak";
import type { WorkspaceState } from "../domain/workspace";
import { agendaTimeZone } from "./agenda-time-zone";
import { writeSyncedStorage } from "./synced-storage";

const POMODORO_DAYS_KEY = "noteoli.pomodoro-streak.v1";

function json(key: string): unknown {
  try {
    return JSON.parse(window.localStorage.getItem(key) ?? "null") as unknown;
  } catch {
    return null;
  }
}

export function readDailyStreak(): DailyStreak {
  return parseDailyStreak(json(DAILY_STREAK_KEY));
}

/** Calcula sem gravar: histórico do espaço, dias marcados e gelo gasto até hoje. */
export function currentDailyStreakRecord(workspace: WorkspaceState, now: Date): DailyStreak {
  const zone = agendaTimeZone();
  const merged = mergeDailyStreaks(readDailyStreak(), {
    days: workspaceActivityDays(workspace, now, zone),
  });
  const legacy = mergeDailyStreaks(merged, { days: json(POMODORO_DAYS_KEY) });
  return settleDailyStreak(legacy, dayFormatter(zone)(now.getTime()));
}

export function saveDailyStreak(record: DailyStreak): void {
  const value = JSON.stringify(record);
  if (value === JSON.stringify(readDailyStreak())) return;
  try {
    writeSyncedStorage(DAILY_STREAK_KEY, value);
  } catch {
    /* Sem espaço no aparelho, o histórico do espaço reconstrói a sequência depois. */
  }
}

/** Ação sem data própria no espaço, como concluir uma tarefa: marca o dia de hoje. */
export function markStudyDay(now = new Date()): void {
  const today = dayFormatter(agendaTimeZone())(now.getTime());
  saveDailyStreak(mergeDailyStreaks(readDailyStreak(), { days: [today] }));
}
