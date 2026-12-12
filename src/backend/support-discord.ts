import { createHash, randomUUID } from "node:crypto";
import type { SupportEvent, SupportTicket } from "../domain/support.js";
import type { KvStore } from "./kv-store.js";
export const SUPPORT_TTL = 30 * 86400;
export type StoredSupportTicket = SupportTicket & {
  discord?: {
    consentAt: number;
    reference: string;
    pending: string[];
    threadId?: string;
    lease?: { token: string; until: number };
  };
};
export function changeSupportStatus(
  ticket: StoredSupportTicket,
  operation: SupportEvent,
  from: "user" | "team",
  at: number,
) {
  const closed = ticket.closedAt !== undefined;
  // "open" abre um atendimento novo ou retoma um encerrado. "reopen" só retoma.
  if (
    operation === "close" ? closed : !closed && (operation === "reopen" || ticket.messages.length)
  )
    return;
  const event: SupportEvent = operation === "close" ? "close" : closed ? "reopen" : "open";
  if (event === "close") ticket.closedAt = at;
  else delete ticket.closedAt;
  ticket.updatedAt = at;
  if (ticket.messages.length < 100) {
    const id = randomUUID();
    const actor = from === "team" ? "pela equipe" : "pelo usuário";
    const verb = { open: "aberto", close: "encerrado", reopen: "reaberto" }[event];
    ticket.messages.push({ id, from, at, event, text: `Atendimento ${verb} ${actor}.` });
    ticket.discord?.pending.push(id);
  }
}
export function publicSupportTicket(ticket: StoredSupportTicket): SupportTicket {
  return {
    id: ticket.id,
    updatedAt: ticket.updatedAt,
    ...(ticket.closedAt !== undefined ? { closedAt: ticket.closedAt } : {}),
    messages: ticket.messages,
  };
}
export type SupportDiscordTransport = {
  ensurePrivateDestination(): Promise<void>;
  conversation(reference: string): Promise<string>;
  send(
    threadId: string,
    text: string,
    nonce: string,
    reference: string,
    fromTeam?: boolean,
    event?: SupportEvent,
  ): Promise<void>;
};
type Options = {
  store: KvStore;
  transport: SupportDiscordTransport;
  guildId: string;
  staffRoleIds: readonly string[];
  adminOnly?: boolean;
  consume(identity: string): Promise<boolean>;
  now?: () => number;
};
const ticketKey = (id: string) => `privateSupport/tickets/${id}`;
const referenceKey = (id: string) => `privateSupport/discordReferences/${id}`;
const referencePattern = /^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$/;
const snowflake = /^\d{5,25}$/;
export function createSupportDiscordBridge(options: Options) {
  const now = options.now ?? Date.now;
  async function edit(id: string, change: (ticket: StoredSupportTicket) => boolean) {
    for (let attempt = 0; attempt < 5; attempt++) {
      const current = await options.store.readVersion!(ticketKey(id));
      if (!current.value) return false;
      const ticket = JSON.parse(current.value) as StoredSupportTicket;
      if (!change(ticket)) return false;
      if (
        await options.store.compareAndSet!(
          ticketKey(id),
          JSON.stringify(ticket),
          SUPPORT_TTL,
          current.version,
        )
      )
        return true;
    }
    throw new Error("support-conflict");
  }
  async function deliver(id: string): Promise<boolean> {
    if (!/^[a-f0-9]{64}$/.test(id)) throw new Error("support-ticket-invalid");
    const token = randomUUID();
    let locked: StoredSupportTicket | undefined;
    const acquired = await edit(id, (ticket) => {
      if (!ticket.discord?.pending.length || (ticket.discord.lease?.until ?? 0) > now())
        return false;
      ticket.discord.lease = { token, until: now() + 120000 };
      locked = ticket;
      return true;
    });
    if (!acquired || !locked?.discord) return false;
    try {
      await options.transport.ensurePrivateDestination();
      const reference = locked.discord.reference;
      if (!referencePattern.test(reference)) throw new Error("support-reference-invalid");
      if (!(await options.consume(`delivery:${id}`))) return false;
      const threadId = locked.discord.threadId ?? (await options.transport.conversation(reference));
      if (!snowflake.test(threadId)) throw new Error("support-thread-invalid");
      if (
        !(await edit(id, (ticket) => {
          if (ticket.discord?.lease?.token !== token || ticket.discord.lease.until <= now())
            return false;
          ticket.discord.threadId = threadId;
          return true;
        }))
      )
        return false;
      await options.store.set(referenceKey(reference), id, SUPPORT_TTL);
      // A outbox pertence ao mesmo registro da mensagem. Só até três envios por execução.
      for (const messageId of locked.discord.pending.slice(0, 3)) {
        const saved = await options.store.get(ticketKey(id));
        const latest = saved ? (JSON.parse(saved) as StoredSupportTicket) : undefined;
        if (
          latest?.discord?.reference !== reference ||
          latest.discord.lease?.token !== token ||
          latest.discord.lease.until <= now()
        )
          return false;
        if (!latest.discord.pending.includes(messageId)) continue;
        const message = latest.messages.find((item) => item.id === messageId);
        if (!message) throw new Error("support-outbox-invalid");
        const nonce = createHash("sha256")
          .update(`${reference}:${messageId}`)
          .digest("hex")
          .slice(0, 24);
        if (message.event)
          await options.transport.send(
            threadId,
            message.text,
            nonce,
            reference,
            message.from === "team",
            message.event,
          );
        else if (message.from === "team")
          await options.transport.send(threadId, message.text, nonce, reference, true);
        else await options.transport.send(threadId, message.text, nonce, reference);
        if (
          !(await edit(id, (ticket) => {
            if (ticket.discord?.lease?.token !== token) return false;
            ticket.discord.pending = ticket.discord.pending.filter((value) => value !== messageId);
            return true;
          }))
        )
          return false;
      }
      return true;
    } finally {
      await edit(id, (ticket) => {
        if (ticket.discord?.lease?.token !== token) return false;
        delete ticket.discord.lease;
        return true;
      });
    }
  }
  function authorized(interaction: Record<string, unknown>): boolean {
    const member = interaction["member"] as
      | { roles?: unknown; permissions?: unknown; user?: { id?: unknown; bot?: unknown } }
      | undefined;
    return (
      interaction["guild_id"] === options.guildId &&
      typeof member?.user?.id === "string" &&
      snowflake.test(member.user.id) &&
      member.user.bot !== true &&
      (options.adminOnly
        ? typeof member.permissions === "string" &&
          /^\d{1,30}$/.test(member.permissions) &&
          (BigInt(member.permissions) & 8n) !== 0n
        : Array.isArray(member.roles) &&
          member.roles.some(
            (role) => typeof role === "string" && options.staffRoleIds.includes(role),
          ))
    );
  }
  async function close(interaction: Record<string, unknown>, reference: string): Promise<string> {
    if (!authorized(interaction) || !referencePattern.test(reference))
      return "Você não pode encerrar este atendimento.";
    const id = await options.store.get(referenceKey(reference));
    if (!id || !/^[a-f0-9]{64}$/.test(id)) return "Esta conversa não está mais disponível.";
    const member = interaction["member"] as { user: { id: string } };
    if (!(await options.consume(`reply:${member.user.id}`)))
      return "Limite atingido. Aguarde um pouco.";
    const saved = await edit(id, (ticket) => {
      if (
        ticket.discord?.reference !== reference ||
        ticket.discord.threadId !== interaction["channel_id"]
      )
        return false;
      changeSupportStatus(ticket, "close", "team", now());
      return true;
    });
    if (saved) {
      try {
        await deliver(id);
      } catch {
        /* Notificação segue na outbox. */
      }
    }
    return saved
      ? "Atendimento encerrado. O histórico continua disponível no OlenaStudy."
      : "Esta conversa não está mais disponível.";
  }
  async function respond(
    interaction: Record<string, unknown>,
    reference: string,
    text: string,
  ): Promise<string> {
    if (!authorized(interaction) || !referencePattern.test(reference))
      return "Você não pode responder a este atendimento.";
    if (!text.trim() || text.length > 2000) return "Escreva uma resposta de até 2.000 caracteres.";
    const interactionId = interaction["id"],
      channelId = interaction["channel_id"];
    if (
      typeof interactionId !== "string" ||
      !snowflake.test(interactionId) ||
      typeof channelId !== "string" ||
      !snowflake.test(channelId)
    )
      return "Interação inválida.";
    const id = await options.store.get(referenceKey(reference));
    if (!id || !/^[a-f0-9]{64}$/.test(id)) return "Esta conversa não está mais disponível.";
    const member = interaction["member"] as { user: { id: string } };
    if (!(await options.consume(`reply:${member.user.id}`)))
      return "Limite de respostas atingido. Aguarde um pouco.";
    const digest = createHash("sha256")
      .update(`discord-support:${interactionId}`)
      .digest("hex")
      .slice(0, 32);
    const messageId = `${digest.slice(0, 8)}-${digest.slice(8, 12)}-${digest.slice(12, 16)}-${digest.slice(16, 20)}-${digest.slice(20)}`;
    let unavailable = false,
      closed = false,
      full = false;
    const saved = await edit(id, (ticket) => {
      if (ticket.discord?.reference !== reference || ticket.discord.threadId !== channelId) {
        unavailable = true;
        return false;
      }
      if (ticket.closedAt !== undefined) {
        closed = true;
        return false;
      }
      if (ticket.messages.some((message) => message.id === messageId)) return true;
      if (ticket.messages.length >= 100) {
        full = true;
        return false;
      }
      ticket.messages.push({ id: messageId, text: text.trim(), from: "team", at: now() });
      ticket.discord.pending.push(messageId);
      ticket.updatedAt = now();
      return true;
    });
    if (closed) return "Este ticket está fechado. A resposta não foi enviada.";
    if (!saved)
      return full
        ? "A conversa atingiu o limite de mensagens. A resposta não foi enviada."
        : unavailable
          ? "Esta conversa não está mais disponível."
          : "Não foi possível salvar. Tente novamente.";
    await options.store.set(referenceKey(reference), id, SUPPORT_TTL);
    // O histórico já está salvo. Falha no índice não transforma a resposta em mensagem perdida.
    for (let attempt = 0; attempt < 5; attempt++) {
      const current = await options.store.readVersion!("privateSupport/inbox");
      if (!current.value) break;
      const index = JSON.parse(current.value) as Record<string, number>;
      if (!(id in index)) break;
      index[id] = now();
      if (
        await options.store.compareAndSet!(
          "privateSupport/inbox",
          JSON.stringify(index),
          SUPPORT_TTL,
          current.version,
        )
      )
        break;
    }
    try {
      await deliver(id);
    } catch {
      /* O espelho no Discord continua na outbox. */
    }
    return "Resposta enviada ao usuário no OlenaStudy.";
  }
  return { deliver, respond, close, authorized };
}
export function supportDiscordInteraction(options: {
  bridge: ReturnType<typeof createSupportDiscordBridge>;
  defer(task: Promise<void>): void;
  complete(interaction: Record<string, unknown>, message: string): Promise<void>;
}) {
  return (interaction: Record<string, unknown>): unknown | undefined => {
    const data = interaction["data"] as
      | {
          custom_id?: unknown;
          components?: { components?: { custom_id?: unknown; value?: unknown }[] }[];
        }
      | undefined;
    if (typeof data?.custom_id !== "string" || !data.custom_id.startsWith("support:"))
      return undefined;
    const refuse = (content: string) => ({
      type: 4,
      data: { content, flags: 64, allowed_mentions: { parse: [] } },
    });
    if (!options.bridge.authorized(interaction))
      return refuse("Você não pode responder a este atendimento.");
    const [prefix, action, reference, extra] = data.custom_id.split(":");
    if (
      prefix !== "support" ||
      extra !== undefined ||
      !reference ||
      !referencePattern.test(reference)
    )
      return refuse("Atendimento inválido.");
    if (interaction["type"] === 3 && action === "close") {
      options.defer(
        options.bridge
          .close(interaction, reference)
          .then((message) => options.complete(interaction, message))
          .catch(() => options.complete(interaction, "Não foi possível encerrar. Tente novamente."))
          .catch(() => {}),
      );
      return { type: 5, data: { flags: 64 } };
    }
    if (interaction["type"] === 3 && action === "reply")
      return {
        type: 9,
        data: {
          custom_id: `support:submit:${reference}`,
          title: "Responder ao usuário",
          components: [
            {
              type: 1,
              components: [
                {
                  type: 4,
                  custom_id: "reply",
                  label: "Sua resposta no OlenaStudy",
                  style: 2,
                  min_length: 1,
                  max_length: 2000,
                  required: true,
                },
              ],
            },
          ],
        },
      };
    if (interaction["type"] !== 5 || action !== "submit") return refuse("Atendimento inválido.");
    const fields = Array.isArray(data.components)
      ? data.components.flatMap((row) =>
          row && Array.isArray(row.components) ? row.components : [],
        )
      : [];
    if (
      fields.length !== 1 ||
      fields[0]?.custom_id !== "reply" ||
      typeof fields[0].value !== "string"
    )
      return refuse("Resposta inválida.");
    const text = fields[0].value;
    // ACK imediato. O runtime mantém a gravação viva após devolver a resposta ao Discord.
    options.defer(
      options.bridge
        .respond(interaction, reference, text)
        .then((message) => options.complete(interaction, message))
        .catch(() =>
          options.complete(interaction, "Não foi possível confirmar o envio. Tente novamente."),
        )
        .catch(() => {
          /* Sem texto, token ou identidade em logs. */
        }),
    );
    return { type: 5, data: { flags: 64 } };
  };
}
