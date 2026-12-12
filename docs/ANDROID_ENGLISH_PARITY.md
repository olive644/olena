# Android: paridade da Ilha de Inglês com a web

Objetivo: o Cais dos Encontros do app Android igual ao da web (partes, questões, animações, transições, recompensas e conta). Contratos de origem: [VOICES_PORT.md](VOICES_PORT.md), [VOICES_DESIGN.md](VOICES_DESIGN.md), [ENGLISH_A1.md](ENGLISH_A1.md), [ENGLISH_SPEAKING.md](ENGLISH_SPEAKING.md).

## O que a web tem (inventário)

| Área               | Fonte na web                                                                       | Conteúdo                                                                                                                                                                                                  |
| ------------------ | ---------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Mundo e mapa       | `voices-language-map.tsx`, `voices-port-journey.tsx`, `math-island-journey.css`    | Oito partes em ordem `0,1,2,3,6,4,7,5`, carrossel com setas de papel, porcentagem sobre o avatar, cadeado de papel, `MathPlaceTreasure` (Poeira), transições de entrada e saída                           |
| Partes             | `english-part-catalog.ts`, `public/languages/english-parts/*.webp`                 | Oito cenários regionais (Boas-vindas, Hábitos, Memórias, Planos, Ideias, Sentidos, Mercado, Arquivo) com título, objetivo e arte                                                                          |
| Currículo          | `public/languages/en/english-v4.json` (189 KB), `english-a1-v1.json` (138 KB)      | Situações bilíngues com quatro formatos cada (interpretar, lacuna, resposta contextual, montar a frase). A1 tem 240 IDs e seis unidades                                                                   |
| Regras             | `english-difficulty/skills/learning/a1/part-order/answer/word-order.ts`            | Faixas didáticas, famílias de habilidade, contexto, cobertura, confirmação de cinco questões (4 de 5), recuperação (4 acertos), desbloqueio por parte                                                     |
| Seleção adaptativa | `english-adaptive.ts`, `POST /api/olena?action=english`                            | Próxima questão por acertos recentes, domínio e exclusões; cai no algoritmo local se a rede falhar                                                                                                        |
| Partida            | `english-island-journey.tsx` (1109 linhas) sobre a arcade de Matemática            | Corações, reserva de tempo, contagem inicial, pontos (20 por acerto), XP (4), sequência, reação da Olena, revisão final com explicação, Aprender antes de praticar (guia recolhível)                      |
| Progresso          | `english-progress-ledger.ts` (`helena.englishProgress.v1`), `language-progress.ts` | Livro com questões resolvidas e partes confirmadas; porcentagem por parte (confirmação vale os últimos pontos) e geral (seis de oito = 75%)                                                               |
| Recompensas        | `english-rewards.ts`, `helena.englishRewards.v1`                                   | Pontos e Poeira separados da Matemática (`english-english`), baú, três espaços, espera de 10 s, 5% arcana, coleção Arcano compartilhada                                                                   |
| Conta              | workspace (`englishAttempt`, `englishA1Attempt`), checkpoint de retomada           | Atividades por resposta, retomada de partida, conquistas, sequência, cosméticos de Inglês                                                                                                                 |
| Voz e fala         | `speech-voice.ts`, `ENGLISH_SPEAKING.md`                                           | Ouvir a fala (voz local). A prática de fala por microfone (Whisper local) existiu na web e foi retirada em 05/11/2026 (commit `d868ccb8`), a pedido; o app a tem por decisão da responsável de 06/12/2026 |

## O que o Android já tinha

Arcade de Matemática (corações, reserva, contagem, reações, revisão), `MathPlaceTreasure` e a abertura da Poeira, XP e recompensas sincronizados com a conta (`MathAccountSync`), carrossel de Praticar e mapa de lugares, cartas e Arcano, e leitura de XP, cartas e sequências de inglês da conta. Não havia nenhum exercício de Inglês.

## Fases

1. **Regras e conteúdo (feito)**: tabelas e funções do currículo no Kotlin (`domain/english/EnglishRules.kt`), livro de progresso (`EnglishLedger.kt`), conteúdo em `assets/english/`, exportado pelo código da web e provado por `EnglishRulesParityTest`.
2. **Conteúdo e seleção (feito)**: leitor do JSON de partes e do A1 (`EnglishCourse.kt`), montagem da questão (`EnglishQuestions.kt`), significado da resposta e escolha local da próxima (`EnglishAdaptive.kt`), provados contra a web. O planejador da API fica fora (ver decisões).
3. **Mapa e entrada (feito)**: `EnglishIslandJourney` mostra as oito partes na ordem da web, com arte, porcentagem sobre o avatar, cadeados, setas, arrastar de 55 px e as transições de 850 ms, aberto pelo "Cais dos Encontros" da Praticar. O tesouro (Poeira cósmica) do mapa entra na fase 5.
4. **Partida e revisão (feito, ver limites)**: `EnglishArcade` com guia de Aprender, contagem, relógio e reserva (`ArcadeClock`), três chances, os quatro formatos (significado, lacuna, resposta, ordem com alternativa digitada), "Ouvir a fala" com voz local, revisão com a Olena, confirmação de cinco questões (quatro certas), retomada e resultado. Regras em `EnglishGame.kt`, armazenamento em `EnglishLocalStore.kt`; pontos, Poeira e XP com os recibos `english:arcade:UUID:índice` (`MathLocalStore.finishEnglishPlace/finishEnglishRound`).
5. **Conta (feito, ver limites)**: livro de progresso e recompensas de Inglês no `MathAccountSync` (`EnglishLedgerMerge` e a mescla de recompensas da Matemática), provado por `EnglishAccountSyncTest`.
6. **Voz, conquistas e cosméticos**: voz local feita; cosméticos de Inglês (moldura e capa) pelo livro feitos (`EnglishCosmeticGoals`); conquistas de Inglês calculadas pelo app e publicadas no perfil (`EnglishAchievements`, `EnglishAchievementPublisher`; ver `CURRENT_STATE_AUDIT.md` para limites); prática de fala por microfone feita (`EnglishSpeakingInput`, ver `CURRENT_STATE_AUDIT.md` e `ENGLISH_SPEAKING.md`, seção Android).
7. **Provas**: claro e escuro, PC e celular, e comparação quadro a quadro com a web.

