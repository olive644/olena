import { createHash } from "node:crypto";
import { waitUntil } from "@vercel/functions";
import type { StoredTags } from "../domain/profile-tags.js";
import type { CardAssets } from "./account-card.js";
import {
  createDiscordPoster,
  discordBody,
  noticeMessage,
  type DiscordNotice,
} from "./discord-poster.js";
import {
  createFirebaseAccessTokenProvider,
  createFirebaseRealtimeStore,
} from "./firebase-realtime-store.js";
import {
  RARITIES,
  rankAchievements,
  renderAchievementCard,
  renderSuggestionCard,
  renderTagCard,
  renderTagPanel,
  type CardPerson,
} from "./notice-cards.js";
import {
  handleRegistry,
  identifyProfileAccount,
  profileAllowedOrigins,
} from "./profile-handle-runtime.js";
import type { EarnedAchievements } from "./profile-social-handler.js";
import { socialRegistry } from "./social-registry.js";
import { createTagDesk, TAG_PANEL_BUTTONS, type TaggedPerson } from "./profile-tag-desk.js";
import { checkRateLimit } from "./rate-limit.js";
import { createSuggestionHandler } from "./suggestion-handler.js";

// Identificadores dos canais do servidor oficial. Não são segredos.
const GUILD = "1562664412530085908";
const ACHIEVEMENTS = "1562664890118971412";
const TAGS = "1562665087490334823";
const SUGGESTIONS = "1581783344847257630";
const SITE = "https://www.olenastudy.com.br";
const PANEL_KEY = "privateSupport/discordTagPanel";

const token = process.env["DISCORD_BOT_TOKEN"] ?? "";
const applicationId = process.env["DISCORD_APPLICATION_ID"] ?? "";
const enabled = process.env["DISCORD_ACCOUNT_LOG_ENABLED"] === "true" && token !== "";
const config = {
  databaseUrl: process.env["FIREBASE_DATABASE_URL"] ?? "",
  serviceAccount: {
    clientEmail: process.env["FIREBASE_CLIENT_EMAIL"] ?? "",
    privateKey: (process.env["FIREBASE_PRIVATE_KEY"] ?? "").replace(/\\n/g, "\n"),
  },
};
const store = createFirebaseRealtimeStore(
  config,
  fetch,
  Date.now,
  createFirebaseAccessTokenProvider(config),
);
const post = createDiscordPoster({ token, guildId: GUILD });

/** As peças já publicadas no site; o caminho vem dos catálogos, nunca do cliente. */
const art: CardAssets = async (path) => {
  const response = await fetch(`${SITE}${path}`, { signal: AbortSignal.timeout(6000) });
  if (!response.ok) throw new Error("card-art");
  return Buffer.from(await response.arrayBuffer());
};
const keyFor = (uid: string) => createHash("sha256").update(uid).digest("hex");

/** Uma mensagem por publicação do app, com a conquista mais rara em destaque. */
export async function noticeEarned(uid: string, earned: EarnedAchievements) {
  if (!enabled) return;
  const [main, ...others] = rankAchievements(earned.ids);
  if (
    !main ||
    !(await checkRateLimit(store, "discord-earned-day", uid, 20, 86400)) ||
    !(await checkRateLimit(store, "discord-earned-global-day", "all", 1000, 86400))
  )
    return;
  const { person } = earned;
  await post(ACHIEVEMENTS, {
    title: `Conquista ${RARITIES[main.rarity].label.toLowerCase()}: ${main.name}`,
    text: `${person.name} (@${person.handle}). ${main.description}${others.length ? ` E mais ${others.length}.` : ""}`,
    color: RARITIES[main.rarity].color,
    png: await renderAchievementCard(earned, art).catch(() => undefined),
    nonce: createHash("sha256")
      .update(`earned:${keyFor(uid)}:${earned.ids.join()}`)
      .digest("hex")
      .slice(0, 24),
  });
}

