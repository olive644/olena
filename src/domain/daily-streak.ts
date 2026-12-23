import { shiftDate } from "./agenda.js";
import type { WorkspaceState } from "./workspace.js";

/**
 * Sequência única da conta. Um dia do calendário da pessoa conta no máximo uma vez, e um dia
 * perdido pode ser coberto por um congelamento, como no Duolingo: o gelo é gasto sozinho,
 * segura a sequência e não soma um dia.
 */
export type DailyStreak = { days: string[]; frozen: string[] };

/** Saldo inicial. A loja de moedas, quando existir, soma os comprados a este valor. */
export const STREAK_FREEZES = 2;
export const DAILY_STREAK_KEY = "helena.daily-streak.v1";
const KEPT_DAYS = 3650;
const DAY = /^\d{4}-\d{2}-\d{2}$/;

function dayList(value: unknown): string[] {
  if (!Array.isArray(value)) return [];
  const valid = value.filter(
    (day): day is string =>
      typeof day === "string" &&
      DAY.test(day) &&
      Number.isFinite(Date.parse(`${day}T00:00:00Z`)) &&
      new Date(`${day}T00:00:00Z`).toISOString().slice(0, 10) === day,
  );
  return [...new Set(valid)].sort().slice(-KEPT_DAYS);
}

export function parseDailyStreak(value: unknown): DailyStreak {
  const item = value && typeof value === "object" ? (value as Record<string, unknown>) : {};
  const days = dayList(item["days"]);
  const active = new Set(days);
  return { days, frozen: dayList(item["frozen"]).filter((day) => !active.has(day)) };
}

/** União de dois aparelhos. Atividade vence o gelo, e o congelamento volta ao saldo. */
export function mergeDailyStreaks(...values: unknown[]): DailyStreak {
  const records = values.map(parseDailyStreak);
  return parseDailyStreak({
    days: records.flatMap((record) => record.days),
    frozen: records.flatMap((record) => record.frozen),
  });
}

export function freezesLeft(record: DailyStreak): number {
  return Math.max(0, STREAK_FREEZES - record.frozen.length);
}

/**
 * Gasta congelamentos nos dias perdidos entre o último dia coberto e ontem. Sem saldo para todos,
 * nenhum é gasto e a sequência termina.
 */
export function settleDailyStreak(record: DailyStreak, today: string): DailyStreak {
  const covered = new Set([...record.days, ...record.frozen]);
  const last = [...covered]
    .filter((day) => day < today)
    .sort()
    .at(-1);
  if (!last) return record;
  const missed: string[] = [];
  for (let day = shiftDate(last, 1); day < today; day = shiftDate(day, 1)) {
    missed.push(day);
    if (missed.length > freezesLeft(record)) return record;
  }
  return missed.length ? { ...record, frozen: [...record.frozen, ...missed].sort() } : record;
}

export function dailyStreakStatus(record: DailyStreak, today: string) {
  const active = new Set(record.days);
  const covered = new Set([...record.days, ...record.frozen]);
  let cursor = covered.has(today) ? today : shiftDate(today, -1);
  let count = 0;
  while (covered.has(cursor)) {
    if (active.has(cursor)) count++;
    cursor = shiftDate(cursor, -1);
  }
  return { count, activeToday: active.has(today), freezes: freezesLeft(record) };
}

export function dayFormatter(timeZone: string): (value: string | number) => string {
  const formatter = new Intl.DateTimeFormat("en-CA", {
    timeZone,
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  });
  return (value) => {
    const date = new Date(value);
    return Number.isFinite(date.getTime()) ? formatter.format(date) : "";
  };
}

/** Dias com avanço registrado no espaço: prática, foco, caderno, biblioteca, quiz e cartões. */
export function workspaceActivityDays(
  workspace: WorkspaceState,
  now: Date,
  timeZone: string,
): string[] {
  const day = dayFormatter(timeZone);
  const today = day(now.getTime());
  const instants = [
    ...(workspace.practiceActivities ?? [])
      .filter((item) => item.answers > 0)
      .map((item) => item.completedAt),
    ...workspace.focusSessions
      .filter((item) => item.durationMinutes > 0)
      .map((item) => item.completedAt),
    ...workspace.notes
      .filter((item) => item.content.trim() || item.assets.length)
      .map((item) => item.updatedAt),
    ...workspace.materials.map((item) => item.createdAt),
    ...workspace.quizAttempts.map((item) => item.completedAt),
  ];
  const reviewed = workspace.flashcards.flatMap((card) => card.lastReviewedOn ?? []);
  return dayList([...instants.map(day), ...reviewed]).filter((value) => value <= today);
}
