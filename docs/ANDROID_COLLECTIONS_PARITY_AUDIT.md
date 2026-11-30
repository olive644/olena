# Auditoria de paridade: Arcano e Conquistas

## Resultado desta retomada, 30/11/2026

Entrega parcial sobre 474c4826, branch fix/arcana-window-touch. Não há correção confirmada do deslocamento do X. Não foi alterado ArcanaScreen nem refeito o X dos slots do Arcano entregue pelo Tecão em 458b9d26.

Em 29/11, antes de instalar qualquer candidato, a galeria real aberta pelo Perfil fechou duas vezes por `adb input tap 906 229`, centro dos bounds [840,163][972,295]. Conquistas fechou por `input tap 966 244`. Evidências: artifacts/arcana-window/real/*-result.json. Capturas do OlenaStudy foram inspecionadas localmente; contêm a conta real e ficam fora do commit/anexo. Não houve clique em favoritas, limpeza, reinstalação ou execução de replay.

A janela terminou quando outro app assumiu o foco. A coleta parou sem capturar esse app. Aparelho devolvido ao Tecão. Inspeções reais e instrumentação nova continuam NÃO PROVADO. A autorização antiga não permite retomar o aparelho em outra data.

Causas comprovadas por fonte e captura: nomes dos destaques do Arcano eram recortados por altura fixa154.3dp e limite de duas linhas em fonte200%; o candidato permite crescimento. Conquistas reservava10dp de cada lado do nome e desenhava um X sem alvo próprio; candidato reduz para4dp e incorpora o alvo44dp da correção histórica b5e10a69. Esses ajustes não explicam o deslocamento do cabeçalho.

Novas provas preparadas: ProfileGalleryWindowTouchDeviceTest cobre oito cenários de Perfil de produção sem runtime de conta, 100%/200%, claro/escuro, abertura por performTouchInput e fechamento por input tap e performTouchInput. CollectionControlsTouchDeviceTest cobre controles em fixtures. Não executados nesta retomada. Script scripts/android-gallery-window-proof.py guarda geometria, exige janela autorizada e interrompe diante de keyguard ou outro app.

Capturas Paparazzi são provas de renderização, não de toque. Nenhuma comparação completa web versus Samsung nos quatro modos foi concluída. Todas as linhas abaixo permanecem NÃO PROVADO para paridade integral. Referências P1 a P6 são históricas e não equivalem à execução do candidato atual.

## Criterio e provas reutilizadas

- P1: device-final-verified.log, 8/8 no Samsung, fixtures em memoria. Quatro cabecalhos Arcano por input tap; cada um dos tres X dos slots em sua posicao original, nos dois temas; nomes e teclado. NAO e prova na composicao real do Perfil nem dupla prova performTouchInput de cada novo X.
- P2: before/ e after/, ArcanaCloseParityTest, 360dp claro/escuro em fonte padrao; after/ tambem tem 840dp. Imagens abertas e inspecionadas. Nao existe nesta entrega comparacao web/aparelho lado a lado em fonte 200%.
- P3: verified-snapshots.log, 9 testes de ArcanaCollection e 4 snapshots aprovados. Prova logica/render, nao prova de toque ou paridade com a web.
- P4: device-candidate-system.log, 7/7 com os dois ajustes locais fornecidos pelo Tecao. O input tap (906,229), bounds [840,163][972,295], fechou o cabecalho. A falha relatada na tela real nao foi reproduzida.
- P5: entrega anterior x-touch-jairo, device-baseline.log/device-candidate.log, 11/12 e 12/12, fixtures. Prova historica de performTouchInput em cabecalhos, slots de Conquistas, abas, favoritas, compartilhar/retorno, cartas, giro, recentralizar e etapas. Nao substitui input tap de cada controle na build integrada atual; b5e10a69 e uma entrega anterior, integracao de alvo e padding retomada no candidato atual.
- P6: profile-friends-parity/README.md e entrega CollectionFilledHighlightsParityTest: relatos e evidencias anteriores de composicao/Rows. Nao revalidados nesta revisao nem suficientes para afirmar a composicao real atual.

Todos os status abaixo sao NÃO PROVADO para paridade integral. A coluna prova distingue comportamento comprovado em fixture de regra apenas encontrada no codigo. Ausencia de prova nao significa ausencia do elemento. Diferencas concretas de fonte aparecem explicitamente na coluna Kotlin.

## Arcano: galeria e destaques

| elemento web | Kotlin | status | prova (teste/captura) |
|---|---|---|---|
| Moldura, fundo, sombra, cantos e escurecimento LibraryDialog | paperPanel presente; medidas/insets precisam confronto com captura do dono | NÃO PROVADO | library-dialog.css:1; ArcanaScreen.kt:224; P2 nao inclui web equivalente |
| Titulo e X no extremo direito, cabecalho sticky | HEAD inclui alinhamento do Tecao com weight unico; geometria real coletada no centro906,229 | NÃO PROVADO | profile-cards.css:150; ArcanaScreen.kt:250; diferenca visivel P2 |
| Toque no centro do desenho do X | Funciona nas fixtures, inclusive no ponto exato relatado com ajustes locais; deslocamento real continua aberto | NÃO PROVADO | P1, P4; real29/11 fechou2/2 em906,229; causa NAO REPRODUZIDA |
| Titulo longo e fonte ampliada | maxLines=1; web permite quebra com overflow-wrap:anywhere. Ha diferenca de regra | NÃO PROVADO | library-dialog.css:31; ArcanaScreen.kt:254; falta captura 200% |
| Painel Destaques do perfil, titulo e recorte | Presente | NÃO PROVADO | profile-cards.css:164; ArcanaScreen.kt:423; P2 |
| Tres slots, carta, nome, vazio Favorita | Presentes; nomes das tres cartas passaram em fixture historica | NÃO PROVADO | profile-cards.tsx:123; ArcanaHighlights.kt; P1/P2 |
| X vermelho em cada slot preenchido, ausente em vazio | Presente em458b9d26 do Tecao, preservado sem duplicar implementacao | NÃO PROVADO | profile-cards.css:195,580; P1 prova remocao isolada por input tap; falta performTouchInput dos novos X e composicao real |
| Espaco entre slots proporcional ao viewport | Web gap clamp(8px,3vw,24px); editor Kotlin fixa 11.7dp. Em 360px a regra web produz 10.8px | NÃO PROVADO | profile-cards.css:28; ArcanaHighlights.kt:96; diferenca de regra, medida no aparelho pendente |
| Destaques em janela baixa | Web max-height:560px reduz miniatura a42px e padding a6px; editor Kotlin mantem thumb70dp e altura minima 154.3dp | NÃO PROVADO | profile-cards.css:645; ArcanaHighlights.kt:97,111; regra responsiva ausente no Kotlin |
| Arrastar, reordenar, destino realcado e soltar para remover | dropSlot, dragToHighlight e remove-target presentes | NÃO PROVADO | profile-cards.tsx:218; ArcanaScreen.kt:203,445; P5 historico, falta dupla prova atual |
| Sete abas, ordem, icones, selecao e foco | Tabs e filtros presentes | NÃO PROVADO | profile-cards.tsx:308; ArcanaScreen.kt:464; P5 nao fecha input tap atual |
| Texto de ajuda e estado sem colecao | Presentes | NÃO PROVADO | profile-cards.tsx:328; ArcanaScreen.kt:330,336; falta web/aparelho equivalente |
| Erro de catalogo e Tentar novamente | Web tem catalogError/retry; galeria Kotlin nao tem estado e controle equivalente | NÃO PROVADO | profile-cards.tsx:299; ArcanaScreen.kt:148,324; ArcanaCatalog.kt:56 usa asset |
| Grade, nomes, raridade, posse, estrela e bloquear nao obtida | CardTile e regras de posse presentes | NÃO PROVADO | profile-cards.tsx:336; ArcanaScreen.kt:507; P5 parcial e P2 |
| Scrollbar visivel e comportamento ao rolar | LazyColumn sem indicador de scrollbar desenhado equivalente | NÃO PROVADO | library-dialog.css:15; ArcanaScreen.kt:323; diferenca de elemento a conferir em aparelho |

## Arcano: inspecao e compartilhar

| elemento web | Kotlin | status | prova (teste/captura) |
|---|---|---|---|
| Voltar a colecao, estrela favorita, compartilhar | Controles presentes, estado de posse considerado | NÃO PROVADO | profile-cards.tsx:233; ArcanaScreen.kt:289; P5, falta input tap atual em cada controle |
| Carta frente/verso, giro por arraste e recentralizar | Palco e controles presentes | NÃO PROVADO | ArcanaInspection.kt:119; P5; falta prova integrada atual e comparacao com web |
| Arte, raridade, halo, sombra, reflexo e movimento reduzido | Arte e CollectionMotion presentes | NÃO PROVADO | ArcanaCardView.kt; CollectionEffectsParityTest historico; sem filme fisico/web equivalente |
| Interpretacao: grupo, titulo, raridade, significado e personagens | Interpretation presente | NÃO PROVADO | oliver-card-inspection.tsx:21; ArcanaInspection.kt:230; fonte 200% pendente |
| Significado normal/invertido, acordeao Simbolismo e fonte | Topic, acordeao e fonte presentes | NÃO PROVADO | oliver-card-inspection.tsx:51; ArcanaInspection.kt:267; acordeao nao coberto por P1/P5 |
| Obtida em, data em algarismos e data ausente | Presentes; proporcao tipografica precisa comparacao | NÃO PROVADO | profile-cards.tsx:274; ArcanaInspection.kt:203 |
| Modal Compartilhar: titulo, X, voltar e enquadramento | Kotlin abre dialogo de tela cheia, mostra voltar/titulo e nao desenha X; web usa LibraryDialog com X | NÃO PROVADO | arcana-share.tsx:83; ShareImageDialog.kt:125; diferenca estrutural confirmada por fonte |
| Preparando imagem com HelenaLoading | Kotlin mostra somente Text(preparingText); loading visual ausente | NÃO PROVADO | arcana-share.tsx:96; ShareImageDialog.kt:144 |
| Previa PNG, salvar e compartilhar em icones | Previa presente; botoes Kotlin textuais PaperButton diferem dos icones web | NÃO PROVADO | arcana-share.tsx:98; ShareImageDialog.kt:153; abertura/retorno em P5, sem envio externo |
| Erros ao preparar, salvar, compartilhar e cancelar | Mensagens e intents presentes; equivalencia de estados nao medida | NÃO PROVADO | arcana-share.tsx:97; ShareImageDialog.kt:103,115,161 |

## Conquistas: galeria e destaques

| elemento web | Kotlin | status | prova (teste/captura) |
|---|---|---|---|
| Galeria fullscreen mobile, fundo, margem, insets e cabecalho | Painel e cabecalho presentes; captura do dono prevalece sobre regras nominais | NÃO PROVADO | math-achievements.css:658; AchievementsScreen.kt:230; sem novo par web/aparelho |
| Titulo CONQUISTAS em papel e X | Presentes; toque historico passou, sem novo input tap atual | NÃO PROVADO | math-achievements.tsx:432; AchievementsScreen.kt:243; P5 |
| Tres destaques, titulo, nomes, X e vazio | Presentes; candidato integra X com alvo proprio 44dp de b5e10a69 | NÃO PROVADO | math-achievements.tsx:448; AchievementsScreen.kt:483,542,548; alvo compilado; toque do candidato NÃO PROVADO |
| Nome Compromisso em dia sem quebra interna | Candidato usa padding horizontal 4dp; captura a 100% nao quebra Compromisso, a 200% ainda quebra | NÃO PROVADO | AchievementsScreen.kt:542; P5 teve red/green; validacao fisica do candidato NÃO PROVADO |
| Arrastar slot/placa, realce e faiscas de pouso | Presentes | NÃO PROVADO | math-achievements.tsx:464; AchievementHighlightsPanel/HighlightDrag; sem dupla prova atual |
| Matematica, Ingles, Geral; icones, ordem e sublinhado | Tabs e marcador presentes | NÃO PROVADO | math-achievements.tsx:499; AchievementsScreen.kt:563; P5 |
| Teclado nas abas: setas, Home/End | Web tem onKeyDown especifico; Tabs Kotlin consultado usa clickable, sem tratamento equivalente explicito | NÃO PROVADO | math-achievements.tsx:515; AchievementsScreen.kt:563 |
| Grade mobile/PC, placa, nome, raridade, XP e obtida/bloqueada | Presentes | NÃO PROVADO | math-achievements.css:340,658; AchievementsScreen.kt:611; font200 e tela real pendentes |
| Vazio por categoria, limites de favoritas e aviso | Codigo de vazio e notice presente | NÃO PROVADO | AchievementsScreen.kt:302,310; faltam estados reais equivalentes |
| Scrollbar e rolagem do dialogo | Kotlin usa LazyColumn sem scrollbar visivel equivalente | NÃO PROVADO | math-achievements.css:450; AchievementsScreen.kt:285 |

## Conquistas: inspecao e compartilhar

| elemento web | Kotlin | status | prova (teste/captura) |
|---|---|---|---|
| X a esquerda, estrela e compartilhar a direita | Ferramentas presentes; compartilhar condicionado a posse | NÃO PROVADO | math-achievements.tsx:583; AchievementsScreen.kt:708; P5, nao input tap atual |
| Arte, estrelas, branco ao fundo, brilho e troca de etapa | Codigo visual e animacoes presentes | NÃO PROVADO | math-achievements.css:694; AchievementsScreen.kt:737; falta captura equivalente do dono |
| Raridade, obtida/bloqueada, data, titulo, curso, descricao | Presentes; tipografia e medidas finais nao comprovadas | NÃO PROVADO | math-achievements.tsx:676; AchievementsScreen.kt:760 |
| Barra e texto de progresso somente quando aplicavel | Presentes | NÃO PROVADO | math-achievements.tsx:720; AchievementsScreen.kt:803 |
| Etapas, meta atual amarela, demais obtidas e quebra 4+3+1 | FlowRow e selecao presentes; quebra final depende de largura/fonte | NÃO PROVADO | math-achievements.tsx:728; AchievementsScreen.kt:821; P5 toque historico, sem novo par visual100/200 |
| Previa compartilhar, voltar, salvar, compartilhar e erros | Reutiliza ShareImageDialog. Web Conquistas troca o corpo dentro da propria inspecao; Kotlin abre outro dialogo | NÃO PROVADO | math-achievements.tsx:638; AchievementsScreen.kt:273; ShareImageDialog.kt:125; diferenca estrutural |

## Vitrines na composicao do Perfil

| elemento web | Kotlin | status | prova (teste/captura) |
|---|---|---|---|
| Secao Conquistas: titulo, contador e seta | ProfileCollectionSections/SectionHeader presentes | NÃO PROVADO | math-achievements.tsx:401; ProfileScreen.kt:247; P6 historico |
| Tres conquistas favoritas, nomes, proporcao e slot vazio | AchievementHighlightsRow presente | NÃO PROVADO | math-achievements.tsx:369; ProfileScreen.kt:248; P6 nao e conta real atual |
| Secao Arcano: titulo, contador /78 e seta | SectionHeader e contagem presentes | NÃO PROVADO | profile-cards.tsx:183; ProfileScreen.kt:250 |
| Tres cartas, nomes, miniaturas110/150px, vazios e abrir | ArcanaHighlightsRow presente, editor=false; X nao aparece na vitrine fechada, como web | NÃO PROVADO | profile-cards.tsx:123,161; ProfileScreen.kt:251; ArcanaHighlights.kt:77; P2 cobre editor, nao Perfil |
| Abrir galeria/inspecao a partir de cada vitrine, voltar sem perder estado | Callbacks presentes; regressao do X real permanece por investigar nesse caminho | NÃO PROVADO | ProfileScreen.kt:152,168; P1 nao navega desde o Perfil real |
| Carregamento, erro, ultima leitura, propriedade, conta e favoritas | ProfileScreen usa fontes de conta existentes; nenhuma escrita real autorizada nesta revisao | NÃO PROVADO | ProfileScreen.kt:103-113; precisa prova so de leitura da composicao real |


## Validação local atual

assembleDebug e assembleDebugAndroidTest concluíram com BUILD SUCCESSFUL. Verify passou: 16 capturas, 9 testes ArcanaCollection e 10 AchievementCollection, total 35, zero falhas e erros. Record gerou 16 capturas a 360dp nos dois temas e fontes 100/200%; as quatro pranchas foram abertas. No Arcano os nomes não ficam mais recortados a200%. Conquistas mantém a palavra Compromisso inteira a100%, mas ainda quebra dentro de palavras a200%; não declarar essa diferença resolvida. Inspeções são capturas do topo, não cobrem todo o conteúdo rolável. Ver artifacts/arcana-window/candidate-build-final.log.

## Pendências

- Reproduzir o deslocamento na composição que falha e coletar janela/insets/camadas antes de atribuir causa.
- Nova janela física autorizada para instalar-r o candidato e executar as duas classes de toque, sem conta real nas fixtures.
- Completar comparação web/aparelho360dp, fontes100/200%, claro/escuro, controles, sons e movimentos. Diferenças restantes estão nas tabelas.
