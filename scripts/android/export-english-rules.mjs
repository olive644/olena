// Exporta as regras do currículo de Inglês (tabelas de dificuldade, famílias de habilidade, contexto e A1) e amostras
// de funções para o app Android. Uso: node scripts/android/export-english-rules.mjs
//
// Roda o mesmo código da web (src/domain/english-*.ts), então o Kotlin lê as tabelas em vez de retranscrevê-las e o
// teste de paridade (EnglishRulesParityTest) compara o resultado das funções com o da web.
import { runnerImport } from "vite";
import { copyFileSync, mkdirSync, writeFileSync } from "node:fs";

const load = async (path) =>
  (await runnerImport(path, { root: process.cwd(), configFile: false, logLevel: "error" })).module;
const diff = await load("/src/domain/english-difficulty.ts");
const skills = await load("/src/domain/english-skills.ts");
const learning = await load("/src/domain/english-learning.ts");
const a1 = await load("/src/domain/english-a1.ts");
const order = await load("/src/domain/english-part-order.ts");
const answer = await load("/src/domain/english-answer.ts");
const words = await load("/src/domain/english-word-order.ts");

const PARTS = order.ENGLISH_PART_COUNT;
const parts = Array.from({ length: PARTS }, (_, part) => {
  const scenes = diff.englishBankSize(part) / 4;
  return {
    bank: diff.englishBankSize(part),
    levels: Array.from({ length: scenes }, (_, scene) => diff.englishDifficulty(part, scene * 4)),
    skills: Array.from({ length: scenes }, (_, scene) => skills.englishSkill(part, scene)),
    contexts: Array.from({ length: scenes }, (_, scene) => skills.englishContext(part, scene)),
  };
});
const rules = {
  partOrder: [...order.ENGLISH_PART_ORDER],
  legacyPartCount: order.LEGACY_ENGLISH_PART_COUNT,
  parts,
  a1: {
    bank: a1.A1_BANK,
    unitTarget: a1.A1_UNIT_TARGET,
    units: Array.from({ length: a1.A1_BANK }, (_, id) => a1.a1Unit(id)),
    difficulty: Array.from({ length: a1.A1_BANK }, (_, id) => a1.a1Difficulty(id)),
  },
};
const dir = "android/app/src/main/assets/english";
mkdirSync(dir, { recursive: true });
writeFileSync(`${dir}/rules.json`, JSON.stringify(rules));
// Conteúdo das partes e do A1, o mesmo JSON que a web baixa sob demanda.
for (const [from, to] of [
  ["public/languages/en/english-v4.json", "english-v4.json"],
  ["public/languages/en/english-a1-v1.json", "english-a1-v1.json"],
])
  copyFileSync(from, `${dir}/${to}`);

// Amostras para o teste de paridade.
const phrases = [
  "I am a student",
  "She likes tea",
  "We read books every day",
  "Where is the station",
  "Do you like it",
  "Yes",
  "a a b a",
];
const answers = [
  "I'm here.",
  "Isn’t it?",
  "They'll go, won't they!",
  "  It  IS  fine ",
  "Can't stop",
  "We've done it",
];
const samples = {
  confirmations: Array.from({ length: PARTS }, (_, part) =>
    Array.from({ length: 12 }, (_, seed) => learning.englishConfirmation(part, seed)),
  ),
  ready: Array.from({ length: PARTS }, (_, part) => {
    const all = Array.from({ length: diff.englishBankSize(part) }, (_, id) => id);
    return [
      learning.englishLearningReady(part, all),
      learning.englishLearningReady(part, all.slice(0, 40)),
      learning.englishLearningReady(part, []),
    ];
  }),
  scrambles: phrases.map((phrase) => ({ phrase, order: words.scrambledWordOrder(phrase) })),
  keys: answers.map((value) => ({ value, key: answer.englishAnswerKey(value) })),
  unlock: [0, 1, 2, 3, 4, 5, 6, 7].map((part) => ({
    part,
    open: Array.from({ length: PARTS }, (_, previous) =>
      order.englishPartUnlocked(
        Array.from({ length: PARTS }, (_, index) => ({ confirmed: index === previous })),
        part,
      ),
    ),
  })),
  a1Coverage: [
    a1.a1Coverage(Array.from({ length: 240 }, (_, id) => id)),
    a1.a1Coverage([0, 1, 2, 130]),
  ],
};
// Questões montadas e seleção adaptativa, para o teste de paridade.
const journey = await load("/src/data/english-journey.ts");
const adaptive = await load("/src/domain/english-adaptive.ts");
import { readFileSync } from "node:fs";
const course = JSON.parse(readFileSync("public/languages/en/english-v4.json", "utf8"));
course.a1 = JSON.parse(readFileSync("public/languages/en/english-a1-v1.json", "utf8"));
const questionIds = (part) => {
  const bank = diff.englishBankSize(part);
  const ids = Array.from({ length: bank }, (_, id) => id).filter(
    (id) => id % 7 === 0 || id >= bank - 4,
  );
  return part === 0 ? [...ids, ...Array.from({ length: 24 }, (_, i) => 120 + i * 5)] : ids;
};
samples.questions = Array.from({ length: PARTS }, (_, part) =>
  questionIds(part).map((id) => journey.englishQuestion(course, part, id)),
);
samples.replyMeanings = [0, 1, 4].map((part) => ({
  part,
  value: course.parts[part].scenes[2][2],
  meaning: journey.englishReplyMeaning(course, part, course.parts[part].scenes[2][2]) ?? null,
}));
const pick = (n, bank) => Array.from({ length: n }, (_, i) => (i * 11 + 3) % bank);
const selections = [];
for (let part = 0; part < PARTS; part++) {
  const bank = diff.englishBankSize(part);
  for (const curriculum of part === 0 ? [4, 5] : [4]) {
    const total = curriculum === 5 ? a1.A1_BANK : bank;
    const solved = [...new Set(pick(30, total))];
    const recent = (flags, from) =>
      flags.map((correct, i) => ({ id: (from + i * 7) % total, correct }));
    const cases = [
      { solved: [], recent: [], exclude: [] },
      { solved: solved.slice(0, 8), recent: recent([true, true, false], 2), exclude: [5, 9, 13] },
      { solved, recent: recent([true, true, true, true, true, true], 4), exclude: pick(6, total) },
      { solved, recent: recent([true, true, true, true, true, false], 9), exclude: pick(5, total) },
      { solved: solved.slice(0, 20), recent: recent([false, false], 1), exclude: [] },
      {
        solved: pick(80, total),
        recent: recent([true, false, true, true, false, true], 6),
        exclude: pick(12, total),
      },
    ];
    for (const input of cases) {
      const request = { curriculum, part, ...input };
      selections.push({ input: request, next: adaptive.nextEnglishQuestion(request) });
    }
  }
}
samples.selections = selections;
mkdirSync("android/app/src/test/resources/english", { recursive: true });
writeFileSync("android/app/src/test/resources/english/parity.json", JSON.stringify(samples));
console.log(`regras de ${PARTS} partes, A1 ${a1.A1_BANK} IDs, amostras gravadas`);
