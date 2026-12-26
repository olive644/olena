import { publicTags, type StoredTags } from "../domain/profile-tags.js";
import { createHash } from "node:crypto";
import { profileLevel } from "../domain/profile-study.js";
import { allowXp, type PublishedXp } from "../domain/xp-allowance.js";
import { decodeAchievements, SHARE_BODY_LIMIT } from "../domain/achievement-wire.js";
import { publicAvatar } from "../domain/avatar.js";
import { publicShowcase, validShowcase, type Showcase } from "../domain/profile-showcase.js";
import { PROFILE_AVATARS, profileAvatarSource } from "../domain/profile-avatars.js";
import { PROFILE_COVERS, profileCover } from "../domain/profile-covers.js";
import type { SocialFeed, SocialProfile } from "../domain/profile-social.js";
import type { HandleIdentity, HandleRegistry } from "./profile-handle-handler.js";
import type { StudyActivity } from "./study-activity-summary.js";
import {
  validSocialProfileDetails,
  publicProfileDetails,
  type SocialProfileDetails,
} from "../domain/social-profile-details.js";
import {
  LEAGUE_DEMOTE_FROM,
  LEAGUE_PROMOTE,
  leagueEnd,
  leagueRoom,
  OLENA_TIERS,
  recordLeagueXp,
  settleLeagues,
  type League,
} from "../domain/olena-league.js";
import { recognizeSocialLink } from "../domain/profile-identity.js";
import {
  isAchievementId,
  validAchievementIds,
  validAchievementDates,
  validAchievementFavorites,
} from "../domain/math-achievements.js";
import { isPublicCardId, validCardDates, validCardFavorites } from "../domain/arcana-profile.js";
import { achievementActivities } from "./reward-activity-summary.js";
import {
  actStreak,
  endStreak,
  FRIEND_STREAK_LIMIT,
  sharedCount,
  streakDate,
  syncDays,
  validDateList,
  type StreakOwner,
} from "./friend-streak.js";

const STREAK_ACTIONS = ["streak-invite", "streak-accept", "streak-end", "streak-nudge"];

type Account = StreakOwner & {
  cards?: Record<string, true>;
  cardDates?: Record<string, string>;
  cardFavorites?: Record<string, number>;
  cardsUpdatedAt?: number;
  cardFavoritesUpdatedAt?: number;
  blocked?: Record<string, number>;
  achievements?: Record<string, true>;
  achievementDates?: Record<string, string>;
  achievementFavorites?: Record<string, number>;
  achievementFavoritesUpdatedAt?: number;
  achievementsUpdatedAt?: number;
  /** `avatar` é o personagem montado por peças, no texto "av1" (ver avatar.ts). */
  display?: { name: string; photoUrl: string; cover?: string; avatar?: string };
  /** O que o balão do perfil mostra a quem visita: fogo e elo do xadrez (ver profile-showcase.ts). */
  showcase?: Showcase;
  details?: SocialProfileDetails;
  /** XP publicado pela própria conta (todas as práticas e só xadrez), usado nos rankings globais. */
  xp?: PublishedXp;
  /** A liga semanal da Olena desta conta (ver olena-league.ts). */
  league?: League;
  following: Record<string, number>;
  notices: Record<
    string,
    {
      at: number;
      read: boolean;
      actor?: string;
      kind?: "activity" | "like";
      owner?: string;
      activity?: StudyActivity;
    }
  >;
  /** Tags dadas pela equipe no Discord (ver profile-tag-desk.ts). O app nunca as envia. */
  tags?: StoredTags;
  /** Data da última conquista já avisada no Discord, para um segundo aparelho não repetir o aviso. */
  achievementsTold?: number;
  activitySince?: number;
  activitySharing?: boolean;
  activities?: Record<string, StudyActivity & { likes: Record<string, number> }>;
};
export type EarnedAchievements = {
  person: { name: string; handle: string; avatar?: string };
  ids: string[];
  total: number;
};
export type SocialState = { accounts: Record<string, Account> };
export type SocialStore = {
  read(): Promise<{ value: SocialState; version: string }>;
  write(value: SocialState, version: string): Promise<boolean>;
};
const MAX_XP = 10_000_000;
export const LEADERBOARD_SIZE = 10;
function validXp(value: unknown): value is { practice: number; chess: number } {
  if (!value || typeof value !== "object" || Array.isArray(value)) return false;
  const item = value as Record<string, unknown>;
  const practice = item["practice"];
  const chess = item["chess"];
  return (
    Object.keys(item).length === 2 &&
    typeof practice === "number" &&
    typeof chess === "number" &&
    Number.isSafeInteger(practice) &&
    Number.isSafeInteger(chess) &&
    practice >= 0 &&
    chess >= 0 &&
    practice <= MAX_XP &&
    chess <= practice
  );
}
const keyFor = (uid: string) => createHash("sha256").update(uid).digest("hex");
const empty = (): Account => ({ following: {}, notices: {} });
const RETENTION = 48 * 60 * 60 * 1000;

/**
 * O nível público acompanha o XP publicado. Os detalhes só eram enviados pelo site, então o nível de quem
 * usa o app ficava parado no último acesso ao site.
 */
