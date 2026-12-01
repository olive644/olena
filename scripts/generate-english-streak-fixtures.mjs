// Synthetic inputs only. Execute the real web implementation, never a second model of its rules.
// Optional argument: path to a checkout's package.json with the existing TypeScript dev dependency.
import { createRequire } from "node:module";
import { readFileSync, writeFileSync, mkdirSync } from "node:fs";
import { resolve, dirname, basename } from "node:path";
import { fileURLToPath } from "node:url";
import { createHash } from "node:crypto";
import { runInThisContext } from "node:vm";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "..");
const require = createRequire(resolve(process.argv[2] ?? resolve(root, "package.json")));
const ts = require("typescript");
const prettier = require("prettier");
const sources = [
  "language-progress",
  "english-a1",
  "english-difficulty",
  "english-part-order",
  "english-areas",
  "english-levels",
];
const cache = new Map();
function load(name) {
  if (!sources.includes(name)) throw new Error(`Unexpected runtime dependency: ${name}`);
  if (cache.has(name)) return cache.get(name).exports;
  const path = resolve(root, "src/domain", `${name}.ts`);
  const source = readFileSync(path, "utf8");
  const code = ts.transpileModule(source, {
    compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022 },
  }).outputText;
  const module = { exports: {} };
  cache.set(name, module);
  runInThisContext(`(function(require,module,exports){${code}\n})`, { filename: path })(
    (specifier) => load(basename(specifier, ".js")),
    module,
    module.exports,
  );
  return module.exports;
}
const { englishProgress } = load("language-progress");
let sequence = 0;
function row({
  curriculum = 3,
  part = 0,
  questions = [0],
  correct = questions,
  mode = "practice",
  ...extra
} = {}) {
  const number = sequence++;
  return {
    id: `english:arcade:${String(number).padStart(5, "0")}`,
    islandId: "english",
    islandName: "English",
    completedAt: new Date(Date.UTC(2026, 10, 26) + number * 1000).toISOString(),
    answers: questions.length,
    correct: correct.length,
    englishAttempt: {
      curriculum,
      area: "english",
      part,
      mode,
      questions,
      correctQuestions: correct,
    },
    ...extra,
  };
}
function practice(ids, options = {}) {
  const records = [];
  for (let index = 0; index < ids.length; index += 6)
    records.push(row({ ...options, questions: ids.slice(index, index + 6) }));
  return records;
}
const range = (count, start = 0) => Array.from({ length: count }, (_, i) => start + i);
const final = (options = {}) =>
  row({ questions: range(5), correct: range(4), mode: "final", ...options });
