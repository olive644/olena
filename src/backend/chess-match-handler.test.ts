import { createHash } from "node:crypto";
import { beforeEach, expect, it } from "vitest";
import {
  createChessMatchHandler,
  MAX_ACTIVE,
  type ChessIndexEntry,
  type ChessMatch,
} from "./chess-match-handler";
import type { SocialState } from "./profile-social-handler";

const key = (uid: string) => createHash("sha256").update(uid).digest("hex");
const people = ["ana", "bia", "caio"];
const DAY = 86_400_000;
let now: number;
let matches: Map<string, { value: ChessMatch; version: number }>;
let indexes: Record<string, Record<string, ChessIndexEntry>>;
let social: SocialState;
let invites: boolean;
let reads: number;

beforeEach(() => {
  now = 1_000_000;
  matches = new Map();
  indexes = {};
  invites = true;
  reads = 0;
  const follow = (...names: string[]) => Object.fromEntries(names.map((name) => [key(name), 1]));
  social = {
    accounts: {
      [key("ana")]: { following: follow("bia", "caio"), notices: {} },
      [key("bia")]: { following: follow("ana"), notices: {} },
      [key("caio")]: { following: {}, notices: {} },
    },
  };
});
const handler = () =>
  createChessMatchHandler({
    allowedOrigins: ["https://app.test"],
    now: () => now,
    whiteFirst: () => true,
    identify: async (request) => {
      const uid = request.headers.get("authorization");
      return uid ? { uid, anonymous: false, emailVerified: true } : undefined;
    },
    consume: async () => true,
    consumeInvite: async () => invites,
    handles: async () =>
      Object.fromEntries(people.map((name) => [key(name), { username: name }])) as never,
    social: async () => social,
    store: {
      async readMatch(id) {
        reads++;
        const saved = matches.get(id);
        return {
          value: saved && structuredClone(saved.value),
          version: String(saved?.version ?? 0),
        };
      },
      async writeMatch(id, value, version) {
        if (String(matches.get(id)?.version ?? 0) !== version) return false;
        if (value) matches.set(id, { value, version: Number(version) + 1 });
        else matches.delete(id);
        return true;
      },
      readIndex: async (player) => structuredClone(indexes[player] ?? {}),
      async writeIndex(player, id, value) {
        const mine = (indexes[player] ??= {});
        if (value) mine[id] = value;
        else delete mine[id];
      },
    },
  });
async function call(who: string, query: string, body?: unknown) {
  const response = await handler().handle(
    new Request(`https://app.test/api/profile-social?${query}`, {
      method: body ? "POST" : "GET",
      headers: {
        origin: "https://app.test",
        authorization: who,
        ...(body ? { "content-type": "application/json" } : {}),
      },
      ...(body ? { body: JSON.stringify(body) } : {}),
    }),
  );
  return { status: response.status, body: await response.json() };
}
const post = (who: string, body: unknown) => call(who, "chess=1", body);
async function started() {
  const id = (await post("ana", { action: "invite", username: "bia" })).body.match.id as string;
  await post("bia", { action: "accept", id });
  return id;
}

