/**
 * Sequência em dupla: até 5 duplas por pessoa, só entre quem se segue, com convite e aceite. A contagem não é
 * guardada: sai, a cada leitura, dos dias que cada um enviou. Um dia soma quando os dois estudaram; se alguém
 * usou um congelamento, o dia mantém a dupla sem somar; se faltar o dia de alguém, a contagem recomeça.
 */
export const FRIEND_STREAK_LIMIT = 5;
const PENDING_LIMIT = 10;
const KEPT_DAYS = 400;
const DAY = 86_400_000;

export type StreakPair = {
  state: "sent" | "received" | "active";
  at: number;
  since?: string;
  nudgedOn?: string;
};
export type StreakOwner = {
  friendStreaks?: Record<string, StreakPair>;
  /** Data local (AAAA-MM-DD) para 1 (estudou) ou 0 (congelada). */
  streakDays?: Record<string, number>;
};

/** Aceita só uma data real e próxima do relógio do servidor (os fusos cabem em dois dias). */
export function streakDate(value: unknown, now: number): string | undefined {
  if (typeof value !== "string" || !validDate(value)) return undefined;
  return Math.abs(Date.parse(value) - now) <= 2 * DAY ? value : undefined;
}
const validDate = (value: string) =>
  /^\d{4}-\d{2}-\d{2}$/.test(value) &&
  !Number.isNaN(Date.parse(value)) &&
  new Date(Date.parse(value)).toISOString().startsWith(value);
export const validDateList = (value: unknown): value is string[] =>
  Array.isArray(value) &&
  value.length <= 90 &&
  value.every((day) => typeof day === "string" && validDate(day));

const previous = (day: string) => new Date(Date.parse(day) - DAY).toISOString().slice(0, 10);

/** Só guarda dias de quem tem dupla ou convite: sem isso o servidor não precisa deles. */
export function syncDays(
  owner: StreakOwner,
  days: string[],
  frozen: string[],
  today: string,
): void {
  if (!Object.keys(owner.friendStreaks ?? {}).length) {
    delete owner.streakDays;
    return;
  }
  const next: Record<string, number> = { ...owner.streakDays };
  for (const day of frozen) if (day <= today) next[day] ??= 0;
  for (const day of days) if (day <= today) next[day] = 1;
  owner.streakDays = Object.fromEntries(
    Object.entries(next)
      .sort(([a], [b]) => b.localeCompare(a))
      .slice(0, KEPT_DAYS),
  );
}

export function sharedCount(
  mine: StreakOwner,
  theirs: StreakOwner,
  since: string,
  today: string,
): number {
  const a = mine.streakDays ?? {};
  const b = theirs.streakDays ?? {};
  // Hoje ainda pode ser cumprido: enquanto faltar alguém, a conta vai até ontem.
  let day = a[today] === undefined || b[today] === undefined ? previous(today) : today;
  let count = 0;
  while (day >= since && a[day] !== undefined && b[day] !== undefined) {
    if (a[day] === 1 && b[day] === 1) count++;
    day = previous(day);
  }
  return count;
}

const pairs = (owner: StreakOwner) => Object.values(owner.friendStreaks ?? {});
const set = (owner: StreakOwner, key: string, pair: StreakPair) => {
  owner.friendStreaks = { ...owner.friendStreaks, [key]: pair };
};

export function endStreak(
  mine: StreakOwner,
  theirs: StreakOwner | undefined,
  me: string,
  other: string,
) {
  for (const [owner, key] of [
    [mine, other],
    [theirs, me],
  ] as const) {
    if (!owner?.friendStreaks?.[key]) continue;
    const rest = { ...owner.friendStreaks };
    delete rest[key];
    owner.friendStreaks = rest;
    if (!Object.keys(rest).length) delete owner.streakDays;
  }
}

/** Devolve a mensagem do impedimento, ou nada quando a ação foi aplicada. */
export function actStreak(
  action: "streak-invite" | "streak-accept" | "streak-nudge",
  mine: StreakOwner,
  theirs: StreakOwner,
  me: string,
  other: string,
  today: string,
  now: number,
): string | undefined {
  const pair = mine.friendStreaks?.[other];
  if (action === "streak-invite") {
    if (pair) return undefined;
    if (pairs(mine).filter((item) => item.state !== "received").length >= FRIEND_STREAK_LIMIT)
      return "Você já tem 5 duplas ou convites. Encerre um para convidar outra pessoa.";
    if (pairs(theirs).length >= PENDING_LIMIT)
      return "Essa pessoa não pode receber convites agora.";
    set(mine, other, { state: "sent", at: now });
    set(theirs, me, { state: "received", at: now });
    return undefined;
  }
  if (action === "streak-accept") {
    if (pair?.state === "active") return undefined;
    if (pair?.state !== "received") return "Esse convite não está mais disponível.";
    const full = (owner: StreakOwner) =>
      pairs(owner).filter((item) => item.state === "active").length >= FRIEND_STREAK_LIMIT;
    if (full(mine) || full(theirs)) return "Limite de 5 duplas atingido.";
    set(mine, other, { state: "active", at: now, since: today });
    set(theirs, me, { state: "active", at: now, since: today });
    return undefined;
  }
  if (pair?.state !== "active") return "Vocês ainda não têm uma sequência em dupla.";
  if (theirs.streakDays?.[today] === 1) return "Essa pessoa já estudou hoje.";
  const received = theirs.friendStreaks?.[me];
  if (received) set(theirs, me, { ...received, nudgedOn: today });
  return undefined;
}
