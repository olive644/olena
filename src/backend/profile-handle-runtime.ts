import { waitUntil } from "@vercel/functions";
import { parseAllowedOrigins } from "../domain/site-origins.js";
import { createFirebaseAccountIdentity } from "./firebase-account-identity.js";
import {
  createFirebaseAccessTokenProvider,
  createFirebaseRealtimeStore,
} from "./firebase-realtime-store.js";
import type { SeenAccount } from "./account-inactivity.js";
import {
  createProfileHandleHandler,
  type HandleIdentity,
  type HandleRegistry,
} from "./profile-handle-handler.js";
import { checkRateLimit } from "./rate-limit.js";
import { createRevisionCache } from "./revision-cache.js";

const config = {
  databaseUrl: process.env["FIREBASE_DATABASE_URL"] ?? "",
  serviceAccount: {
    clientEmail: process.env["FIREBASE_CLIENT_EMAIL"] ?? "",
    privateKey: (process.env["FIREBASE_PRIVATE_KEY"] ?? "").replace(/\\n/g, "\n"),
  },
};
const token = createFirebaseAccessTokenProvider(config);
const rateStore = createFirebaseRealtimeStore(config);
const identity = createFirebaseAccountIdentity(process.env["VITE_FIREBASE_PROJECT_ID"] ?? "");
export const profileAllowedOrigins = [
  ...parseAllowedOrigins(process.env["HELENA_ALLOWED_ORIGINS"]),
  ...[process.env["VERCEL_URL"], process.env["VERCEL_BRANCH_URL"]]
    .filter(Boolean)
    .map((host) => `https://${host}`),
]
  .map((value) => value.trim())
  .filter(Boolean);
export async function identifyProfileAccount(request: Request) {
  const verified = await identity(request);
  if (!verified || verified.anonymous) return undefined;
  // Consulta atual impede reservar com token de conta removida/desativada.
  const response = await fetch(
    `https://identitytoolkit.googleapis.com/v1/accounts:lookup?key=${encodeURIComponent(process.env["VITE_FIREBASE_API_KEY"] ?? "")}`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ idToken: request.headers.get("authorization")!.slice(7) }),
    },
  );
  if (!response.ok) return undefined;
  const payload = (await response.json()) as {
    users?: {
      localId?: string;
      disabled?: boolean;
      email?: string;
      emailVerified?: boolean;
      createdAt?: string;
      displayName?: string;
    }[];
  };
  const user = payload.users?.[0];
  if (!user || user.localId !== verified.uid || user.disabled) return undefined;
  return {
    uid: verified.uid,
    authTime: verified.authTime,
    anonymous: false,
    emailVerified: user.emailVerified === true,
    ...(user.email ? { email: user.email } : {}),
    ...(user.createdAt ? { createdAt: Number(user.createdAt) } : {}),
    ...(user.displayName ? { name: user.displayName } : {}),
    ...(verified.signInProvider ? { provider: verified.signInProvider } : {}),
  };
}
/** Avisos de conta para a equipe, depois da resposta e sem poder derrubá-la. */
export function noticeSeen(
  account: HandleIdentity,
  seen: Pick<SeenAccount, "name" | "handle" | "profile">,
) {
  if (process.env["DISCORD_ACCOUNT_LOG_ENABLED"] !== "true") return;
  waitUntil(
    import("./discord-account-log-runtime.js")
      .then(({ noticeAccountSeen }) => noticeAccountSeen(account, seen))
      .catch(() => undefined),
  );
  waitUntil(
    import("./discord-community-runtime.js")
      .then(({ ensureTagPanel }) => ensureTagPanel())
      .catch(() => undefined),
  );
}
/** Nomes de usuário de todas as contas, com a cópia compartilhada pelas rotas de perfil e de amigos. */
export const handleRegistry = createRevisionCache<HandleRegistry>({
  url: `${config.databaseUrl}/privateProfileHandles.json`,
  revisionUrl: `${config.databaseUrl}/privateProfileHandlesRevision.json`,
  token,
  empty: () => ({}),
});
export const handleProfileHandle = createProfileHandleHandler({
  ownerEmail: process.env["CREKS_OWNER_EMAIL"] ?? "",
  allowedOrigins: profileAllowedOrigins,
  identify: identifyProfileAccount,
  async afterDelete(request) {
    const { handleProfileSocial } = await import("./profile-social-runtime.js");
    const response = await handleProfileSocial(request);
    if (!response.ok) throw new Error("delete-social");
    const account = await identifyProfileAccount(request);
    if (!account) throw new Error("support-delete-identity");
    const { removeSupportAccount } = await import("./support-runtime.js");
    await removeSupportAccount(account.uid);
    const { removeAccountDevices } = await import("./account-devices-runtime.js");
    await removeAccountDevices(account.uid);
  },
  seen: (account, handle) => noticeSeen(account, { handle }),
  consume: (uid) => checkRateLimit(rateStore, "profile-handles-minute", uid, 30, 60),
  // Reservar ou apagar baixa o registro inteiro (cerca de 1 MB com 10 mil @). Por isso há teto por
  // conta e um teto global por dia, para uma conta ou algumas poucas não gastarem o limite de
  // download do banco. O teto global de 2.000 é um valor de proteção, ajustável pelo uso real.
  async consumeWrite(uid) {
    return (
      (await checkRateLimit(rateStore, "profile-handles-write-minute", uid, 6, 60)) &&
      (await checkRateLimit(rateStore, "profile-handles-write-day", uid, 60, 86400)) &&
      (await checkRateLimit(rateStore, "profile-handles-write-global", "all", 2000, 86400))
    );
  },
  // Perguntar se um @ está livre usa a cópia compartilhada do registro. O teto por conta cobre quem
  // escolhe com calma; o global segura muitas contas juntas.
  async consumeCheck(uid) {
    return (
      (await checkRateLimit(rateStore, "profile-handles-check-day", uid, 150, 86400)) &&
      (await checkRateLimit(rateStore, "profile-handles-check-global", "all", 5000, 86400))
    );
  },
  store: {
    async readOne(key) {
      const response = await fetch(`${config.databaseUrl}/privateProfileHandles/${key}.json`, {
        headers: { Authorization: `Bearer ${await token()}` },
      });
      if (!response.ok) throw new Error("read");
      const value = (await response.json()) as { username?: unknown } | null;
      return typeof value?.username === "string" ? { username: value.username } : undefined;
    },
    read: handleRegistry.read,
    write: handleRegistry.write,
  },
});
