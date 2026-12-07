// Converte os catálogos do INEP 2024 usados na busca de escola do onboarding (public/data/*-inep-2024.json) em linhas
// "nome<TAB>município<TAB>UF<TAB>sigla" para o app Android ler em fluxo, sem montar a lista inteira na memória.
// Uso: node scripts/android/export-onboarding-catalogs.mjs
import { mkdirSync, readFileSync, writeFileSync } from "node:fs";

mkdirSync("android/app/src/main/assets/onboarding", { recursive: true });
for (const [source, target] of [
  ["schools", "schools"],
  ["universities", "universities"],
]) {
  const rows = JSON.parse(readFileSync(`public/data/${source}-inep-2024.json`, "utf8"));
  const text = rows
    .map((row) => {
      const cells = [row[0], row[1], row[2], row[3] ?? ""];
      if (cells.some((cell) => /[\t\n\r]/.test(cell)))
        throw new Error(`linha inválida: ${JSON.stringify(row)}`);
      return cells.join("\t");
    })
    .join("\n");
  writeFileSync(`android/app/src/main/assets/onboarding/${target}.tsv`, `${text}\n`);
  console.log(`${target}: ${rows.length} linhas`);
}
