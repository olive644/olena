import { expect, it, vi } from "vitest";
import { publicTags, tagText, type StoredTags } from "../domain/profile-tags";
import type { DiscordNotice } from "./discord-poster";
import { createTagDesk, TAG_PANEL_BUTTONS } from "./profile-tag-desk";

const REF = "a".repeat(32);
const GUILD = "100000";
const CHANNEL = "200000";
type Button = { custom_id: string; options?: { value: string }[] };

function setup() {
  let tags: StoredTags = {};
  const shown: (DiscordNotice | string)[] = [];
  const published: DiscordNotice[] = [];
  const pending: Promise<void>[] = [];
  const consume = vi.fn(async () => true);
  const desk = createTagDesk({
    guildId: GUILD,
    channelId: CHANNEL,
    find: async (by) =>
      ("ref" in by ? by.ref === REF : by.username === "caio.estuda")
        ? { ref: REF, name: "Caio", handle: "caio.estuda", tags }
        : undefined,
    edit: async (_ref, change) => {
      const next = change({ ...tags });
      if (next) tags = next;
      return next !== null;
    },
    render: async () => Buffer.from("png"),
    complete: async (_interaction, notice) => void shown.push(notice),
    publish: async (notice) => void published.push(notice),
    consume,
    defer: (task) => void pending.push(task),
  });
  const call = async (type: number, data: unknown, extra: Record<string, unknown> = {}) => {
    const response = desk({
      type,
      data,
      guild_id: GUILD,
      channel_id: CHANNEL,
      member: { permissions: "8", user: { id: "300000" } },
      ...extra,
    });
    await Promise.all(pending.splice(0));
    return response as { type: number; data?: { content?: string; custom_id?: string } };
  };
  const form = (user: string, text: string, color: string) =>
    call(5, {
      custom_id: "tag:new",
      components: [
        { type: 18, component: { custom_id: "user", value: user } },
        { type: 18, component: { custom_id: "text", value: text } },
        { type: 18, component: { custom_id: "color", values: [color] } },
      ],
    });
  const buttons = (notice: DiscordNotice | string | undefined) =>
    (typeof notice === "object" ? (notice.components ?? []) : []).flatMap(
      (row) => (row as { components: Button[] }).components,
    );
  return { call, form, buttons, shown, published, consume, tags: () => tags };
}

it("pergunta pessoa, texto e cor, mostra a prévia e só salva ao confirmar", async () => {
  const s = setup();
  const ask = await s.call(3, { custom_id: "tag:new" });
  expect(ask.type).toBe(9);
  expect(JSON.stringify(ask)).toMatch(/"user".*"text".*"color"/s);
  expect((await s.form("@Caio.Estuda", " beta  tester ", "amarelo")).type).toBe(5);
  expect(s.tags()).toEqual({});
  const [confirm, cancel] = s.buttons(s.shown[0]);
  expect(cancel!.custom_id).toBe("tag:no");
  expect(confirm!.custom_id.length).toBeLessThanOrEqual(100);
  expect((await s.call(3, { custom_id: confirm!.custom_id })).type).toBe(6);
  expect(publicTags(s.tags())).toEqual([
    { id: expect.any(String), text: "BETA TESTER", color: "amarelo" },
  ]);
  expect(s.published[0]).toMatchObject({ title: "Tag nova" });
  // Confirmar duas vezes não duplica.
  await s.call(3, { custom_id: confirm!.custom_id });
  expect(Object.keys(s.tags())).toHaveLength(1);
  expect(s.published).toHaveLength(1);
});
it("a maior tag possível cabe no botão de confirmar", async () => {
  const s = setup();
  await s.form("caio.estuda", "A".repeat(18), "vermelho");
  expect(s.buttons(s.shown[0])[0]!.custom_id.length).toBeLessThanOrEqual(100);
});
it("remove pelo botão da mensagem e pela lista da pessoa", async () => {
  const s = setup();
  await s.form("caio.estuda", "DEV", "roxo");
  await s.call(3, { custom_id: s.buttons(s.shown[0])[0]!.custom_id });
  const del = s.buttons(s.published[0])[0]!.custom_id;
  await s.call(3, { custom_id: del });
  expect(s.tags()).toEqual({});
  expect(s.shown.at(-1)).toMatchObject({ title: "Tag removida", components: [] });
  await s.call(3, { custom_id: del });
  expect(s.shown.at(-1)).toBe("Esta tag já tinha sido removida.");

  await s.form("caio.estuda", "DEV", "roxo");
  await s.call(3, { custom_id: s.buttons(s.shown.at(-1))[0]!.custom_id });
  await s.call(5, {
    custom_id: "tag:list",
    components: [{ type: 18, component: { custom_id: "user", value: "caio.estuda" } }],
  });
  const select = s.buttons(s.shown.at(-1))[0]!;
  await s.call(3, { custom_id: select.custom_id, values: [select.options![0]!.value] });
  expect(s.tags()).toEqual({});
  expect(s.published.at(-1)).toMatchObject({ title: "Tag removida" });
});
it("só administrador, no canal certo, muda tags", async () => {
  const s = setup();
  const data = { custom_id: `tag:ok:roxo:${REF}:DEV` };
  for (const extra of [
    { member: { permissions: "1024", user: { id: "300000" } } },
    { member: { permissions: "8", user: { id: "300000", bot: true } } },
    { channel_id: "999999" },
    { guild_id: "999999" },
  ])
    expect((await s.call(3, data, extra)).data?.content).toContain("Só administradores");
  expect(s.tags()).toEqual({});
  expect(await s.call(3, { custom_id: "support:reply:x" })).toBeUndefined();
});
it("recusa texto, cor, pessoa e botão inválidos, e respeita o limite de uso", async () => {
  const s = setup();
  expect((await s.form("caio.estuda", "🌟🌟", "roxo")).data?.content).toContain("2 a 18");
  expect((await s.form("caio.estuda", "DEV", "neon")).data?.content).toContain("cores");
  expect((await s.form("não vale!", "DEV", "roxo")).data?.content).toContain("não é válido");
  await s.form("ninguem", "DEV", "roxo");
  expect(s.shown.at(-1)).toContain("Não achei ninguém");
  expect((await s.call(3, { custom_id: `tag:ok:roxo:${REF}:dev` })).data?.content).toContain(
    "não vale mais",
  );
  s.consume.mockResolvedValueOnce(false);
  await s.call(3, { custom_id: `tag:ok:roxo:${REF}:DEV` });
  expect(s.shown.at(-1)).toContain("Muitas mudanças");
  expect(s.tags()).toEqual({});
});
it("no máximo quatro tags por pessoa", async () => {
  const s = setup();
  for (const text of ["UM", "DOIS", "TRES", "QUATRO", "CINCO"])
    await s.call(3, { custom_id: `tag:ok:roxo:${REF}:${text}` });
  expect(Object.keys(s.tags())).toHaveLength(4);
  expect(s.shown.at(-1)).toContain("já tem 4 tags");
});
it("o cartão fixo tem os dois botões e o texto é padronizado", () => {
  expect(JSON.stringify(TAG_PANEL_BUTTONS)).toMatch(/tag:new.*tag:list/);
  expect(tagText("  moderação ")).toBe("MODERAÇÃO");
  expect(tagText("a:b")).toBeNull();
  expect(tagText("...")).toBeNull();
});
