import { createHash } from "node:crypto";
import type { SupportEvent } from "../domain/support.js";
import type { SupportDiscordTransport } from "./support-discord.js";

type Configuration = {
  token: string;
  guildId: string;
  channelId: string;
  botId: string;
  staffRoleIds: readonly string[];
  categoryId?: string;
  adminOnly?: boolean;
};
export function createSupportDiscordTransport(
  config: Configuration,
  fetchImpl: typeof fetch = fetch,
) {
  async function discord(path: string, body?: unknown, method = body ? "POST" : "GET") {
    const response = await fetchImpl(`https://discord.com/api/v10${path}`, {
      method,
      headers: { Authorization: `Bot ${config.token}`, "Content-Type": "application/json" },
      ...(body ? { body: JSON.stringify(body) } : {}),
      signal: AbortSignal.timeout(2000),
    });
    if (!response.ok) throw new Error(`discord-support-http-${response.status}`);
    return response;
  }
  const transport = {
    async ensurePrivateDestination() {
      const channel = (await (await discord(`/channels/${config.channelId}`)).json()) as {
        type: number;
        guild_id: string;
        parent_id?: string;
        permission_overwrites?: { id: string; type: number; allow: string; deny: string }[];
      };
      const rules = channel.permission_overwrites ?? [];
      if (
        channel.type !== 0 ||
        channel.guild_id !== config.guildId ||
        (config.categoryId !== undefined && channel.parent_id !== config.categoryId) ||
        !rules.some(
          (rule) =>
            rule.id === config.guildId && rule.type === 0 && (BigInt(rule.deny) & 1024n) !== 0n,
        )
      )
        throw new Error("discord-support-channel-not-private");
      let adminRoles: Set<string> | undefined;
      let botRoles: Set<string> | undefined;
      let owner: string | undefined;
      async function admin(rule: { id: string; type: number }): Promise<boolean> {
        if (!config.adminOnly) return false;
        if (!adminRoles) {
          const roles = (await (await discord(`/guilds/${config.guildId}/roles`)).json()) as {
            id: string;
            permissions: string;
            tags?: { bot_id?: string };
          }[];
          if (!Array.isArray(roles)) throw new Error("discord-support-roles-invalid");
          botRoles = new Set(
            roles.filter((role) => role.tags?.bot_id === config.botId).map((role) => role.id),
          );
          adminRoles = new Set(
            roles.filter((role) => (BigInt(role.permissions) & 8n) !== 0n).map((role) => role.id),
          );
        }
        if (rule.type === 0) return adminRoles.has(rule.id) || botRoles?.has(rule.id) === true;
        if (rule.type !== 1) return false;
        if (!owner) {
          const guild = (await (await discord(`/guilds/${config.guildId}`)).json()) as {
            owner_id: string;
          };
          owner = guild.owner_id;
        }
        if (rule.id === owner) return true;
        const member = (await (
          await discord(`/guilds/${config.guildId}/members/${rule.id}`)
        ).json()) as { roles: string[] };
        return Array.isArray(member.roles) && member.roles.some((id) => adminRoles!.has(id));
      }
      async function checkRules(list: typeof rules) {
        if (
          !list.some(
            (rule) =>
              rule.id === config.guildId && rule.type === 0 && (BigInt(rule.deny) & 1024n) !== 0n,
          )
        )
          throw new Error("discord-support-channel-not-private");
        for (const rule of list)
          if (
            (BigInt(rule.allow) & 1024n) !== 0n &&
            !(rule.type === 1 && rule.id === config.botId) &&
            !(rule.type === 0 && !config.adminOnly && config.staffRoleIds.includes(rule.id)) &&
            !(await admin(rule))
          )
            throw new Error("discord-support-extra-viewer");
      }
      await checkRules(rules);
      if (config.categoryId) {
        const category = (await (await discord(`/channels/${config.categoryId}`)).json()) as {
          guild_id: string;
          type: number;
          permission_overwrites?: typeof rules;
        };
        if (category.type !== 4 || category.guild_id !== config.guildId)
          throw new Error("discord-support-category-invalid");
        await checkRules(category.permission_overwrites ?? []);
      }
    },
    async conversation(reference: string) {
      const nonce = createHash("sha256")
        .update(`support-thread:${reference}`)
        .digest("hex")
        .slice(0, 24);
      const starter = (await (
        await discord(`/channels/${config.channelId}/messages`, {
          content:
            "Atendimento privado do OlenaStudy. Responda usando o botão Responder nas mensagens do usuário.",
          nonce,
          enforce_nonce: true,
          allowed_mentions: { parse: [] },
        })
      ).json()) as { id: string };
      if (!/^\d{5,25}$/.test(starter.id)) throw new Error("discord-support-message-invalid");
      try {
        const thread = (await (
          await discord(`/channels/${config.channelId}/messages/${starter.id}/threads`, {
            name: `atendimento-${reference.slice(0, 8)}`,
            auto_archive_duration: 1440,
          })
        ).json()) as { id: string };
        if (thread.id !== starter.id) throw new Error("discord-support-thread-invalid");
      } catch {
        const thread = (await (await discord(`/channels/${starter.id}`)).json()) as {
          id: string;
          type: number;
          parent_id: string;
          guild_id: string;
        };
        if (
          thread.id !== starter.id ||
          thread.type !== 11 ||
          thread.parent_id !== config.channelId ||
          thread.guild_id !== config.guildId
        )
          throw new Error("discord-support-thread-invalid");
      }
      return starter.id;
    },
    async send(
      threadId: string,
      text: string,
      nonce: string,
      reference: string,
      fromTeam = false,
      event?: SupportEvent,
    ) {
      const channel = (await (await discord(`/channels/${threadId}`)).json()) as {
        type: number;
        parent_id: string;
        guild_id: string;
        thread_metadata?: { archived?: boolean; locked?: boolean };
      };
      if (
        channel.type !== 11 ||
        channel.parent_id !== config.channelId ||
        channel.guild_id !== config.guildId ||
        (channel.thread_metadata?.locked && event !== "close")
      )
        throw new Error("discord-support-thread-invalid");
      if (channel.thread_metadata?.archived)
        await discord(`/channels/${threadId}`, { archived: false }, "PATCH");
      await discord(`/channels/${threadId}/messages`, {
        ...(event
          ? {
              embeds: [
                {
                  title: `Ticket ${{ open: "aberto", close: "fechado", reopen: "reaberto" }[event]} ${
                    fromTeam ? "pela equipe" : "pelo usuário"
                  }`,
                },
              ],
            }
          : fromTeam
            ? { embeds: [{ title: "Resposta enviada ao OlenaStudy", description: text }] }
            : { content: text }),
        nonce,
        enforce_nonce: true,
        allowed_mentions: { parse: [] },
        components: (event ? event === "close" : fromTeam)
          ? []
          : [
              {
                type: 1,
                components: [
                  {
                    type: 2,
                    custom_id: `support:reply:${reference}`,
                    label: "Responder",
                    style: 1,
                  },
                  {
                    type: 2,
                    custom_id: `support:close:${reference}`,
                    label: "Fechar atendimento",
                    style: 2,
                  },
                ],
              },
            ],
      });
      // Atendimento encerrado: o thread é trancado e arquivado. O próximo abre outro.
      if (event === "close")
        await discord(`/channels/${threadId}`, { archived: true, locked: true }, "PATCH").catch(
          () => {},
        );
    },
    async remove(threadId: string) {
      if (!/^\d{5,25}$/.test(threadId)) throw new Error("discord-support-thread-invalid");
      const response = await fetchImpl(`https://discord.com/api/v10/channels/${threadId}`, {
        headers: { Authorization: `Bot ${config.token}` },
        signal: AbortSignal.timeout(2000),
      });
      if (response.status === 404) return;
      if (!response.ok) throw new Error("discord-support-cleanup-unavailable");
      const channel = (await response.json()) as {
        type: number;
        parent_id: string;
        guild_id: string;
      };
      if (
        channel.type !== 11 ||
        channel.parent_id !== config.channelId ||
        channel.guild_id !== config.guildId
      )
        throw new Error("discord-support-thread-invalid");
      await discord(`/channels/${threadId}`, undefined, "DELETE");
    },
  } satisfies SupportDiscordTransport & { remove(threadId: string): Promise<void> };
  return transport;
}