async function findPerson(
  by: { username: string } | { ref: string },
): Promise<TaggedPerson | undefined> {
  const [{ value: handles }, { value: social }] = await Promise.all([
    handleRegistry.read(),
    socialRegistry.read(),
  ]);
  const key = Object.keys(handles).find((id) =>
    "ref" in by ? id.startsWith(by.ref) : handles[id]?.username === by.username,
  );
  const handle = key ? handles[key]?.username : undefined;
  if (!key || !handle) return undefined;
  const account = social.accounts?.[key];
  return {
    ref: key.slice(0, 32),
    handle,
    name: account?.display?.name ?? handle,
    ...(account?.display?.avatar ? { avatar: account.display.avatar } : {}),
    tags: account?.tags ?? {},
  };
}
async function editTags(ref: string, change: (tags: StoredTags) => StoredTags | null) {
  const { value: handles } = await handleRegistry.read();
  const key = Object.keys(handles).find((id) => id.startsWith(ref));
  if (!key) return false;
  for (let attempt = 0; attempt < 8; attempt += 1) {
    const { value, version } = await socialRegistry.read();
    value.accounts ??= {};
    if (!value.accounts[key] && Object.keys(value.accounts).length >= 1000) return false;
    const account = (value.accounts[key] ??= { following: {}, notices: {} });
    const tags = change({ ...account.tags });
    if (!tags) return false;
    if (Object.keys(tags).length) account.tags = tags;
    else delete account.tags;
    if (await socialRegistry.write(value, version)) return true;
  }
  throw new Error("tag-conflict");
}

async function complete(interaction: Record<string, unknown>, notice: DiscordNotice | string) {
  const reply = interaction["token"];
  if (
    interaction["application_id"] !== applicationId ||
    typeof reply !== "string" ||
    !/^[\w.-]{1,512}$/.test(reply)
  )
    throw new Error("discord-interaction-invalid");
  const png = typeof notice === "string" ? undefined : notice.png;
  const payload =
    typeof notice === "string"
      ? {
          content: notice,
          embeds: [],
          components: [],
          attachments: [],
          allowed_mentions: { parse: [] },
        }
      : { content: "", ...noticeMessage(notice) };
  const body = discordBody(payload, png);
  const response = await fetch(
    `https://discord.com/api/v10/webhooks/${applicationId}/${reply}/messages/@original`,
    {
      method: "PATCH",
      ...(typeof body === "string" ? { headers: { "Content-Type": "application/json" } } : {}),
      body,
      signal: AbortSignal.timeout(10_000),
    },
  );
  if (!response.ok) throw new Error("discord-interaction-failed");
}

export const handleTagInteraction = enabled
  ? createTagDesk({
      guildId: GUILD,
      channelId: TAGS,
      find: findPerson,
      edit: editTags,
      render: (kind, person, tags) => renderTagCard({ kind, person, tags }, art),
      complete,
      publish: (notice) => post(TAGS, notice),
      consume: (id) => checkRateLimit(store, "discord-tag-minute", id, 20, 60),
      defer: waitUntil,
    })
  : undefined;

let panelChecked = false;
/** Deixa o cartão com os botões no canal de tags, uma vez só. Uma falha é tentada de novo em dez minutos. */
export async function ensureTagPanel() {
  if (!enabled || panelChecked) return;
  panelChecked = true;
  const current = await store.readVersion!(PANEL_KEY);
  if (current.value || !(await store.compareAndSet!(PANEL_KEY, "enviando", 600, current.version)))
    return;
  await post(TAGS, {
    title: "Tags do app",
    text: "Dê ou remova tags no perfil das pessoas pelos botões abaixo.",
    color: 0x7c3aed,
    png: await renderTagPanel(art).catch(() => undefined),
    components: TAG_PANEL_BUTTONS,
  });
  await store.set(PANEL_KEY, "pronto", 10 * 365 * 86400);
}

export const handleSuggestion = createSuggestionHandler({
  allowedOrigins: profileAllowedOrigins,
  identify: identifyProfileAccount,
  consume: async (uid) =>
    enabled &&
    (await checkRateLimit(store, "suggestion-minute", uid, 3, 60)) &&
    (await checkRateLimit(store, "suggestion-day", uid, 15, 86400)) &&
    (await checkRateLimit(store, "suggestion-global-day", "all", 500, 86400)),
  async send(identity, suggestion) {
    const key = keyFor(identity.uid);
    const [{ value: handles }, { value: social }] = await Promise.all([
      handleRegistry.read(),
      socialRegistry.read(),
    ]);
    const display = social.accounts?.[key]?.display;
    const handle = handles[key]?.username ?? "";
    const person: CardPerson = {
      name: display?.name ?? (handle || "Estudante"),
      handle,
      ...(display?.avatar ? { avatar: display.avatar } : {}),
    };
    const { question, reason, text } = suggestion;
    await post(SUGGESTIONS, {
      title: `${reason}: ${text || question?.text || ""}`,
      text: [
        text,
        question &&
          `**${question.subject}**\n${question.text}\nResposta no app: ${question.answer}`,
      ]
        .filter(Boolean)
        .join("\n\n"),
      color: question ? 0xfb7a29 : 0x7c3aed,
      png: await renderSuggestionCard({ ...suggestion, person }, art).catch(() => undefined),
      searchable: true,
    });
  },
});
