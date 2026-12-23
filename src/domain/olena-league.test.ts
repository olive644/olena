import { readFileSync } from "node:fs";
import { expect, it } from "vitest";
import {
  leagueEnd,
  leagueRoom,
  leagueWeek,
  OLENA_TIERS,
  recordLeagueXp,
  settleLeagues,
  startingTier,
  type League,
} from "./olena-league";

type Accounts = Record<string, { league?: League }>;
const now = Date.parse("2026-12-21T15:00:00Z");
const WEEK = 7 * 24 * 60 * 60 * 1000;
const all = () => true;
/** [count] pessoas na mesma liga; a pessoa p0 ganha mais XP e a última ganha menos. */
function room(count: number, base = 500): Accounts {
  const accounts: Accounts = {};
  for (let i = 0; i < count; i++) {
    accounts[`p${i}`] = {};
    recordLeagueXp(accounts, `p${i}`, base, now);
    recordLeagueXp(accounts, `p${i}`, base + (count - i) * 10, now + i);
  }
  return accounts;
}

it("os limiares são os mesmos do app", () => {
  const kotlin = readFileSync(
    "android/app/src/main/java/olenastudy/app/domain/chess/Ranks.kt",
    "utf8",
  );
  const list = kotlin.split("object OlenaXpTiers")[1]!.match(/listOf\(([\s\S]*?)\)/)![1]!;
  expect(list.match(/\d+/g)!.map(Number)).toEqual(OLENA_TIERS);
});

it("a semana vira segunda à meia-noite de Brasília", () => {
  const week = leagueWeek(now);
  expect(leagueWeek(Date.parse("2026-12-21T02:59:59Z"))).toBe(week - 1);
  expect(leagueWeek(Date.parse("2026-12-21T03:00:00Z"))).toBe(week);
  expect(new Date(leagueEnd(week)).toISOString()).toBe("2026-12-28T03:00:00.000Z");
});

it("a pessoa começa na liga da Olena que já tem", () => {
  expect([0, 100, 420, 10_000_000].map(startingTier)).toEqual([1, 1, 2, 28]);
});

it("só conta o XP ganho depois de entrar, e refazer XP apagado não rende", () => {
  const accounts: Accounts = { a: {} };
  recordLeagueXp(accounts, "a", 500, now);
  expect(accounts["a"]!.league!.xp).toBe(0);
  recordLeagueXp(accounts, "a", 560, now);
  recordLeagueXp(accounts, "a", 100, now);
  recordLeagueXp(accounts, "a", 570, now);
  expect(accounts["a"]!.league!.xp).toBe(70);
});

it("salas têm no máximo 10 pessoas e só juntam a mesma Olena", () => {
  const accounts = room(12);
  recordLeagueXp(((accounts["x"] = {}), accounts), "x", 5000, now);
  const { week } = accounts["p0"]!.league!;
  expect(leagueRoom(accounts, { week, tier: 2, room: 0 }, all)).toHaveLength(10);
  expect(leagueRoom(accounts, { week, tier: 2, room: 1 }, all)).toHaveLength(2);
  expect(accounts["x"]!.league).toMatchObject({ tier: 5, room: 0 });
});

it("no fim da semana os 3 primeiros sobem e os lugares 8, 9 e 10 descem, uma vez só", () => {
  const accounts = room(10);
  settleLeagues(accounts, now + 1000, all);
  expect(accounts["p0"]!.league!.tier).toBe(2);
  settleLeagues(accounts, now + 3 * WEEK, all);
  settleLeagues(accounts, now + 4 * WEEK, all);
  expect(Object.values(accounts).map((a) => a.league!.tier)).toEqual([
    3, 3, 3, 2, 2, 2, 2, 1, 1, 1,
  ]);
  expect(accounts["p9"]!.league!.last).toMatchObject({ tier: 2, rank: 10, move: "down" });
  recordLeagueXp(accounts, "p0", 700, now + 4 * WEEK);
  expect(accounts["p0"]!.league).toMatchObject({ tier: 3, xp: 100, open: true });
});

it("não sobe sem XP, não desce da primeira nem passa da última", () => {
  const idle: Accounts = { a: {} };
  recordLeagueXp(idle, "a", 500, now);
  settleLeagues(idle, now + WEEK, all);
  expect(idle["a"]!.league).toMatchObject({ tier: 2, last: { move: "stay" } });
  const first = room(10, 100);
  settleLeagues(first, now + WEEK, all);
  expect(first["p9"]!.league!.tier).toBe(1);
  const top = room(3, 10_000_000);
  settleLeagues(top, now + WEEK, all);
  expect(top["p0"]!.league!.tier).toBe(28);
});

it("no empate, quem chegou antes fica na frente, e quem saiu do público não ocupa lugar", () => {
  const accounts: Accounts = { b: {}, a: {}, c: {} };
  for (const id of ["b", "a", "c"]) recordLeagueXp(accounts, id, 500, now);
  recordLeagueXp(accounts, "b", 520, now + 1);
  recordLeagueXp(accounts, "a", 520, now + 2);
  recordLeagueXp(accounts, "c", 900, now + 3);
  const of = accounts["a"]!.league!;
  expect(leagueRoom(accounts, of, (id) => id !== "c").map((m) => m.id)).toEqual(["b", "a"]);
});
