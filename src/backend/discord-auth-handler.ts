import { createHash, randomBytes } from "node:crypto";
import type { KvStore } from "./kv-store.js";
import { clientAddress } from "./client-address.js";
import { checkRateLimit } from "./rate-limit.js";

type DiscordIdentity = { id: string; name: string; email?: string; verified?: boolean };
type AuthRecord = {
  binding: string;
  uid?: string;
  linked?: boolean;
  verifier?: string;
  /** Fluxo do aplicativo: sem cookie, preso a um segredo que só o app tem. */
  app?: boolean;
  profile?: DiscordIdentity;
};
type Dependencies = {
  clientId: string;
  clientSecret: string;
  origin: string;
  allowedOrigins: readonly string[];
  store: KvStore;
  fetchImpl?: typeof fetch;
  identify: (request: Request) => Promise<{ uid: string; authTime?: number } | undefined>;
  now?: () => number;
  resolve: (profile: DiscordIdentity, linkUid?: string) => Promise<string>;
  mint: (uid: string) => Promise<string>;
};
const COOKIE = "__Host-olena_discord_oauth";
// Vincular um método dá acesso permanente à conta, então exige o mesmo login recente da desvinculação.
const RECENT_LOGIN_SECONDS = 240;
/** Endereço de retorno do app Android. O código que ele leva não vale sem o segredo do app. */
export const DISCORD_APP_REDIRECT = "olenastudy://discord";
const nonce = () => randomBytes(32).toString("base64url");
const digest = (value: string) => createHash("sha256").update(value).digest("hex");
const isNonce = (value: string | null): value is string =>
  !!value && /^[A-Za-z0-9_-]{43}$/.test(value);
const challengeOf = (secret: string) => createHash("sha256").update(secret).digest("base64url");

