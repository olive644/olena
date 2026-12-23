import { englishProgress } from "./language-progress.js";
import { dailyStreakStatus, dayFormatter, type DailyStreak } from "./daily-streak.js";
import type { PracticeActivity, WorkspaceState } from "./workspace.js";

/** A sequência é uma só. Matemática e Inglês só disputam qual destaque abre primeiro. */
export function practiceHeroPriority(
  workspace: WorkspaceState,
  record: DailyStreak,
  now: Date,
  timeZone: string,
) {
  const day = dayFormatter(timeZone);
  const today = day(now.getTime());
  const status = dailyStreakStatus(record, today);
  // Primeiro minuto do dia seguinte no fuso da pessoa, procurado dentro das próximas 24 horas.
  let low = 0,
    high = 1500;
  while (low < high) {
    const middle = Math.floor((low + high) / 2);
    if (day(now.getTime() + middle * 60000) === today) low = middle + 1;
    else high = middle;
  }
  const latest = (records: PracticeActivity[]) =>
    Math.max(
      0,
      ...records
        .map((item) => (item.answers > 0 ? Date.parse(item.completedAt) : NaN))
        .filter((at) => Number.isFinite(at) && at <= now.getTime()),
    );
  const math = latest(
    (workspace.practiceActivities ?? []).filter((item) =>
      /^(math|mathematics)(:|$)/.test(item.islandId),
    ),
  );
  const english = latest(englishProgress(workspace.practiceActivities).accepted);
  return {
    streak: status.count,
    minutesLeft: low,
    expiring: status.count > 0 && !status.activeToday && low <= 60,
    preferred: english > math ? ("english" as const) : ("math" as const),
  };
}
