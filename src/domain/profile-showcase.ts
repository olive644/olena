/**
 * O que o balão do perfil mostra a quem visita: a sequência de dias, o elo do xadrez e o XP que define a Olena.
 * O app publica a sequência e o elo; o XP é o que o servidor já aceitou para os rankings.
 */
export type Showcase = { streak: number; day: string; elo: number };

const DAY = 86_400_000;
const MAX_STREAK = 3650;
const MAX_ELO = 4000;

const whole = (value: unknown, max: number): value is number =>
  typeof value === "number" && Number.isSafeInteger(value) && value >= 0 && value <= max;

/** `day` é o último dia que segura a sequência, na data local de quem publica. */
export function validShowcase(value: unknown, now: number): value is Showcase {
  if (!value || typeof value !== "object" || Array.isArray(value)) return false;
  const item = value as Record<string, unknown>;
  const day = item["day"];
  return (
    Object.keys(item).length === 3 &&
    whole(item["streak"], MAX_STREAK) &&
    whole(item["elo"], MAX_ELO) &&
    typeof day === "string" &&
    /^\d{4}-\d{2}-\d{2}$/.test(day) &&
    Number.isFinite(Date.parse(day)) &&
    Date.parse(day) <= now + 2 * DAY
  );
}

/**
 * Sem estudar, o app da pessoa não publica nada novo: a sequência apaga sozinha aqui. Quem estudou ontem ainda
 * está em dia até o fim de hoje no fuso mais atrasado, por isso a folga é de dois dias e meio contados do início do dia.
 */
export function publicShowcase(value: Showcase | undefined, xp: number, now: number) {
  const fresh = value !== undefined && now - Date.parse(value.day) < 2.5 * DAY;
  return { streak: fresh ? value.streak : 0, elo: value?.elo ?? 0, xp };
}
