import { localizeResource } from "../i18n/runtime.js";
import { PRIDE_THEMES } from "./profile-cosmetics.js";
export const PROFILE_COVERS = localizeResource([
  { id: "helena", name: "Noite da Olena" },
  { id: "solar", name: "Eclipse Solar" },
  { id: "aurora", name: "Aurora" },
  { id: "forest", name: "Bosque" },
  { id: "ocean", name: "Oceano" },
  ...PRIDE_THEMES,
  { id: "mathematics", name: "Horizonte dos números" },
  { id: "english", name: "Horizonte das palavras" },
  { id: "chess", name: "Horizonte do tabuleiro" },
  { id: "natal_noite", name: "Noite de Natal" },
  { id: "natal_presentes", name: "Presentes de Natal" },
  { id: "natal_luzes", name: "Luzes de Natal" },
] as const);
export type ProfileCover = (typeof PROFILE_COVERS)[number]["id"];
export function profileCover(value: unknown): ProfileCover {
  return PROFILE_COVERS.find((cover) => cover.id === value)?.id ?? "helena";
}
