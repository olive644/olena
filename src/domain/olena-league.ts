/**
 * As ligas das Olenas: cada etapa de Olena é um ranking semanal, em salas de até 10 pessoas. Os três primeiros sobem para a Olena
 * seguinte e os lugares 8, 9 e 10 descem para a anterior. Não há tarefa agendada: a semana vencida é fechada na primeira leitura ou
 * gravação depois dela, sempre com o mesmo resultado, porque o XP da semana para de mudar quando ela acaba.
 */

/** O XP total em que cada Olena começa. A mesma lista de OlenaXpTiers (android, Ranks.kt); um teste confere as duas. */
export const OLENA_TIERS = [
  100, 300, 700, 1500, 3000, 6000, 10000, 20000, 35000, 60000, 100000, 160000, 250000, 400000,
  650000, 1000000, 1300000, 1700000, 2200000, 2800000, 3500000, 4300000, 5200000, 6200000, 7200000,
  8200000, 9100000, 10000000,
];
export const LEAGUE_ROOM = 10;
export const LEAGUE_PROMOTE = 3;
export const LEAGUE_DEMOTE_FROM = 8;

export type LeagueMove = "up" | "down" | "stay";
export type League = {
  /** A Olena desta liga, de 1 a 28. */
  tier: number;
  week: number;
  room: number;
  /** XP ganho nesta semana. */
  xp: number;
  /** Maior XP total já visto: só o que passa dele conta, então apagar e refazer não rende de novo. */
  peak: number;
  /** Quando o XP da semana mudou pela última vez; no empate, quem chegou antes fica na frente. */
  at: number;
  /** Verdadeiro enquanto a semana não foi fechada. */
  open: boolean;
  last?: { week: number; tier: number; rank: number; move: LeagueMove };
};
type Member = { league?: League };

const DAY = 24 * 60 * 60 * 1000;
/** Segunda-feira, 5 de janeiro de 1970, à meia-noite de Brasília. */
const FIRST_MONDAY = 4 * DAY + 3 * 60 * 60 * 1000;
export const leagueWeek = (now: number) => Math.floor((now - FIRST_MONDAY) / (7 * DAY));
export const leagueEnd = (week: number) => FIRST_MONDAY + (week + 1) * 7 * DAY;

/** A liga em que uma conta entra pela primeira vez: a da Olena que ela já tem (quem ainda não tem começa na primeira). */
export const startingTier = (xp: number) =>
  Math.max(1, OLENA_TIERS.filter((goal) => xp >= goal).length);

export function leagueMove(tier: number, rank: number, xp: number): LeagueMove {
  if (rank <= LEAGUE_PROMOTE && xp > 0 && tier < OLENA_TIERS.length) return "up";
  if (rank >= LEAGUE_DEMOTE_FROM && tier > 1) return "down";
  return "stay";
}

/** Quem está na sala, do primeiro ao último. [visible] deixa de fora quem saiu do perfil público. */
export function leagueRoom<T extends Member>(
  accounts: Record<string, T>,
  of: Pick<League, "week" | "tier" | "room">,
  visible: (id: string) => boolean,
): { id: string; league: League }[] {
  return Object.entries(accounts)
    .flatMap(([id, { league }]) =>
      league?.open &&
      league.week === of.week &&
      league.tier === of.tier &&
      league.room === of.room &&
      visible(id)
        ? [{ id, league }]
        : [],
    )
    .sort(
      (a, b) => b.league.xp - a.league.xp || a.league.at - b.league.at || (a.id < b.id ? -1 : 1),
    );
}

/** Fecha as semanas vencidas: cada sala é classificada e cada pessoa sobe, desce ou fica. */
export function settleLeagues<T extends Member>(
  accounts: Record<string, T>,
  now: number,
  visible: (id: string) => boolean,
): void {
  const week = leagueWeek(now);
  const rooms = new Map<string, Pick<League, "week" | "tier" | "room">>();
  for (const { league } of Object.values(accounts))
    if (league?.open && league.week < week)
      rooms.set(`${league.week}:${league.tier}:${league.room}`, {
        week: league.week,
        tier: league.tier,
        room: league.room,
      });
  // As salas são lidas antes de qualquer mudança, para uma promoção não mexer na classificação de outra sala.
  const results = [...rooms.values()].map((room) => leagueRoom(accounts, room, visible));
  for (const members of results)
    members.forEach(({ league }, index) => {
      const rank = index + 1;
      const move = leagueMove(league.tier, rank, league.xp);
      league.last = { week: league.week, tier: league.tier, rank, move };
      league.tier += move === "up" ? 1 : move === "down" ? -1 : 0;
      league.open = false;
    });
  for (const { league } of Object.values(accounts))
    if (league?.open && league.week < week) league.open = false;
}

/** Registra o XP total [practice] da conta [id]: entra numa sala da semana, se ainda não entrou, e soma o que ganhou. */
export function recordLeagueXp<T extends Member>(
  accounts: Record<string, T>,
  id: string,
  practice: number,
  now: number,
): void {
  const account = accounts[id];
  if (!account) return;
  const week = leagueWeek(now);
  let league = account.league;
  if (!league?.open || league.week !== week) {
    const tier = league?.tier ?? startingTier(practice);
    const taken = new Map<number, number>();
    for (const [other, member] of Object.entries(accounts))
      if (
        other !== id &&
        member.league?.open &&
        member.league.week === week &&
        member.league.tier === tier
      )
        taken.set(member.league.room, (taken.get(member.league.room) ?? 0) + 1);
    let room = 0;
    while ((taken.get(room) ?? 0) >= LEAGUE_ROOM) room++;
    league = {
      tier,
      week,
      room,
      xp: 0,
      peak: league?.peak ?? practice,
      at: now,
      open: true,
      ...(league?.last ? { last: league.last } : {}),
    };
    account.league = league;
  }
  const gained = practice - league.peak;
  if (gained <= 0) return;
  league.xp += gained;
  league.peak = practice;
  league.at = now;
}
