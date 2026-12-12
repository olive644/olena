import { createHash, randomUUID } from "node:crypto";
import { describe, expect, it, vi } from "vitest";
import { createSupportHandler, deleteSupportAccount } from "./support-handler";
import {
  createSupportDiscordBridge,
  supportDiscordInteraction,
  type StoredSupportTicket,
} from "./support-discord";
import type { KvStore } from "./kv-store";

const guild = "123456789012345678",
  thread = "223456789012345678",
  role = "323456789012345678";
function setup() {
  const data = new Map<string, string>(),
    versions = new Map<string, number>();
  const store: KvStore = {
    get: async (key) => data.get(key),
    set: async (key, value) => {
      data.set(key, value);
      versions.set(key, (versions.get(key) ?? 0) + 1);
    },
    del: async (key) => {
      data.delete(key);
      versions.set(key, (versions.get(key) ?? 0) + 1);
    },
    readVersion: async (key) => ({ value: data.get(key), version: String(versions.get(key) ?? 0) }),
    compareAndSet: async (key, value, _ttl, version) => {
      if (version !== String(versions.get(key) ?? 0)) return false;
      data.set(key, value);
      versions.set(key, (versions.get(key) ?? 0) + 1);
      return true;
    },
  };
  const transport = {
    ensurePrivateDestination: vi.fn(async () => {}),
    conversation: vi.fn(async () => thread),
    send: vi.fn(async () => {}),
  };
  const bridge = createSupportDiscordBridge({
    store,
    transport,
    guildId: guild,
    staffRoleIds: [role],
    consume: async () => true,
  });
  const handler = createSupportHandler({
    store,
    discord: bridge,
    identify: async (request) =>
      request.headers.get("authorization")
        ? { uid: request.headers.get("authorization")!, emailVerified: true, anonymous: false }
        : undefined,
    allowedOrigins: ["https://app.test"],
    staffHashes: [],
    consume: async () => true,
  });
  const id = createHash("sha256").update("alice").digest("hex");
  const request = (uid = "alice", body?: unknown) =>
    handler(
      new Request("https://app.test/api/olena?action=support", {
        method: body ? "POST" : "GET",
        headers: {
          origin: "https://app.test",
          authorization: uid,
          "content-type": "application/json",
        },
        ...(body ? { body: JSON.stringify(body) } : {}),
      }),
    );
  const stored = () => JSON.parse(data.get(`privateSupport/tickets/${id}`)!) as StoredSupportTicket;
  const interaction = (reference: string, type = 5) => ({
    type,
    id: "423456789012345678",
    guild_id: guild,
    channel_id: thread,
    member: { roles: [role], user: { id: "523456789012345678" } },
    data: {
      custom_id: `support:${type === 3 ? "reply" : "submit"}:${reference}`,
      components: [
        {
          type: 1,
          components: [{ custom_id: "reply", value: "Resolvido! Pode tentar novamente." }],
        },
      ],
    },
  });
  return { data, store, transport, bridge, request, stored, interaction, id };
}
describe("suporte app e Discord", () => {
  it("autoriza qualquer administrador por permissão real, sem depender do nome do cargo", () => {
    const s = setup();
    const bridge = createSupportDiscordBridge({
      store: s.store,
      transport: s.transport,
      guildId: guild,
      staffRoleIds: [],
      adminOnly: true,
      consume: async () => true,
    });
    const base = s.interaction(randomUUID());
    expect(
      bridge.authorized({
        ...base,
        member: { roles: [], permissions: "8", user: { id: "523456789012345678" } },
      }),
    ).toBe(true);
    expect(
      bridge.authorized({
        ...base,
        member: { roles: [role], permissions: "32", user: { id: "523456789012345678" } },
      }),
    ).toBe(false);
    expect(
      bridge.authorized({
        ...base,
        member: { roles: [role], permissions: "Administrator", user: { id: "523456789012345678" } },
      }),
    ).toBe(false);
    expect(
      bridge.authorized({
        ...base,
        guild_id: "999999999",
        member: { permissions: "8", user: { id: "523456789012345678" } },
      }),
    ).toBe(false);
  });
  it("aceita envio direto, mantém fila atômica, entrega e não expõe metadados privados", async () => {
    const s = setup(),
      message = {
        text: "@everyone <script> Minha dúvida",
        requestId: randomUUID(),
        discordConsent: true,
      };
    s.transport.send.mockRejectedValueOnce(new Error("offline"));
    const first = await (await s.request("alice", message)).json();
    expect(first.deliveryPending).toBe(true);
    expect(first.ticket.discord).toBeUndefined();
    expect(s.stored().discord?.pending).toEqual([message.requestId]);
    const retry = await (await s.request("alice", message)).json();
    expect(retry.deliveryPending).toBe(false);
    expect(retry.ticket.messages).toHaveLength(1);
    expect(s.transport.conversation).toHaveBeenCalledTimes(1);
    expect(s.transport.send.mock.calls[0]).toEqual(s.transport.send.mock.calls[1]);
    expect((await (await s.request("bob")).json()).ticket).toBeUndefined();
    expect(JSON.stringify(s.transport.send.mock.calls)).not.toContain(s.id);
  });
  it("abre formulário, confirma imediatamente, grava resposta uma vez e ela volta ao usuário", async () => {
    const s = setup();
    await s.request("alice", { text: "Ajuda", requestId: randomUUID(), discordConsent: true });
    const ref = s.stored().discord!.reference,
      tasks: Promise<void>[] = [],
      complete = vi.fn(async () => {});
    const handle = supportDiscordInteraction({
      bridge: s.bridge,
      defer: (task) => tasks.push(task),
      complete,
    });
    expect(handle(s.interaction(ref, 3))).toMatchObject({
      type: 9,
      data: { custom_id: `support:submit:${ref}` },
    });
    expect(handle(s.interaction(ref))).toEqual({ type: 5, data: { flags: 64 } });
    await Promise.all(tasks);
    expect(complete).toHaveBeenLastCalledWith(
      s.interaction(ref),
      "Resposta enviada ao usuário no OlenaStudy.",
    );
    handle(s.interaction(ref));
    await Promise.all(tasks);
    const feed = await (await s.request()).json();
    expect(feed.ticket.messages).toHaveLength(2);
    expect(feed.ticket.messages[1]).toMatchObject({
      from: "team",
      text: "Resolvido! Pode tentar novamente.",
    });
    expect(s.transport.send).toHaveBeenCalledTimes(2);
  });
  it("recusa outro cargo, servidor e conversa, inclusive referência antiga após exclusão", async () => {
    const s = setup();
    await s.request("alice", { text: "Ajuda", requestId: randomUUID(), discordConsent: true });
    const ref = s.stored().discord!.reference,
      original = s.interaction(ref);
    expect(
      await s.bridge.respond({ ...original, guild_id: "999999999" }, ref, "Ataque"),
    ).not.toContain("Resposta enviada");
    expect(
      await s.bridge.respond(
        { ...original, member: { roles: [], user: { id: "523456789012345678" } } },
        ref,
        "Ataque",
      ),
    ).not.toContain("Resposta enviada");
    expect(
      await s.bridge.respond({ ...original, channel_id: "999999999" }, ref, "Ataque"),
    ).not.toContain("Resposta enviada");
    await deleteSupportAccount(s.store, "alice");
    expect(await s.bridge.respond(original, ref, "Antiga")).not.toContain("Resposta enviada");
    expect(s.data.has(`privateSupport/tickets/${s.id}`)).toBe(false);
  });
  it("serializa entregas concorrentes e não perde mensagem nova durante o envio", async () => {
    const s = setup();
    s.transport.send.mockRejectedValueOnce(new Error("offline"));
    await s.request("alice", { text: "Primeira", requestId: randomUUID(), discordConsent: true });
    let release: () => void = () => {};
    const gate = new Promise<void>((resolve) => {
      release = resolve;
    });
    s.transport.send.mockImplementationOnce(async () => gate);
    const sending = s.bridge.deliver(s.id);
    await vi.waitFor(() => expect(s.transport.send).toHaveBeenCalledTimes(2));
    await s.request("alice", { text: "Segunda", requestId: randomUUID(), discordConsent: true });
    release();
    await sending;
    expect(s.stored().discord?.pending).toHaveLength(1);
    await s.bridge.deliver(s.id);
    expect(s.stored().discord?.pending).toEqual([]);
    expect(s.stored().messages).toHaveLength(2);
  });
});

