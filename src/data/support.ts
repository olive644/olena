import { uiText } from "../i18n/runtime.js";
import { getFirebaseAccountServices } from "./firebase-account";
import type { SupportFeed, SupportTicket } from "../domain/support";

function isTicket(value: unknown): value is SupportTicket {
  if (!value || typeof value !== "object") return false;
  const ticket = value as Record<string, unknown>;
  return (
    typeof ticket["id"] === "string" &&
    /^[a-f0-9]{64}$/.test(ticket["id"]) &&
    Number.isFinite(ticket["updatedAt"]) &&
    (!("closedAt" in ticket) || Number.isFinite(ticket["closedAt"])) &&
    Array.isArray(ticket["messages"]) &&
    ticket["messages"].length <= 100 &&
    ticket["messages"].every((m: unknown) =>
      Boolean(
        m &&
        typeof m === "object" &&
        "id" in m &&
        typeof m.id === "string" &&
        "text" in m &&
        typeof m.text === "string" &&
        m.text.length <= 2000 &&
        "at" in m &&
        Number.isFinite(m.at) &&
        "from" in m &&
        ["user", "team"].includes(String(m.from)),
      ),
    )
  );
}
export async function requestSupport(
  options: {
    operation?: "open" | "close" | "reopen";
    ticket?: string;
    inbox?: boolean;
    text?: string;
    requestId?: string;
    discordConsent?: boolean;
  } = {},
  signal?: AbortSignal,
): Promise<SupportFeed> {
  const { auth } = await getFirebaseAccountServices();
  await auth.authStateReady();
  const user = auth.currentUser;
  if (!user || user.isAnonymous) throw new Error(uiText(1087));
  const token = await user.getIdToken();
  if (auth.currentUser?.uid !== user.uid) throw new Error(uiText(1088));
  const query = new URLSearchParams({ action: "support" });
  if (options.ticket) query.set("ticket", options.ticket);
  if (options.inbox) query.set("inbox", "1");
  const response = await fetch(`/api/olena?${query}`, {
    method: options.text !== undefined || options.operation ? "POST" : "GET",
    headers: { Authorization: `Bearer ${token}`, "Content-Type": "application/json" },
    signal: AbortSignal.any([AbortSignal.timeout(15000), ...(signal ? [signal] : [])]),
    cache: "no-store",
    ...(options.text !== undefined || options.operation
      ? {
          body: JSON.stringify(
            options.operation
              ? { operation: options.operation }
              : {
                  text: options.text,
                  requestId: options.requestId,
                  discordConsent: options.discordConsent,
                },
          ),
        }
      : {}),
  });
  const body: unknown = await response.json();
  if (auth.currentUser?.uid !== user.uid) throw new Error(uiText(1088));
  if (!response.ok)
    throw new Error(
      body && typeof body === "object" && "error" in body && typeof body.error === "string"
        ? body.error
        : uiText(1089),
    );
  if (
    !body ||
    typeof body !== "object" ||
    !("staff" in body) ||
    typeof body.staff !== "boolean" ||
    ("discordAvailable" in body && typeof body.discordAvailable !== "boolean") ||
    ("deliveryPending" in body && typeof body.deliveryPending !== "boolean") ||
    ("ticket" in body && !isTicket(body.ticket)) ||
    ("inbox" in body &&
      (!Array.isArray(body.inbox) ||
        body.inbox.length > 50 ||
        !body.inbox.every((item: unknown) =>
          Boolean(
            item &&
            typeof item === "object" &&
            "id" in item &&
            typeof item.id === "string" &&
            /^[a-f0-9]{64}$/.test(item.id) &&
            "updatedAt" in item &&
            Number.isFinite(item.updatedAt),
          ),
        )))
  )
    throw new Error(uiText(1090));
  return body as SupportFeed;
}
