import { randomBytes } from "node:crypto";
import {
  isTagColor,
  MAX_TAG_LENGTH,
  MAX_TAGS,
  publicTags,
  TAG_COLORS,
  tagText,
  type ProfileTag,
  type StoredTags,
  type TagColor,
} from "../domain/profile-tags.js";
import type { DiscordNotice } from "./discord-poster.js";
import type { CardPerson, TagCardKind } from "./notice-cards.js";

type Interaction = Record<string, unknown>;
export type TaggedPerson = CardPerson & { ref: string; tags: StoredTags };
export type TagDeskOptions = {
  guildId: string;
  channelId: string;
  /** Procura pelo @ ou pela referência curta guardada nos botões. */
  find(by: { username: string } | { ref: string }): Promise<TaggedPerson | undefined>;
  /** Grava o que [change] devolver. Nulo em [change] não grava. */
  edit(ref: string, change: (tags: StoredTags) => StoredTags | null): Promise<boolean>;
  render(kind: TagCardKind, person: CardPerson, tags: ProfileTag[]): Promise<Buffer | undefined>;
  /** Troca a mensagem da interação. */
  complete(interaction: Interaction, notice: DiscordNotice | string): Promise<void>;
  publish(notice: DiscordNotice): Promise<void>;
  consume(userId: string): Promise<boolean>;
  defer(task: Promise<void>): void;
  now?: () => number;
};
const REF = /^[a-f0-9]{32}$/;
const TAG_ID = /^[a-f0-9]{8}$/;
const button = (custom_id: string, label: string, style: number) => ({
  type: 2,
  custom_id,
  label,
  style,
});
const row = (...components: unknown[]) => [{ type: 1, components }];
const color = (tag: ProfileTag) => Number.parseInt(TAG_COLORS[tag.color].face.slice(1), 16);
const at = (person: CardPerson) => `${person.name} (@${person.handle})`;

export const TAG_PANEL_BUTTONS = row(
  button("tag:new", "Dar uma tag", 1),
  button("tag:list", "Remover uma tag", 2),
);

const userField = {
  type: 18,
  label: "@ da pessoa no app",
  component: {
    type: 4,
    custom_id: "user",
    style: 1,
    min_length: 1,
    max_length: 31,
    placeholder: "@nome",
    required: true,
  },
};

/** Campos do formulário, no formato novo (etiqueta com um campo) e no antigo (linha de campos). */
function formValues(data: unknown): Record<string, string> {
  const rows = (data as { components?: unknown })?.components;
  const values: Record<string, string> = {};
  for (const item of Array.isArray(rows) ? rows : []) {
    const { component, components } = (item ?? {}) as { component?: unknown; components?: unknown };
    for (const field of [component, ...(Array.isArray(components) ? components : [])]) {
      const { custom_id: id, value, values: chosen } = (field ?? {}) as Record<string, unknown>;
      const picked = Array.isArray(chosen) ? (chosen as unknown[])[0] : value;
      if (typeof id === "string" && typeof picked === "string") values[id] = picked;
    }
  }
  return values;
}

