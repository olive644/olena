import { isRewardCourse, isEnglishRewardCourse, type RewardCourseId } from "./reward-courses";

import {
  cardBoost,
  drawOliverCards,
  isOliverCard,
  randomCardRoll,
  type OliverCardId,
} from "./oliver-cards";
import { OLIVER_TAROT, type OliverArtworkId } from "./oliver-tarot";
import { writeSyncedStorage } from "./synced-storage";
import { activeArcanaId } from "./arcana-ids";

export const MATH_PLACE_REWARDS_KEY = "helena.mathPlaceRewards.v1";
export const ENGLISH_REWARDS_KEY = "helena.englishRewards.v1";
export function rewardsStorageKey(course: RewardCourseId) {
  return isEnglishRewardCourse(course) ? ENGLISH_REWARDS_KEY : MATH_PLACE_REWARDS_KEY;
}
export const COMMON_CHEST_POINTS = 100;
const COMMON_CHEST_WAIT = 10_000;
const MAX_MATH_CHESTS = 3;
/** Lendária (a Estrela do Oliver): 5% com 100 pontos, subindo até 15% com 700 ou mais. */
export function arcaneChestChance(points: number) {
  return 0.05 + 0.1 * cardBoost(points);
}
export type MathChest = {
  id: string;
  unlockAt: number | null;
  opened: boolean;
  cards?: OliverCardId[];
  revealed?: number;
  revealedAt?: (number | null)[];
  kind?: "common" | "arcane";
  arcana?: typeof OLIVER_TAROT.id | "oliver-star-tarot";
};
export function chestCards(chest: MathChest): OliverArtworkId[] {
  return (chest.arcana ? [chest.arcana] : (chest.cards ?? []))
    .map(activeArcanaId)
    .filter((id) => id !== undefined);
}
export function isChestCollected(chest: MathChest) {
  return (
    chest.opened &&
    (chestCards(chest).length === 0 || (chest.revealed ?? 0) >= chestCards(chest).length)
  );
}
export type MathPlaceRewards = {
  points: number;
  receipts: string[];
  chests: MathChest[];
  rounds?: Record<string, number>;
};
const empty = (): MathPlaceRewards => ({ points: 0, receipts: [], chests: [] });
export function parseMathRewards(
  serialized: string,
): Partial<Record<RewardCourseId, MathPlaceRewards>> {
  try {
    const raw: unknown = JSON.parse(serialized);
    if (!raw || typeof raw !== "object") return {};
    return Object.fromEntries(
      Object.entries(raw).filter(([course, item]) => {
        if (!isRewardCourse(course) || !item || typeof item !== "object") return false;
        const value = item as MathPlaceRewards;
        return (
          Number.isSafeInteger(value.points) &&
          value.points >= 0 &&
          (value.rounds === undefined ||
            (value.rounds !== null &&
              typeof value.rounds === "object" &&
              !Array.isArray(value.rounds) &&
              Object.values(value.rounds).every(
                (points) => Number.isSafeInteger(points) && points >= 0,
              ) &&
              Object.values(value.rounds).reduce((sum, points) => sum + points, 0) <=
                value.points)) &&
          Array.isArray(value.receipts) &&
          value.receipts.every((id) => typeof id === "string") &&
          Array.isArray(value.chests) &&
          value.chests.every(
            (chest) =>
              chest &&
              typeof chest.id === "string" &&
              typeof chest.opened === "boolean" &&
              (chest.revealedAt === undefined ||
                (Array.isArray(chest.revealedAt) &&
                  chest.revealedAt.length <= 2 &&
                  chest.revealedAt.every(
                    (at) =>
                      at === null ||
                      (Number.isSafeInteger(at) && at >= 0 && at <= 8640000000000000),
                  ))) &&
              (chest.kind === undefined || chest.kind === "common" || chest.kind === "arcane") &&
              (chest.arcana === undefined ||
                (chest.kind === "arcane" &&
                  (chest.arcana === OLIVER_TAROT.id || chest.arcana === "oliver-star-tarot") &&
                  (!chest.opened ||
                    (Number.isInteger(chest.revealed) &&
                      chest.revealed! >= 0 &&
                      chest.revealed! <= 2)))) &&
              (chest.kind !== "arcane" ||
                chest.arcana === OLIVER_TAROT.id ||
                chest.arcana === "oliver-star-tarot") &&
              (chest.cards === undefined ||
                (Array.isArray(chest.cards) &&
                  chest.cards.length >= 1 &&
                  chest.cards.length <= 2 &&
                  chest.cards.every(isOliverCard) &&
                  chest.opened &&
                  Number.isInteger(chest.revealed) &&
                  chest.revealed! >= 0 &&
                  chest.revealed! <= chest.cards.length)) &&
              (chest.unlockAt === null ||
                (Number.isSafeInteger(chest.unlockAt) && chest.unlockAt >= 0)),
          )
        );
      }),
    );
  } catch {
    return {};
  }
}
function readAll() {
  const english = Object.fromEntries(
    Object.entries(parseMathRewards(localStorage.getItem(ENGLISH_REWARDS_KEY) ?? "{}")).filter(
      ([key]) => isEnglishRewardCourse(key),
    ),
  );
  return {
    ...parseMathRewards(localStorage.getItem(MATH_PLACE_REWARDS_KEY) ?? "{}"),
    ...english,
  };
}
export function mathPlaceRewards(course: RewardCourseId): MathPlaceRewards {
  return readAll()[course] ?? empty();
}
function save(course: RewardCourseId, value: MathPlaceRewards) {
  const key = rewardsStorageKey(course);
  writeSyncedStorage(
    key,
    JSON.stringify({ ...parseMathRewards(localStorage.getItem(key) ?? "{}"), [course]: value }),
  );
  return value;
}
export function finishMathPlace(
  course: RewardCourseId,
  id: string,
  points: number,
  random = randomCardRoll,
) {
  return settlePlace(course, id, points, points, random);
}

