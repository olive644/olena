export type PracticeSubject = "mathematics" | "english" | "chess";
export type PracticeXpEntry = { subject: PracticeSubject; xp: number; rounds: number };

export const PRACTICE_SUBJECT_NAMES: Record<PracticeSubject, string> = {
  mathematics: "Matemática",
  english: "Inglês",
  chess: "Xadrez",
};

export function practiceSubjectOf(islandId: string | undefined): PracticeSubject | undefined {
  if (!islandId) return;
  if (/^(math|mathematics)(:|$)/.test(islandId)) return "mathematics";
  if (islandId === "english" || islandId === "languages") return "english";
  if (islandId === "chess") return "chess";
  return;
}

/**
 * XP e rodadas por matéria, a mesma conta do app: o recibo do XP é o id da atividade, e a
 * atividade diz a ilha. O XP antigo, sem recibo, não tem matéria conhecida e fica de fora.
 */
export function practiceXp(
  rewards: Readonly<Record<string, number>>,
  activities: readonly { id: string; islandId?: string | undefined }[],
): PracticeXpEntry[] {
  const totals: Record<PracticeSubject, PracticeXpEntry> = {
    mathematics: { subject: "mathematics", xp: 0, rounds: 0 },
    english: { subject: "english", xp: 0, rounds: 0 },
    chess: { subject: "chess", xp: 0, rounds: 0 },
  };
  const counted = new Set<string>();
  for (const activity of activities) {
    const subject = practiceSubjectOf(activity.islandId);
    if (!subject || !activity.id || counted.has(activity.id)) continue;
    counted.add(activity.id);
    totals[subject].rounds += 1;
    totals[subject].xp += rewards[activity.id] ?? 0;
  }
  // A rodada de matemática do site grava o XP com recibo próprio, `math:<curso>:<uuid>`.
  for (const [id, amount] of Object.entries(rewards))
    if (id.startsWith("math:") && !counted.has(id)) totals.mathematics.xp += amount;
  return [totals.mathematics, totals.english, totals.chess].sort(
    (a, b) => b.xp - a.xp || b.rounds - a.rounds,
  );
}
