import type { MathAchievement } from "./math-achievements.js";

export type ChessAchievementMetric =
  | "wins"
  | "elo"
  | "games"
  | "mates"
  | "checkmate"
  | "castle"
  | "promotion"
  | "fork"
  | "pin"
  | "defense"
  | "opening"
  | "endgame";
export type ChessAchievement = Omit<MathAchievement, "category" | "metric"> & {
  category: "chess";
  metric: ChessAchievementMetric;
  family: string;
};
// Quatro famílias de quatro etapas, só do app Android: o app calcula o progresso e publica os ids
// (ver ChessAchievements.kt). Nunca renomeie nem reordene: o id é o que a conta guarda.
const families: readonly [ChessAchievementMetric, string, string, readonly number[]][] = [
  ["wins", "Salto da vitória", "Vença {0} partidas contra a Olena.", [1, 5, 10, 25]],
  ["elo", "Coroa do tabuleiro", "Chegue a {0} de Elo contra a Olena.", [300, 700, 1200, 1500]],
  [
    "games",
    "Tempo de tabuleiro",
    "Termine {0} partidas de 10 minutos contra a Olena.",
    [5, 15, 30, 60],
  ],
  [
    "mates",
    "Livro de mates",
    "Aprenda {0} mates nos treinos da Torre dos Lances.",
    [5, 15, 30, 60],
  ],
  ["checkmate", "Mate de mestre", "Dê xeque-mate em {0} partidas contra a Olena.", [1, 3, 10, 25]],
  ["castle", "Rei em segurança", "Faça roque em {0} partidas contra a Olena.", [1, 5, 15, 30]],
  ["promotion", "Peão coroado", "Promova um peão em {0} partidas contra a Olena.", [1, 3, 10, 25]],
  [
    "fork",
    "Garfo certeiro",
    "Ataque duas peças maiores ao mesmo tempo, com uma peça só, em {0} partidas.",
    [1, 5, 15, 30],
  ],
  [
    "pin",
    "Cravada firme",
    "Crave uma peça da Olena contra outra de maior valor em {0} partidas.",
    [1, 5, 15, 30],
  ],
  [
    "defense",
    "Defesa de ferro",
    "Vença {0} partidas depois de ficar 3 pontos de material atrás.",
    [1, 3, 8, 20],
  ],
  [
    "opening",
    "Abertura sólida",
    "Jogue os 10 primeiros lances sem perder nenhuma peça em {0} partidas.",
    [1, 5, 15, 30],
  ],
  [
    "endgame",
    "Mestre dos finais",
    "Vença {0} partidas que acabam com 8 peças ou menos no tabuleiro.",
    [1, 3, 10, 20],
  ],
];
export const CHESS_ACHIEVEMENTS: readonly ChessAchievement[] = families.flatMap(
  ([metric, name, description, targets], art) =>
    targets.map((target, tier): ChessAchievement => ({
      category: "chess",
      id: `chess-${metric}-${target}`,
      family: `chess-${metric}`,
      name,
      description,
      metric,
      target,
      art,
      rarity: tier === targets.length - 1 ? "rare" : tier > 1 ? "uncommon" : "common",
    })),
);
