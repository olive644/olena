# Streaks do Perfil Android e conta, 27/11/2026

Auditoria da base `92041336`, somente arquivos indicados. O login Google real não implica que o histórico do Foco já esteja ligado à conta no Android. Não foram consultados dados reais, rede ou aparelho nesta frente.

## Ponte ausente comprovada no código

- `android/app/src/main/java/olenastudy/app/ui/AppShell.kt:176` passa `rememberProfileStreaks(snapshot.records)` ao Perfil. Esse snapshot é do Foco.
- `ui/screens/ProfileClock.kt:18` recebe somente `List<FocusRecord>` e, na linha 28, calcula com `ZoneId.systemDefault()`. Não recebe uid, workspace, prática, dias Pomodoro legados ou fuso da conta.
- `focus/FocusController.kt:35` constrói `FocusStore(context)`. `data/focus/FocusStore.kt:23` abre DataStore `focus`, e a linha 39 define `records_json`. Não há chave por uid nesse armazenamento.
- `data/account/AccountDataRepository.kt:84` declara AccountSnapshot sem histórico/streaks. As leituras de estado nas linhas 101 a 104 são XP, perfil e recompensas de Math/English, que não substituem atividades concluídas.
- `ui/screens/ProfileStreakBadges.kt:55` só apresenta os valores recebidos. A existência das artes de Math/English não prova integração nem progresso.

Os caminhos Android abreviados acima são relativos a `android/app/src/main/java/olenastudy/app/`.

## Contrato real da web

| Modalidade | Fonte de dias                                                                                                        | Corte                                                                                                                                 |
| ---------- | -------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------- |
| Pomodoro   | `workspace.focusSessions`, duração positiva e mode pomodoro, somados aos dias salvos em `noteoli.pomodoro-streak.v1` | Dias únicos consecutivos, terminando hoje ou ontem. Não tem expiração de 24h.                                                         |
| Cronômetro | `workspace.focusSessions`, duração positiva e mode diferente de pomodoro                                             | Sequência diária só enquanto a última conclusão válida tiver menos de 24h. A meia-noite não mata a flor.                              |
| Math       | `workspace.practiceActivities`, islandId que corresponde a `^(math\|mathematics)(:\|$)` e answers positivo           | Data finita, não futura; última atividade com menos de 24h, depois sequência diária. Não lê XP, recompensas ou agenda.                |
| English    | `englishProgress(workspace.practiceActivities).accepted`                                                             | Mesmos dias e corte de 24h da prática, depois de validar currículo e desbloqueios. Nome de ilha e answers positivo são insuficientes. |

Fontes: `src/domain/profile-streaks.ts:5,15,24,27,55`; `src/domain/focus-flower.ts:32`. O Android existente diverge no Cronômetro: `domain/focus/FocusFlower.kt:37` usa minutos de hoje, cortando na meia-noite. O adaptador novo segue as 24h da web sem alterar a flor/timer existentes.

`src/domain/language-progress.ts:25,68,95,119,128,171` valida tentativas, ordena por completedAt/id, elimina ids repetidos, confere answers/correct contra as questões, respeita áreas/níveis e partes desbloqueadas, domínio, revisão e confirmação final. Escolhe englishA1Attempt, depois englishAttempt, depois languageAttempt. O helper isolado EnglishStreakAcceptance implementa essa aceitação para o contrato ISO dos produtores, sem UI de prática; prova diferencial e limites em docs/ANDROID_ENGLISH_STREAK_ACCEPTANCE.md. O callback ainda precisa ser ligado pela frente de integração.

`src/hooks/use-profile-study.ts:10` e `src/domain/profile-study.ts:3` cuidam de cursos/XP/nível/caderno. Não são a origem dos streaks. O componente certo é `src/components/profile-streaks.tsx:10`, que recebe workspace e lê o legado Pomodoro.

Fuso: `src/data/agenda-time-zone.ts:20` aceita uma das 17 zonas brasileiras da conta, senão uma brasileira do aparelho, senão America/Sao_Paulo. Dias com timestamp são convertidos nesse fuso. O legado Pomodoro já contém datas sem horário: preservar essas datas sem inventar timestamp ou reinterpretar fuso. A gravação antiga usa `toDateKey(new Date(deadline))` em `src/views/focus-view.tsx:346`, portanto não permite recuperar depois o offset original.