const cases = [];
function add(name, build) {
  sequence = 0;
  const activities = build();
  const acceptedIndices = englishProgress(activities).accepted.map((record) =>
    activities.indexOf(record),
  );
  cases.push({ name, activities, acceptedIndices });
}
add("validation-and-precedence", () => {
  const valid = row();
  const mutations = [
    { curriculum: 1 },
    { curriculum: null },
    { curriculum: "4" },
    { area: "math" },
    { area: null },
    { level: "z9" },
    { level: null },
    { part: -1 },
    { part: 8 },
    { part: "0" },
    { part: 0.5 },
    { mode: "preview" },
    { questions: [] },
    { questions: range(7), correctQuestions: [] },
    { questions: [0, 0] },
    { questions: ["0"] },
    { questions: [0.5] },
    { questions: [-1] },
    { questions: [24] },
    { correctQuestions: [1] },
    { correctQuestions: [0, 0] },
    { correctQuestions: ["0"] },
    { correctQuestions: null },
    { mode: "final" },
  ];
  return [
    valid,
    ...mutations.map((mutation) => {
      const item = row();
      item.englishAttempt = { ...item.englishAttempt, ...mutation };
      return item;
    }),
    row({ answers: "1" }),
    row({ correct: "1" }),
    row({ answers: 2 }),
    row({ correct: 2 }),
    row({ id: "" }),
    row({ islandId: "english:future" }),
    row({ completedAt: "bad" }),
    row({ englishA1Attempt: null }),
    row({ englishA1Attempt: {} }),
    row({ englishA1Attempt: false }),
    row({ englishA1Attempt: { ...valid.englishAttempt, curriculum: 5 } }),
    row({ englishAttempt: null, languageAttempt: valid.englishAttempt }),
    row({ englishAttempt: {}, languageAttempt: valid.englishAttempt }),
  ];
});
add("legacy-preview-and-curriculum-two", () => {
  const preview = row({ curriculum: undefined, islandId: "languages" });
  delete preview.englishAttempt.curriculum;
  delete preview.englishAttempt.area;
  const two = row({ curriculum: 2, islandId: "languages" });
  delete two.englishAttempt.area;
  return [
    preview,
    two,
    row({ curriculum: 2, part: 6 }),
    row({ curriculum: 2, questions: [23] }),
    row({ curriculum: 2, questions: [24] }),
  ];
});
add("mastery-twenty-unlocks-next-part", () => [
  row({ part: 1 }),
  ...practice(range(24)),
  final(),
  row({ part: 1 }),
]);
add("mastery-one-hundred-and-unique-correct-answers", () => [
  ...practice(range(99), { curriculum: 4 }),
  final({ curriculum: 4 }),
  row({ curriculum: 4, questions: [99], correct: [] }),
  final({ curriculum: 4 }),
  row({ curriculum: 4, questions: [99] }),
  final({ curriculum: 4 }),
  row({ curriculum: 4, part: 1 }),
]);
add("failed-final-and-four-correct-reviews", () => [
  ...practice(range(24)),
  final({ correct: [0, 1] }),
  final(),
  row({ questions: [0, 1, 2], correct: [0, 1, 2] }),
  final(),
  row({ questions: [3] }),
  final(),
  row({ part: 1 }),
]);
add("early-final-failure-flags-set-review-without-crediting-mastery", () => [
  ...practice(range(18)),
  row({ questions: [18, 19, 20], englishFinalFailure: true }),
  final(),
  row({ questions: [18, 19], englishA1FinalFailure: true }),
  final(),
  row({ questions: [18, 19, 20, 21] }),
  final(),
  row({ part: 1 }),
]);
add("expanded-parts-six-and-seven-and-bank-boundaries", () => {
  const records = [row({ part: 6 }), row({ part: 7 })];
  for (const part of load("english-part-order").ENGLISH_PART_ORDER) {
    records.push(...practice(range(24), { part }), final({ part }));
  }
  for (let part = 0; part < 8; part++) {
    const size = load("english-difficulty").englishBankSize(part);
    records.push(
      row({ curriculum: 4, part, questions: [size - 1] }),
      row({ curriculum: 4, part, questions: [size] }),
    );
  }
  return records;
});
add("legacy-levels-unlock-only-after-six-confirmations", () => {
  const records = [row({ curriculum: 2, level: "a2" })];
  for (let part = 0; part < 6; part++)
    records.push(...practice(range(24), { curriculum: 2, part }), final({ curriculum: 2, part }));
  records.push(row({ curriculum: 2, level: "a2" }), row({ curriculum: 3, level: "c2" }));
  return records;
});
add("a1-needs-six-units-in-addition-to-one-hundred", () => {
  const units = range(6).flatMap((unit) => range(12, 120 + unit * 20));
  return [
    ...practice(range(100), { curriculum: 5 }),
    final({ curriculum: 5 }),
    ...practice(units, { curriculum: 5 }),
    final({ curriculum: 5 }),
    row({ curriculum: 5, questions: [239] }),
    row({ curriculum: 5, questions: [240] }),
    row({ curriculum: 5, part: 1 }),
    row({ curriculum: 4, part: 1 }),
  ];
});
add("duplicate-id-consumption-before-unlock-and-after-basic-validation", () => {
  const invalid = row({ id: "same-invalid", answers: 2 });
  const locked = row({ id: "same-locked", part: 1 });
  const first = row({ id: "same-valid" });
  return [
    invalid,
    locked,
    first,
    ...practice(range(24)),
    final(),
    row({ id: "same-invalid" }),
    row({ id: "same-locked", part: 1 }),
    row({ id: "same-valid" }),
  ].reverse();
});
add("stable-sort-and-lexical-nonnumeric-id-order", () => {
  const time = "2026-11-26T00:00:00.000Z";
  return [
    row({ id: "english:arcade:2", completedAt: time }),
    row({ id: "english:arcade:10", completedAt: time }),
    row({ id: "english:arcade:1", completedAt: time }),
    row({ id: "english:arcade:1", completedAt: time, questions: [1] }),
  ];
});
add("future-is-accepted-here-and-filtered-only-by-streak-clock", () => [
  ...practice(range(24)),
  final({ completedAt: "2099-01-01T00:00:00.000Z" }),
  row({ part: 1, completedAt: "2099-01-01T00:00:01.000Z" }),
]);

const fixture = {
  description:
    "Synthetic differential examples, not user progress. Oracle: actual englishProgress(activities).accepted with empty ledger.",
  sourceSha256: Object.fromEntries(
    sources.map((name) => [
      name,
      createHash("sha256")
        .update(
          readFileSync(resolve(root, "src/domain", `${name}.ts`), "utf8").replace(/\r\n/g, "\n"),
        )
        .digest("hex"),
    ]),
  ),
  bankSizes: range(8).map((part) => load("english-difficulty").englishBankSize(part)),
  legacyA1Units: range(30).map((scene) => load("english-a1").a1Unit(scene * 4)),
  cases,
};
const destination = resolve(
  root,
  "android/app/src/test/resources/account/english-accepted-cases.json",
);
mkdirSync(dirname(destination), { recursive: true });
const formatting = await prettier.resolveConfig(destination);
const output = await prettier.format(JSON.stringify(fixture), { ...formatting, parser: "json" });
writeFileSync(destination, output);
console.log(
  `${cases.length} differential cases, ${cases.reduce((count, item) => count + item.activities.length, 0)} activities, ${Buffer.byteLength(output)} bytes`,
);
