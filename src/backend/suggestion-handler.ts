import type { HandleIdentity } from "./profile-handle-handler.js";
import type { SuggestionCard } from "./notice-cards.js";

/** Os motivos que o app oferece. Os quatro primeiros falam de uma questão; o último é livre. */
export const SUGGESTION_REASONS = {
  answer: "A resposta está errada",
  text: "O texto está confuso",
  repeated: "Já vi esta pergunta",
  other: "Outro problema",
  idea: "Sugestão",
} as const;
export type SuggestionReason = keyof typeof SUGGESTION_REASONS;
export type Suggestion = Omit<SuggestionCard, "person">;

const field = (value: unknown, max: number) =>
  typeof value === "string" && value.length <= max ? value.trim() : undefined;

export function parseSuggestion(value: unknown): Suggestion | undefined {
  if (!value || typeof value !== "object" || Array.isArray(value)) return undefined;
  const body = value as Record<string, unknown>;
  if (Object.keys(body).some((key) => !["reason", "text", "question"].includes(key)))
    return undefined;
  const reason = body["reason"];
  if (typeof reason !== "string" || !Object.hasOwn(SUGGESTION_REASONS, reason)) return undefined;
  const text = field(body["text"] ?? "", 600);
  if (text === undefined) return undefined;
  let question: Suggestion["question"];
  if (body["question"] !== undefined) {
    const raw = body["question"] as Record<string, unknown> | null;
    const subject = field(raw?.["subject"], 120);
    const asked = field(raw?.["text"], 1000);
    const answer = field(raw?.["answer"], 400);
    if (!subject || !asked || !answer) return undefined;
    question = { subject, text: asked, answer };
  }
  // Sugestão precisa de texto; problema precisa da questão.
  if (reason === "idea" ? text.length < 3 : !question) return undefined;
  return { reason: SUGGESTION_REASONS[reason as SuggestionReason], text, question };
}

export function createSuggestionHandler(options: {
  allowedOrigins: readonly string[];
  identify(request: Request): Promise<HandleIdentity | undefined>;
  consume(uid: string): Promise<boolean>;
  send(identity: HandleIdentity, suggestion: Suggestion): Promise<void>;
}) {
  const reply = (status: number, error?: string) =>
    new Response(error ? JSON.stringify({ error }) : null, {
      status,
      headers: {
        "Cache-Control": "no-store",
        "X-Content-Type-Options": "nosniff",
        ...(error ? { "Content-Type": "application/json" } : {}),
      },
    });
  return async (request: Request): Promise<Response> => {
    if (request.method !== "POST") return reply(405, "Método não permitido.");
    if (!options.allowedOrigins.includes(request.headers.get("origin") ?? ""))
      return reply(403, "Origem não autorizada.");
    if (Number(request.headers.get("content-length") ?? 0) > 16_384)
      return reply(413, "Texto muito longo.");
    try {
      const identity = await options.identify(request);
      if (!identity || identity.anonymous) return reply(401, "Entre na conta para enviar.");
      const raw = await request.text();
      if (raw.length > 16_384) return reply(413, "Texto muito longo.");
      let suggestion: Suggestion | undefined;
      try {
        suggestion = parseSuggestion(JSON.parse(raw));
      } catch {
        suggestion = undefined;
      }
      if (!suggestion) return reply(400, "Sugestão inválida.");
      if (!(await options.consume(identity.uid)))
        return reply(429, "Você já enviou bastante por hoje. Tente amanhã.");
      await options.send(identity, suggestion);
      return reply(204);
    } catch {
      return reply(503, "Não foi possível enviar agora. Tente novamente.");
    }
  };
}