/** Tags do app dadas pela equipe no Discord. Cada passo é um clique; nada fica pela metade no banco. */
export function createTagDesk(options: TagDeskOptions) {
  const now = options.now ?? Date.now;
  const refuse = (content: string) => ({
    type: 4,
    data: { content, flags: 64, allowed_mentions: { parse: [] } },
  });
  function staff(interaction: Interaction) {
    const member = interaction["member"] as
      { permissions?: unknown; user?: { id?: unknown; bot?: unknown } } | undefined;
    return interaction["guild_id"] === options.guildId &&
      interaction["channel_id"] === options.channelId &&
      typeof member?.user?.id === "string" &&
      member.user.bot !== true &&
      typeof member.permissions === "string" &&
      /^\d{1,30}$/.test(member.permissions) &&
      (BigInt(member.permissions) & 8n) !== 0n
      ? member.user.id
      : undefined;
  }
  const notice = async (
    kind: TagCardKind,
    title: string,
    person: CardPerson,
    tags: ProfileTag[],
    components: unknown[] = [],
  ): Promise<DiscordNotice> => ({
    title,
    text: `${at(person)}: ${tags.map(({ text }) => text).join(", ")}`,
    color: color(tags[0]!),
    png: await options.render(kind, person, tags).catch(() => undefined),
    components,
  });

  async function preview(interaction: Interaction, username: string, tag: ProfileTag) {
    const person = await options.find({ username });
    if (!person) return options.complete(interaction, `Não achei ninguém com @${username} no app.`);
    const tags = publicTags(person.tags);
    if (tags.some(({ text }) => text === tag.text))
      return options.complete(interaction, `${at(person)} já tem a tag ${tag.text}.`);
    if (tags.length >= MAX_TAGS)
      return options.complete(
        interaction,
        `${at(person)} já tem ${MAX_TAGS} tags. Remova uma antes.`,
      );
    await options.complete(
      interaction,
      await notice(
        "preview",
        "Prévia da tag",
        person,
        [tag],
        row(
          button(`tag:ok:${tag.color}:${person.ref}:${tag.text}`, "Confirmar", 3),
          button("tag:no", "Cancelar", 2),
        ),
      ),
    );
  }

  async function save(interaction: Interaction, ref: string, tag: ProfileTag) {
    const id = randomBytes(4).toString("hex");
    let problem = "";
    const saved = await options.edit(ref, (stored) => {
      const tags = publicTags(stored);
      problem = tags.some(({ text }) => text === tag.text)
        ? "Esta pessoa já tem essa tag."
        : tags.length >= MAX_TAGS
          ? `Esta pessoa já tem ${MAX_TAGS} tags.`
          : "";
      return problem ? null : { ...stored, [id]: { ...tag, at: now() } };
    });
    const person = saved ? await options.find({ ref }) : undefined;
    if (!person) return options.complete(interaction, problem || "Esta conta não existe mais.");
    await options.complete(interaction, `Tag ${tag.text} salva no perfil de ${at(person)}.`);
    await options.publish(
      await notice(
        "saved",
        "Tag nova",
        person,
        [tag],
        row(button(`tag:del:${ref}:${id}`, "Remover tag", 4)),
      ),
    );
  }

  async function remove(ref: string, id: string) {
    const person = await options.find({ ref });
    const tag = publicTags(person?.tags).find((item) => item.id === id);
    if (!person || !tag) return undefined;
    const removed = await options.edit(ref, (stored) => {
      if (!stored[id]) return null;
      const rest = { ...stored };
      delete rest[id];
      return rest;
    });
    return removed ? notice("removed", "Tag removida", person, [tag]) : undefined;
  }

  async function list(interaction: Interaction, username: string) {
    const person = await options.find({ username });
    if (!person) return options.complete(interaction, `Não achei ninguém com @${username} no app.`);
    const tags = publicTags(person.tags);
    if (!tags.length)
      return options.complete(interaction, `${at(person)} não tem nenhuma tag dada por aqui.`);
    await options.complete(
      interaction,
      await notice(
        "list",
        "Tags da pessoa",
        person,
        tags,
        row({
          type: 3,
          custom_id: `tag:pick:${person.ref}`,
          placeholder: "Qual tag remover?",
          options: tags.map(({ id, text }) => ({ label: text, value: id })),
        }),
      ),
    );
  }

  /** Roda depois da resposta ao Discord, que só espera três segundos. */
  const later = (interaction: Interaction, userId: string, task: () => Promise<unknown>) =>
    options.defer(
      (async () => {
        try {
          if (await options.consume(userId)) await task();
          else await options.complete(interaction, "Muitas mudanças seguidas. Espere um minuto.");
        } catch {
          await options
            .complete(interaction, "Não deu certo agora. Tente de novo.")
            .catch(() => undefined);
        }
      })(),
    );

  return (interaction: Interaction): unknown | undefined => {
    const data = interaction["data"] as { custom_id?: unknown; values?: unknown } | undefined;
    if (typeof data?.custom_id !== "string" || !data.custom_id.startsWith("tag:")) return undefined;
    const userId = staff(interaction);
    if (!userId) return refuse("Só administradores mudam as tags, e só no canal de tags.");
    const [, action, ...rest] = data.custom_id.split(":");
    const click = interaction["type"] === 3;
    const form = interaction["type"] === 5;
    if (click && action === "new" && !rest.length)
      return {
        type: 9,
        data: {
          custom_id: "tag:new",
          title: "Dar uma tag",
          components: [
            userField,
            {
              type: 18,
              label: "Texto da tag",
              description: `Até ${MAX_TAG_LENGTH} letras ou números. Sai em maiúsculas.`,
              component: {
                type: 4,
                custom_id: "text",
                style: 1,
                min_length: 2,
                max_length: MAX_TAG_LENGTH,
                placeholder: "BETA TESTER",
                required: true,
              },
            },
            {
              type: 18,
              label: "Cor",
              component: {
                type: 3,
                custom_id: "color",
                placeholder: "Escolha a cor",
                required: true,
                options: Object.entries(TAG_COLORS).map(([value, { label }]) => ({ label, value })),
              },
            },
          ],
        },
      };
    if (click && action === "list" && !rest.length)
      return {
        type: 9,
        data: { custom_id: "tag:list", title: "Remover uma tag", components: [userField] },
      };
    if (form && (action === "new" || action === "list")) {
      const values = formValues(data);
      const username = (values["user"] ?? "").trim().replace(/^@/, "").toLowerCase();
      if (!/^[a-z0-9._]{1,30}$/.test(username)) return refuse("Esse @ não é válido.");
      if (action === "list") later(interaction, userId, () => list(interaction, username));
      else {
        const text = tagText(values["text"]);
        if (!text)
          return refuse(
            `O texto da tag precisa ter de 2 a ${MAX_TAG_LENGTH} letras ou números, sem emoji.`,
          );
        if (!isTagColor(values["color"])) return refuse("Escolha uma das cores da lista.");
        const chosen: TagColor = values["color"];
        later(interaction, userId, () => preview(interaction, username, { text, color: chosen }));
      }
      return { type: 5, data: { flags: 64 } };
    }
    if (click && action === "no")
      return {
        type: 7,
        data: {
          content: "Cancelado. Nada foi salvo.",
          embeds: [],
          components: [],
          attachments: [],
        },
      };
    if (click && action === "ok") {
      const [chosen, ref, text] = rest;
      if (isTagColor(chosen) && ref && REF.test(ref) && text && tagText(text) === text) {
        later(interaction, userId, () => save(interaction, ref, { text, color: chosen }));
        return { type: 6 };
      }
    }
    if (click && action === "del") {
      const [ref, id] = rest;
      if (ref && REF.test(ref) && id && TAG_ID.test(id)) {
        // A própria mensagem do canal vira o aviso de remoção.
        later(interaction, userId, async () =>
          options.complete(
            interaction,
            (await remove(ref, id)) ?? "Esta tag já tinha sido removida.",
          ),
        );
        return { type: 6 };
      }
    }
    if (click && action === "pick") {
      const [ref] = rest;
      const id = Array.isArray(data.values) ? (data.values as unknown[])[0] : undefined;
      if (ref && REF.test(ref) && typeof id === "string" && TAG_ID.test(id)) {
        later(interaction, userId, async () => {
          const removed = await remove(ref, id);
          await options.complete(
            interaction,
            removed ? "Tag removida do perfil." : "Esta tag já tinha sido removida.",
          );
          if (removed) await options.publish(removed);
        });
        return { type: 6 };
      }
    }
    return refuse("Este botão não vale mais.");
  };
}
