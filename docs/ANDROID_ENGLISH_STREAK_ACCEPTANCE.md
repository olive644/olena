# Aceitação de atividades English para streaks, 27/11/2026

Helper puro em `android/app/src/main/java/olenastudy/app/data/account/EnglishStreakAcceptance.kt`, separado de UI, rede, relógio e persistência. API para o callback já entregue:

```kotlin
val data = AccountProfileStreaks.parse(
    items,
    deviceZone,
    englishAccepted = EnglishStreakAcceptance::accepted,
)
val values = data?.valuesFor(currentUid, nowMs)
```

Integração no AccountDataRepository/Runtime/telas continua na frente proprietária. Este commit não faz essa ligação. A rosa continua morrendo em 0/60 conforme decisão do usuário; a expiração do streak é responsabilidade separada do adaptador.

## Escopo e dependências reais

`src/domain/language-progress.ts`, `english-a1.ts`, `english-difficulty.ts`, `english-part-order.ts`, `english-areas.ts` e `english-levels.ts` totalizam 265 linhas e 10.708 bytes na base auditada, incluindo formatação e código que não precisa entrar no helper. O import do livro English é apenas de tipo; o Perfil web chama `englishProgress(activities).accepted` sem ledger. Por isso este helper também começa com ledger vazio, sem ler XP/recompensas como prova de atividade.

Do currículo entram somente oito limites de banco (120, 176, 176, 176, 176, 120, 100, 100), 30 índices de unidade legada A1, seis nomes de nível e a regra de desbloqueio das partes. Não entram textos, questões, alternativas, áudios, imagens, assets, biblioteca nova ou UI de prática.

O helper preserva as regras da fonte:

- Ordenação estável por completedAt e id, com colação da localidade do ambiente e sem ordenação numérica, como localeCompare. Devolve as próprias linhas recebidas, na ordem aceita.
- Precedência `englishA1Attempt ?? englishAttempt ?? languageAttempt`. Objeto prioritário inválido não permite fallback; null permite.
- Currículos ausente/2/3/4/5, áreas/níveis permitidos, limites por parte/banco, questões inteiras únicas (1 a 6), respostas corretas únicas e contidas nas questões, final com cinco questões, answers/correct iguais aos respectivos tamanhos.
- Estados de domínio únicos, confirmação e revisão, separados entre currículo atual e seis níveis legados. Currículo atual 3/4/5 compartilha o estado, como a web.
- Id válido é consumido antes das verificações de desbloqueio/domínio. Id malformado ou tentativa inválida não consome a duplicata posterior.
- Partes 6 e 7 dependem respectivamente de 3 e 4; parte já confirmada segue disponível. O nível legado seguinte exige seis confirmações anteriores.
- Final exige 20 resolvidas nos currículos antigos ou 100 nos currículos 4/5, sem revisão pendente. Currículo 5 exige também pelo menos 12 questões em cada uma das seis unidades A1.
- Final com quatro acertos confirma; falha exige quatro acertos de revisão. Flags de falha antecipada ativam revisão sem acrescentar domínio.
- Não retém estado entre chamadas ou contas. Não calcula nível, percentual, XP, cartas, recompensas ou progresso de outras ilhas.

Datas futuras são aceitas pelo motor curricular porque a fonte também as aceita. O adaptador `AccountProfileStreaks.valuesFor` exclui conclusões futuras antes de calcular dias. Antecipar esse filtro dentro de accepted mudaria o contrato da web.

## Prova diferencial

`scripts/generate-english-streak-fixtures.mjs` executa os seis módulos TypeScript reais, com o TypeScript e o Prettier já existentes nas devDependencies. Não reimplementa suas regras. Exporta somente exemplos sintéticos, índices das linhas aceitas, metadados mínimos e hashes das fontes. O corpus não contém progresso ou dados de usuário.

```powershell
node scripts/generate-english-streak-fixtures.mjs
```

Opcionalmente, passar o caminho do package.json de outro checkout com as mesmas dependências já instaladas. Nenhuma instalação é feita. O resultado fica em `android/app/src/test/resources/account/english-accepted-cases.json`.

Doze casos diferenciais, 241 atividades: válidas/inválidas, precedência/null, legado/atual, domínio de 20/100, respostas repetidas/incorretas, finais, revisão, flags de falha, partes 6/7, limites por banco, bloqueio de nível, cobertura A1, ordenação, consumo de ids duplicados e futuro. `EnglishStreakAcceptanceDifferentialTest` compara índices e ordem, não somente a contagem. Mais três testes conferem os metadados contra os exports web, o callback real com corte temporal no adaptador e a ausência de estado entre chamadas.

Resultado: `OK (15 tests)` via compilador Kotlin JVM em cache e JUnitCore, sem Gradle, ADB, APK ou rede. Não foram repetidos testes de UI/prática já aprovados. A compilação isolada inclui apenas fontes puras do adaptador e suas dependências já existentes.

## Limites de prova

Os produtores de atividades usam timestamps ISO gerados por toISOString e ids gerados pela aplicação. O corpus cobre esse contrato, incluindo futuro e empates de horário. O helper aceita ISO com Z/offset e datas ISO sem horário; não replica os formatos informais/normalizações permissivas de Date.parse. Colação de ids arbitrários em outros ambientes/localidades, datas históricas não canônicas, wiring Android e comportamento no aparelho não foram comprovados. Não declarar equivalência universal entre implementações JavaScript/Java para essas entradas nem Perfil 100% integrado por estes testes.

Nenhuma alteração em AccountDataRepository, AccountRuntime, ProfileScreen, AppShell, FocusFlower, timer, serviço, som, regras cloud ou preferências reais. As gravações desta frente são código, documentação, corpus sintético e logs/classes temporários de prova local.
