import { expect, it, vi } from "vitest";
import { createSupportDiscordTransport } from "./support-discord-transport";
const config = {
  token: "private-bot-token",
  botId: "333333333",
  guildId: "111111111",
  channelId: "222222222",
  staffRoleIds: ["444444444"],
};
it("confere categoria privada e reconhece os cargos com Administrador", async () => {
  const fetchMock: typeof fetch = async (url) =>
    Response.json(
      String(url).endsWith("/roles")
        ? [{ id: "777777777", permissions: "8" }]
        : {
            type: String(url).endsWith("/666666666") ? 4 : 0,
            guild_id: config.guildId,
            parent_id: "666666666",
            permission_overwrites: [
              { id: config.guildId, type: 0, allow: "0", deny: "1024" },
              { id: "777777777", type: 0, allow: "1024", deny: "0" },
            ],
          },
    );
  await expect(
    createSupportDiscordTransport(
      { ...config, adminOnly: true, categoryId: "666666666" },
      fetchMock,
    ).ensurePrivateDestination(),
  ).resolves.toBeUndefined();
});
it("recusa destino público ou com leitores fora da equipe antes de enviar dados", async () => {
  const fetchMock = vi.fn(async () =>
    Response.json({ guild_id: config.guildId, type: 0, permission_overwrites: [] }),
  );
  const transport = createSupportDiscordTransport(config, fetchMock);
  await expect(transport.ensurePrivateDestination()).rejects.toThrow("not-private");
  fetchMock.mockImplementation(async () =>
    Response.json({
      guild_id: config.guildId,
      type: 0,
      permission_overwrites: [
        { id: config.guildId, type: 0, allow: "0", deny: "1024" },
        { id: "999999999", type: 0, allow: "1024", deny: "0" },
      ],
    }),
  );
  await expect(transport.ensurePrivateDestination()).rejects.toThrow("extra-viewer");
});
it("desativa menções e usa botão, nonce estável e somente o thread configurado", async () => {
  const calls: { url: string; init?: RequestInit }[] = [];
  const fetchMock: typeof fetch = async (url, init) => {
    calls.push({ url: String(url), ...(init ? { init } : {}) });
    return Response.json(
      String(url).endsWith("/messages")
        ? { id: "555555555" }
        : { type: 11, parent_id: config.channelId, guild_id: config.guildId },
    );
  };
  const transport = createSupportDiscordTransport(config, fetchMock);
  await transport.send("555555555", "@everyone dúvida", "stable", "ref");
  const body = JSON.parse(String(calls[1]!.init!.body));
  expect(body.allowed_mentions).toEqual({ parse: [] });
  expect(body.enforce_nonce).toBe(true);
  expect(body.nonce).toBe("stable");
  expect(body.components[0].components[0]).toMatchObject({
    label: "Responder",
    custom_id: "support:reply:ref",
  });
});
