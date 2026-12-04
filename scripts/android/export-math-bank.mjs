// Exporta o banco de questões de Matemática da web para o app Android.
// Uso: node scripts/android/export-math-bank.mjs
// Gera android/app/src/main/assets/math/bank.json (banco) e
// android/app/src/test/resources/math/*.json (amostras para testes de paridade).
import { runnerImport } from "vite";
import { writeFileSync } from "node:fs";

const load = async (path) =>
  (await runnerImport(path, { root: process.cwd(), configFile: false, logLevel: "error" })).module;
const bank = await load("/src/data/math-challenge-bank.ts");
const { MATH_COURSES } = await load("/src/data/math-courses.ts");
const { mathReviewExplanation } = await load("/src/domain/math-review-explanation.ts");
const engine = await load("/src/domain/math-mastery-engine.ts");
const mastery = await load("/src/domain/math-mastery-progress.ts");
const challenge = await load("/src/domain/math-challenge-progress.ts");
const game = await load("/src/domain/math-game-progress.ts");

// Permutação aplicada por challengeQuestion para um embaralhamento.
function permutation(index, level, shuffle) {
  const p = [0, 1, 2, 3];
  let state = ((shuffle + index * 97 + level * 389) % 2147483646) + 1;
  for (let i = 3; i > 0; i--) {
    state = (state * 16807) % 2147483647;
    const j = state % (i + 1);
    [p[i], p[j]] = [p[j], p[i]];
  }
  return p;
}

const sources = [];
const reviews = [];
const intern = (list, value) => {
  const at = list.indexOf(value);
  if (at !== -1) return at;
  list.push(value);
  return list.length - 1;
};
const courses = MATH_COURSES.map((course) => ({
  id: course.id,
  title: course.title,
  subject: course.subject,
  initialQuestionSeconds: course.initialQuestionSeconds,
  color: course.color,
  shade: course.shade,
  light: course.light,
  topics: [...course.topics],
  levels: Array.from({ length: 6 }, (_, level) =>
    Array.from({ length: 72 }, (_, index) => {
      const q = bank.challengeQuestion(course.id, level, index, 1);
      const p = permutation(index, level, 1);
      const base = [];
      p.forEach((from, k) => (base[from] = q.choices[k]));
      let explanation = null;
      try {
        explanation = mathReviewExplanation(course.id, {
          ...q,
          phase: index >= 48 ? "final" : "practice",
          position: null,
        });
      } catch {
        explanation = null;
      }
      return {
        id: q.id,
        format: q.format,
        expression: q.expression,
        answer: q.answer,
        choices: base,
        seed: q.seed,
        budget: q.budget,
        drain: q.drain,
        difficulty: q.difficulty,
        source: intern(sources, q.source),
        review: intern(reviews, q.review),
        explanation,
      };
    }),
  ),
}));
writeFileSync(
  "android/app/src/main/assets/math/bank.json",
  JSON.stringify({ revision: 3, sources, reviews, courses }),
);

// Amostras de embaralhamento: questão completa como a web entrega.
const samples = [];
let rng = 12345;
const rand = (n) => ((rng = (rng * 16807) % 2147483647), rng % n);
for (let k = 0; k < 400; k++) {
  const course = MATH_COURSES[rand(6)].id;
  const level = rand(6),
    index = rand(72),
    shuffle = 1 + rand(100000);
  samples.push({
    course,
    level,
    index,
    shuffle,
    question: bank.challengeQuestion(course, level, index, shuffle),
  });
}
writeFileSync("android/app/src/test/resources/math/shuffle-samples.json", JSON.stringify(samples));

