import {
  profileFrame,
  profileBackground,
  type ProfileFrame,
  type ProfileBackground,
} from "./profile-cosmetics.js";
import { recognizeSocialLink } from "./profile-identity.js";

// Metadados visuais, nunca autorização de plano, recompensa ou XP.
export type SocialProfileDetails = {
  level: number;
  frame?: ProfileFrame;
  background?: ProfileBackground;
  streaks: { pomodoro: number; timer: number; islands: number; english?: number; daily?: number };
  socialLinks: string[];
  updatedAt?: number;
};

export function validSocialProfileDetails(value: unknown): value is SocialProfileDetails {
  if (!value || typeof value !== "object") return false;
  const item = value as Partial<SocialProfileDetails>;
  return (
    (item.frame === undefined || profileFrame(item.frame) === item.frame) &&
    (item.background === undefined || profileBackground(item.background) === item.background) &&
    Number.isSafeInteger(item.level) &&
    Number(item.level) >= 1 &&
    Number(item.level) <= 1_000_000 &&
    !!item.streaks &&
    typeof item.streaks === "object" &&
    ["pomodoro", "timer", "islands"].every((key) => {
      const count = item.streaks![key as keyof SocialProfileDetails["streaks"]];
      return Number.isSafeInteger(count) && Number(count) >= 0 && Number(count) <= 100_000;
    }) &&
    (item.streaks.daily === undefined ||
      (Number.isSafeInteger(item.streaks.daily) &&
        Number(item.streaks.daily) >= 0 &&
        Number(item.streaks.daily) <= 100_000)) &&
    (item.streaks.english === undefined ||
      (Number.isSafeInteger(item.streaks.english) &&
        Number(item.streaks.english) >= 0 &&
        Number(item.streaks.english) <= 100_000)) &&
    Array.isArray(item.socialLinks) &&
    item.socialLinks.length <= 5 &&
    item.socialLinks.every((link) => typeof link === "string" && !!recognizeSocialLink(link))
  );
}

// O Realtime Database omite listas vazias. Ausência de links não apaga nível ou streaks.
export function publicProfileDetails(value: unknown): SocialProfileDetails | undefined {
  if (!value || typeof value !== "object" || Array.isArray(value)) return undefined;
  const record = value as Record<string, unknown>;
  const normalized = { ...record, socialLinks: record["socialLinks"] ?? [] };
  return validSocialProfileDetails(normalized) ? normalized : undefined;
}
