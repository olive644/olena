import { waitUntil } from "@vercel/functions";
import {
  createFirebaseAccessTokenProvider,
  createFirebaseRealtimeStore,
} from "./firebase-realtime-store.js";
import { checkRateLimit } from "./rate-limit.js";
import { createSupportDiscordBridge, supportDiscordInteraction } from "./support-discord.js";
import { createSupportDiscordTransport } from "./support-discord-transport.js";
import { isCronAuthorized } from "./cron-auth.js";

const enabled = process.env["DISCORD_SUPPORT_ENABLED"] === "true";
const guildId = process.env["DISCORD_SUPPORT_GUILD_ID"] ?? "1562664412530085908";
const channelId = process.env["DISCORD_SUPPORT_CHANNEL_ID"] ?? "1563026197078605834";
const categoryId = process.env["DISCORD_SUPPORT_CATEGORY_ID"] ?? "1562664695339417672";
const adminOnly = process.env["DISCORD_SUPPORT_ADMIN_ONLY"] !== "false";
const botId = process.env["DISCORD_APPLICATION_ID"] ?? "";
const token = process.env["DISCORD_BOT_TOKEN"] ?? "";
const staffRoleIds = (process.env["DISCORD_SUPPORT_ROLE_IDS"] ?? "")
  .split(",")
  .map((value) => value.trim())
  .filter(Boolean);
if (
  enabled &&
  (!token ||
    !/^[a-f0-9]{64}$/i.test(process.env["DISCORD_PUBLIC_KEY"] ?? "") ||
    !(process.env["DISCORD_ALLOWED_GUILD_IDS"] ?? "")
      .split(",")
      .map((id) => id.trim())
      .includes(guildId) ||
    ![guildId, channelId, categoryId, botId, ...staffRoleIds].every((id) =>
      /^\d{5,25}$/.test(id),
    ) ||
    (!adminOnly && !staffRoleIds.length))
)
  throw new Error("discord-support-not-configured");
const config = {
  databaseUrl: process.env["FIREBASE_DATABASE_URL"] ?? "",
  serviceAccount: {
    clientEmail: process.env["FIREBASE_CLIENT_EMAIL"] ?? "",
    privateKey: (process.env["FIREBASE_PRIVATE_KEY"] ?? "").replace(/\\n/g, "\n"),
  },
};
export const supportDiscordStore = createFirebaseRealtimeStore(
  config,
  fetch,
  Date.now,
  createFirebaseAccessTokenProvider(config),
);
const transport = createSupportDiscordTransport({
  token,
  guildId,
  channelId,
  categoryId,
  botId,
  staffRoleIds,
  adminOnly,
});
const bridge = createSupportDiscordBridge({
  store: supportDiscordStore,
  transport,
  guildId,
  staffRoleIds,
  adminOnly,
  consume: async (identity) =>
    (await checkRateLimit(
      supportDiscordStore,
      "support-discord-identity-minute",
      identity,
      10,
      60,
    )) &&
    (await checkRateLimit(supportDiscordStore, "support-discord-global-minute", "all", 100, 60)) &&
    (await checkRateLimit(supportDiscordStore, "support-discord-global-day", "all", 2000, 86400)),
});
export const discordSupport = enabled ? bridge : undefined;
export const handleSupportDiscordInteraction = enabled
  ? supportDiscordInteraction({
      bridge,
      defer: waitUntil,
      complete: async (interaction, message) => {
        if (
          interaction["application_id"] !== botId ||
          typeof interaction["token"] !== "string" ||
          !/^[\w.-]{1,512}$/.test(interaction["token"])
        )
          return;
        const response = await fetch(
          `https://discord.com/api/v10/webhooks/${botId}/${interaction["token"]}/messages/@original`,
          {
            method: "PATCH",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ content: message, allowed_mentions: { parse: [] } }),
            signal: AbortSignal.timeout(2000),
          },
        );
        if (!response.ok) throw new Error("discord-support-completion-failed");
      },
    })
  : undefined;

/** O agendamento é externo e só pode ser ativado pelo proprietário. Sem segredo, recusa tudo. */
export async function handleSupportDelivery(request: Request): Promise<Response> {
  if (!enabled) return new Response(null, { status: 503 });
  if (request.method !== "GET" || !isCronAuthorized(request, process.env["CRON_SECRET"]))
    return new Response(null, { status: 403 });
  if (!(await checkRateLimit(supportDiscordStore, "support-discord-retry", "all", 1, 60)))
    return new Response(null, { status: 429 });
  const removals = JSON.parse(
    (await supportDiscordStore.get("privateSupport/discordRemovals")) ?? "{}",
  ) as Record<string, number>;
  for (const id of Object.keys(removals)
    .filter((id) => /^\d{5,25}$/.test(id))
    .slice(0, 5)) {
    try {
      await transport.remove(id);
      await clearDiscordRemoval(id);
    } catch {
      /* Continua na fila de remoção. */
    }
  }
  const index = JSON.parse(
    (await supportDiscordStore.get("privateSupport/inbox")) ?? "{}",
  ) as Record<string, number>;
  const ids = Object.keys(index)
    .filter((id) => /^[a-f0-9]{64}$/.test(id))
    .sort();
  const cursor = await supportDiscordStore.get("privateSupport/discordCursor");
  const after = ids.filter((id) => !cursor || id > cursor);
  const batch = (after.length ? after : ids).slice(0, 5);
  for (const id of batch) {
    try {
      await bridge.deliver(id);
    } catch {
      /* Mantém a mensagem na outbox. */
    }
  }
  if (batch.length)
    await supportDiscordStore.set(
      "privateSupport/discordCursor",
      batch[batch.length - 1]!,
      30 * 86400,
    );
  return Response.json({ checked: batch.length }, { headers: { "Cache-Control": "no-store" } });
}

async function clearDiscordRemoval(threadId: string) {
  for (let attempt = 0; attempt < 5; attempt++) {
    const current = await supportDiscordStore.readVersion!("privateSupport/discordRemovals");
    const pending = JSON.parse(current.value ?? "{}") as Record<string, number>;
    delete pending[threadId];
    if (
      await supportDiscordStore.compareAndSet!(
        "privateSupport/discordRemovals",
        JSON.stringify(pending),
        30 * 86400,
        current.version,
      )
    )
      return;
  }
}
export async function queueSupportDiscordRemoval(threadId: string) {
  if (!/^\d{5,25}$/.test(threadId)) throw new Error("support-cleanup-invalid");
  let queued = false;
  for (let attempt = 0; attempt < 5; attempt++) {
    const current = await supportDiscordStore.readVersion!("privateSupport/discordRemovals");
    const pending = JSON.parse(current.value ?? "{}") as Record<string, number>;
    pending[threadId] = Date.now();
    if (
      await supportDiscordStore.compareAndSet!(
        "privateSupport/discordRemovals",
        JSON.stringify(pending),
        30 * 86400,
        current.version,
      )
    ) {
      queued = true;
      break;
    }
  }
  if (!queued) throw new Error("support-cleanup-conflict");
}