export function createDiscordAuthHandler(deps: Dependencies) {
  const fetcher = deps.fetchImpl ?? fetch;
  const clock = deps.now ?? Date.now;
  const configured = !!deps.clientId && !!deps.clientSecret && /^https:\/\//.test(deps.origin);
  const callback = `${deps.origin}/api/olena?action=account-auth&step=callback`;
  const headers = {
    "Cache-Control": "no-store",
    "Referrer-Policy": "no-referrer",
    "X-Content-Type-Options": "nosniff",
  };
  const json = (status: number, body: unknown, extra: Record<string, string> = {}) =>
    new Response(JSON.stringify(body), {
      status,
      headers: { ...headers, "Content-Type": "application/json", ...extra },
    });
  const cookie = (value: string, maxAge = 600) =>
    `${COOKIE}=${value}; Path=/; HttpOnly; Secure; SameSite=Lax; Max-Age=${maxAge}`;
  async function consume(key: string, binding: string): Promise<AuthRecord | undefined> {
    const entry = await deps.store.readVersion!(key);
    if (!entry.value || entry.value === "used") return undefined;
    const record: AuthRecord = JSON.parse(entry.value);
    if (record.binding !== binding) return undefined;
    return (await deps.store.compareAndSet!(key, "used", 600, entry.version)) ? record : undefined;
  }
  return async (request: Request): Promise<Response> => {
    const url = new URL(request.url);
    const step = url.searchParams.get("step");
    if (request.method === "GET" && step === "status") return json(200, { discord: configured });
    if (!configured) return json(503, { error: "provider-unavailable" });
    if (request.method !== (step === "callback" ? "GET" : "POST"))
      return json(405, { error: "method" });
    if (step !== "callback" && !deps.allowedOrigins.includes(request.headers.get("origin") ?? ""))
      return json(403, { error: "origin" });
    const cookieValue =
      request.headers
        .get("cookie")
        ?.split(";")
        .map((part) => part.trim())
        .find((part) => part.startsWith(`${COOKIE}=`))
        ?.slice(COOKIE.length + 1) ?? "";
    try {
      // O início de cada login tem limite próprio por endereço. O retorno e a troca têm outro, bem mais
      // folgado, para uma turma atrás do mesmo IP conseguir entrar. O teto global do dia só é gasto por
      // um início já validado (abaixo): antes, qualquer pedido inválido contava, e 2.000 deles, sem
      // conta e de um IP só, derrubavam o login pelo Discord de todo mundo até o dia seguinte.
      const address = clientAddress(request);
      const within = (name: string, limit: number, seconds: number) =>
        checkRateLimit(deps.store, "room-limits", `${name}:${address}`, limit, seconds);
      if (
        address !== undefined &&
        !(step === "start"
          ? (await within("account-auth", 60, 600)) &&
            (await within("account-auth-day", 300, 86400))
          : await within("account-auth-return", 600, 600))
      )
        return json(429, { error: "rate-limit" });
      if (step === "start") {
        if (url.origin !== deps.origin) return json(503, { error: "canonical-origin-required" });
        const identity = request.headers.has("authorization")
          ? await deps.identify(request)
          : undefined;
        if (request.headers.has("authorization") && !identity)
          return json(401, { error: "identity" });
        if (
          identity &&
          !(
            typeof identity.authTime === "number" &&
            identity.authTime <= clock() / 1000 &&
            clock() / 1000 - identity.authTime < RECENT_LOGIN_SECONDS
          )
        )
          return json(401, { error: "recent-login" });
        const app = url.searchParams.get("app");
        if (app !== null && !isNonce(app)) return json(400, { error: "app" });
        if (!(await checkRateLimit(deps.store, "room-limits", "account-auth:global", 2000, 86400)))
          return json(429, { error: "rate-limit" });
        const state = nonce();
        const secret = nonce();
        const verifier = nonce();
        await deps.store.set(
          `room-limits/oauth-state-${digest(state)}`,
          JSON.stringify({
            binding: app ?? digest(secret),
            ...(app ? { app: true } : {}),
            verifier,
            ...(identity ? { uid: identity.uid } : {}),
          }),
          600,
        );
        const authorize = new URL("https://discord.com/oauth2/authorize");
        authorize.search = new URLSearchParams({
          client_id: deps.clientId,
          response_type: "code",
          scope: "identify email",
          redirect_uri: callback,
          state,
          prompt: "consent",
          code_challenge: createHash("sha256").update(verifier).digest("base64url"),
          code_challenge_method: "S256",
        }).toString();
        return json(
          200,
          { url: authorize.toString() },
          app ? {} : { "Set-Cookie": cookie(secret) },
        );
      }
      if (step === "callback") {
        const state = url.searchParams.get("state");
        if (!isNonce(state)) return json(403, { error: "state" });
        const key = `room-limits/oauth-state-${digest(state)}`;
        const pending = await deps.store.readVersion!(key);
        const saved: AuthRecord | undefined =
          pending.value && pending.value !== "used" ? JSON.parse(pending.value) : undefined;
        if (!saved?.app && !isNonce(cookieValue)) return json(403, { error: "session" });
        const record = await consume(key, saved?.app ? saved.binding : digest(cookieValue));
        if (!record) return json(403, { error: "state" });
        const back = (location: string) =>
          new Response(null, {
            status: 303,
            headers: {
              ...headers,
              Location: location,
              ...(record.app ? {} : { "Set-Cookie": cookie("", 0) }),
            },
          });
        const failure = (association = false) => {
          const reason = association ? "discord-link" : "discord";
          return back(
            record.app
              ? `${DISCORD_APP_REDIRECT}?error=${reason}`
              : `${deps.origin}/?login=1&authError=${reason}`,
          );
        };
        if (url.searchParams.has("error")) return failure();
        const code = url.searchParams.get("code");
        if (
          !code ||
          code.length > 2048 ||
          !isNonce(record.verifier ?? null) ||
          url.searchParams.get("iss") !== "https://discord.com"
        )
          return failure();
        const response = await fetcher("https://discord.com/api/oauth2/token", {
          method: "POST",
          headers: { "Content-Type": "application/x-www-form-urlencoded" },
          body: new URLSearchParams({
            client_id: deps.clientId,
            client_secret: deps.clientSecret,
            code_verifier: record.verifier!,
            grant_type: "authorization_code",
            code,
            redirect_uri: callback,
          }),
          signal: AbortSignal.timeout(10000),
        });
        if (!response.ok) return failure();
        const token: unknown = await response.json();
        if (
          !token ||
          typeof token !== "object" ||
          !("access_token" in token) ||
          typeof token.access_token !== "string" ||
          !("token_type" in token) ||
          String(token.token_type).toLowerCase() !== "bearer"
        )
          return failure();
        const profileResponse = await fetcher("https://discord.com/api/v10/users/@me", {
          headers: { Authorization: `Bearer ${token.access_token}` },
          signal: AbortSignal.timeout(10000),
        });
        if (!profileResponse.ok) return failure();
        const profile: unknown = await profileResponse.json();
        if (
          !profile ||
          typeof profile !== "object" ||
          !("id" in profile) ||
          typeof profile.id !== "string" ||
          !/^\d{17,20}$/.test(profile.id) ||
          !("username" in profile) ||
          typeof profile.username !== "string"
        )
          return failure();
        const identity: DiscordIdentity = {
          id: profile.id,
          name: profile.username.slice(0, 80),
          ...("email" in profile && typeof profile.email === "string" && profile.email.length <= 320
            ? { email: profile.email, verified: "verified" in profile && profile.verified === true }
            : {}),
        };
        const exchange = nonce();
        const exchangeKey = `room-limits/oauth-exchange-${digest(exchange)}`;
        // No app, nada é criado ou associado aqui: quem abriu o endereço de autorização pode não
        // ser quem pediu. A conta só é resolvida na troca, por quem provar o segredo do app.
        if (record.app) {
          await deps.store.set(
            exchangeKey,
            JSON.stringify({
              binding: record.binding,
              app: true,
              profile: identity,
              ...(record.uid ? { uid: record.uid } : {}),
            }),
            60,
          );
          return back(`${DISCORD_APP_REDIRECT}?code=${exchange}`);
        }
        let uid: string;
        try {
          uid = await deps.resolve(identity, record.uid);
        } catch (cause) {
          if (cause instanceof Error && cause.message === "email-association-required")
            return failure(true);
          throw cause;
        }
        await deps.store.set(
          exchangeKey,
          JSON.stringify({ binding: record.binding, uid, linked: !!record.uid }),
          60,
        );
        return back(`${deps.origin}/?login=1&discord=${exchange}`);
      }
      if (step === "exchange") {
        // A requisição só transporta o código descartável, nunca o token do Discord.
        const code = url.searchParams.get("code");
        if (!isNonce(code)) return json(400, { error: "code" });
        const secret = request.headers.get("x-olena-app-secret");
        if (secret !== null) {
          if (!isNonce(secret)) return json(403, { error: "session" });
          const record = await consume(
            `room-limits/oauth-exchange-${digest(code)}`,
            challengeOf(secret),
          );
          if (!record?.app || !record.profile) return json(403, { error: "code" });
          // Associar exige que a troca venha da mesma conta que pediu.
          if (record.uid && (await deps.identify(request))?.uid !== record.uid)
            return json(401, { error: "identity" });
          try {
            const uid = await deps.resolve(record.profile, record.uid);
            return json(200, { token: await deps.mint(uid), linked: !!record.uid });
          } catch (cause) {
            if (cause instanceof Error && cause.message === "email-association-required")
              return json(409, { error: "discord-link" });
            throw cause;
          }
        }
        if (!isNonce(cookieValue)) return json(403, { error: "session" });
        const record = await consume(
          `room-limits/oauth-exchange-${digest(code)}`,
          digest(cookieValue),
        );
        if (!record?.uid) return json(403, { error: "code" });
        return json(
          200,
          { token: await deps.mint(record.uid), linked: record.linked === true },
          { "Set-Cookie": cookie("", 0) },
        );
      }
      return json(400, { error: "step" });
    } catch {
      return json(503, { error: "authentication-unavailable" });
    }
  };
}
