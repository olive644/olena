import { createHash } from "node:crypto";
import { discordSupport, queueSupportDiscordRemoval } from "./support-discord-runtime.js";
import { createFirebaseRealtimeStore } from "./firebase-realtime-store.js";
import { identifyProfileAccount, profileAllowedOrigins } from "./profile-handle-runtime.js";
import { checkRateLimit } from "./rate-limit.js";
import { createSupportHandler, deleteSupportAccount } from "./support-handler.js";

const store = createFirebaseRealtimeStore({
  databaseUrl: process.env["FIREBASE_DATABASE_URL"] ?? "",
  serviceAccount: {
    clientEmail: process.env["FIREBASE_CLIENT_EMAIL"] ?? "",
    privateKey: (process.env["FIREBASE_PRIVATE_KEY"] ?? "").replace(/\\n/g, "\n"),
  },
});
// Identidade fixa autorizada pelo proprietário. Nunca dar papel de atendente por @ editável.
const STAFF_HASHES = ["b1f899ba2ec489824196d6dfa851c7216e75843a99d1fbd421d02f32a5dfa26a"];
export const handleSupport = createSupportHandler({
  store,
  ...(discordSupport ? { discord: discordSupport } : {}),
  identify: identifyProfileAccount,
  allowedOrigins: profileAllowedOrigins,
  staffHashes: STAFF_HASHES,
  consume: async (uid, write) =>
    (await checkRateLimit(
      store,
      write ? "support-write-minute" : "support-read-minute",
      uid,
      write ? 10 : 30,
      60,
    )) &&
    (!write || (await checkRateLimit(store, "support-write-day", uid, 60, 86400))) &&
    (await checkRateLimit(store, "support-global-minute", "all", 1000, 60)) &&
    (!write || (await checkRateLimit(store, "support-global-write-day", "all", 2000, 86400))),
});
export async function removeSupportAccount(uid: string) {
  const id = createHash("sha256").update(uid).digest("hex");
  const saved = await store.get(`privateSupport/tickets/${id}`);
  const ticket = saved
    ? (JSON.parse(saved) as { pastThreads?: string[]; discord?: { threadId?: string } })
    : undefined;
  for (const threadId of [...(ticket?.pastThreads ?? []), ticket?.discord?.threadId])
    if (threadId) await queueSupportDiscordRemoval(threadId);
  return deleteSupportAccount(store, uid);
}
