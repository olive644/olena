import {
  ARCANA_IDS,
  isArcanaId,
  isLegacyCard,
  type ArcanaId,
  type LegacyCardId,
} from "./arcana-ids";
export const OLIVER_CARDS = ARCANA_IDS.filter((id) => id !== "major-17").map((id) => ({
  id,
  chance: 100 / 77,
}));
export type OliverCardId = ArcanaId | LegacyCardId;
export function isOliverCard(value: unknown): value is OliverCardId {
  return isArcanaId(value) || isLegacyCard(value);
}
export function randomCardRoll() {
  const sample = new Uint32Array(1);
  crypto.getRandomValues(sample);
  return sample[0]! / 4294967296;
}
function roll(random: () => number) {
  const value = random();
  if (!Number.isFinite(value) || value < 0 || value >= 1) throw new Error("Sorteio inválido.");
  return value;
}
/** Rodadas com mais pontos deixam a Poeira mais brilhante: 0 até 100 pontos, 1 a partir de 700. */
export const BOOST_START_POINTS = 100;
export const BOOST_FULL_POINTS = 700;
export function cardBoost(points: number) {
  if (!Number.isFinite(points)) return 0;
  return Math.min(
    1,
    Math.max(0, (points - BOOST_START_POINTS) / (BOOST_FULL_POINTS - BOOST_START_POINTS)),
  );
}
/** As 21 Épicas (arcanos maiores sem a Estrela) vêm primeiro em OLIVER_CARDS. */
const EPIC_COUNT = OLIVER_CARDS.filter((card) => card.id.startsWith("major-")).length;
const BASE_EPIC = EPIC_COUNT / OLIVER_CARDS.length;
/**
 * Sem bônus, cada carta sai com a mesma chance (Épica 21/77) e 2 cartas em 20%. Com bônus máximo,
 * Épica 50% e 2 cartas 40%. Um só sorteio por carta: com bônus 0 o resultado é o mesmo de antes.
 */
export function drawOliverCards(random = randomCardRoll, boost = 0): ArcanaId[] {
  const level = Math.min(1, Math.max(0, Number.isFinite(boost) ? boost : 0));
  const count = roll(random) < 0.8 - 0.2 * level ? 1 : 2;
  const epic = BASE_EPIC + (0.5 - BASE_EPIC) * level;
  return Array.from({ length: count }, () => {
    const value = roll(random);
    const index =
      value < epic
        ? Math.floor((value / epic) * EPIC_COUNT)
        : EPIC_COUNT +
          Math.floor(((value - epic) / (1 - epic)) * (OLIVER_CARDS.length - EPIC_COUNT));
    return OLIVER_CARDS[Math.min(OLIVER_CARDS.length - 1, index)]!.id;
  });
}
