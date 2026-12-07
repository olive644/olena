// Exporta as perguntas do onboarding e amostras de configuração para o app Android.
// Uso: node scripts/android/export-onboarding-rules.mjs
//
// Roda o mesmo código da web (src/domain/onboarding-configuration.ts e o cálculo do id em onboarding-handler.ts),
// então o teste OnboardingParityTest confere que o Kotlin chega ao mesmo id e à mesma configuração.
import { runnerImport } from "vite";
import { createHash } from "node:crypto";
import { mkdirSync, writeFileSync } from "node:fs";

const load = async (path) =>
  (await runnerImport(path, { root: process.cwd(), configFile: false, logLevel: "error" })).module;
const rules = await load("/src/domain/onboarding-configuration.ts");

const options = rules.ONBOARDING_OPTIONS;
// Todas as respostas únicas de cada pergunta, uma de cada vez, sobre uma base fixa, mais combinações de modalidades.
const base = options.map((list, step) => (step === 4 ? [list[0]] : list[0]));
const samples = [];
const seen = new Set();
const add = (answers) => {
  const key = JSON.stringify(answers);
  if (seen.has(key)) return;
  seen.add(key);
  const parsed = rules.parseOnboardingAnswers(answers);
  const id = `onboarding-v1-${createHash("sha256").update(key).digest("hex").slice(0, 24)}`;
  samples.push({
    answers,
    valid: parsed !== null,
    id,
    configuration: parsed ? rules.prepareOnboarding(parsed, id) : null,
  });
};
add(base);
options.forEach((list, step) => {
  if (step === 4) return;
  for (const option of list) add(base.map((value, index) => (index === step ? option : value)));
});
add(base.map((value, index) => (index === 4 ? [...options[4]] : value)));
add(base.map((value, index) => (index === 4 ? [options[4][2], options[4][0]] : value)));
add(
  base.map((value, index) => (index === 1 ? options[1][0] : index === 2 ? options[2][1] : value)),
);
add(
  base.map((value, index) => (index === 1 ? options[1][0] : index === 2 ? options[2][5] : value)),
);
// Respostas inválidas: o Kotlin precisa recusar as mesmas.
add(base.slice(0, 8));
add(base.map((value, index) => (index === 4 ? [] : value)));
add(base.map((value, index) => (index === 4 ? ["Visual", "Visual"] : value)));
add(base.map((value, index) => (index === 0 ? "Outra coisa" : value)));
add(base.map((value, index) => (index === 4 ? "Visual" : value)));

mkdirSync("android/app/src/test/resources/onboarding", { recursive: true });
writeFileSync(
  "android/app/src/test/resources/onboarding/parity.json",
  JSON.stringify({ options, samples }),
);
console.log(`${samples.length} amostras de onboarding gravadas`);
