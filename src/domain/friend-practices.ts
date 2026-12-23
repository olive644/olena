import type { PracticeSubject } from "./practice-xp";

export type FriendPractice = { subject: PracticeSubject; rounds: number; days: number };

const FAMILY: Record<PracticeSubject, RegExp> = {
  mathematics: /^rounds-(\d+)$/,
  english: /^english-rounds-(\d+)$/,
  chess: /^chess-games-(\d+)$/,
};

/**
 * Matérias que a pessoa visitada já praticou. O XP não é publicado: as rodadas vêm da maior meta
 * de conquista publicada ("pelo menos N") e os dias, das sequências recentes.
 */
export function friendPractices(
  achievements: readonly string[],
  streaks?: { islands?: number; english?: number },
): FriendPractice[] {
  return (["mathematics", "english", "chess"] as const)
    .map((subject) => ({
      subject,
      rounds: Math.max(0, ...achievements.map((id) => Number(FAMILY[subject].exec(id)?.[1] ?? 0))),
      days:
        (subject === "mathematics"
          ? streaks?.islands
          : subject === "english"
            ? streaks?.english
            : 0) ?? 0,
    }))
    .filter((item) => item.rounds > 0 || item.days > 0)
    .sort((a, b) => b.rounds - a.rounds || b.days - a.days);
}
