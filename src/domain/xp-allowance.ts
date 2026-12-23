/**
 * Quanto XP uma conta pode mostrar nos rankings. O XP é informado pelo app, então o servidor só aceita o que caberia no tempo:
 * um crédito que enche por hora e se gasta a cada aumento, e um começo limitado pela idade da conta no Firebase, que o app não muda.
 * O ritmo cobre horas seguidas de estudo por dia (uma partida de xadrez vale até 30 e uma prova da estrada até 40).
 */
export const XP_CREDIT_MAX = 8_000;
export const XP_CREDIT_PER_HOUR = 300;
export const FIRST_XP_LIMIT = 100_000;

export type PublishedXp = {
  practice: number;
  chess: number;
  at: number;
  /** XP que ainda pode ser somado. Ausente em contas de antes desta regra: começam com o crédito cheio. */
  credit?: number;
};

/** O máximo da primeira publicação. Sem data de criação conhecida, vale como conta criada agora. */
export function firstXpLimit(createdAt: number | undefined, now: number): number {
  const known = createdAt !== undefined && Number.isFinite(createdAt) && createdAt > 0;
  const hours = known ? Math.max(0, now - createdAt) / 3_600_000 : 0;
  return Math.min(FIRST_XP_LIMIT, Math.floor(XP_CREDIT_MAX + hours * XP_CREDIT_PER_HOUR));
}

export function allowXp(
  before: PublishedXp | undefined,
  sent: { practice: number; chess: number },
  now: number,
  createdAt?: number,
): PublishedXp {
  if (!before) {
    const limit = firstXpLimit(createdAt, now);
    const practice = Math.min(sent.practice, limit);
    return {
      practice,
      chess: Math.min(sent.chess, practice),
      at: now,
      credit: Math.min(XP_CREDIT_MAX, limit - practice),
    };
  }
  const hours = Math.max(0, now - before.at) / 3_600_000;
  const credit = Math.min(
    XP_CREDIT_MAX,
    Math.max(0, before.credit ?? XP_CREDIT_MAX) + hours * XP_CREDIT_PER_HOUR,
  );
  const room = Math.floor(credit);
  // XP ganho não se perde: um celular novo, ainda sem o histórico, não derruba o que já foi publicado.
  const practice = Math.max(before.practice, Math.min(sent.practice, before.practice + room));
  const chess = Math.max(before.chess, Math.min(sent.chess, practice, before.chess + room));
  const spent = Math.max(practice - before.practice, chess - before.chess);
  return { practice, chess, at: Math.max(now, before.at), credit: credit - spent };
}
