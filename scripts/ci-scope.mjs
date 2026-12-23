// Decide quanto do e2e o CI precisa rodar e se os checks de resultado devem passar.
//
// Decisão da proprietária de 23/12/2026: o foco é o app Android e o site no computador está
// fechado, então o e2e automático roda só no formato de celular.
//   mobile  pull request que mexe em qualquer coisa fora da lista abaixo, push na main e execução
//           semanal.
//   none    pull request que só mexe em documentação ou na pasta android/: nenhum e2e.
//   full    só na execução manual (workflow_dispatch): desktop e mobile, para quando o site voltar.
// Em caso de dúvida (erro ao listar os arquivos, evento desconhecido) o escopo é "mobile".
// Medição que embasa isto (execução completa de 18/10/2026, ver docs/CI_MINUTOS.md): o e2e é
// cerca de 68% dos minutos faturáveis e o mobile sozinho cerca de metade; instalar os
// navegadores custa só 22 a 44 s por job, então cache de navegador não compensa.
import { execFileSync } from "node:child_process";
import { appendFileSync } from "node:fs";
import { pathToFileURL } from "node:url";

const DOCS_ONLY = [
  /^docs\//,
  /\.md$/i,
  /^LICENSE/,
  /^\.gitignore$/,
  /^\.gitleaksignore$/,
  // Arquivos de verificação servidos em /.well-known/ (security.txt, assetlinks.json): texto e
  // JSON estáticos que o app não importa, testados por testes unitários (src/security-txt.test.ts,
  // src/android-twa.test.ts). Só um nível, para não pegar subpastas com outro uso.
  /^public\/\.well-known\/[^/]+\.(txt|json)$/,
  // App nativo Android (Gradle e Kotlin): o navegador não carrega nada dessa pasta, e o que o site
  // lê dela (android/twa-manifest.json) é coberto por src/android-twa.test.ts, que roda sempre.
  /^android\//,
];

const MATRIX = {
  desktop1: {
    project: "desktop",
    label: "desktop shard 1/2",
    browser: "chromium",
    workers: 2,
    shard: "1/2",
  },
  desktop2: {
    project: "desktop",
    label: "desktop shard 2/2",
    browser: "chromium",
    workers: 2,
    shard: "2/2",
  },
  mobile1: {
    project: "mobile",
    label: "mobile shard 1/2",
    browser: "chromium",
    workers: 2,
    shard: "1/2",
  },
  mobile2: {
    project: "mobile",
    label: "mobile shard 2/2",
    browser: "chromium",
    workers: 2,
    shard: "2/2",
  },
};

export const isDocsFile = (file) => DOCS_ONLY.some((pattern) => pattern.test(file));

export function decideScope({ event, changedFiles }) {
  if (event === "workflow_dispatch") return "full";
  if (event !== "pull_request" || !Array.isArray(changedFiles)) return "mobile";
  const files = changedFiles.map((file) => file.trim()).filter(Boolean);
  return files.length > 0 && files.every(isDocsFile) ? "none" : "mobile";
}

export function matrixFor(scope) {
  // Cada formato roda em duas partes: um job só passava de 20 minutos em runners lentos.
  const mobile = [MATRIX.mobile1, MATRIX.mobile2];
  const include = scope === "full" ? [MATRIX.desktop1, MATRIX.desktop2, ...mobile] : mobile;
  return { include };
}

// Quem exige "Desktop and mobile smoke tests" precisa de um resultado honesto: o gate nunca
// passa quando o escopo não pôde ser decidido, e só aceita e2e pulado quando o escopo é "none".
export function evaluateGate({ job, scope, changesResult, e2eResult }) {
  if (changesResult !== "success")
    return { ok: false, message: `Não foi possível decidir o escopo do e2e (${changesResult}).` };
  if (scope === "none")
    return e2eResult === "skipped"
      ? {
          ok: true,
          message:
            "Só documentação, arquivos de verificação estáticos ou a pasta android/ mudaram: e2e dispensado.",
        }
      : { ok: false, message: `Escopo "none" com e2e em estado "${e2eResult}".` };
  if (scope === "mobile")
    return e2eResult === "success"
      ? {
          ok: true,
          message:
            job === "desktop"
              ? "Desktop não rodou: a proprietária decidiu testar só o celular. O mobile passou."
              : "Mobile passou.",
        }
      : { ok: false, message: `Resultado do e2e: ${e2eResult}.` };
  if (scope === "full")
    return e2eResult === "success"
      ? { ok: true, message: "Desktop e mobile passaram." }
      : { ok: false, message: `Resultado do e2e: ${e2eResult}.` };
  return { ok: false, message: `Escopo desconhecido: "${scope}".` };
}

function changedFilesOfPullRequest() {
  try {
    // O checkout de pull request é o commit de mesclagem: o primeiro pai é a base.
    return execFileSync("git", ["diff", "--name-only", "HEAD^1", "HEAD"], { encoding: "utf8" })
      .split("\n")
      .filter(Boolean);
  } catch {
    return undefined;
  }
}

function main(argv, env) {
  const [command, ...flags] = argv;
  if (command === "scope") {
    const event = env.EVENT_NAME ?? "";
    const scope = decideScope({
      event,
      changedFiles: event === "pull_request" ? changedFilesOfPullRequest() : undefined,
    });
    const lines = `scope=${scope}\nmatrix=${JSON.stringify(matrixFor(scope))}\n`;
    if (env.GITHUB_OUTPUT) appendFileSync(env.GITHUB_OUTPUT, lines);
    console.log(lines.trim());
    return 0;
  }
  if (command === "gate") {
    const job = flags.find((flag) => flag.startsWith("--job="))?.slice(6) ?? "e2e";
    const result = evaluateGate({
      job,
      scope: env.SCOPE ?? "",
      changesResult: env.CHANGES_RESULT ?? "",
      e2eResult: env.E2E_RESULT ?? "",
    });
    console.log(result.message);
    return result.ok ? 0 : 1;
  }
  console.error("Uso: ci-scope.mjs scope | gate --job=e2e|desktop|mobile");
  return 2;
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href)
  process.exit(main(process.argv.slice(2), process.env));
