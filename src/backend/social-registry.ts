import { createFirebaseAccessTokenProvider } from "./firebase-realtime-store.js";
import type { SocialState } from "./profile-social-handler.js";
import { createRevisionCache } from "./revision-cache.js";

const databaseUrl = process.env["FIREBASE_DATABASE_URL"] ?? "";

/** O registro de amigos e perfis públicos, com uma cópia por instância para todas as rotas. */
export const socialRegistry = createRevisionCache<SocialState>({
  url: `${databaseUrl}/privateProfileSocial.json`,
  revisionUrl: `${databaseUrl}/privateProfileSocialRevision.json`,
  token: createFirebaseAccessTokenProvider({
    databaseUrl,
    serviceAccount: {
      clientEmail: process.env["FIREBASE_CLIENT_EMAIL"] ?? "",
      privateKey: (process.env["FIREBASE_PRIVATE_KEY"] ?? "").replace(/\\n/g, "\n"),
    },
  }),
  empty: () => ({ accounts: {} }),
});