// Partidas simuladas no motor da web: cada passo guarda pergunta, resposta e progresso.
function simulate(courseId, seedValue, steps, accuracy) {
  let s = seedValue;
  const r = () => ((s = (s * 16807) % 2147483647), (s - 1) / 2147483646);
  let p = mastery.upgradeMasteryProgress(challenge.upgradeChallengeProgress(game.emptyMathGame()));
  let streak = 0;
  const trace = [];
  for (let step = 0; step < steps; step++) {
    const q = engine.nextMasteryQuestion(courseId, p);
    const roll = r();
    const timedOut = roll > 0.97;
    const right = roll < accuracy;
    const wrongChoices = q.choices.filter((c) => c !== q.answer);
    const choice = right ? q.answer : wrongChoices[Math.floor(r() * wrongChoices.length)];
    const limit = q.budget / q.drain;
    const elapsed = timedOut ? limit : Math.round(r() * limit * 0.9 * 1000) / 1000;
    const result = engine.assessMastery(courseId, p, q, choice, elapsed, streak, timedOut);
    trace.push({
      question: q,
      choice,
      elapsed,
      streak,
      timedOut,
      correct: result.correct,
      fast: result.fast,
      points: result.points,
      message: result.message,
      nextStreak: result.streak,
      milestone: result.milestone,
      finalOutcome: result.finalOutcome,
      progress: result.progress,
      percent: mastery.masteryCompletion(result.progress).percent,
    });
    p = result.progress;
    streak = result.streak;
    if (p.confirmed === 63) break;
  }
  return trace;
}
const traces = [
  { course: "foundations", trace: simulate("foundations", 7, 900, 0.9) },
  { course: "school", trace: simulate("school", 99, 400, 0.6) },
  { course: "calculus2", trace: simulate("calculus2", 4242, 300, 0.75) },
];
writeFileSync("android/app/src/test/resources/math/engine-traces.json", JSON.stringify(traces));

// Mesclagem e validação de progresso, para o porte do armazenamento.
const merges = [];
for (let k = 0; k + 1 < traces[0].trace.length && merges.length < 40; k += 17) {
  const a = traces[0].trace[k].progress,
    b = traces[1].trace[Math.min(k, traces[1].trace.length - 1)].progress;
  merges.push({
    a,
    b,
    merged: mastery.mergeMasteryProgress(a, b),
    valid: mastery.validMasteryProgress(a),
  });
}
writeFileSync("android/app/src/test/resources/math/merge-samples.json", JSON.stringify(merges));
console.log(
  "banco:",
  courses.length,
  "lugares; fontes",
  sources.length,
  "revisões",
  reviews.length,
  "| passos:",
  traces
    .map(
      (t) =>
        t.course +
        "=" +
        t.trace.length +
        (t.trace.at(-1).progress.confirmed === 63 ? " (completo)" : ""),
    )
    .join(" "),
);

// Formatação das expressões (math-notation.ts) para cada questão do banco e alguns casos extremos.
const { formatMathNotation } = await load("/src/domain/math-notation.ts");
const notationInputs = new Set([
  "x^2y",
  "sqrt(x+1)",
  "f'(2) = ?",
  "a_12 + b^(−3)",
  "x^1.5",
  "f(3) + f'(x)",
  "2x + 3y",
  "xy",
]);
for (const course of courses)
  for (const level of course.levels)
    for (const entry of level) notationInputs.add(entry.expression);
writeFileSync(
  "android/app/src/test/resources/math/notation-samples.json",
  JSON.stringify([...notationInputs].map((input) => [input, formatMathNotation(input)])),
);
console.log("notação:", notationInputs.size, "expressões");

// Sorteio das cartas com o bônus por pontos (oliver-cards.ts) e a chance da Lendária.
const cards = await load("/src/data/oliver-cards.ts");
const rewards = await load("/src/data/math-place-rewards.ts");
const draws = [];
let seed = 7;
const next = () => ((seed = (seed * 48271) % 2147483647), seed / 2147483647);
for (const points of [0, 100, 150, 400, 699, 700, 2000]) {
  for (let i = 0; i < 60; i++) {
    const rolls = [next(), next(), next()];
    const used = [...rolls];
    draws.push({
      points,
      boost: cards.cardBoost(points),
      rolls: used,
      cards: cards.drawOliverCards(() => rolls.shift(), cards.cardBoost(points)),
    });
  }
}
writeFileSync(
  "android/app/src/test/resources/math/card-draws.json",
  JSON.stringify({
    ids: cards.OLIVER_CARDS.map((c) => c.id),
    draws,
    arcane: [0, 100, 250, 400, 700, 900].map((p) => [p, rewards.arcaneChestChance(p)]),
  }),
);
console.log("cartas:", draws.length, "sorteios");
