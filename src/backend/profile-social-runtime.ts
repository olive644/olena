import { waitUntil } from "@vercel/functions";
import {
  createFirebaseAccessTokenProvider,
  createFirebaseRealtimeStore,
} from "./firebase-realtime-store.js";
import {
  handleRegistry,
  noticeSeen,
  identifyProfileAccount,
  profileAllowedOrigins,
} from "./profile-handle-runtime.js";
import { createProfileSocialHandler } from "./profile-social-handler.js";
import { checkRateLimit } from "./rate-limit.js";
import { socialRegistry } from "./social-registry.js";
import { createChessMatchRuntime } from "./chess-match-runtime.js";
import { createFirebaseSocialWatcher } from "./firebase-social-events.js";
import { createProfileSocialEvents } from "./profile-social-events.js";
import { studyActivitySummary } from "./study-activity-summary.js";
import { cardActivities, rewardLedgerKeys } from "./reward-activity-summary.js";
import { resolveBrazilianZone } from "../data/agenda-time-zone.js";
const config = {
  databaseUrl: process.env["FIREBASE_DATABASE_URL"] ?? "",
  serviceAccount: {
    clientEmail: process.env["FIREBASE_CLIENT_EMAIL"] ?? "",
    privateKey: (process.env["FIREBASE_PRIVATE_KEY"] ?? "").replace(/\\n/g, "\n"),
  },
};
const token = createFirebaseAccessTokenProvider(config);
const rateStore = createFirebaseRealtimeStore(config);
const SOCIAL_USER_DAY = 3_000;
const SOCIAL_GLOBAL_DAY = 200_000;
const chess = createChessMatchRuntime({
  databaseUrl: config.databaseUrl,
  token,
  rateStore,
  social: async () => (await socialRegistry.read()).value,
});
const handleFeed = createProfileSocialHandler({
  seen: noticeSeen,
  earned(uid, earned) {
    if (process.env["DISCORD_ACCOUNT_LOG_ENABLED"] !== "true") return;
    waitUntil(
      import("./discord-community-runtime.js")
        .then(({ noticeEarned }) => noticeEarned(uid, earned))
        .catch(() => undefined),
    );
  },
  allowedOrigins: profileAllowedOrigins,
  identify: identifyProfileAccount,
  consume: async (uid) =>
    (await checkRateLimit(rateStore, "profile-social-minute", uid, 30, 60)) &&
    // Depois de cada mudança, o registro social inteiro é baixado de novo. O app aberto consulta a cada 90 s (até 960 por dia).
    (await checkRateLimit(rateStore, "profile-social-day", uid, SOCIAL_USER_DAY, 86400)) &&
    (await checkRateLimit(rateStore, "profile-social-global-minute", "all", 3000, 60)) &&
    (await checkRateLimit(rateStore, "profile-social-global-day", "all", SOCIAL_GLOBAL_DAY, 86400)),
  async completedActivities(uid) {
    if (
      !(await checkRateLimit(rateStore, "profile-activities-minute", uid, 2, 60)) ||
      !(await checkRateLimit(rateStore, "profile-activities-day", uid, 120, 86400)) ||
      !(await checkRateLimit(rateStore, "profile-activities-global-day", "all", 10000, 86400))
    )
      throw new Error("activity-quota");
    const workspaceKey = `k_${Buffer.from("helenastudy.workspace.v1").toString("base64url")}`;
    const response = await fetch(
      `${config.databaseUrl}/users/${uid}/stateV2/items/${workspaceKey}.json`,
      { signal: AbortSignal.timeout(10000), headers: { Authorization: `Bearer ${await token()}` } },
    );
    if (!response.ok) throw new Error("activity-state");
    const raw: unknown = await response.json();
    const zoneKey = `k_${Buffer.from("helena.agendaTimeZone.v1").toString("base64url")}`;
    const zoneResponse = await fetch(
      `${config.databaseUrl}/users/${uid}/stateV2/items/${zoneKey}.json`,
      { signal: AbortSignal.timeout(10000), headers: { Authorization: `Bearer ${await token()}` } },
    );
    if (!zoneResponse.ok) throw new Error("activity-zone");
    const zone: unknown = await zoneResponse.json();
    const now = Date.now();
    // Até duas leituras pequenas por publicação (mesmas cotas acima), nunca por GET. Se falhar, só as
    // cartas ficam de fora: os resumos de estudo continuam saindo.
    const cards = await (async () => {
      try {
        const keys = rewardLedgerKeys(raw);
        const ledgers = await Promise.all(
          keys.map(async (key) => {
            const wire = `k_${Buffer.from(key).toString("base64url")}`;
            const response = await fetch(
              `${config.databaseUrl}/users/${uid}/stateV2/items/${wire}.json`,
              {
                signal: AbortSignal.timeout(10000),
                headers: { Authorization: `Bearer ${await token()}` },
              },
            );
            if (!response.ok) return [];
            const value: unknown = await response.json();
            if (typeof value !== "string") return [];
            const ledger: unknown = JSON.parse(value);
            return ledger && typeof ledger === "object" && !Array.isArray(ledger)
              ? Object.entries(ledger)
              : [];
          }),
        );
        return cardActivities(JSON.stringify(Object.fromEntries(ledgers.flat())), now);
      } catch {
        return [];
      }
    })();
    return [
      ...studyActivitySummary(
        typeof raw === "string" ? raw : null,
        now,
        resolveBrazilianZone(typeof zone === "string" ? zone : null, "America/Sao_Paulo"),
      ),
      ...cards,
    ];
  },
  handles: async () => (await handleRegistry.read()).value,
  store: socialRegistry,
});

const handleEvents = createProfileSocialEvents({
  allowedOrigins: profileAllowedOrigins,
  identify: identifyProfileAccount,
  consume: async (uid) =>
    (await checkRateLimit(rateStore, "profile-social-stream-minute", uid, 6, 60)) &&
    (await checkRateLimit(rateStore, "profile-social-stream-day", uid, SOCIAL_USER_DAY, 86400)) &&
    (await checkRateLimit(rateStore, "profile-social-stream-global", "all", 300, 60)),
  watch: createFirebaseSocialWatcher({ databaseUrl: config.databaseUrl, token }),
});

export async function handleProfileSocial(request: Request) {
  const params = new URL(request.url).searchParams;
  // Mesma função da Vercel para as partidas de xadrez: o plano tem limite de funções.
  if (params.has("chess")) return chess.handle(request);
  if (params.has("stream")) return handleEvents(request);
  const identity = request.method === "DELETE" ? await identifyProfileAccount(request) : undefined;
  const response = await handleFeed(request);
  if (identity && response.ok) await chess.forget(identity.uid).catch(() => undefined);
  return response;
}
