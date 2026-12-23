import { test } from "node:test";
import assert from "node:assert/strict";
import { decideScope, evaluateGate, isDocsFile, matrixFor } from "./ci-scope.mjs";

test("pull request só com documentação não roda e2e", () => {
  assert.equal(
    decideScope({
      event: "pull_request",
      changedFiles: ["docs/CURRENT_STATE_AUDIT.md", "README.md", ".gitleaksignore", "LICENSE"],
    }),
    "none",
  );
});

test("qualquer arquivo de interface, de teste ou do CI na pull request pede o e2e do celular", () => {
  for (const file of [
    "src/hooks/use-cloud-sync.ts",
    "src/components/handwriting-studio.tsx",
    "src/domain/handwriting.ts",
    "src/styles.css",
    "e2e/room.spec.ts",
    "package.json",
    "vite.config.ts",
    ".github/workflows/application.yml",
    "scripts/ci-scope.mjs",
    "public/helena.png",
    "api/speech.ts",
    "src/backend/speech-quota.ts",
    "firebase-room.rules.json",
    "scripts/discord-commands.json",
  ])
    assert.equal(
      decideScope({ event: "pull_request", changedFiles: ["docs/a.md", file] }),
      "mobile",
    );
});

test("na dúvida, na main e na execução semanal, o e2e do celular roda", () => {
  assert.equal(decideScope({ event: "pull_request", changedFiles: undefined }), "mobile");
  assert.equal(decideScope({ event: "pull_request", changedFiles: [] }), "mobile");
  assert.equal(decideScope({ event: "pull_request", changedFiles: [""] }), "mobile");
  assert.equal(decideScope({ event: "schedule" }), "mobile");
  assert.equal(decideScope({ event: "algo-novo" }), "mobile");
  assert.equal(decideScope({ event: "push", changedFiles: ["src/a.ts"] }), "mobile");
  assert.equal(decideScope({ event: "push", changedFiles: ["docs/a.md"] }), "mobile");
});

test("só a execução manual inclui o desktop", () => {
  assert.equal(decideScope({ event: "workflow_dispatch" }), "full");
});

test("a matriz corresponde ao escopo", () => {
  assert.deepEqual(
    matrixFor("full").include.map((entry) => entry.label),
    ["desktop shard 1/2", "desktop shard 2/2", "mobile shard 1/2", "mobile shard 2/2"],
  );
  assert.deepEqual(
    matrixFor("mobile").include.map((entry) => entry.label),
    ["mobile shard 1/2", "mobile shard 2/2"],
  );
  assert.ok(matrixFor("full").include.every((entry) => entry.browser === "chromium"));
});

test("padrões de documentação não pegam código com nomes parecidos", () => {
  assert.equal(isDocsFile("docs/x.png"), true);
  assert.equal(isDocsFile("src/docs/x.ts"), false);
  assert.equal(isDocsFile("src/readme-helper.ts"), false);
  assert.equal(isDocsFile("notes.md.ts"), false);
});

test("o gate só aceita e2e pulado quando o escopo é none e a decisão deu certo", () => {
  const base = { job: "e2e", changesResult: "success" };
  assert.equal(evaluateGate({ ...base, scope: "none", e2eResult: "skipped" }).ok, true);
  assert.equal(evaluateGate({ ...base, scope: "none", e2eResult: "success" }).ok, false);
  assert.equal(evaluateGate({ ...base, scope: "full", e2eResult: "skipped" }).ok, false);
  assert.equal(evaluateGate({ ...base, scope: "mobile", e2eResult: "skipped" }).ok, false);
});

test("o gate falha quando a decisão de escopo falhou, em vez de passar por tudo ter sido pulado", () => {
  for (const changesResult of ["failure", "cancelled", "skipped", ""])
    assert.equal(
      evaluateGate({ job: "e2e", scope: "none", changesResult, e2eResult: "skipped" }).ok,
      false,
    );
});