it("encerra por ambos os lados, bloqueia respostas e preserva o histórico ao reabrir", async () => {
  const s = setup();
  await s.request("alice", { text: "Ajuda", requestId: randomUUID() });
  const reference = s.stored().discord!.reference;
  expect((await s.request("bob", { operation: "close" })).status).toBe(404);
  expect((await s.request("alice", { operation: "close" })).status).toBe(200);
  expect(s.stored().closedAt).toBeTypeOf("number");
  expect((await s.request("alice", { text: "Bloqueada", requestId: randomUUID() })).status).toBe(
    409,
  );
  expect(await s.bridge.respond(s.interaction(reference), reference, "Resposta tardia")).toContain(
    "fechado",
  );
  await s.request("alice", { operation: "open" });
  expect(s.stored().closedAt).toBeUndefined();
  expect(s.stored().messages.map((message) => message.event)).toEqual(["open"]);
  expect(s.stored().pastThreads).toEqual([thread]);
  expect(s.stored().discord!.reference).not.toBe(reference);
  expect(await s.bridge.respond(s.interaction(reference), reference, "Antiga")).toContain(
    "não está mais disponível",
  );
  const next = s.stored().discord!.reference;
  expect(await s.bridge.close({ ...s.interaction(next), channel_id: "999999999" }, next)).toContain(
    "não está mais disponível",
  );
  expect(
    await s.bridge.close(
      { ...s.interaction(next), member: { roles: [], user: { id: "523456789012345678" } } },
      next,
    ),
  ).toContain("não pode");
  const tasks: Promise<void>[] = [];
  const complete = vi.fn(async () => {});
  const handle = supportDiscordInteraction({
    bridge: s.bridge,
    defer: (task) => tasks.push(task),
    complete,
  });
  expect(
    handle({ ...s.interaction(next, 3), data: { custom_id: `support:close:${next}` } }),
  ).toEqual({ type: 5, data: { flags: 64 } });
  await Promise.all(tasks);
  expect(s.stored().closedAt).toBeTypeOf("number");
  expect(s.transport.send).toHaveBeenLastCalledWith(
    thread,
    "Atendimento encerrado pela equipe.",
    expect.any(String),
    next,
    true,
    "close",
  );
  expect(complete).toHaveBeenCalledWith(expect.anything(), expect.stringContaining("encerrado"));
});

it("abre o ticket antes da primeira mensagem, avisa a equipe e lista na fila", async () => {
  const s = setup();
  expect((await s.request("bob", { operation: "close" })).status).toBe(404);
  const opened = await (await s.request("alice", { operation: "open" })).json();
  expect(opened.ticket.messages).toMatchObject([{ event: "open", from: "user" }]);
  expect(opened.deliveryPending).toBe(false);
  expect(s.transport.send).toHaveBeenLastCalledWith(
    thread,
    "Atendimento aberto pelo usuário.",
    expect.any(String),
    s.stored().discord!.reference,
    false,
    "open",
  );
  expect(JSON.parse(s.data.get("privateSupport/inbox")!)).toHaveProperty(s.id);
  await s.request("alice", { operation: "open" });
  expect(s.stored().messages).toHaveLength(1);
  await s.request("alice", { operation: "close" });
  const reopened = await (await s.request("alice", { operation: "open" })).json();
  expect(reopened.ticket.closedAt).toBeUndefined();
  expect(reopened.ticket.messages.map((message: { event?: string }) => message.event)).toEqual([
    "open",
  ]);
});
