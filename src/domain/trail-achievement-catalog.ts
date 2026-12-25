import type { AchievementTheme, AchievementTier } from "./general-achievement-catalog.js";
import type { MathAchievement } from "./math-achievements.js";

export type TrailAchievementMetric =
  "legend" | "days" | "thaw" | "duo" | "steps" | "stops" | "done" | "subjects";
export type TrailAchievement = Omit<MathAchievement, "category" | "metric"> & {
  category: "trail";
  metric: TrailAchievementMetric;
  family: string;
  theme: AchievementTheme;
  tier: AchievementTier;
};
const TIERS = ["bronze", "silver", "gold", "emerald"] as const;
// Conquistas do fogo e das estradas, só do app Android: o app calcula o progresso e publica os ids
// (ver TrailAchievements.kt). Nunca renomeie nem reordene: o id é o que a conta guarda.
const families: readonly [
  "fire" | "road",
  TrailAchievementMetric,
  string,
  string,
  readonly number[],
  AchievementTheme,
][] = [
  [
    "fire",
    "legend",
    "Fogo lendário",
    "Mantenha a ofensiva acesa por {0} dias seguidos.",
    [50, 200, 365, 500],
    "focus",
  ],
  [
    "fire",
    "days",
    "Coleção de brasas",
    "Acenda o fogo em {0} dias, seguidos ou não.",
    [5, 25, 100, 300],
    "focus",
  ],
  ["fire", "thaw", "Quebra-gelo", "Descongele {0} ofensiva antes de ela apagar.", [1], "friends"],
  [
    "fire",
    "duo",
    "Fogo em dupla",
    "Some {0} dias de fogo com a mesma dupla.",
    [3, 10, 30, 100],
    "friends",
  ],
  [
    "road",
    "steps",
    "Passo a passo",
    "Conclua {0} etapas nas suas estradas.",
    [5, 25, 100, 300],
    "routine",
  ],
  [
    "road",
    "stops",
    "Parada marcada",
    "Termine {0} assuntos completos nas suas estradas.",
    [1, 10, 40, 120],
    "routine",
  ],
  [
    "road",
    "done",
    "Linha de chegada",
    "Chegue ao fim de {0} estradas inteiras.",
    [1, 3, 8, 20],
    "routine",
  ],
  [
    "road",
    "subjects",
    "Muitos caminhos",
    "Avance em estradas de {0} matérias diferentes.",
    [2, 4, 7, 10],
    "routine",
  ],
];
export const TRAIL_ACHIEVEMENTS: readonly TrailAchievement[] = families.flatMap(
  ([kind, metric, name, description, targets, theme], art) =>
    targets.map((target, index): TrailAchievement => ({
      category: "trail",
      id: `${kind}-${metric}-${target}`,
      family: `${kind}-${metric}`,
      name,
      description,
      metric,
      target,
      theme,
      tier: targets.length === 1 ? "gold" : TIERS[index]!,
      art,
      rarity: targets.length === 1 || index === 1 ? "uncommon" : index === 0 ? "common" : "rare",
    })),
);
