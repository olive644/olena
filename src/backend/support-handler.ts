import { createHash, randomUUID } from "node:crypto";
import type { KvStore } from "./kv-store.js";
import type { HandleIdentity } from "./profile-handle-handler.js";
import {
  changeSupportStatus,
  publicSupportTicket,
  type StoredSupportTicket,
} from "./support-discord.js";

const accountKey = (uid: string) => createHash("sha256").update(uid).digest("hex");
const TTL = 30 * 86400;
const INBOX = "privateSupport/inbox";
type Inbox = Record<string, number>;

export function createSupportHandler(options: {
  store: KvStore;
  identify(request: Request): Promise<HandleIdentity | undefined>;
  allowedOrigins: string[];
  staffHashes: readonly string[];
  consume(uid: string, write: boolean): Promise<boolean>;
  discord?: { deliver(id: string): Promise<boolean> };
  now?: () => number;
}) {
  const now = options.now ?? Date.now;
  async function feed(staff: boolean, ticket?: StoredSupportTicket) {
    if (options.discord && ticket?.discord?.pending.length) {
      try {
        await options.discord.deliver(ticket.id);
      } catch {
        /* A outbox será tentada novamente. */
      }
      const fresh = await options.store.get(`privateSupport/tickets/${ticket.id}`);
      ticket = fresh ? (JSON.parse(fresh) as StoredSupportTicket) : undefined;
    }
    return {
      staff,
      ...(options.discord
        ? { discordAvailable: true, deliveryPending: Boolean(ticket?.discord?.pending.length) }
        : {}),
      ...(ticket ? { ticket: publicSupportTicket(ticket) } : {}),
    };
  }
  const reply = (status: number, value: unknown) =>
    Response.json(value, {
      status,
      headers: {
        "Cache-Control": "no-store",
        "X-Content-Type-Options": "nosniff",
        "Referrer-Policy": "no-referrer",
      },
    });
  // Índice tem teto e guarda apenas IDs/timestamps, nunca o conteúdo das mensagens.
  async function markInbox(id: string): Promise<Response | undefined> {
    for (let retry = 0; retry < 5; retry++) {
      const snapshot = await options.store.readVersion!(INBOX);
      const index: Inbox = snapshot.value ? (JSON.parse(snapshot.value) as Inbox) : {};
      for (const [key, at] of Object.entries(index))
        if (now() - at >= TTL * 1000) delete index[key];
      if (!(id in index) && Object.keys(index).length >= 500)
        return reply(503, {
          error: "O atendimento está com a fila cheia. Tente novamente mais tarde.",
        });
      index[id] = now();
      if (await options.store.compareAndSet!(INBOX, JSON.stringify(index), TTL, snapshot.version))
        return undefined;
    }
    return reply(409, { error: "A fila mudou. Tente enviar novamente." });
  }
  return async (request: Request): Promise<Response> => {
    if (!["GET", "POST"].includes(request.method))
      return reply(405, { error: "Método não permitido." });
    const url = new URL(request.url);
    if (
      [...url.searchParams.keys()].some((key) => !["action", "ticket", "inbox"].includes(key)) ||
      ["action", "ticket", "inbox"].some((key) => url.searchParams.getAll(key).length > 1) ||
      url.searchParams.get("action") !== "support" ||
      (url.searchParams.has("inbox") && url.searchParams.get("inbox") !== "1")
    )
      return reply(400, { error: "Consulta inválida." });
    const origin =
      request.headers.get("origin") ||
      (request.headers.get("sec-fetch-site") === "same-origin" ? url.origin : "");
    if (!options.allowedOrigins.includes(origin))
      return reply(403, { error: "Origem não permitida." });
    try {
      const identity = await options.identify(request);
      if (!identity || identity.anonymous || !identity.emailVerified)
        return reply(401, { error: "Entre em uma conta verificada para conversar com o time." });
      const own = accountKey(identity.uid);
      const staff = options.staffHashes.includes(own);
      const id = url.searchParams.get("ticket") ?? own;
      if (!/^[a-f0-9]{64}$/.test(id)) return reply(400, { error: "Ticket inválido." });
      if ((!staff && id !== own) || (!staff && url.searchParams.has("inbox")))
        return reply(403, { error: "Você não pode acessar esta conversa." });
      if (!(await options.consume(identity.uid, request.method === "POST")))
        return reply(429, { error: "Muitas solicitações. Aguarde um pouco." });
      if (url.searchParams.has("inbox")) {
        if (request.method !== "GET" || url.searchParams.has("ticket"))
          return reply(400, { error: "Consulta inválida." });
        const saved = await options.store.get(INBOX);
        const index = saved ? (JSON.parse(saved) as Inbox) : {};
        return reply(200, {
          staff,
          inbox: Object.entries(index)
            .filter(([, at]) => now() - at < TTL * 1000)
            .sort((a, b) => b[1] - a[1])
            .slice(0, 50)
            .map(([id, updatedAt]) => ({ id, updatedAt })),
        });
      }
      const key = `privateSupport/tickets/${id}`;
      if (request.method === "GET") {
        const saved = await options.store.get(key);
        return reply(
          200,
          await feed(staff, saved ? (JSON.parse(saved) as StoredSupportTicket) : undefined),
        );
      }
      if (!request.headers.get("content-type")?.startsWith("application/json"))
        return reply(415, { error: "Envie JSON." });
      const raw = await request.text();
      if (new TextEncoder().encode(raw).length > 12000)
        return reply(413, { error: "Mensagem muito grande." });
      let body: unknown;
      try {
        body = JSON.parse(raw);
      } catch {
        return reply(400, { error: "Mensagem inválida." });
      }
      if (body && typeof body === "object" && !Array.isArray(body) && "operation" in body) {
        if (
          Object.keys(body).length !== 1 ||
          typeof body.operation !== "string" ||
          !["open", "close", "reopen"].includes(String(body.operation))
        )
          return reply(400, { error: "Operação inválida." });
        for (let attempt = 0; attempt < 5; attempt++) {
          const current = await options.store.readVersion!(key);
          const team = staff && id !== own;
          // "reopen" é aceito por apps antigos e, como "open", começa um atendimento novo.
          const opening = body.operation !== "close";
          if (!current.value && (!opening || team))
            return reply(404, { error: "Conversa não encontrada." });
          const saved = current.value
            ? (JSON.parse(current.value) as StoredSupportTicket)
            : undefined;
          if (opening && team)
            return reply(403, { error: "Só o usuário abre um novo atendimento." });
          let ticket: StoredSupportTicket = saved ?? { id, updatedAt: now(), messages: [] };
          if (opening && saved?.closedAt !== undefined) {
            // O aviso de encerramento precisa sair antes de o registro antigo ser substituído.
            if (options.discord && saved.discord?.pending.length)
              await options.discord.deliver(id).catch(() => false);
            const past = [...(saved.pastThreads ?? [])];
            if (saved.discord?.threadId) past.push(saved.discord.threadId);
            const latest = await options.store.readVersion!(key);
            if (latest.value) current.version = latest.version;
            ticket = {
              id,
              updatedAt: now(),
              messages: [],
              ...(past.length ? { pastThreads: past.slice(-30) } : {}),
            };
          }
          if (opening && options.discord && !team)
            ticket.discord ??= { reference: randomUUID(), consentAt: now(), pending: [] };
          changeSupportStatus(ticket, opening ? "open" : "close", team ? "team" : "user", now());
          if (opening) {
            const refused = await markInbox(id);
            if (refused) return refused;
          }
          if (await options.store.compareAndSet!(key, JSON.stringify(ticket), TTL, current.version))
            return reply(200, await feed(staff, ticket));
        }
        return reply(409, { error: "A conversa mudou. Tente novamente." });
      }
      if (
        !body ||
        typeof body !== "object" ||
        Array.isArray(body) ||
        Object.keys(body).some((key) => !["text", "requestId", "discordConsent"].includes(key)) ||
        !("text" in body) ||
        typeof body.text !== "string" ||
        !body.text.trim() ||
        body.text.length > 2000 ||
        !("requestId" in body) ||
        typeof body.requestId !== "string" ||
        !/^[a-f0-9-]{36}$/.test(body.requestId)
      )
        return reply(400, { error: "Escreva uma mensagem de até 2.000 caracteres." });
      if ("discordConsent" in body && typeof body.discordConsent !== "boolean")
        return reply(400, { error: "Confirmação inválida." });
      for (let attempt = 0; attempt < 5; attempt++) {
        const snapshot = await options.store.readVersion!(key);
        const ticket: StoredSupportTicket = snapshot.value
          ? (JSON.parse(snapshot.value) as StoredSupportTicket)
          : { id, updatedAt: now(), messages: [] };
        if (staff && id !== own && !snapshot.value)
          return reply(404, { error: "Conversa não encontrada." });
        if (ticket.closedAt !== undefined)
          return reply(409, {
            error: "Atendimento encerrado. Reabra a conversa para enviar mensagens.",
          });
        if (ticket.messages.some((message) => message.id === body.requestId))
          return reply(200, await feed(staff, ticket));
        if (ticket.messages.length >= 100)
          return reply(409, {
            error: "Esta conversa atingiu o limite de 100 mensagens. Nenhuma mensagem foi enviada.",
          });
        ticket.messages.push({
          id: body.requestId,
          text: body.text.trim(),
          at: now(),
          from: staff && id !== own ? "team" : "user",
        });
        if (options.discord && !(staff && id !== own)) {
          ticket.discord ??= { reference: randomUUID(), consentAt: now(), pending: [] };
          ticket.discord.pending.push(body.requestId);
        }
        ticket.updatedAt = now();
        const refused = await markInbox(id);
        if (refused) return refused;
        if (await options.store.compareAndSet!(key, JSON.stringify(ticket), TTL, snapshot.version))
          return reply(200, await feed(staff, ticket));
      }
      return reply(409, { error: "A conversa mudou. Tente novamente." });
    } catch {
      return reply(503, { error: "Não foi possível conectar ao atendimento. Tente novamente." });
    }
  };
}

export async function deleteSupportAccount(store: KvStore, uid: string) {
  const id = accountKey(uid);
  const previous = await store.get(`privateSupport/tickets/${id}`);
  await store.del(`privateSupport/tickets/${id}`);
  const reference = previous
    ? (JSON.parse(previous) as StoredSupportTicket).discord?.reference
    : undefined;
  if (reference) await store.del(`privateSupport/discordReferences/${reference}`);
  for (let attempt = 0; attempt < 5; attempt++) {
    const snapshot = await store.readVersion!(INBOX);
    if (!snapshot.value) return;
    const index = JSON.parse(snapshot.value) as Inbox;
    delete index[id];
    if (await store.compareAndSet!(INBOX, JSON.stringify(index), TTL, snapshot.version)) return;
  }
  throw new Error("support-cleanup");
}
