import {
  OLENA_API_VERSION,
  isOlenaIslandId,
  olenaCatalog,
  olenaIslands,
  olenaMethodologies,
  type OlenaApiError,
  type OlenaErrorCode,
} from "../domain/olena.js";
import { clientAddress } from "./client-address.js";
import { mathResponse } from "./math-handler.js";
import { createMemoryRateLimit } from "./memory-rate-limit.js";

const allowCompute = createMemoryRateLimit(120, 60_000);

function json(status: number, body: unknown): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
      "X-Olena-API-Version": String(OLENA_API_VERSION),
      "X-Content-Type-Options": "nosniff",
      "Referrer-Policy": "no-referrer",
    },
  });
}

function error(status: number, code: OlenaErrorCode, message: string): Response {
  const body: OlenaApiError = { version: OLENA_API_VERSION, error: { code, message } };
  return json(status, body);
}

/** Catálogo e desafios matemáticos calculados, sem provedor de IA ou escrita no servidor. */
export async function handleOlena(request: Request): Promise<Response> {
  const url = new URL(request.url);
  if (["english", "math", "onboarding"].includes(url.searchParams.get("action") ?? "")) {
    const address = clientAddress(request);
    if (address && !allowCompute(address)) {
      const response = json(429, { error: "Muitos pedidos. Aguarde um minuto e tente novamente." });
      response.headers.set("Retry-After", "60");
      return response;
    }
  }
  if (url.searchParams.get("action") === "english") {
    if (
      [...url.searchParams.keys()].some((key) => key !== "action") ||
      url.searchParams.getAll("action").length !== 1
    )
      return error(400, "invalid_request", "Parâmetros inválidos.");
    const { englishResponse } = await import("./english-handler.js");
    const result = await englishResponse(request);
    const response = json(result.status, result.body);
    if (result.status === 405) response.headers.set("Allow", "POST");
    return response;
  }
  if (url.searchParams.get("action") === "online-presence") {
    const { handleOnlinePresence } = await import("./online-presence-runtime.js");
    return handleOnlinePresence(request);
  }
  if (url.searchParams.get("action") === "account-inactivity") {
    const { handleAccountInactivity } = await import("./discord-account-log-runtime.js");
    return handleAccountInactivity(request);
  }
  if (url.searchParams.get("action") === "account-log") {
    const { handleAccountLog } = await import("./discord-account-log-runtime.js");
    return handleAccountLog(request);
  }
  if (url.searchParams.get("action") === "account-auth") {
    const { handleDiscordAuth } = await import("./discord-auth-runtime.js");
    return handleDiscordAuth(request);
  }
  if (url.searchParams.get("action") === "onboarding") {
    const { handleOnboarding } = await import("./onboarding-handler.js");
    return handleOnboarding(request);
  }
  if (url.searchParams.get("action") === "discord-interactions") {
    const { handleDiscordInteractions } = await import("./discord-interactions-runtime.js");
    return handleDiscordInteractions(request);
  }
  if (url.searchParams.get("action") === "support-delivery") {
    const { handleSupportDelivery } = await import("./support-discord-runtime.js");
    return handleSupportDelivery(request);
  }
  if (url.searchParams.get("action") === "suggestion") {
    const { handleSuggestion } = await import("./discord-community-runtime.js");
    return handleSuggestion(request);
  }
  if (url.searchParams.get("action") === "support") {
    const { handleSupport } = await import("./support-runtime.js");
    return handleSupport(request);
  }
  if (url.searchParams.get("action") === "profile-completion") {
    const { handleProfileCompletion } = await import("./profile-completion-runtime.js");
    return handleProfileCompletion(request);
  }
  if (url.searchParams.get("action") === "math") {
    if (
      [...url.searchParams.keys()].some((key) => !["action", "version"].includes(key)) ||
      url.searchParams.getAll("action").length !== 1 ||
      url.searchParams.getAll("version").length > 1 ||
      (url.searchParams.has("version") &&
        !["1", "2", "3", "4", "5"].includes(url.searchParams.get("version")!))
    )
      return error(400, "invalid_request", "Parâmetros inválidos.");
    const mathVersion =
      url.searchParams.get("version") === "5"
        ? 5
        : url.searchParams.get("version") === "4"
          ? 4
          : url.searchParams.get("version") === "3"
            ? 3
            : url.searchParams.get("version") === "2"
              ? 2
              : 1;
    const result = await mathResponse(request, mathVersion);
    const response = json(result.status, result.body);
    response.headers.set("X-Olena-API-Version", String(mathVersion));
    if (result.status === 405) response.headers.set("Allow", "POST");
    return response;
  }
  if (request.method !== "GET") {
    const response = error(405, "method_not_allowed", "Método não permitido.");
    response.headers.set("Allow", "GET");
    return response;
  }
  const parameters = new URL(request.url).searchParams;
  if (
    [...parameters.keys()].some((key) => !["version", "action", "island"].includes(key)) ||
    ["version", "action", "island"].some((key) => parameters.getAll(key).length > 1)
  )
    return error(400, "invalid_request", "Parâmetros inválidos.");
  if (parameters.has("version") && parameters.get("version") !== String(OLENA_API_VERSION))
    return error(400, "unsupported_version", "Versão da API não suportada.");

  const action = parameters.get("action") ?? "catalog";
  if (!["catalog", "islands", "methodologies"].includes(action))
    return error(404, "not_found", "Capacidade não disponível.");
  const island = parameters.get("island");
  if (island !== null && (action !== "methodologies" || !isOlenaIslandId(island)))
    return error(400, "invalid_request", "Ilha ou filtro inválido.");

  if (action === "catalog") return json(200, olenaCatalog());
  if (action === "islands")
    return json(200, { version: OLENA_API_VERSION, islands: olenaIslands() });
  return json(200, {
    version: OLENA_API_VERSION,
    status: "foundation",
    methodologies: olenaMethodologies(isOlenaIslandId(island) ? island : undefined),
  });
}
