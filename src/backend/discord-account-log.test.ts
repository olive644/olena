import { expect, it, vi } from "vitest";
import { createAccountLogHandler, type LogAccount } from "./discord-account-log";
import { PRIVACY_POLICY_VERSION } from "../domain/privacy-policy";

function setup() {
  const observe = vi.fn(async () => {});
  const farewell = vi.fn(async () => {});
  const now = Date.now();
  let account: LogAccount | undefined = {
    uid: "private-uid",
    authTime: Math.floor(now / 1000),
    provider: "google.com",
    createdAt: now,
    deleted: false,
    name: "Pessoa verificada",
  };
  let quota = true;
  const handler = createAccountLogHandler({
    secret: "test-only-log-key",
    now: () => now,
    allowedOrigins: ["https://app.test"],
    observe,
    farewell,
    identify: async () => account,
    consume: async () => quota,
  });
  return {
    observe,
    farewell,
    setAccount: (value: LogAccount | undefined) => {
      account = value;
    },
    noQuota: () => {
      quota = false;
    },
    call: (event = "login", consent = PRIVACY_POLICY_VERSION, origin = "https://app.test") =>
      handler(
        new Request("https://app.test/api/olena?action=account-log", {
          method: "POST",
          headers: { origin },
          body: JSON.stringify({ event, consent, uid: "forged-user", provider: "password" }),
        }),
      ),
    now,
  };
}
it("deriva conta e método do servidor, com referência no lugar do UID", async () => {
  const s = setup();
  expect((await s.call()).status).toBe(204);
  expect(s.observe).toHaveBeenCalledWith(
    expect.objectContaining({ name: "Pessoa verificada" }),
    expect.stringMatching(/^[a-f0-9]{16}$/),
    "Google",
  );
  expect(JSON.stringify(s.observe.mock.calls)).not.toContain("forged-user");
});
it("entrar, sair e usar só atualizam o acompanhamento", async () => {
  const s = setup();
  for (const event of ["login", "logout", "activity"])
    expect((await s.call(event)).status).toBe(204);
  expect(s.observe).toHaveBeenCalledTimes(3);
  expect(s.farewell).not.toHaveBeenCalled();
});
it("recusa origem, aceite antigo, identidade ausente, cota e tipo desconhecido", async () => {
  const s = setup();
  expect((await s.call("login", PRIVACY_POLICY_VERSION, "https://evil.test")).status).toBe(403);
  expect((await s.call("login", "old")).status).toBe(400);
  expect((await s.call("created")).status).toBe(400);
  s.setAccount(undefined);
  expect((await s.call()).status).toBe(401);
  s.noQuota();
  expect((await s.call()).status).toBe(429);
  expect(s.observe).not.toHaveBeenCalled();
});
it("exclusão exige conta comprovadamente ausente", async () => {
  const s = setup();
  expect((await s.call("deleted")).status).toBe(401);
  expect(s.farewell).not.toHaveBeenCalled();
  s.setAccount({ uid: "u", authTime: s.now / 1000, provider: "password", deleted: true });
  expect((await s.call("deleted")).status).toBe(204);
  expect(s.farewell).toHaveBeenCalledWith(expect.stringMatching(/^[a-f0-9]{16}$/));
});
it("falha ao registrar não vira sucesso", async () => {
  const s = setup();
  s.observe.mockRejectedValueOnce(new Error("offline"));
  expect((await s.call()).status).toBe(503);
  expect((await s.call()).status).toBe(204);
});
it("recusa login antigo ou método não suportado", async () => {
  const s = setup();
  s.setAccount({ uid: "u", authTime: s.now / 1000 - 901, provider: "google.com", deleted: false });
  expect((await s.call()).status).toBe(401);
  s.setAccount({ uid: "u", authTime: s.now / 1000, provider: "anonymous", deleted: false });
  expect((await s.call()).status).toBe(401);
});
