import {
  createChessMatchHandler,
  type ChessIndexEntry,
  type ChessMatch,
} from "./chess-match-handler.js";
import type { KvStore } from "./kv-store.js";
import {
  handleRegistry,
  identifyProfileAccount,
  profileAllowedOrigins,
} from "./profile-handle-runtime.js";
import type { SocialState } from "./profile-social-handler.js";
import { checkRateLimit } from "./rate-limit.js";

/** Liga as partidas entre amigos ao banco: um registro pequeno por partida e uma lista por pessoa, só do servidor. */
export function createChessMatchRuntime(options: {
  databaseUrl: string;
  token(): Promise<string>;
  rateStore: KvStore;
  social(): Promise<SocialState>;
}) {
  const call = async (path: string, init: RequestInit = {}, headers: Record<string, string> = {}) =>
    fetch(`${options.databaseUrl}/privateChess/${path}.json`, {
      ...init,
      signal: AbortSignal.timeout(10_000),
      headers: {
        Authorization: `Bearer ${await options.token()}`,
        "Content-Type": "application/json",
        ...headers,
      },
    });
  const limit = (name: string, who: string, count: number, seconds: number) =>
    checkRateLimit(options.rateStore, name, who, count, seconds);
  return createChessMatchHandler({
    allowedOrigins: profileAllowedOrigins,
    identify: identifyProfileAccount,
    handles: async () => (await handleRegistry.read()).value,
    social: options.social,
    // Na vez do amigo o app consulta a cada 2 segundos. Uma partida que gasta os 20 minutos passa de 400 pedidos por pessoa.
    consume: async (uid) =>
      (await limit("chess-match-minute", uid, 60, 60)) &&
      (
        await Promise.all([
          limit("chess-match-day", uid, 5_000, 86400),
          limit("chess-match-global-day", "all", 100_000, 86400),
        ])
      ).every(Boolean),
    consumeInvite: (uid) => limit("chess-invite-day", uid, 20, 86400),
    store: {
      async readMatch(id) {
        const response = await call(`matches/${id}`, {}, { "X-Firebase-ETag": "true" });
        const version = response.headers.get("etag");
        if (!response.ok || !version) throw new Error("chess-read");
        return { value: ((await response.json()) as ChessMatch | null) ?? undefined, version };
      },
      async writeMatch(id, value, version) {
        const response = await call(
          `matches/${id}`,
          { method: "PUT", body: JSON.stringify(value ?? null) },
          { "if-match": version },
        );
        if (response.status === 412) return false;
        if (!response.ok) throw new Error("chess-write");
        return true;
      },
      async readIndex(player) {
        const response = await call(`players/${player}`);
        if (!response.ok) throw new Error("chess-index");
        return ((await response.json()) as Record<string, ChessIndexEntry> | null) ?? {};
      },
      async writeIndex(player, id, value) {
        const response = await call(`players/${player}/${id}`, {
          method: "PUT",
          body: JSON.stringify(value ?? null),
        });
        if (!response.ok) throw new Error("chess-index-write");
      },
    },
  });
}
