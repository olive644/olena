/** Tags que a equipe dá a uma pessoa pelo Discord. O app desenha com estas mesmas cores. */
export const TAG_COLORS = {
  roxo: { label: "Roxo", face: "#7c3aed", ink: "#fff9ef", shade: "#51259b" },
  amarelo: { label: "Amarelo", face: "#facc15", ink: "#292432", shade: "#b88c13" },
  preto: { label: "Preto", face: "#19171e", ink: "#fffdf7", shade: "#514b5b" },
  azul: { label: "Azul", face: "#2563eb", ink: "#fff9ef", shade: "#173f9c" },
  marinho: { label: "Azul escuro", face: "#25416c", ink: "#fff9ef", shade: "#172a48" },
  verde: { label: "Verde", face: "#15803d", ink: "#fff9ef", shade: "#0c5226" },
  vermelho: { label: "Vermelho", face: "#c81e35", ink: "#fff9ef", shade: "#861322" },
  laranja: { label: "Laranja", face: "#fb7a29", ink: "#292432", shade: "#b34d10" },
  rosa: { label: "Rosa", face: "#f28ab8", ink: "#292432", shade: "#b4527f" },
  creme: { label: "Creme", face: "#f1e2c4", ink: "#292432", shade: "#bfa777" },
} as const;
export type TagColor = keyof typeof TAG_COLORS;
export type ProfileTag = { text: string; color: TagColor };
export type StoredTags = Record<string, ProfileTag & { at: number }>;
export const MAX_TAGS = 4;
export const MAX_TAG_LENGTH = 18;

export const isTagColor = (value: unknown): value is TagColor =>
  typeof value === "string" && Object.hasOwn(TAG_COLORS, value);

/** Maiúsculas, espaços simples e só letras, números e poucos sinais. Nulo quando não serve. */
export function tagText(value: unknown): string | null {
  if (typeof value !== "string") return null;
  const text = value.normalize("NFC").replace(/\s+/g, " ").trim().toLocaleUpperCase("pt-BR");
  return text.length >= 2 &&
    text.length <= MAX_TAG_LENGTH &&
    /^[A-ZÀ-ÖØ-Ý0-9 .!+&'-]+$/.test(text) &&
    /[A-ZÀ-ÖØ-Ý0-9]/.test(text)
    ? text
    : null;
}

/** As tags guardadas, da mais antiga para a mais nova, sem nada que o app não saiba desenhar. */
export function publicTags(stored: StoredTags | undefined): (ProfileTag & { id: string })[] {
  return Object.entries(stored ?? {})
    .filter(([, tag]) => tagText(tag?.text) === tag?.text && isTagColor(tag.color))
    .sort(([, a], [, b]) => a.at - b.at)
    .slice(0, MAX_TAGS)
    .map(([id, { text, color }]) => ({ id, text, color }));
}