Sincronização web: `src/data/synced-storage.ts:3` inclui workspace, legado, sessão em andamento e fuso. `src/hooks/use-cloud-sync.ts:205,336,338` controla geração/uid e lê `users/{uid}/stateV2`; linhas 492 e 551 unem dias legados e aplicam os itens da conta. `src/data/sync-conflict.ts:153` escolhe a sessão mais recente para recuperação e a linha 164 une dias Pomodoro. `olena.focus-session.v1` guarda fase/contagem/tempo em andamento, não conclusões nem dias de streak. Nunca transformar essa sessão em histórico ou iniciar contador em outro aparelho.

## API de integração entregue, ainda sem wiring

Arquivo `data/account/AccountProfileStreaks.kt`:

1. Capturar uid e geração da sessão. Ler cada chave de `AccountProfileStreaks.keys` com `AccountStateApi.readItem`. Usar o mesmo uid em todas as leituras, descartando respostas depois de troca de conta. O transporte existente já codifica as chaves com `AccountStateKeys.wire` e autentica a leitura.
2. Somente se as três leituras derem sucesso, construir `AccountStreakItems(uid, workspace, pomodoroDays, agendaZone)`. `null` significa ausência confirmada do item. Falha HTTP, login pendente ou erro de leitura permanecem erro/carregamento da seção, nunca viram null/vazio.
3. Chamar `AccountProfileStreaks.parse(items, deviceZone)`. Não passar envelopes REST nem aplicar JSON.stringify outra vez no fuso. Resultado null significa formato ilegível, deve virar erro da seção. A projeção lê só focusSessions/practiceActivities e não substitui o carregador/migrador completo do workspace. Compactação de manuscrito não muda essas coleções (`src/data/handwriting-pack.ts:114`).
4. Para English, fornecer `englishAccepted = EnglishStreakAcceptance::accepted`. Recebe todas as atividades e devolve as próprias linhas aceitas do mesmo payload. Se houver atividades English sem callback, `pending` contém English; não exibir isso como zero confirmado. Outras modalidades continuam disponíveis. Um retorno com linhas alheias é recusado. Conferir os limites de datas/colação documentados antes de afirmar equivalência para dados históricos fora do contrato dos produtores.
5. Reavaliar `data.valuesFor(currentUid, nowMs)` no relógio da tela e ao retomar. Uid diferente ou saída da conta devolvem null. Renderizar somente os streaks positivos devolvidos e preservar o estado pending. Não unir o FocusStore global ao resultado da conta: falta atribuição comprovada por uid/fila offline.

O adaptador ignora timestamps futuros mesmo no mesmo dia, valores inválidos, outras ilhas e sessão em andamento. Não cria registros, não soma XP e não grava cache ou conta. Datas ISO com Z/offset e datas ISO sem horário são aceitas; formatos informais de Date.parse e timestamps sem offset não são normalizados nesta projeção. Os produtores atuais gravam ISO por toISOString.

## Prova e limites

- 12 testes novos de parser/integração em `AccountProfileStreaksTest`: payloads da conta, legado, fuso, corte do Cronômetro após meia-noite, futuro no mesmo dia, fontes de Math, dados inválidos, English pendente e contrato de aceitação, linha alheia, troca de uid, ausência versus formato inválido e sessão ativa sem histórico.
- Executados pelo compilador Kotlin JVM já em cache e JUnitCore, sem Gradle, rede, ADB ou APK: `OK (12 tests)`. O stub de English prova somente a fronteira de aceitação, não o currículo real. Nenhum teste de UI ou algoritmo previamente aprovado foi repetido.
- Compilação Android, integração AccountSnapshot/Runtime/telas, comportamento visual e leituras Google reais desta ponte não verificados. Integração fica com a frente proprietária desses arquivos. Não declarar Perfil 100% web ou sincronização do Foco concluída por este commit.
- Sem alterações em AppShell/ProfileScreen/AccountDataRepository/AccountRuntime, timer/serviço/sons, preferências, dados reais ou regras cloud. Nenhuma chamada remota nova; o parser não amplia os privilégios de conta. O uid do envelope é responsabilidade da leitura autenticada e da geração da sessão, não uma prova de identidade emitida pelo parser.