it("convida, aceita, joga até o mate e cada um vê o próprio resultado", async () => {
  const invited = await post("ana", { action: "invite", username: "bia" });
  const id = invited.body.match.id;
  expect(invited.body.match).toMatchObject({ status: "invited", mine: "white", invitedByMe: true });
  expect((await call("bia", "chess=waiting")).body.waiting).toMatchObject([{ id, kind: "invite" }]);
  await post("bia", { action: "accept", id });
  for (const [ply, move] of ["f2f3", "e7e5", "g2g4", "d8h4"].entries())
    expect((await post(ply % 2 ? "bia" : "ana", { action: "move", id, ply, move })).status).toBe(
      200,
    );
  expect((await call("bia", `chess=match&id=${id}`)).body.match).toMatchObject({
    status: "done",
    result: 1,
    reason: "checkmate",
  });
  expect((await call("ana", "chess=list")).body.matches[0]).toMatchObject({ result: -1 });
  expect((await call("ana", "chess=waiting")).body.waiting).toEqual([]);
});
it("recusa lance impossível, fora da vez e de quem não está na partida", async () => {
  const id = await started();
  expect((await post("ana", { action: "move", id, ply: 0, move: "e2e5" })).status).toBe(400);
  expect((await post("bia", { action: "move", id, ply: 0, move: "e7e5" })).status).toBe(409);
  expect((await post("caio", { action: "move", id, ply: 0, move: "e2e4" })).status).toBe(404);
  expect((await call("caio", `chess=match&id=${id}`)).status).toBe(404);
});
it("o mesmo lance enviado duas vezes vale uma só", async () => {
  const id = await started();
  const move = { action: "move", id, ply: 0, move: "e2e4" };
  await post("ana", move);
  expect((await post("ana", move)).body.match.moves).toBe("e2e4");
});
it("só convida quem segue de volta, sem bloqueio e sem partida aberta", async () => {
  expect((await post("ana", { action: "invite", username: "caio" })).status).toBe(403);
  await post("ana", { action: "invite", username: "bia" });
  expect((await post("bia", { action: "invite", username: "ana" })).status).toBe(409);
  social.accounts[key("bia")]!.blocked = { [key("ana")]: 1 };
  expect((await post("ana", { action: "invite", username: "bia" })).status).toBe(403);
  expect((await call("ana", "chess=list")).body).toEqual({ matches: [], friends: [] });
});
it("tem teto de partidas abertas e de convites por dia", async () => {
  indexes[key("bia")] = Object.fromEntries(
    Array.from({ length: MAX_ACTIVE }, (_, i) => [
      String(i),
      { opponent: "x", state: "wait" as const, at: now },
    ]),
  );
  expect((await post("ana", { action: "invite", username: "bia" })).status).toBe(409);
  indexes = {};
  invites = false;
  expect((await post("ana", { action: "invite", username: "bia" })).status).toBe(429);
});
it("dez minutos para cada um: só anda o relógio de quem está na vez", async () => {
  const id = await started();
  now += 62_000;
  const first = await post("ana", { action: "move", id, ply: 0, move: "e2e4" });
  // Um minuto pensando; os dois segundos do caminho não contam.
  expect(first.body.match.clock).toEqual({ mine: 540_000, rival: 600_000, hold: 2_000 });
  now += 32_000;
  expect((await call("ana", `chess=match&id=${id}&ply=1`)).body).toEqual({
    same: true,
    clock: { mine: 540_000, rival: 570_000, hold: 0 },
  });
  expect((await call("ana", `chess=match&id=${id}&ply=0`)).body.match.moves).toBe("e2e4");
  expect((await call("caio", `chess=match&id=${id}&ply=1`)).status).toBe(404);
});
it("acabou o tempo, perdeu: dá para jogar de novo e a partida velha some do banco", async () => {
  const id = await started();
  now += 602_000 - 1;
  expect((await call("bia", `chess=match&id=${id}&ply=0`)).body.same).toBe(true);
  now += 1;
  expect((await post("ana", { action: "move", id, ply: 0, move: "e2e4" })).status).toBe(409);
  expect((await call("bia", `chess=match&id=${id}&ply=0`)).body.match).toMatchObject({
    result: 1,
    reason: "time",
    clock: { mine: 600_000, rival: 0 },
  });
  const again = await post("ana", { action: "invite", username: "bia" });
  expect(again.status).toBe(200);
  await post("bia", { action: "decline", id: again.body.match.id });
  now += 15 * DAY;
  await call("ana", "chess=list");
  await call("bia", "chess=list");
  expect(matches.size).toBe(0);
  expect(indexes[key("bia")]).toEqual({});
});
it("o relógio espera os dois estarem na sala, e quem falta é chamado uma vez", async () => {
  const id = (await post("ana", { action: "invite", username: "bia" })).body.match.id as string;
  expect((await post("bia", { action: "join", id })).status).toBe(409);
  now += 60_000; // ana saiu da sala
  expect((await post("bia", { action: "accept", id })).body.match.status).toBe("ready");
  const called = (await call("ana", "chess=waiting")).body.waiting;
  expect(called).toMatchObject([{ id, kind: "ready" }]);
  now += 8_000;
  expect((await post("bia", { action: "join", id })).body.match.status).toBe("ready");
  expect((await call("ana", "chess=waiting")).body.waiting).toEqual(called);
  now += 60_000; // bia também saiu: ana entra e agora é bia quem falta
  expect((await post("ana", { action: "join", id })).body.match.status).toBe("ready");
  expect((await call("ana", "chess=waiting")).body.waiting).toEqual([]);
  expect((await call("bia", "chess=waiting")).body.waiting).toMatchObject([{ kind: "ready" }]);
  now += 8_000;
  expect((await post("bia", { action: "join", id })).body.match).toMatchObject({
    status: "playing",
    clock: { mine: 600_000, rival: 600_000 },
  });
  expect((await post("ana", { action: "join", id })).body.match.status).toBe("playing");
});
it("a sala em que ninguém se encontra some em um dia", async () => {
  await post("ana", { action: "invite", username: "bia" });
  now += DAY + 1;
  expect((await call("bia", "chess=waiting")).body.waiting).toEqual([]);
  expect((await call("ana", "chess=list")).body.matches).toEqual([]);
});
it("desistir, recusar e excluir a conta", async () => {
  const id = await started();
  expect((await post("ana", { action: "resign", id })).body.match.result).toBe(-1);
  const next = (await post("bia", { action: "invite", username: "ana" })).body.match.id;
  await post("ana", { action: "decline", id: next });
  expect(matches.has(next)).toBe(false);
  await handler().forget("ana");
  expect(matches.size).toBe(0);
  expect(indexes[key("bia")]).toEqual({});
});
it("consultar os avisos não abre nenhuma partida", async () => {
  await started();
  reads = 0;
  await call("ana", "chess=waiting");
  expect(reads).toBe(0);
});