function currentDetails(saved: unknown, practice: number): SocialProfileDetails | undefined {
  const details = publicProfileDetails(saved);
  const level = profileLevel(practice).level;
  if (details) return { ...details, level: Math.max(details.level, level) };
  return practice > 0
    ? { level, streaks: { pomodoro: 0, timer: 0, islands: 0 }, socialLinks: [] }
    : undefined;
}

export function createProfileSocialHandler(options: {
  store: SocialStore;
  handles(): Promise<HandleRegistry>;
  identify(request: Request): Promise<HandleIdentity | undefined>;
  allowedOrigins: string[];
  consume(uid: string): Promise<boolean>;
  now?: () => number;
  /** A conta abriu ou publicou o perfil. `profile` é nulo quando ele não é público. */
  seen?(
    identity: HandleIdentity,
    seen: {
      handle: string;
      name?: string;
      profile: { avatar?: string; stats: { streak: number; elo: number; xp: number } } | null;
    },
  ): void;
  /** Conquistas novas de quem tem perfil público e mostra as atividades. */
  earned?(uid: string, earned: EarnedAchievements): void;
  completedActivities?(uid: string): Promise<StudyActivity[]>;
}) {
  return async (request: Request): Promise<Response> => {
    const reply = (status: number, body: unknown) =>
      new Response(JSON.stringify(body), {
        status,
        headers: { "Content-Type": "application/json", "Cache-Control": "no-store" },
      });
    if (!["GET", "POST", "DELETE"].includes(request.method))
      return reply(405, { error: "Método não permitido." });
    const origin =
      request.headers.get("origin") ||
      (request.method === "GET" && request.headers.get("sec-fetch-site") === "same-origin"
        ? new URL(request.url).origin
        : null);
    if (!origin || !options.allowedOrigins.includes(origin))
      return reply(403, { error: "Origem não autorizada." });
    try {
      const identity = await options.identify(request);
      if (!identity || identity.anonymous)
        return reply(401, { error: "Entre na conta para encontrar pessoas." });
      if (!(await options.consume(identity.uid)))
        return reply(429, { error: "Aguarde um pouco antes de tentar novamente." });
      const key = keyFor(identity.uid);
      const handles = await options.handles();
      const username = handles[key]?.username;
      if (!username && request.method !== "DELETE")
        return reply(409, { error: "Defina seu Nome de usuário no perfil para usar amigos." });
      const live = (id: string) => !!handles[id]?.username;
      const now = options.now?.() ?? Date.now();
      let body: Record<string, unknown> = {};
      if (request.method === "POST") {
        if (!request.headers.get("content-type")?.startsWith("application/json"))
          return reply(415, { error: "Envie JSON." });
        const raw = await request.text();
        if (new TextEncoder().encode(raw).length > SHARE_BODY_LIMIT)
          return reply(413, { error: "Requisição muito longa." });
        try {
          const parsed: unknown = JSON.parse(raw);
          if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) throw new Error();
          body = parsed as Record<string, unknown>;
        } catch {
          return reply(400, { error: "JSON inválido." });
        }
        const fields =
          body["action"] === "activity-privacy"
            ? ["action", "enabled"]
            : body["action"] === "publish-activities"
              ? ["action"]
              : body["action"] === "like-activity"
                ? ["action", "username", "activityId", "liked"]
                : body["action"] === "share"
                  ? [
                      "action",
                      "enabled",
                      "name",
                      "photoUrl",
                      "cover",
                      "expectedUsername",
                      "details",
                      "achievements",
                      "achievementDates",
                      "achievementWire",
                      "achievementFavorites",
                      "cards",
                      "cardDates",
                      "cardFavorites",
                      "xp",
                      "avatar",
                      "showcase",
                    ]
                  : body["action"] === "read"
                    ? ["action"]
                    : body["action"] === "streak-sync"
                      ? ["action", "days", "frozen", "today"]
                      : STREAK_ACTIONS.includes(String(body["action"]))
                        ? ["action", "username", "today"]
                        : ["action", "username"];
        if (Object.keys(body).some((field) => !fields.includes(field)))
          return reply(400, { error: "Campos não permitidos." });
        if (body["achievementWire"] !== undefined) {
          const decoded = decodeAchievements(body["achievementWire"]);
          if (
            !decoded ||
            body["achievements"] !== undefined ||
            body["achievementDates"] !== undefined
          )
            return reply(400, { error: "Conquistas inválidas." });
          body["achievements"] = decoded.ids;
          body["achievementDates"] = decoded.dates;
        }
        if (
          ![
            "share",
            "block",
            "unblock",
            "read",
            "follow",
            "unfollow",
            "remove-follower",
            "activity-privacy",
            "publish-activities",
            "like-activity",
            "streak-sync",
            ...STREAK_ACTIONS,
          ].includes(String(body["action"]))
        )
          return reply(400, { error: "Ação inválida." });
        if (
          String(body["action"]).startsWith("streak-") &&
          (!streakDate(body["today"], now) ||
            (body["action"] === "streak-sync" &&
              (!validDateList(body["days"]) || !validDateList(body["frozen"]))))
        )
          return reply(400, { error: "Sequência inválida." });
        if (body["action"] === "activity-privacy" && typeof body["enabled"] !== "boolean")
          return reply(400, { error: "Preferência inválida." });
        if (
          body["action"] === "like-activity" &&
          (typeof body["liked"] !== "boolean" ||
            typeof body["activityId"] !== "string" ||
            !/^[a-f0-9]{32}$/.test(body["activityId"]))
        )
          return reply(400, { error: "Atividade inválida." });
        if (
          body["action"] === "share" &&
          (typeof body["enabled"] !== "boolean" ||
            (body["enabled"] &&
              (typeof body["name"] !== "string" ||
                !body["name"].trim() ||
                body["name"].length > 80 ||
                !PROFILE_AVATARS.some((avatar) => avatar.photoUrl === body["photoUrl"]))))
        )
          return reply(400, { error: "Nome ou personagem inválido." });
        if (
          body["cover"] !== undefined &&
          !PROFILE_COVERS.some((item) => item.id === body["cover"])
        )
          return reply(400, { error: "Capa inválida." });
        if (body["avatar"] !== undefined && !publicAvatar(body["avatar"]))
          return reply(400, { error: "Personagem inválido." });
        if (body["showcase"] !== undefined && !validShowcase(body["showcase"], now))
          return reply(400, { error: "Resumo do perfil inválido." });
        if (body["expectedUsername"] !== undefined && body["expectedUsername"] !== username)
          return reply(409, { error: "A conta mudou. Abra seu perfil novamente." });
        if (body["details"] !== undefined && !validSocialProfileDetails(body["details"]))
          return reply(400, { error: "Dados públicos do perfil inválidos." });
        if (body["xp"] !== undefined && !validXp(body["xp"]))
          return reply(400, { error: "XP inválido." });
        if (body["achievements"] !== undefined && !validAchievementIds(body["achievements"]))
          return reply(400, { error: "Conquistas inválidas." });
        if (
          body["achievementFavorites"] !== undefined &&
          !validAchievementFavorites(body["achievementFavorites"])
        )
          return reply(400, { error: "Conquistas inválidas." });
        if (
          body["achievementDates"] !== undefined &&
          !validAchievementDates(body["achievementDates"])
        )
          return reply(400, { error: "Conquistas inválidas." });
        if (
          (body["cards"] !== undefined && !validCardFavorites(body["cards"])) ||
          (body["cardFavorites"] !== undefined && !validCardFavorites(body["cardFavorites"])) ||
          (body["cardDates"] !== undefined &&
            (!validCardDates(body["cardDates"]) || Object.keys(body["cardDates"]).length > 3))
        )
          return reply(400, { error: "Cartas inválidas." });
      }
      const params = new URL(request.url).searchParams;
      const board = params.get("leaderboard");
      if (request.method === "GET" && board !== null) {
        if (board !== "practice" && board !== "chess")
          return reply(400, { error: "Ranking inválido." });
        const accounts = (await options.store.read()).value.accounts ?? {};
        const mine = accounts[key];
        // Só entram contas que escolheram aparecer (perfil público) e têm nome de usuário; bloqueios nos dois sentidos escondem a pessoa.
        const ranked = Object.entries(accounts)
          .filter(
            ([id, account]) =>
              account.display &&
              account.xp &&
              account.xp[board] > 0 &&
              live(id) &&
              !account.blocked?.[key] &&
              !mine?.blocked?.[id],
          )
          .map(([id, account]) => ({
            id,
            username: handles[id]!.username,
            name: account.display!.name,
            photoUrl: account.display!.photoUrl,
            ...(account.display!.cover ? { cover: account.display!.cover } : {}),
            ...(account.display!.avatar ? { avatar: account.display!.avatar } : {}),
            xp: account.xp![board],
          }))
          .sort((a, b) => b.xp - a.xp || a.username.localeCompare(b.username));
        const position = ranked.findIndex((item) => item.id === key);
        return reply(200, {
          leaderboard: {
            board,
            entries: ranked.slice(0, LEADERBOARD_SIZE).map((item, index) => ({
              rank: index + 1,
              username: item.username,
              name: item.name,
              photoUrl: item.photoUrl,
              ...(item.cover ? { cover: item.cover } : {}),
              ...(item.avatar ? { avatar: item.avatar } : {}),
              xp: item.xp,
            })),
            mine: position >= 0 ? { rank: position + 1, xp: ranked[position]!.xp } : null,
          },
        });
      }
      if (request.method === "GET" && params.get("league") === "1") {
        const accounts = (await options.store.read()).value.accounts ?? {};
        const visible = (id: string) => !!accounts[id]?.display && live(id);
        // Fecha a semana só nesta cópia; a próxima gravação de XP guarda o mesmo resultado.
        settleLeagues(accounts, now, visible);
        const self = accounts[key];
        const league = self?.league;
        // Cada pessoa só recebe a própria sala: não há parâmetro para pedir outra Olena.
        if (!league || !visible(key)) return reply(200, { league: null });
        const members = league.open ? leagueRoom(accounts, league, visible) : [];
        const position = members.findIndex(({ id }) => id === key);
        return reply(200, {
          league: {
            tier: league.tier,
            endsAt: leagueEnd(league.week),
            promoteTo: league.tier < OLENA_TIERS.length ? LEAGUE_PROMOTE : 0,
            demoteFrom: league.tier > 1 ? LEAGUE_DEMOTE_FROM : 0,
            // Bloqueios nos dois sentidos escondem a pessoa, sem mudar o lugar de ninguém.
            entries: members.flatMap(({ id, league: theirs }, index) =>
              accounts[id]!.blocked?.[key] || self.blocked?.[id]
                ? []
                : [
                    {
                      rank: index + 1,
                      username: handles[id]!.username,
                      name: accounts[id]!.display!.name,
                      photoUrl: accounts[id]!.display!.photoUrl,
                      ...(accounts[id]!.display!.avatar
                        ? { avatar: accounts[id]!.display!.avatar }
                        : {}),
                      xp: theirs.xp,
                    },
                  ],
            ),
            mine: position >= 0 ? { rank: position + 1, xp: league.xp } : null,
            last: league.last ?? null,
          },
        });
      }
      // Cliente novo avisa que entende os eventos card/achievement; os antigos nunca os recebem.
      const rewards = params.get("rewards") === "1";
      const visible = (activity?: { kind: string }) =>
        !activity || rewards || (activity.kind !== "card" && activity.kind !== "achievement");
      // A sequência em dupla só vai para o cliente que a pede, com a data local dele.
      const streakToday =
        params.get("streaks") === "1"
          ? streakDate(body["today"] ?? params.get("today"), now)
          : undefined;
      const query = params.get("search");
      const list = params.get("list");
      const offset = Number(params.get("offset") ?? 0);
      if (
        (list !== null && !["followers", "following"].includes(list)) ||
        !Number.isSafeInteger(offset) ||
        offset < 0 ||
        offset > 1000
      )
        return reply(400, { error: "Lista inválida." });
      const targetName = request.method === "GET" ? params.get("username") : body["username"];
      if (query !== null && !/^[\p{L}\p{M}\p{N} ._'-]{2,80}$/u.test(query))
        return reply(400, { error: "Busque com pelo menos duas letras do nome ou @." });
      let target: string | undefined;
      if (targetName !== undefined && targetName !== null) {
        if (typeof targetName !== "string" || !/^[a-z0-9._]{1,30}$/.test(targetName))
          return reply(400, { error: "Nome de usuário inválido." });
        target = Object.keys(handles).find((id) => handles[id]?.username === targetName);
        if (!target) return reply(404, { error: "Perfil não encontrado." });
      }
      if (
        ["follow", "unfollow", "remove-follower", "block", "unblock", ...STREAK_ACTIONS].includes(
          String(body["action"]),
        ) &&
        (!target || target === key)
      )
        return reply(400, { error: "Escolha outra pessoa para seguir." });
      let completed: StudyActivity[] | undefined;
      let earned: string[] = [];
      for (let attempt = 0; attempt < 8; attempt++) {
        const snapshot = await options.store.read();
        const state: SocialState = {
          accounts: Object.fromEntries(
            Object.entries(snapshot.value.accounts ?? {}).map(([id, account]) => [
              id,
              {
                ...account,
                blocked: { ...account.blocked },
                following: { ...account.following },
                ...(account.friendStreaks ? { friendStreaks: { ...account.friendStreaks } } : {}),
                notices: { ...account.notices },
                activities: Object.fromEntries(
                  Object.entries(account.activities ?? {}).map(([id, activity]) => [
                    id,
                    { ...activity, likes: { ...activity.likes } },
                  ]),
                ),
              },
            ]),
          ),
        };
        if (request.method === "POST") {
          const latest = await options.handles();
          if (
            latest[key]?.username !== username ||
            (target && latest[target]?.username !== targetName)
          )
            return reply(409, { error: "O perfil mudou. Busque novamente antes de seguir." });
        }
        const self = state.accounts[key] ?? empty();
        const blocked = (id: string) =>
          self.blocked?.[id] !== undefined || state.accounts[id]?.blocked?.[key] !== undefined;
        if (target && state.accounts[target]?.blocked?.[key] !== undefined)
          return reply(404, { error: "Perfil indisponível." });
        if (
          target &&
          blocked(target) &&
          ["follow", "like-activity"].includes(String(body["action"]))
        )
          return reply(403, { error: "Desbloqueie esta pessoa antes de interagir." });
        const profile = (id: string): SocialProfile => {
          const account = state.accounts[id] ?? empty();
          const details =
            !blocked(id) && account.display
              ? currentDetails(account.details, account.xp?.practice ?? 0)
              : undefined;
          // Redes sociais saíram do perfil: o que já está salvo não é apagado, só deixa de ser publicado.
          // A lista vazia mantém o formato que versões anteriores do app e do site esperam.
          return {
            username: handles[id]?.username ?? "",
            name: (account.display?.name ?? handles[id]?.username ?? "").slice(0, 80),
            photoUrl: profileAvatarSource(account.display?.photoUrl),
            followers: Object.entries(state.accounts).filter(
              ([other, value]) => live(other) && value.following[id] !== undefined,
            ).length,
            following: Object.keys(account.following).filter(live).length,
            followsYou: account.following[key] !== undefined,
            followed: self.following[id] !== undefined,
            // Quem ainda não publicou nada lê o próprio perfil como público: é o sinal para o app enviar
            // nome e personagem. Para as outras pessoas vale só o que foi publicado de verdade.
            shared: !!account.display || id === key,
            cover: profileCover(account.display?.cover),
            ...(account.display?.avatar ? { avatar: account.display.avatar } : {}),
            ...(!blocked(id) && account.display
              ? { showcase: publicShowcase(account.showcase, account.xp?.practice ?? 0, now) }
              : {}),
            ...(!blocked(id) && account.tags
              ? { tags: publicTags(account.tags).map(({ text, color }) => ({ text, color })) }
              : {}),
            blocked: self.blocked?.[id] !== undefined,
            ...(!blocked(id) && account.display && account.achievementsUpdatedAt !== undefined
              ? {
                  achievements: Object.keys(account.achievements ?? {}).filter(isAchievementId),
                  ...(account.achievementFavoritesUpdatedAt !== undefined
                    ? {
                        achievementFavorites: Object.entries(account.achievementFavorites ?? {})
                          .filter(
                            ([id, rank]) =>
                              isAchievementId(id) &&
                              account.achievements?.[id] &&
                              Number.isInteger(rank) &&
                              rank > 0 &&
                              rank <= 3,
                          )
                          .sort((a, b) => a[1] - b[1])
                          .slice(0, 3)
                          .map(([id]) => id),
                      }
                    : {}),
                  ...(validAchievementDates(account.achievementDates)
                    ? {
                        achievementDates: Object.fromEntries(
                          Object.entries(account.achievementDates).filter(
                            ([id]) => account.achievements?.[id],
                          ),
                        ),
                      }
                    : {}),
                }
              : {}),
            // Visitante recebe só os destaques (até 3 obtidos). O inventário fica privado.
            ...(!blocked(id) &&
            account.display &&
            account.cardsUpdatedAt !== undefined &&
            account.cardFavoritesUpdatedAt !== undefined
              ? (() => {
                  const favorites = Object.entries(account.cardFavorites ?? {})
                    .filter(
                      ([card, rank]) =>
                        isPublicCardId(card) &&
                        account.cards?.[card] &&
                        Number.isInteger(rank) &&
                        rank > 0 &&
                        rank <= 3,
                    )
                    .sort((a, b) => a[1] - b[1])
                    .slice(0, 3)
                    .map(([card]) => card);
                  return {
                    cards: favorites,
                    cardFavorites: favorites,
                    ...(validCardDates(account.cardDates)
                      ? {
                          cardDates: Object.fromEntries(
                            Object.entries(account.cardDates).filter(([card]) =>
                              favorites.includes(card),
                            ),
                          ),
                        }
                      : {}),
                  };
                })()
              : {}),
            ...(details ? { details: { ...details, socialLinks: [] } } : {}),
          };
        };
        const friendStreaks = (today: string) => {
          const pairs = Object.entries(self.friendStreaks ?? {}).filter(
            ([id]) => live(id) && !blocked(id),
          );
          return {
            limit: FRIEND_STREAK_LIMIT,
            pairs: pairs.map(([id, pair]) => {
              const other = state.accounts[id] ?? empty();
              const active = pair.state === "active";
              return {
                person: profile(id),
                status: pair.state,
                count: active ? sharedCount(self, other, pair.since ?? today, today) : 0,
                meToday: active && self.streakDays?.[today] === 1,
                friendToday: active && other.streakDays?.[today] === 1,
                nudgedMe: active && pair.nudgedOn === today,
                nudged: active && other.friendStreaks?.[key]?.nudgedOn === today,
              };
            }),
            // Quem pode ser convidado: segue e é seguido, ainda sem dupla nem convite.
            candidates: Object.keys(self.following)
              .filter(
                (id) =>
                  live(id) &&
                  !blocked(id) &&
                  !self.friendStreaks?.[id] &&
                  state.accounts[id]?.following[key] !== undefined,
              )
              .slice(0, 20)
              .map(profile),
          };
        };
        const feed = (): SocialFeed => ({
          self: profile(key),
          activitySharing: self.activitySharing !== false,
          activities: Object.entries(state.accounts)
            .filter(
              ([id, account]) =>
                live(id) &&
                !blocked(id) &&
                account.activitySince !== undefined &&
                (id === key || self.following[id] !== undefined || id === target),
            )
            .flatMap(([id, account]) =>
              Object.values(account.activities ?? {})
                .filter(
                  (activity) =>
                    visible(activity) &&
                    activity.at >= account.activitySince! &&
                    now - activity.at < RETENTION,
                )
                .map((activity) => ({
                  id: activity.id,
                  kind: activity.kind,
                  value: activity.value,
                  at: activity.at,
                  ...(activity.ref ? { ref: activity.ref } : {}),
                  ...(activity.course ? { course: activity.course } : {}),
                  ...(activity.level !== undefined ? { level: activity.level } : {}),
                  person: profile(id),
                  liked: activity.likes[key] !== undefined,
                  likes: Object.keys(activity.likes)
                    .filter((id) => live(id) && !blocked(id))
                    .map((actor) => ({
                      username: profile(actor).username,
                      name: profile(actor).name,
                    })),
                })),
            )
            .sort((a, b) => b.at - a.at)
            .slice(0, 40),
          notifications: Object.entries(self.notices)
            .filter(
              ([id, notice]) =>
                live(notice.actor ?? id) &&
                !blocked(notice.actor ?? id) &&
                (!notice.owner || !blocked(notice.owner)) &&
                visible(notice.activity) &&
                (!notice.owner || state.accounts[notice.owner]?.activitySince !== undefined) &&
                now - notice.at >= 0 &&
                now - notice.at < RETENTION,
            )
            .sort(([, a], [, b]) => b.at - a.at)
            .slice(0, 50)
            .map(([id, notice]) => ({
              person: profile(notice.actor ?? id),
              at: notice.at,
              read: notice.read,
              ...(notice.kind ? { kind: notice.kind, activity: notice.activity } : {}),
            })),
          ...(query !== null
            ? {
                results: Object.keys(handles)
                  .filter(
                    (id) =>
                      id !== key &&
                      state.accounts[id]?.blocked?.[key] === undefined &&
                      (handles[id]!.username.startsWith(query) ||
                        state.accounts[id]?.display?.name
                          .toLocaleLowerCase("pt-BR")
                          .includes(query.toLocaleLowerCase("pt-BR"))),
                  )
                  .slice(0, 10)
                  .map(profile),
              }
            : {}),
          suggestions: Object.keys(handles)
            .filter((id) => id !== key && !blocked(id) && self.following[id] === undefined)
            .map((id) => ({
              ...profile(id),
              mutualCount: Object.keys(self.following).filter(
                (other) => live(other) && state.accounts[other]?.following[id] !== undefined,
              ).length,
            }))
            .filter((item) => item.mutualCount > 0)
            .sort((a, b) => b.mutualCount - a.mutualCount)
            .slice(0, 10),
          ...(target ? { profile: profile(target) } : {}),
          ...(streakToday ? { friendStreaks: friendStreaks(streakToday) } : {}),
          ...(list === "followers" || list === "following"
            ? (() => {
                const owner = target ?? key;
                const ids = Object.keys(handles)
                  .filter(
                    (id) =>
                      id !== owner &&
                      !blocked(id) &&
                      (list === "followers"
                        ? state.accounts[id]?.following[owner] !== undefined
                        : state.accounts[owner]?.following[id] !== undefined),
                  )
                  .sort((a, b) => handles[a]!.username.localeCompare(handles[b]!.username));
                return {
                  connections: {
                    kind: list,
                    owner: handles[owner]!.username,
                    people: ids.slice(offset, offset + 50).map(profile),
                    ...(offset + 50 < ids.length ? { next: offset + 50 } : {}),
                  },
                };
              })()
            : {}),
        });
        const noticed = () => {
          const { display, showcase, xp } = self;
          options.seen?.(identity, {
            handle: username ?? "",
            ...(display ? { name: display.name } : {}),
            profile: display
              ? {
                  ...(display.avatar ? { avatar: display.avatar } : {}),
                  stats: publicShowcase(showcase, xp?.practice ?? 0, now),
                }
              : null,
          });
        };
        if (request.method === "GET") {
          noticed();
          return reply(200, feed());
        }
        if (request.method === "DELETE") {
          delete state.accounts[key];
          for (const account of Object.values(state.accounts)) {
            delete account.following[key];
            if (account.blocked) delete account.blocked[key];
            if (account.friendStreaks?.[key]) endStreak(account, undefined, "", key);
            delete account.notices[key];
            for (const [id, notice] of Object.entries(account.notices))
              if (notice.actor === key || notice.owner === key) delete account.notices[id];
            for (const activity of Object.values(account.activities ?? {}))
              delete activity.likes[key];
          }
        } else {
          if (!state.accounts[key] && Object.keys(state.accounts).length >= 1000)
            return reply(503, { error: "Novas conexões estão temporariamente indisponíveis." });
          state.accounts[key] = self;
          self.following = Object.fromEntries(
            Object.entries(self.following).filter(([id]) => live(id)),
          );
          self.notices = Object.fromEntries(
            Object.entries(self.notices).filter(
              ([id, value]) => live(value.actor ?? id) && now - value.at < RETENTION,
            ),
          );
          if (body["action"] === "activity-privacy") {
            self.activitySharing = body["enabled"] === true;
            if (body["enabled"] === true) self.activitySince ??= now;
            else {
              delete self.activitySince;
              delete self.activities;
              for (const account of Object.values(state.accounts))
                for (const [id, notice] of Object.entries(account.notices))
                  if (notice.owner === key) delete account.notices[id];
            }
          } else if (body["action"] === "publish-activities") {
            if (self.activitySharing !== false) {
              self.activitySince ??= now;
              completed ??= (await options.completedActivities?.(identity.uid)) ?? [];
              self.activities ??= {};
              // Conquistas vêm do que a própria conta já publicou, sem leitura extra.
              const events = [
                ...completed,
                ...achievementActivities(self.achievements, self.achievementDates, now),
              ]
                .sort((a, b) => b.at - a.at)
                .slice(0, 12);
              for (const activity of events) {
                if (activity.at < self.activitySince) continue;
                const previous = self.activities[activity.id];
                if (previous && previous.value === activity.value) continue;
                self.activities[activity.id] = { ...activity, likes: previous?.likes ?? {} };
                for (const [id, account] of Object.entries(state.accounts)) {
                  if (id !== key && account.following[key] !== undefined) {
                    const noticeKey = `activity:${key}:${activity.id}`;
                    const existing = account.notices[noticeKey];
                    account.notices[noticeKey] = {
                      actor: key,
                      owner: key,
                      kind: "activity",
                      activity,
                      at: existing?.at ?? now,
                      read: existing?.read ?? false,
                    };
                  }
                }
              }
              self.activities = Object.fromEntries(
                Object.entries(self.activities)
                  .filter(([, activity]) => now - activity.at < RETENTION)
                  .sort(([, a], [, b]) => b.at - a.at)
                  .slice(0, 12),
              );
            }
          } else if (body["action"] === "like-activity") {
            const owner = target && state.accounts[target];
            const activity =
              owner && owner.activitySince !== undefined
                ? owner.activities?.[String(body["activityId"])]
                : undefined;
            if (!target || !owner || !activity || now - activity.at >= RETENTION || target === key)
              return reply(404, { error: "Atividade indisponível." });
            const noticeId = `like:${key}:${activity.id}`;
            if (body["liked"] === true) {
              if (activity.likes[key] === undefined) {
                if (Object.keys(activity.likes).length >= 200)
                  return reply(409, { error: "Limite de curtidas atingido." });
                activity.likes[key] = now;
                owner.notices[noticeId] = {
                  actor: key,
                  owner: target,
                  kind: "like",
                  activity: {
                    id: activity.id,
                    kind: activity.kind,
                    value: activity.value,
                    at: activity.at,
                    ...(activity.ref ? { ref: activity.ref } : {}),
                    ...(activity.course ? { course: activity.course } : {}),
                    ...(activity.level !== undefined ? { level: activity.level } : {}),
                  },
                  at: now,
                  read: false,
                };
              }
            } else {
              delete activity.likes[key];
              delete owner.notices[noticeId];
            }
          } else if (body["action"] === "share") {
            const before = self.achievements ?? {};
            if (body["achievements"] !== undefined) {
              self.achievements = Object.fromEntries(
                (body["achievements"] as string[]).map((id) => [id, true as const]),
              );
              self.achievementsUpdatedAt = now;
              if (validAchievementDates(body["achievementDates"]))
                self.achievementDates = Object.fromEntries(
                  Object.entries(body["achievementDates"]).filter(
                    ([id]) => self.achievements?.[id],
                  ),
                );
            }
            earned = [];
            if (body["achievements"] !== undefined && body["enabled"]) {
              // Só o que tem data recente e ainda não foi avisado: abrir o perfil hoje não anuncia o passado.
              const since = Math.max(now - RETENTION, self.achievementsTold ?? 0);
              const fresh = Object.entries(self.achievementDates ?? {}).filter(([id, date]) => {
                const at = Date.parse(date);
                return self.achievements?.[id] && !before[id] && at > since && at <= now + 300_000;
              });
              if (fresh.length) {
                self.achievementsTold = Math.max(...fresh.map(([, date]) => Date.parse(date)));
                if (self.activitySharing !== false) earned = fresh.map(([id]) => id);
              }
            }
            if (validAchievementFavorites(body["achievementFavorites"])) {
              self.achievementFavorites = Object.fromEntries(
                body["achievementFavorites"]
                  .filter((id) => self.achievements?.[id])
                  .map((id, index) => [id, index + 1]),
              );
              self.achievementFavoritesUpdatedAt = now;
            }
            if (body["cards"] !== undefined && validCardFavorites(body["cards"])) {
              self.cards = Object.fromEntries(body["cards"].map((id) => [id, true as const]));
              self.cardsUpdatedAt = now;
              if (validCardDates(body["cardDates"]))
                self.cardDates = Object.fromEntries(
                  Object.entries(body["cardDates"]).filter(([id]) => self.cards?.[id]),
                );
            }
            if (validCardFavorites(body["cardFavorites"])) {
              self.cardFavorites = Object.fromEntries(
                body["cardFavorites"]
                  .filter((id) => self.cards?.[id])
                  .map((id, index) => [id, index + 1]),
              );
              self.cardFavoritesUpdatedAt = now;
            }
            if (validSocialProfileDetails(body["details"])) {
              const details = body["details"];
              self.details = {
                level: details.level,
                ...(details.frame ? { frame: details.frame } : {}),
                ...(details.background ? { background: details.background } : {}),
                streaks: {
                  pomodoro: details.streaks.pomodoro,
                  timer: details.streaks.timer,
                  islands: details.streaks.islands,
                  english: details.streaks.english ?? 0,
                },
                socialLinks: [
                  ...new Set(details.socialLinks.map((link) => recognizeSocialLink(link)!.url)),
                ],
                updatedAt: now,
              };
            }
            // As versões antigas do app somavam só Matemática, Inglês e xadrez. A primeira publicação com o resumo do
            // perfil traz o livro de XP inteiro: vale o limite da idade da conta, uma vez, e o salto não conta na semana.
            const wholeLedger = body["showcase"] !== undefined && self.showcase === undefined;
            if (validXp(body["xp"])) {
              // O XP é informado pelo app da própria conta: o ritmo é limitado no servidor (ver xp-allowance.ts).
              const paced = allowXp(self.xp, body["xp"], now, identity.createdAt);
              const first = wholeLedger
                ? allowXp(undefined, body["xp"], now, identity.createdAt)
                : paced;
              self.xp = first.practice > paced.practice ? { ...first, chess: paced.chess } : paced;
              if (wholeLedger && self.league)
                self.league = {
                  ...self.league,
                  peak: Math.max(self.league.peak, self.xp.practice),
                };
            }
            if (validShowcase(body["showcase"], now)) self.showcase = body["showcase"];
            // Versões antigas do app não mandam o personagem: o último publicado continua valendo.
            const avatar = publicAvatar(body["avatar"]) ?? self.display?.avatar;
            if (body["enabled"])
              self.display = {
                name: String(body["name"]).trim(),
                photoUrl: String(body["photoUrl"]),
                ...(body["cover"] !== undefined ? { cover: String(body["cover"]) } : {}),
                ...(avatar ? { avatar } : {}),
              };
            else delete self.display;
            if (self.xp && self.display && body["xp"] !== undefined) {
              state.accounts[key] = self;
              settleLeagues(state.accounts, now, (id) => !!state.accounts[id]?.display && live(id));
              recordLeagueXp(state.accounts, key, self.xp.practice, now);
            }
          } else if (body["action"] === "streak-sync") {
            syncDays(
              self,
              body["days"] as string[],
              body["frozen"] as string[],
              String(body["today"]),
            );
          } else if (target && STREAK_ACTIONS.includes(String(body["action"]))) {
            const other = state.accounts[target] ?? empty();
            if (body["action"] === "streak-end") endStreak(self, other, key, target);
            else {
              if (
                body["action"] !== "streak-nudge" &&
                (self.following[target] === undefined || other.following[key] === undefined)
              )
                return reply(403, { error: "A sequência em dupla é só entre quem se segue." });
              const problem = actStreak(
                body["action"] as "streak-invite" | "streak-accept" | "streak-nudge",
                self,
                other,
                key,
                target,
                String(body["today"]),
                now,
              );
              if (problem) return reply(409, { error: problem });
              state.accounts[target] = other;
            }
          } else if (body["action"] === "read") {
            for (const notice of Object.values(self.notices)) notice.read = true;
          } else if (target) {
            if (body["action"] === "block") {
              self.blocked ??= {};
              if (self.blocked[target] === undefined && Object.keys(self.blocked).length >= 200)
                return reply(409, { error: "Limite de 200 bloqueios atingido." });
              self.blocked[target] = now;
              delete self.following[target];
              const other = state.accounts[target];
              if (other) delete other.following[key];
              endStreak(self, other, key, target);
              for (const [owner, account] of [
                [key, self],
                [target, other],
              ] as const) {
                if (!account) continue;
                const opposite = owner === key ? target : key;
                for (const [id, notice] of Object.entries(account.notices))
                  if (id === opposite || notice.actor === opposite || notice.owner === opposite)
                    delete account.notices[id];
                for (const activity of Object.values(account.activities ?? {}))
                  delete activity.likes[opposite];
              }
            } else if (body["action"] === "unblock") {
              if (self.blocked) delete self.blocked[target];
            } else if (body["action"] === "remove-follower") {
              const other = state.accounts[target];
              if (other) delete other.following[key];
              endStreak(self, other, key, target);
              delete self.notices[target];
            } else if (body["action"] === "unfollow") {
              endStreak(self, state.accounts[target], key, target);
              delete self.following[target];
            } else if (self.following[target] === undefined) {
              if (Object.keys(self.following).length >= 200)
                return reply(409, { error: "Você pode seguir até 200 pessoas nesta versão." });
              if (!state.accounts[target] && Object.keys(state.accounts).length >= 1000)
                return reply(503, { error: "Novas conexões estão temporariamente indisponíveis." });
              self.following[target] = now;
              const other = (state.accounts[target] ??= empty());
              other.notices[key] = { at: now, read: false };
              other.notices = Object.fromEntries(
                Object.entries(other.notices)
                  .filter(([, value]) => now - value.at < RETENTION)
                  .sort(([, a], [, b]) => b.at - a.at)
                  .slice(0, 50),
              );
            }
          }
        }
        for (const account of Object.values(state.accounts))
          account.notices = Object.fromEntries(
            Object.entries(account.notices)
              .filter(([, notice]) => now - notice.at < RETENTION)
              .sort(([, a], [, b]) => b.at - a.at)
              .slice(0, 50),
          );
        if (JSON.stringify(state).length > 5_000_000)
          return reply(503, { error: "Conexões temporariamente indisponíveis." });
        if (await options.store.write(state, snapshot.version)) {
          if (body["action"] === "share") noticed();
          if (earned.length && self.display)
            options.earned?.(identity.uid, {
              person: {
                name: self.display.name,
                handle: username ?? "",
                ...(self.display.avatar ? { avatar: self.display.avatar } : {}),
              },
              ids: earned,
              total: Object.keys(self.achievements ?? {}).length,
            });
          return reply(200, request.method === "DELETE" ? { deleted: true } : feed());
        }
      }
      return reply(503, { error: "Muitas alterações simultâneas. Tente novamente." });
    } catch {
      return reply(503, { error: "Não foi possível consultar amigos. Tente novamente." });
    }
  };
}