/** Practice answers already have point receipts; completion only grants its chest. */
export function finishEnglishRound(
  course: RewardCourseId,
  id: string,
  earnedPoints: number,
  random = randomCardRoll,
) {
  if (!isEnglishRewardCourse(course) || earnedPoints > 4800)
    throw new Error("Rodada de inglês inválida.");
  return settlePlace(course, `${id}:completed`, 0, earnedPoints, random);
}

function settlePlace(
  course: RewardCourseId,
  id: string,
  points: number,
  chestPoints: number,
  random: () => number,
) {
  const value = mathPlaceRewards(course);
  if (
    !id ||
    !Number.isSafeInteger(points) ||
    points < 0 ||
    !Number.isSafeInteger(chestPoints) ||
    chestPoints < 0 ||
    !Number.isSafeInteger(value.points + points)
  )
    throw new Error("Pontuação inválida.");
  if (value.receipts.includes(id)) return value;
  const eligible =
    chestPoints >= COMMON_CHEST_POINTS &&
    value.chests.filter((chest) => !isChestCollected(chest)).length < MAX_MATH_CHESTS;
  const roll = eligible ? random() : 1;
  if (!Number.isFinite(roll) || roll < 0 || (eligible && roll >= 1))
    throw new Error("Sorteio inválido.");
  const arcane = roll < arcaneChestChance(chestPoints);
  return save(course, {
    points: value.points + points,
    receipts: [...value.receipts, id],
    rounds: { ...value.rounds, [id]: points },
    chests: eligible
      ? [
          ...value.chests,
          {
            id,
            unlockAt: Date.now() + COMMON_CHEST_WAIT,
            opened: false,
            ...(arcane ? { kind: "arcane" as const, arcana: OLIVER_TAROT.id } : {}),
          },
        ]
      : value.chests,
  });
}
export function unlockMathChest(course: RewardCourseId, id: string, now = Date.now()) {
  const value = mathPlaceRewards(course);
  return save(course, {
    ...value,
    chests: value.chests.map((chest) =>
      chest.id === id && !chest.opened
        ? { ...chest, unlockAt: Math.min(chest.unlockAt ?? Infinity, now + COMMON_CHEST_WAIT) }
        : chest,
    ),
  });
}
export function openMathChest(
  course: RewardCourseId,
  id: string,
  now = Date.now(),
  random?: () => number,
) {
  const value = mathPlaceRewards(course);
  return save(course, {
    ...value,
    chests: value.chests.map((chest) =>
      chest.id === id && !chest.opened && chest.unlockAt !== null && chest.unlockAt <= now
        ? {
            ...chest,
            opened: true,
            ...(chest.arcana
              ? {}
              : { cards: drawOliverCards(random, cardBoost(value.rounds?.[id] ?? 0)) }),
            revealed: 0,
          }
        : chest,
    ),
  });
}
export function revealMathCard(course: RewardCourseId, id: string, now = Date.now()) {
  if (!Number.isSafeInteger(now) || now < 0 || now > 8640000000000000)
    throw new Error("Data inválida.");
  const value = mathPlaceRewards(course);
  return save(course, {
    ...value,
    chests: value.chests.map((chest) =>
      chest.id === id && chest.opened && (chest.revealed ?? 0) < chestCards(chest).length
        ? {
            ...chest,
            revealed: (chest.revealed ?? 0) + 1,
            revealedAt: [
              ...Array.from(
                { length: chest.revealed ?? 0 },
                (_, i) => chest.revealedAt?.[i] ?? null,
              ),
              now,
            ],
          }
        : chest,
    ),
  });
}
export function oliverCollection(): Partial<Record<OliverArtworkId, number>> {
  const collection: Partial<Record<OliverArtworkId, number>> = {};
  for (const place of Object.values(readAll()))
    for (const chest of place.chests) {
      for (const card of chestCards(chest).slice(0, chest.revealed ?? 0))
        collection[card] = (collection[card] ?? 0) + 1;
    }
  return collection;
}
export function oliverCardDates(): Partial<Record<OliverArtworkId, number>> {
  const dates: Partial<Record<OliverArtworkId, number>> = {};
  for (const place of Object.values(readAll()))
    for (const chest of place.chests) {
      chestCards(chest)
        .slice(0, chest.revealed ?? 0)
        .forEach((id, index) => {
          const at = chest.revealedAt?.[index];
          if (typeof at === "number" && (dates[id] === undefined || at < dates[id]!))
            dates[id] = at;
        });
    }
  return dates;
}
