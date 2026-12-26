export type DiscordNotice = {
  /** Descrição do cartão, lida por quem não vê a imagem e usada sozinha se a imagem falhar. */
  title: string;
  text: string;
  color: number;
  png?: Buffer | undefined;
  components?: unknown[];
  nonce?: string;
  /** Mostra [text] também quando há imagem, para a mensagem poder ser buscada no Discord. */
  searchable?: boolean;
};
const TEXT = 0;
const NEWS = 5;
const FORUMS = [15, 16];
const FILE = "olena.png";

/** O corpo de uma mensagem com ou sem imagem, igual em canal, fórum e resposta de interação. */
export function noticeMessage(notice: DiscordNotice) {
  return {
    allowed_mentions: { parse: [] },
    embeds: [
      {
        color: notice.color,
        ...(notice.png
          ? {
              image: { url: `attachment://${FILE}` },
              ...(notice.searchable ? { description: notice.text.slice(0, 4000) } : {}),
            }
          : { title: notice.title.slice(0, 250), description: notice.text.slice(0, 4000) }),
      },
    ],
    components: notice.components ?? [],
    attachments: notice.png
      ? [{ id: 0, filename: FILE, description: `${notice.title}. ${notice.text}`.slice(0, 1000) }]
      : [],
  };
}
export function discordBody(payload: unknown, png?: Buffer): string | FormData {
  if (!png) return JSON.stringify(payload);
  const form = new FormData();
  form.set("payload_json", JSON.stringify(payload));
  form.set("files[0]", new Blob([new Uint8Array(png)], { type: "image/png" }), FILE);
  return form;
}

export function createDiscordPoster(options: {
  token: string;
  guildId: string;
  fetchImpl?: typeof fetch;
}) {
  const send = async (path: string, body?: string | FormData) =>
    (options.fetchImpl ?? fetch)(`https://discord.com/api/v10${path}`, {
      method: body === undefined ? "GET" : "POST",
      headers: {
        Authorization: `Bot ${options.token}`,
        // No envio com imagem, o próprio fetch monta o cabeçalho do formulário.
        ...(typeof body === "string" ? { "Content-Type": "application/json" } : {}),
      },
      ...(body === undefined ? {} : { body }),
      signal: AbortSignal.timeout(body instanceof FormData ? 10_000 : 4000),
    });

  /** Publica em canal de texto ou abre um tópico quando o canal é um fórum. */
  return async (channelId: string, notice: DiscordNotice) => {
    const response = await send(`/channels/${channelId}`);
    if (!response.ok) throw new Error("discord-channel-access");
    const channel = (await response.json()) as {
      guild_id?: string;
      type?: number;
      flags?: number;
      available_tags?: { id: string; name: string }[];
    };
    const forum = FORUMS.includes(channel.type ?? -1);
    if (
      channel.guild_id !== options.guildId ||
      (!forum && channel.type !== TEXT && channel.type !== NEWS)
    )
      throw new Error("discord-channel-invalid");
    const attempt = (item: DiscordNotice) => {
      const message = noticeMessage(item);
      if (!forum)
        return send(
          `/channels/${channelId}/messages`,
          discordBody(
            { ...message, ...(item.nonce ? { nonce: item.nonce, enforce_nonce: true } : {}) },
            item.png,
          ),
        );
      // Fórum que exige etiqueta recusa tópico sem ela: usa a de sugestão ou a primeira.
      const tags = channel.available_tags ?? [];
      const tag = tags.find(({ name }) => /sugest|ideia/i.test(name)) ?? tags[0];
      return send(
        `/channels/${channelId}/threads`,
        discordBody(
          {
            name: item.title.slice(0, 100),
            message,
            ...(tag && ((channel.flags ?? 0) & 16) !== 0 ? { applied_tags: [tag.id] } : {}),
          },
          item.png,
        ),
      );
    };
    let sent = await attempt(notice);
    // Sem a permissão de anexar arquivos, sai em texto.
    if (sent.status === 403 && notice.png) sent = await attempt({ ...notice, png: undefined });
    if (!sent.ok) throw new Error("discord-send-failed");
  };
}
