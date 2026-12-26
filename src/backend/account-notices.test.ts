import { readFile } from "node:fs/promises";
import { afterEach, beforeEach, expect, it, vi } from "vitest";

vi.mock("./rate-limit", () => ({ checkRateLimit: async () => true }));
vi.mock("./firebase-realtime-store", () => ({
  createFirebaseAccessTokenProvider: () => async () => "admin-token",
  createFirebaseRealtimeStore: () => ({}),
}));
const GUILD = "1562664412530085908";
const CATEGORY = "1562664695339417672";

function world(options: { art?: boolean; publicChannel?: boolean; noAttach?: boolean } = {}) {
  let entry: unknown = null;
  let version = 0;
  const messages: RequestInit[] = [];
  vi.stubGlobal(
    "fetch",
    vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      if (url.startsWith("https://db.test/")) {
        if (init?.method === "PUT") {
          entry = JSON.parse(String(init.body));
          version++;
        }
        return Response.json(entry, { headers: { etag: String(version) } });
      }
      if (url.startsWith("https://www.olenastudy.com.br/"))
        return options.art === false
          ? new Response(null, { status: 404 })
          : new Response(new Uint8Array(await readFile(`public${new URL(url).pathname}`)));
      if (init?.method === "POST") {
        if (options.noAttach && init.body instanceof FormData)
          return new Response(null, { status: 403 });
        messages.push(init);
        return Response.json({ id: "1" });
      }
      if (url.endsWith("/users/@me")) return Response.json({ id: "bot" });
      const category = url.endsWith(CATEGORY);
      return Response.json({
        type: category ? 4 : 0,
        guild_id: GUILD,
        parent_id: CATEGORY,
        permission_overwrites: [
          { id: GUILD, type: 0, deny: options.publicChannel ? "0" : "1024", allow: "0" },
          { id: "bot", type: 1, allow: "3072", deny: "0" },
        ],
      });
    }),
  );
  return { messages, entry: () => entry };
}
const person = {
  uid: "private-uid",
  provider: "google.com",
  name: "Caio Silva",
  createdAt: Date.now() - 60_000,
};
const seen = {
  name: "Caio",
  handle: "caio",
  profile: { avatar: "av1.r0.p0.c0.o0.s0.n0.b0.a0", stats: { streak: 3, elo: 740, xp: 900 } },
};
beforeEach(() => {
  vi.resetModules();
  vi.stubEnv("FIREBASE_DATABASE_URL", "https://db.test");
  vi.stubEnv("DISCORD_BOT_TOKEN", "test-only-bot");
  vi.stubEnv("DISCORD_ACCOUNT_LOG_ENABLED", "true");
});
afterEach(() => vi.unstubAllEnvs());

it("conta nova vista pelo app sai com o cartão, sem UID", async () => {
  const w = world();
  const { noticeAccountSeen } = await import("./discord-account-log-runtime");
  await noticeAccountSeen(person, seen);
  await noticeAccountSeen(person, seen);
  expect(w.messages).toHaveLength(1);
  const form = w.messages[0]!.body as FormData;
  const payload = JSON.parse(String(form.get("payload_json")));
  expect((form.get("files[0]") as Blob).size).toBeGreaterThan(10_000);
  expect(new Headers(w.messages[0]!.headers).has("content-type")).toBe(false);
  expect(payload.allowed_mentions).toEqual({ parse: [] });
  expect(payload.attachments[0].description).toContain("Conta criada: Caio (@caio)");
  expect(JSON.stringify([payload, w.entry()])).not.toContain("private-uid");
});
it.each([{ art: false }, { noAttach: true }])(
  "sem a imagem o aviso sai em texto: %j",
  async (options) => {
    const w = world(options);
    const { noticeAccountSeen } = await import("./discord-account-log-runtime");
    await noticeAccountSeen(person, seen);
    const payload = JSON.parse(String(w.messages[0]!.body));
    expect(payload.embeds[0]).toMatchObject({
      title: "Conta criada",
      fields: [{ value: "Caio (@caio)" }, { value: "Google" }, {}],
    });
  },
);
it("exclusão avisa com o que estava guardado e apaga o registro", async () => {
  const w = world({ art: false });
  const { noticeAccountDeleted, noticeAccountSeen } = await import("./discord-account-log-runtime");
  await noticeAccountSeen({ ...person, createdAt: 1_700_000_000_000 }, seen);
  expect(w.messages).toHaveLength(0);
  await noticeAccountDeleted(person.uid);
  expect(String(w.messages[0]!.body)).toContain("Conta apagada");
  expect(w.entry()).toBeNull();
});
it("canal aberto não recebe nada e o pedido de quem usa o app não falha", async () => {
  const w = world({ publicChannel: true });
  const { noticeAccountSeen } = await import("./discord-account-log-runtime");
  await expect(noticeAccountSeen(person, seen)).resolves.toBeUndefined();
  expect(w.messages).toHaveLength(0);
});
it("desligado ou sem método conhecido não lê o banco", async () => {
  world();
  const { noticeAccountSeen } = await import("./discord-account-log-runtime");
  await noticeAccountSeen({ ...person, provider: "anonymous" }, seen);
  vi.stubEnv("DISCORD_ACCOUNT_LOG_ENABLED", "false");
  vi.resetModules();
  const off = await import("./discord-account-log-runtime");
  await off.noticeAccountSeen(person, seen);
  expect(fetch).not.toHaveBeenCalled();
});
