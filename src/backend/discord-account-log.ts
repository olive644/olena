import { createHmac } from "node:crypto";
import { PRIVACY_POLICY_VERSION } from "../domain/privacy-policy.js";

export type LogAccount = {
  uid: string;
  authTime: number;
  provider: string;
  createdAt?: number;
  deleted: boolean;
  name?: string;
};
type Dependencies = {
  /** Registra a visita e, se a conta for nova, avisa. */
  observe: (account: LogAccount, reference: string, method: string) => Promise<void>;
  farewell: (reference: string) => Promise<void>;
  identify: (request: Request, deleted: boolean) => Promise<LogAccount | undefined>;
  consume: (request: Request, uid?: string) => Promise<boolean>;
  allowedOrigins: readonly string[];
  secret: string;
  now?: () => number;
};
export const ACCOUNT_METHODS: Readonly<Record<string, string>> = {
  "google.com": "Google",
  password: "E-mail e senha",
  custom: "Discord",
};

/** Pseudônimo da conta: 16 caracteres que só o servidor consegue refazer. */
export const accountReference = (secret: string, uid: string) =>
  createHmac("sha256", secret).update(uid).digest("hex").slice(0, 16);

/**
 * Aviso vindo do site. Entrar e sair só atualizam o acompanhamento: o canal recebe conta criada, conta
 * apagada e sete dias sem aparecer. O app não usa esta rota (ver account-notices.ts).
 */
export function createAccountLogHandler(deps: Dependencies) {
  const clock = deps.now ?? Date.now;
  const reply = (status: number) =>
    new Response(null, { status, headers: { "Cache-Control": "no-store" } });
  return async (request: Request): Promise<Response> => {
    if (request.method !== "POST") return reply(405);
    if (!deps.allowedOrigins.includes(request.headers.get("origin") ?? "")) return reply(403);
    if (!deps.secret) return reply(503);
    try {
      if (!(await deps.consume(request))) return reply(429);
      const raw = await request.text();
      if (raw.length > 512) return reply(413);
      let body: { event?: unknown; consent?: unknown };
      try {
        body = JSON.parse(raw) as typeof body;
      } catch {
        return reply(400);
      }
      if (
        !body ||
        !["login", "logout", "deleted", "activity"].includes(String(body.event)) ||
        body.consent !== PRIVACY_POLICY_VERSION
      )
        return reply(400);
      const account = await deps.identify(request, body.event === "deleted");
      if (
        !account ||
        account.deleted !== (body.event === "deleted") ||
        !Object.hasOwn(ACCOUNT_METHODS, account.provider)
      )
        return reply(401);
      const age = clock() / 1000 - account.authTime;
      if (!Number.isFinite(age) || age < 0 || (body.event === "login" && age > 900))
        return reply(401);
      if (!(await deps.consume(request, account.uid))) return reply(429);
      const reference = accountReference(deps.secret, account.uid);
      if (body.event === "deleted") await deps.farewell(reference);
      else await deps.observe(account, reference, ACCOUNT_METHODS[account.provider]!);
      return reply(204);
    } catch {
      return reply(503);
    }
  };
}

export function accountLogName(name?: string) {
  return (
    [...(name ?? "")]
      .map((char) => {
        const code = char.codePointAt(0)!;
        return code < 32 || code === 127 ? " " : char;
      })
      .join("")
      .trim()
      .slice(0, 100) || "Nome não informado"
  );
}