## Decisões que dependem da responsável

- **Atividades no workspace.** A web guarda cada resposta como atividade no workspace (até 20 milhões de caracteres, com cadernos e agenda). Gravar isso do app é arriscado. Proposta: o app grava só o livro de progresso, as recompensas e o XP (chaves pequenas). Consequência: a sequência de prática e as conquistas que derivam das atividades de Inglês não contam respostas feitas no app até haver uma decisão.
- **Planejador da API (`action=english`).** Envia só IDs públicos, mas é uma chamada de rede. Proposta: usar o algoritmo local no app e só chamar a API depois de documentar o fluxo e o consentimento (AGENTS.md).
- **Prática de fala (decidido).** A web a retirou em 05/11/2026. A responsável escolheu tê-la no app depois de testar um protótipo com a própria voz (06/12/2026). Motor: Whisper tiny.en local pelo sherpa-onnx, com o modelo dentro do app (sem download nem aviso), sem reconhecimento do sistema, sem envio de áudio e com a permissão de microfone só ao tocar no botão. Só frases de até 6 palavras viram fala.
- **Voz.** `TextToSpeech` local do Android (só voz local, sem serviço remoto), sob ação do aluno.

## Limites conhecidos

- A revisão depois de falhar na confirmação, o histórico recente, a contagem de tentativas e os contadores das conquistas vão à conta pelo registro `olena.english.device.v1` (depende de a dona publicar as regras do Firebase). Só o ponto de retomada fica no aparelho (`olena.english.local.v1` e `olena.english.checkpoint.v1`). A web deriva isso das atividades do workspace, que o app não grava. Entre aparelhos, o livro, as recompensas, o XP, a revisão, o histórico e os contadores passam a ser iguais depois do envio.
- Livro e recompensas de Inglês sobem à conta; falta conferir o fluxo real entre app e site com uma conta de teste.
- O tesouro do mapa de Inglês (pontos e três espaços de Poeira, `MathPlaceTreasure` com a chave `helena.englishRewards.v1`) existe; falta o voo da Poeira do resultado até o espaço (ao tocar na Poeira do resultado o app volta ao mapa, onde ela já aparece). Abrir e revelar cartas em Inglês só foi provado pela presença do tesouro no mapa, não por um fluxo completo no aparelho.
- A prática de fala por microfone existe só no app (a web atual não a tem). Ela depende de arm64 ou x86_64 (aparelhos de 32 bits recebem a alternativa de palavras) e da permissão de microfone; o modelo (cerca de 104 MB) vem dentro do app. A política de privacidade pública ainda diz que o app não pede microfone: a dona precisa atualizá-la e preencher a Segurança de dados da Play antes de publicar uma versão com este recurso.

## Práticas gravadas na conta, 10/12/2026

Substitui a decisão de que o app não grava atividades no espaço de trabalho. O proprietário relatou que partidas jogadas no app não contavam na tela Práticas e pediu a correção para Inglês e Matemática.

Cada resposta (e cada confirmação de Inglês) vira um registro no formato do site, numa fila no aparelho (`olena.practice.pending.v1`). A fila é enviada a `helenastudy.workspace.v1` alguns segundos depois da última resposta, e a tela Práticas conta o que ainda está na fila. As respostas de Inglês anteriores são recuperadas uma vez do histórico do aparelho (até 60 por parte), com a data da última partida. Matemática anterior não tem registro por resposta e não é recuperada.

### Modelo de ameaça

- Perder cadernos ou tarefas: o app só acrescenta em `practiceActivities` e preserva os outros campos. Grava com `If-Match`; se outro aparelho gravou no meio, lê de novo. Registro ausente ou ilegível nunca é gravado.
- Conta sem espaço de estudos (nunca abriu o site): a fila fica no aparelho até o site criar o registro.
- Mistura entre contas: cada item da fila tem dono.
- Custo: o envio baixa o registro inteiro, por isso espera as respostas pararem. Teto de leitura de 24 MB e de gravação de 20 milhões de caracteres, o mesmo das regras do banco.

Testes: `PracticeUploadTest`. Os registros que ele gera em `android/app/build/practice-samples.json` foram conferidos uma vez com `workspaceReducer` e `isWorkspaceState` do site.