test("o gate exige sucesso do e2e quando ele deveria rodar", () => {
  for (const scope of ["full", "mobile"]) {
    assert.equal(
      evaluateGate({ job: "e2e", scope, changesResult: "success", e2eResult: "success" }).ok,
      true,
    );
    for (const e2eResult of ["failure", "cancelled", "skipped", ""])
      assert.equal(
        evaluateGate({ job: "e2e", scope, changesResult: "success", e2eResult }).ok,
        false,
      );
  }
});

test("escopo desconhecido ou vazio nunca passa", () => {
  for (const scope of ["", "tudo", undefined])
    assert.equal(
      evaluateGate({ job: "mobile", scope, changesResult: "success", e2eResult: "success" }).ok,
      false,
    );
});

test("o gate do desktop diz que o desktop não rodou, em vez de fingir que passou", () => {
  const base = { scope: "mobile", changesResult: "success", e2eResult: "success" };
  assert.match(evaluateGate({ ...base, job: "desktop" }).message, /Desktop não rodou/);
  assert.equal(evaluateGate({ ...base, job: "mobile" }).message, "Mobile passou.");
});

test("arquivos de /.well-known/ não pedem e2e, mas nada além deles", () => {
  assert.equal(
    decideScope({
      event: "pull_request",
      changedFiles: ["public/.well-known/assetlinks.json", "public/.well-known/security.txt"],
    }),
    "none",
  );
  for (const file of [
    "public/.well-known/sub/x.json",
    "public/.well-known/script.js",
    "public/manifest.webmanifest",
    "public/other/.well-known/a.json",
  ])
    assert.equal(decideScope({ event: "pull_request", changedFiles: [file] }), "mobile");
});

test("cada formato roda em duas partes que cobrem tudo, sem repetir nem faltar", () => {
  for (const project of ["desktop", "mobile"]) {
    const parts = matrixFor("full").include.filter((entry) => entry.project === project);
    assert.deepEqual(
      parts.map((entry) => entry.shard),
      ["1/2", "2/2"],
    );
  }
  const labels = matrixFor("full").include.map((entry) => entry.label);
  assert.equal(new Set(labels).size, labels.length);
});

test("o gate do desktop segue o resultado do e2e e mantém o nome histórico do check", () => {
  const base = { job: "desktop", changesResult: "success" };
  assert.equal(evaluateGate({ ...base, scope: "mobile", e2eResult: "success" }).ok, true);
  assert.equal(evaluateGate({ ...base, scope: "full", e2eResult: "success" }).ok, true);
  assert.equal(evaluateGate({ ...base, scope: "none", e2eResult: "skipped" }).ok, true);
  assert.equal(evaluateGate({ ...base, scope: "full", e2eResult: "failure" }).ok, false);
  assert.equal(evaluateGate({ ...base, scope: "full", e2eResult: "cancelled" }).ok, false);
});

test("pull request só da pasta android/ não roda o e2e do site, mas misturada com interface roda o celular", () => {
  assert.equal(
    decideScope({
      event: "pull_request",
      changedFiles: [
        "android/app/build.gradle.kts",
        "android/app/src/main/java/olenastudy/app/MainActivity.kt",
      ],
    }),
    "none",
  );
  assert.equal(
    decideScope({ event: "pull_request", changedFiles: ["android/gradlew", "src/app.tsx"] }),
    "mobile",
  );
  assert.equal(isDocsFile("android/twa-manifest.json"), true);
  assert.equal(isDocsFile("src/android/x.ts"), false);
  assert.equal(isDocsFile("my-android/x.kt"), false);
});

test("o mobile usa dois workers por parte, como o desktop", () => {
  const mobile = matrixFor("full").include.filter((entry) => entry.project === "mobile");
  assert.equal(mobile.length, 2);
  for (const entry of mobile) assert.equal(entry.workers, 2);
});
