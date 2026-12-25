import { createHash, randomInt, randomUUID } from "node:crypto";
import { profileAvatarSource } from "../domain/profile-avatars.js";
import { replay, type ChessEnd } from "../domain/chess-rules.js";
import type { HandleIdentity, HandleRegistry } from "./profile-handle-handler.js";
import type { SocialState } from "./profile-social-handler.js";

/**
 * Partidas de xadrez ao vivo entre amigos, com dez minutos para cada lado. O servidor guarda os lances e os relógios, confere se cada
 * lance é legal e de quem é a vez. O relógio só começa quando os dois estão na tela. Não há conexão aberta: o app consulta.
 */
export type ChessMatch = {
  white: string;
  black: string;
  inviter: string;
  /** "ready": o convite foi aceito e falta os dois estarem na tela ao mesmo tempo. */
  status: "invited" | "ready" | "playing" | "done";
  moves: string;
  /** Milissegundos que restavam a cada lado em [at]. */
  clock?: { white: number; black: number };
  /** Última vez que cada um deu sinal na sala de espera. */
  seen?: { white?: number; black?: number };
  /** Quem está sendo esperado, para o aviso ir só para essa pessoa. */
  called?: string;
  result?: "white" | "black" | "draw";
  reason?: ChessEnd | "resign" | "time";
  /** Última mudança: dela contam o relógio de quem está na vez e a validade do convite. */
  at: number;
};
export type ChessIndexEntry = {
  opponent: string;
  state: "invite" | "ready" | "turn" | "wait" | "done";
  at: number;
};
export type ChessMatchStore = {
  readMatch(id: string): Promise<{ value: ChessMatch | undefined; version: string }>;
  writeMatch(id: string, value: ChessMatch | undefined, version: string): Promise<boolean>;
  readIndex(player: string): Promise<Record<string, ChessIndexEntry>>;
  writeIndex(player: string, id: string, value: ChessIndexEntry | undefined): Promise<void>;
};
const DAY = 86_400_000;
export const CLOCK_MS = 600_000;
/** Cada lance leva um instante para chegar ao outro celular: esse tempo não sai do relógio de ninguém. */
export const GRACE_MS = 2_000;
/** Quem deu sinal há menos que isto está na sala. O app avisa a cada 8 segundos. */
export const FRESH_MS = 25_000;
export const MAX_ACTIVE = 8;
const KEEP_DAYS = 14;
const ID = /^[0-9a-f-]{36}$/;
const MOVE = /^[a-h][1-8][a-h][1-8][qrbn]?$/;
const keyFor = (uid: string) => createHash("sha256").update(uid).digest("hex");
const plies = (match: ChessMatch) => (match.moves ? match.moves.split(" ") : []);
const turnOf = (match: ChessMatch) => (plies(match).length % 2 === 0 ? match.white : match.black);
const other = (match: ChessMatch, player: string) =>
  match.white === player ? match.black : match.white;

const sideOf = (match: ChessMatch, player: string) => (match.white === player ? "white" : "black");
const spent = (match: ChessMatch, now: number) => Math.max(0, now - match.at - GRACE_MS);

/** Os relógios agora: só anda o de quem está na vez. */
function clocks(match: ChessMatch, now: number) {
  const clock = { white: CLOCK_MS, black: CLOCK_MS, ...match.clock };
  if (match.status === "playing") {
    const side = sideOf(match, turnOf(match));
    clock[side] = Math.max(0, clock[side] - spent(match, now));
  }
  return clock;
}

/** Quem fica sem tempo perde. Um convite sem resposta, ou uma sala em que os dois não se encontram, some em um dia. */
export function settle(match: ChessMatch, now: number): ChessMatch | undefined {
  if (match.status === "invited" || match.status === "ready")
    return now - match.at > DAY ? undefined : match;
  if (match.status === "playing") {
    const clock = clocks(match, now);
    const side = sideOf(match, turnOf(match));
    if (clock[side] > 0) return match;
    const left = match.clock?.[side] ?? CLOCK_MS;
    match = {
      ...match,
      status: "done",
      result: side === "white" ? "black" : "white",
      reason: "time",
      clock,
      at: match.at + GRACE_MS + left,
    };
  }
  return now - match.at > KEEP_DAYS * DAY ? undefined : match;
}

