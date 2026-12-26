import { expect, it, vi } from "vitest";
import { createSuggestionHandler, parseSuggestion } from "./suggestion-handler";

const question = { subject: "Matemática", text: "Quanto é 2 + 2?", answer: "4" };
function setup() {
  const send = vi.fn(async () => {});
  const consume = vi.fn(async () => true);
  const handler = createSuggestionHandler({
    allowedOrigins: ["https://app.test"],
    identify: async (request) =>
      request.headers.has("authorization")
        ? { uid: "u", anonymous: false, emailVerified: true }
        : undefined,
    consume,
    send,
  });
  const call = (body: unknown, headers: Record<string, string> = {}) =>
    handler(
      new Request("https://app.test/api/olena?action=suggestion", {
        method: "POST",
        headers: { origin: "https://app.test", authorization: "Bearer x", ...headers },
        body: JSON.stringify(body),
      }),
    );
  return { call, send, consume, handler };
}
it("aceita sugestão com texto e problema com a questão", async () => {
  const s = setup();
  expect((await s.call({ reason: "idea", text: "Mais estradas" })).status).toBe(204);
  expect((await s.call({ reason: "answer", text: "", question })).status).toBe(204);
  expect(s.send).toHaveBeenLastCalledWith(expect.anything(), {
    reason: "A resposta está errada",
    text: "",
    question,
  });
});
it("recusa o que está incompleto, longo ou fora do formato", () => {
  for (const body of [
    null,
    { reason: "idea", text: " " },
    { reason: "answer", text: "sem questão" },
    { reason: "toString", text: "oi oi" },
    { reason: "idea", text: "a".repeat(601) },
    { reason: "idea", text: "abc", uid: "outro" },
    { reason: "idea", text: "abc", question: { subject: "x" } },
  ])
    expect(parseSuggestion(body)).toBeUndefined();
});
it("exige origem, conta e cota, e não finge envio quando o Discord falha", async () => {
  const s = setup();
  const idea = { reason: "idea", text: "Mais estradas" };
  expect((await s.call(idea, { origin: "https://evil.test" })).status).toBe(403);
  s.consume.mockResolvedValueOnce(false);
  expect((await s.call(idea)).status).toBe(429);
  expect(s.send).not.toHaveBeenCalled();
  s.send.mockRejectedValueOnce(new Error("offline"));
  expect((await s.call(idea)).status).toBe(503);
  const anonymous = new Request("https://app.test", {
    method: "POST",
    headers: { origin: "https://app.test" },
    body: "{}",
  });
  expect((await s.handler(anonymous)).status).toBe(401);
});
