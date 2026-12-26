import { expect, it, vi } from "vitest";
import { createDiscordPoster } from "./discord-poster";

const notice = { title: "Sugestão: x", text: "corpo @everyone", color: 1 };
function setup(channel: Record<string, unknown>, statuses = [200]) {
  const sent: { url: string; body: unknown }[] = [];
  const post = createDiscordPoster({
    token: "test-only",
    guildId: "10",
    fetchImpl: vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      if (init?.method === "GET") return Response.json({ guild_id: "10", ...channel });
      const body = init?.body;
      sent.push({
        url: String(input),
        body: JSON.parse(
          body instanceof FormData ? String(body.get("payload_json")) : String(body),
        ),
      });
      return Response.json({ id: "1" }, { status: statuses[sent.length - 1] ?? 200 });
    }),
  });
  return { post, sent };
}
it("canal de texto recebe mensagem; fórum abre um tópico com etiqueta quando ele exige", async () => {
  const text = setup({ type: 0 });
  await text.post("20", notice);
  expect(text.sent[0]).toMatchObject({
    url: expect.stringContaining("/channels/20/messages"),
    body: { allowed_mentions: { parse: [] }, embeds: [{ title: "Sugestão: x" }] },
  });
  const tags = [
    { id: "1", name: "Bugs" },
    { id: "2", name: "Sugestões" },
  ];
  const forum = setup({ type: 15, flags: 16, available_tags: tags });
  await forum.post("20", notice);
  expect(forum.sent[0]).toMatchObject({
    url: expect.stringContaining("/channels/20/threads"),
    body: { name: "Sugestão: x", applied_tags: ["2"], message: { embeds: [{}] } },
  });
});
it("sem permissão de anexar, sai em texto; outro servidor ou canal de voz é recusado", async () => {
  const s = setup({ type: 0 }, [403, 200]);
  await s.post("20", { ...notice, png: Buffer.from("png") });
  expect(s.sent[0]!.body).toMatchObject({ embeds: [{ image: { url: "attachment://olena.png" } }] });
  expect(s.sent[1]!.body).toMatchObject({ embeds: [{ title: "Sugestão: x" }], attachments: [] });
  for (const channel of [{ guild_id: "99", type: 0 }, { type: 2 }]) {
    const wrong = setup(channel);
    await expect(wrong.post("20", notice)).rejects.toThrow();
    expect(wrong.sent).toEqual([]);
  }
});