/** Alguém entrou na sala: se o outro também está, o relógio começa; se não, o outro é chamado uma vez. */
function enter(match: ChessMatch, player: string, now: number): ChessMatch {
  const rival = other(match, player);
  const here = (who: string) => now - (match.seen?.[sideOf(match, who)] ?? -Infinity) <= FRESH_MS;
  const { seen, called, ...rest } = match;
  if (match.status === "ready" && here(rival))
    return {
      ...rest,
      status: "playing",
      clock: { white: CLOCK_MS, black: CLOCK_MS },
      at: now,
    };
  const next = { ...match, seen: { ...seen, [sideOf(match, player)]: now } };
  if (match.status === "invited" || (called === rival && here(player))) return next;
  return { ...next, called: rival, at: now };
}

const entryFor = (match: ChessMatch, player: string): ChessIndexEntry => ({
  opponent: other(match, player),
  state:
    match.status === "done"
      ? "done"
      : match.status === "invited"
        ? match.inviter === player
          ? "wait"
          : "invite"
        : match.status === "ready"
          ? match.called === player
            ? "ready"
            : "wait"
          : turnOf(match) === player
            ? "turn"
            : "wait",
  at: match.at,
});

export function createChessMatchHandler(options: {
  store: ChessMatchStore;
  social(): Promise<SocialState>;
  handles(): Promise<HandleRegistry>;
  identify(request: Request): Promise<HandleIdentity | undefined>;
  consume(uid: string): Promise<boolean>;
  /** Convites têm um teto próprio, para ninguém encher a tela dos amigos. */
  consumeInvite(uid: string): Promise<boolean>;
  allowedOrigins: string[];
  now?: () => number;
  whiteFirst?: () => boolean;
}) {
  const { store } = options;
  const reply = (status: number, body: unknown) =>
    new Response(JSON.stringify(body), {
      status,
      headers: { "Content-Type": "application/json", "Cache-Control": "no-store" },
    });

  async function index(id: string, match: ChessMatch | undefined, players: string[]) {
    // A partida já está salva: se isto falhar, a próxima leitura da lista conserta.
    await Promise.all(
      players.map((player) =>
        store.writeIndex(player, id, match && entryFor(match, player)).catch(() => undefined),
      ),
    );
  }

  async function handle(request: Request): Promise<Response> {
    if (request.method !== "GET" && request.method !== "POST")
      return reply(405, { error: "Método não permitido." });
    const origin = request.headers.get("origin");
    if (!origin || !options.allowedOrigins.includes(origin))
      return reply(403, { error: "Origem não autorizada." });
    try {
      const identity = await options.identify(request);
      if (!identity || identity.anonymous)
        return reply(401, { error: "Entre na conta para jogar com amigos." });
      if (!(await options.consume(identity.uid)))
        return reply(429, { error: "Aguarde um pouco antes de tentar novamente." });
      const me = keyFor(identity.uid);
      const now = options.now?.() ?? Date.now();
      const params = new URL(request.url).searchParams;
      const times = (match: ChessMatch) => {
        const clock = clocks(match, now);
        const side = sideOf(match, me);
        return {
          mine: clock[side],
          rival: clock[side === "white" ? "black" : "white"],
          hold: match.status === "playing" ? Math.max(0, GRACE_MS - (now - match.at)) : 0,
        };
      };
      if (request.method === "GET" && params.get("chess") === "match" && params.has("ply")) {
        // O caminho mais usado: durante a partida, "mudou algo?" custa uma leitura pequena.
        const id = params.get("id") ?? "";
        if (!ID.test(id)) return reply(400, { error: "Partida inválida." });
        const saved = (await store.readMatch(id)).value;
        const match = saved && settle(saved, now);
        if (
          match?.status === "playing" &&
          (match.white === me || match.black === me) &&
          String(plies(match).length) === params.get("ply")
        )
          return reply(200, { same: true, clock: times(match) });
      }
      const [handles, social] = await Promise.all([options.handles(), options.social()]);
      if (!handles[me]?.username)
        return reply(409, { error: "Defina seu Nome de usuário no perfil para jogar com amigos." });
      const accounts = social.accounts ?? {};
      const blocked = (id: string) =>
        accounts[me]?.blocked?.[id] !== undefined || accounts[id]?.blocked?.[me] !== undefined;
      const friend = (id: string) =>
        id !== me &&
        !!handles[id]?.username &&
        accounts[me]?.following?.[id] !== undefined &&
        accounts[id]?.following?.[me] !== undefined &&
        !blocked(id);
      const person = (id: string) => ({
        username: handles[id]?.username ?? "",
        name: (accounts[id]?.display?.name ?? handles[id]?.username ?? "Conta removida").slice(
          0,
          80,
        ),
        photoUrl: profileAvatarSource(accounts[id]?.display?.photoUrl),
        ...(accounts[id]?.display?.avatar ? { avatar: accounts[id].display.avatar } : {}),
      });
      const view = (id: string, match: ChessMatch) => ({
        id,
        mine: match.white === me ? "white" : "black",
        opponent: person(other(match, me)),
        status: match.status,
        invitedByMe: match.inviter === me,
        moves: match.moves,
        result:
          match.result === undefined
            ? null
            : match.result === "draw"
              ? 0
              : (match.result === "white") === (match.white === me)
                ? 1
                : -1,
        reason: match.reason ?? null,
        at: match.at,
        clock: times(match),
      });

      if (request.method === "GET") {
        const what = params.get("chess");
        if (what === "waiting") {
          const mine = await store.readIndex(me);
          return reply(200, {
            waiting: Object.entries(mine)
              .filter(
                ([, entry]) =>
                  (entry.state === "turn"
                    ? now - entry.at <= CLOCK_MS
                    : (entry.state === "invite" || entry.state === "ready") &&
                      now - entry.at <= DAY) && !blocked(entry.opponent),
              )
              .map(([id, entry]) => ({
                id,
                kind: entry.state,
                name: person(entry.opponent).name,
                at: entry.at,
              })),
          });
        }
        if (what === "match") {
          const id = params.get("id") ?? "";
          if (!ID.test(id)) return reply(400, { error: "Partida inválida." });
          const { value: saved, version } = await store.readMatch(id);
          const match = saved && settle(saved, now);
          if (!match || (match.white !== me && match.black !== me) || blocked(other(match, me)))
            return reply(404, { error: "Partida não encontrada." });
          // O tempo acabou agora: fica gravado, para os dois poderem jogar de novo.
          if (match !== saved && (await store.writeMatch(id, match, version)))
            await index(id, match, [match.white, match.black]);
          return reply(200, { match: view(id, match) });
        }
        if (what !== "list") return reply(400, { error: "Consulta inválida." });
        const mine = await store.readIndex(me);
        const matches = await Promise.all(
          Object.entries(mine).map(async ([id, entry]) => {
            const saved = await store.readMatch(id);
            const match = saved.value && settle(saved.value, now);
            if (!match || (match.white !== me && match.black !== me)) {
              // Vencida ou apagada: sai da lista, e o registro da partida também.
              if (saved.value) await store.writeMatch(id, undefined, saved.version);
              await store.writeIndex(me, id, undefined);
              return [];
            }
            const right = entryFor(match, me);
            if (right.state !== entry.state || right.at !== entry.at)
              await store.writeIndex(me, id, right);
            return blocked(right.opponent) ? [] : [view(id, match)];
          }),
        );
        return reply(200, {
          matches: matches.flat().sort((a, b) => b.at - a.at),
          friends: Object.keys(accounts[me]?.following ?? {})
            .filter(friend)
            .map(person)
            .sort((a, b) => a.name.localeCompare(b.name))
            .slice(0, 100),
        });
      }

      if (!request.headers.get("content-type")?.startsWith("application/json"))
        return reply(415, { error: "Envie JSON." });
      const raw = await request.text();
      if (raw.length > 512) return reply(413, { error: "Requisição muito longa." });
      let body: Record<string, unknown>;
      try {
        const parsed: unknown = JSON.parse(raw);
        if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) throw new Error();
        body = parsed as Record<string, unknown>;
      } catch {
        return reply(400, { error: "JSON inválido." });
      }

      if (body["action"] === "invite") {
        const target = Object.keys(handles).find(
          (id) => handles[id]?.username === body["username"],
        );
        if (!target || !friend(target))
          return reply(403, { error: "Vocês precisam seguir um ao outro para jogar." });
        const [mine, theirs] = await Promise.all([store.readIndex(me), store.readIndex(target)]);
        const active = (entries: Record<string, ChessIndexEntry>) =>
          Object.values(entries).filter((entry) => entry.state !== "done" && now - entry.at <= DAY);
        if (active(mine).some((entry) => entry.opponent === target))
          return reply(409, { error: "Vocês já têm uma partida aberta." });
        if (active(mine).length >= MAX_ACTIVE || active(theirs).length >= MAX_ACTIVE)
          return reply(409, { error: "Há partidas demais abertas. Termine uma antes." });
        if (!(await options.consumeInvite(identity.uid)))
          return reply(429, { error: "Você já convidou bastante gente hoje. Tente amanhã." });
        const id = randomUUID();
        const white = options.whiteFirst?.() ?? randomInt(2) === 0;
        const match: ChessMatch = {
          white: white ? me : target,
          black: white ? target : me,
          inviter: me,
          status: "invited",
          moves: "",
          at: now,
          // Quem convida já fica na sala de espera.
          seen: { [white ? "white" : "black"]: now },
        };
        const empty = await store.readMatch(id);
        if (!(await store.writeMatch(id, match, empty.version)))
          return reply(503, { error: "Não deu para criar a partida. Tente de novo." });
        await index(id, match, [me, target]);
        return reply(200, { match: view(id, match) });
      }

      const id = body["id"];
      const action = body["action"];
      if (
        typeof id !== "string" ||
        !ID.test(id) ||
        !["accept", "join", "decline", "move", "resign"].includes(String(action))
      )
        return reply(400, { error: "Ação inválida." });
      for (let attempt = 0; attempt < 4; attempt++) {
        const saved = await store.readMatch(id);
        const match = saved.value && settle(saved.value, now);
        if (!match || (match.white !== me && match.black !== me))
          return reply(404, { error: "Partida não encontrada." });
        const rival = other(match, me);
        let next: ChessMatch | undefined;
        if (action === "decline") {
          // Quem convidou cancela, quem foi convidado recusa: nos dois casos a partida some.
          if (match.status !== "invited" && match.status !== "ready")
            return reply(409, { error: "A partida já começou." });
        } else if (action === "accept") {
          if (match.status === "playing") return reply(200, { match: view(id, match) });
          if (match.status === "done" || match.inviter === me || blocked(rival))
            return reply(409, { error: "Este convite não está mais aberto." });
          next = enter({ ...match, status: "ready" }, me, now);
        } else if (action === "join") {
          if (match.status === "playing" || match.status === "done")
            return reply(200, { match: view(id, match) });
          if (blocked(rival)) return reply(404, { error: "Partida não encontrada." });
          if (match.status === "invited" && match.inviter !== me)
            return reply(409, { error: "Aceite o convite para entrar." });
          next = enter(match, me, now);
        } else {
          if (match.status !== "playing")
            return reply(409, { error: "A partida não está aberta." });
          if (action === "resign") {
            next = {
              ...match,
              status: "done",
              clock: clocks(match, now),
              result: match.white === me ? "black" : "white",
              reason: "resign",
              at: now,
            };
          } else {
            const { ply, move } = body;
            const moves = plies(match);
            if (typeof ply !== "number" || typeof move !== "string" || !MOVE.test(move))
              return reply(400, { error: "Lance inválido." });
            // A resposta do lance se perdeu e o app mandou de novo: já está feito.
            const mine = (match.white === me ? 0 : 1) === ply % 2;
            if (mine && ply === moves.length - 1 && moves[ply] === move)
              return reply(200, { match: view(id, match) });
            if (ply !== moves.length || turnOf(match) !== me)
              return reply(409, { error: "Não é a sua vez." });
            if (blocked(rival)) return reply(404, { error: "Partida não encontrada." });
            const played = replay([...moves, move]);
            if (!played) return reply(400, { error: "Esse lance não vale." });
            next = {
              ...match,
              moves: [...moves, move].join(" "),
              clock: clocks(match, now),
              at: now,
            };
            if (played.end)
              next = {
                ...next,
                status: "done",
                reason: played.end,
                result:
                  played.end === "checkmate" ? (match.white === me ? "white" : "black") : "draw",
              };
          }
        }
        if (!(await store.writeMatch(id, next, saved.version))) continue;
        // Só dar sinal na sala não muda a lista de ninguém.
        if (!next || next.at !== match.at || next.status !== match.status)
          await index(id, next, [me, rival]);
        return reply(200, { match: next ? view(id, next) : null });
      }
      return reply(503, { error: "A partida está ocupada. Tente de novo." });
    } catch {
      return reply(503, { error: "As partidas não estão disponíveis agora." });
    }
  }

  return {
    handle,
    /** Conta excluída: as partidas dela somem para os dois lados. */
    async forget(uid: string) {
      const me = keyFor(uid);
      for (const [id, entry] of Object.entries(await store.readIndex(me))) {
        const saved = await store.readMatch(id);
        if (saved.value) await store.writeMatch(id, undefined, saved.version);
        await store.writeIndex(entry.opponent, id, undefined);
        await store.writeIndex(me, id, undefined);
      }
    },
  };
}
