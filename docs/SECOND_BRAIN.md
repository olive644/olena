## Continuação isolada do Foco, 25/11/2026

Branch local `feat/focus-parity-on704` baseada na PR 704. Preservar ReadState, navegação e armazenamento; não usar o checkout antigo `helenastudy-android` como fonte de produto nem instalar seu APK no aparelho. A cópia de trabalho é `C:/Users/User/.codex/worktrees/android-focus-current/helenastudy-site`.

`FocusModeChange` centraliza o bloqueio de modo e `PomodoroCatchUp` avança fases vencidas apenas pelo callback da tela ativa. O callback de recuperação existente mantém a próxima fase pausada. `FocusTomato` executa o mesmo arquivo Rive da web com a máquina Tomate e entradas instante/etapa; captura e movimento reduzido usam a arte estática. Testes visuais recebem `animateEntrance=false` para não capturar um quadro transparente da entrada. Validação nativa da animação e paridade da rosa/widget continuam pendentes.

## Migração Android por módulos, 25/11/2026

Etapa 2d, branch `fix/android-focus-read`, sobre o commit local `9a498edb` da 2c: FocusController publica `ReadState<FocusSnapshot>` e bloqueia todos os comandos antes de uma leitura bem-sucedida. `retryRead` só parte de Failed; cliques durante a espera não são enfileirados para aplicar depois. Foco, resumo do Espaço e durações em Estudo e foco aguardam esse estado. FocusPersistence injeta armazenamento nos testes; a implementação do app continua sendo FocusStore.

FocusRecordsCodec não transforma mais JSON inválido em lista vazia. A falha de leitura impede edição e sobrescrita por padrões. Ausência de histórico, formato válido e campos adicionais mantêm compatibilidade. `readFocusSnapshot` lê as mesmas chaves sem gravar. ReadStateContent aceita `scrollStatus=false` dentro de painéis com rolagem própria, como Configurações. HelenaLoading expõe progresso indeterminado; `awaitAppReady` aguarda navegação e ausência desse progresso. Gravações assíncronas do Foco, erros de gravação, conta e recuperação remota continuam pendentes.

Build de validação com identificador temporário deve usar também `--project-cache-dir ../tmp/android-isolated-validation/project-cache` e saída de build separada, além do init script local. Compartilhar o cache de projeto entre identificadores e diretórios deixou uma referência intermediária ao R.jar de outro build. Nesta rodada, `clean` e `--no-build-cache` recuperaram o build normal. Não limpar dados do app para resolver um problema de artefatos do Gradle.

Validação da 2d: 153 testes JVM aprovados, com os mesmos 36 snapshots sem regeneração; build e lint aprovados, com 110 avisos existentes. No emulador, 90 execuções aprovadas, 32 por tema mobile e 13 por tema amplo. Evidências em `tmp/android-focus-read-evidence`. Regressão web de Foco, acessibilidade e app: 34 aprovados e quatro exclusões condicionais existentes, usando Edge. A auditoria registra o recorte, os limites e os comandos. Continuar pela falha e ordenação das gravações, sem tratar a etapa 2 completa como concluída.

Etapa 2c, leituras: `ReadState` distingue Loading, Ready (inclusive vazio) e Failed para I/O. `rememberReadState` acompanha o ciclo de vida e recolhe o fluxo ao tentar novamente. `ReadStateContent` mantém estados saveable do conteúdo durante a recuperação. MainActivity espera uma versão completa do perfil e as preferências; Agenda e resumo de tarefas/compromissos esperam as duas fontes locais. Não converter falha em lista vazia nem oferecer edição de um perfil padrão antes da leitura. Esses dados ainda não são sincronizados com conta. Gravação e histórico de Foco exigem continuação própria.

`HelenaLoading` nativo desenha o lápis de `public/helena-pencil-loading.svg` em Canvas, sem dependência nova, mantendo a atribuição a gustavofusco/Uiverse. `OlenaTheme` distribui ReduceMotion e HighlightSelections já salvos; a espera inicial é estática enquanto as preferências são desconhecidas. PaperButton usa sublinhado neutro no teclado e amarelo quando a preferência está ligada. Isso não comprova que os outros controles/animações já respeitam as opções. Verificação Android: `./gradlew.bat verifyPaparazziDebug lintDebug assembleDebug assembleDebugAndroidTest`. Os testes de navegação aguardam a leitura inicial com `awaitAppReady`; não usar pausa fixa. Testes de componente aceitam `-e evidenceName mobile-light` no runner para gravar capturas em `Android/data/olenastudy.app.debug/files/read-state-evidence` do emulador.

Capturas de componentes usam `onRoot().captureToImage()` para aguardar o desenho do Compose. A captura via UiAutomation ainda retornou quadros anteriores após as asserções semânticas, mostrando carregamento no arquivo de erro e omitindo o sublinhado em um foco confirmado. Conferir os pixels antes de declarar a validação visual. A captura da raiz não inclui as barras do sistema e não comprova seu comportamento.

Retomada da etapa 2c: 66 execuções instrumentadas aprovadas, 26 por tema mobile e sete por tema amplo. Evidências corrigidas em `tmp/android-read-state-resume-evidence`; build completo em `tmp/android-resume-final-build.log`. Havendo assinatura de debug incompatível no emulador, preservar a instalação e seus dados. Nesta rodada, um init script temporário mudou apenas o identificador do build de validação para `olenastudy.app.validation.debug`, com saída separada. O produto manteve seu identificador. `npm run verify` repetido continua parando no lint por formatação herdada, principalmente CRLF; detalhes e limites na auditoria.

Regressão web dos fluxos de referência em `accessibility-preferences.spec.ts`, `agenda-calendar.spec.ts`, `agenda.spec.ts` e `app.spec.ts`: 86 testes aprovados e quatro exclusões condicionais existentes, em desktop/mobile com Edge instalado (`PLAYWRIGHT_SYSTEM_EDGE=1`). A suíte web integral não foi concluída. Não confundir esse recorte com `npm run verify` integral aprovado nem com a validação do aplicativo nativo.

`docs/ANDROID_MIGRATION.md` é o inventário inicial da migração completa para Kotlin e Jetpack Compose, baseado na main `b108c84c` e nas PRs #699, #701 e #702. Contém rotas, ações, situação nativa, contratos de conta/workspace, dependências de APIs e 27 entregas por PR. Perfil, Agenda, Foco e Praticar ainda são parciais; tela existente não equivale a dados sincronizados. Servidor e infraestrutura ficam fora da reescrita. Login Discord exige conferir cookie e retorno web; APIs com validação de origem precisam de prova de compatibilidade nativa antes da integração. Não relaxar segurança para adaptar o app.

Orientação atual do proprietário: testar o app antes de enviar qualquer PR. Após o encerramento da PR #703 e a validação local das etapas 2c/2d, o proprietário solicitou explicitamente um novo PR do conjunto em `fix/android-focus-read`. `npm run verify` repetido antes da publicação continua reprovado no lint por formatação herdada; informar essa falha no PR. Merge continua exigindo autorização própria, sem merge automático. Cada etapa atualiza o inventário e a auditoria com evidências e limites. A ausência de testes instrumentados registrada no inventário inicial foi suprida na etapa 2a.

Etapa 2a, navegação: Configurações tem rota própria `profile/settings`; a barra reconhece sua associação ao Perfil. Voltar percorre seção, lista de configurações e perfil, e fecha diálogos antes de sair. Tocar novamente na aba Perfil retorna à raiz; alternar para outra aba conserva a seção para a volta. Estado da seção sobrevive à recriação da atividade. Os testes em `android/app/src/androidTest` usam AndroidJUnitRunner e Compose Test v2, com bibliotecas restritas a androidTestImplementation. Preparar os APKs com `./gradlew.bat assembleDebug assembleDebugAndroidTest`; instalar app e testes somente no emulador escolhido e executar `adb -s emulator-5554 shell am instrument -w -r -e class olenastudy.app.ui.navigation.AppNavigationTest olenastudy.app.debug.test/androidx.test.runner.AndroidJUnitRunner`. Esse comando seleciona um único dispositivo, mesmo com celular físico conectado. Links externos, estados compartilhados e componentes ainda são continuação da etapa 2.

Etapa 2b, links: AppLinks resolve somente HTTPS nos hosts www.olenastudy.com.br e olenastudy.com.br, sem credenciais e com porta padrão ou 443. Espaço, Agenda, Praticar, Foco, Perfil próprio e o alias /habitos têm entrada nativa. Biblioteca e módulos ainda não portados permanecem no navegador. Qualquer query ou fragmento também segue para o site, preservando o contexto de perfis públicos e retornos de login. O seletor do navegador exclui MainActivity para evitar ciclos. A entrada pública remove extras não confiáveis antes de criar o NavHost. Links recebidos com o app aberto são eventos de navegação consumidos uma vez; o Intent de abertura permanece estável. Recriar a atividade não reaplica um link já consumido. Cada entrada nativa retorna ao Espaço ao apertar Voltar. O manifesto reclama apenas os caminhos exatos disponíveis, com barra final opcional, sem capturar documentos, APIs ou módulos pendentes. A associação automática do domínio na versão assinada precisa de conferência própria; os testes com Intent direcionado não provam essa associação. Nenhuma configuração externa ou certificado foi alterado.

Ambiente local preparado com autorização do proprietário no NVMe de 1 TB, unidade D:. JDK 21 em `D:/Apps/DevTools/Java/jdk-21.0.13.1+2`, SDK em `D:/Apps/DevTools/Android/Sdk`, Gradle em `D:/DevCaches/gradle`, preferências Android em `D:/DevCaches/AndroidUser` e AVDs em `D:/DevCaches/AndroidAvd`. Variáveis JAVA_HOME, ANDROID_HOME, ANDROID_SDK_ROOT, ANDROID_USER_HOME, ANDROID_AVD_HOME e GRADLE_USER_HOME salvas no escopo do usuário. Reabrir o terminal para herdar as variáveis; Gradle usa JAVA_HOME, mesmo se uma entrada Java antiga do PATH do sistema ainda aparecer em `java -version`. Ferramentas de linha de comando ficam no SDK, em `cmdline-tools/latest/bin`.

## Balão de progresso e Beta Tester, 23/11/2026

Progresso Enem ancorado ao summary por position absolute, usando coordenada horizontal relativa ao botão e limite da área do acervo. Acompanha rolagem; recalcula margem ao redimensionar. Grupo details e fechamento explícito mantêm apenas um balão aberto. Corrigido recorte do primeiro cartão junto à borda do conteúdo. Playwright confirmou três cartões, rolagem, exclusividade e limites em 1366/390px claro/escuro; capturas tmp/enem-progress-anchored-*.png. 19 testes focados passaram. Rótulo BETA TESTER adicionado ao identificador exato spyei pelo mecanismo existente profileLabelNames, sem conceder a nomes parecidos.

## Navegação creme e grafite, 23/11/2026

Por pedido do proprietário, itens da navegação voltaram às variantes originais paper, sem colorful. Grafite no claro, creme no escuro e creme sobre o item ativo roxo, em PC e celular. Avatar preservado. Verificação no navegador nos dois temas/larguras confirmou variantes; 24 testes de app passaram. Capturas tmp/nav-restored-*.png.

## Enem por área e editor compartilhado, 23/11/2026

src/data/enem-progress.ts centraliza compatibilidade attempt/attempts, preenchimento A-E por idioma e média das áreas. Não converter enviada em 100% de objetiva; redação vale 100% quando enviada. Preservar tentativas das outras áreas ao salvar. EnemArchive recebe workspace/collectionId/dispatch do TypewriterDesk. EnemEssayWriting reutiliza EssayWriting com proposalContent e onSubmit, persistindo no workspace com tag por ano/variante; EnemEssayPrompt mostra só a página da proposta encontrada por texto ou OCR local. Estilos compartilhados da folha precisam funcionar também fora de #main-content, pois o editor Enem é portaled. Ver limite de bundle pendente em CURRENT_STATE_AUDIT.

## Leitor PDF e gabarito oficial, 22/11/2026

Leitor PDF: importar estaticamente a URL `pdf.worker.min.mjs?url`, mantendo `import("pdfjs-dist")` opcional. A importação dinâmica da URL produzia um valor inválido em `workerSrc` na prévia Vite, embora o build funcionasse. O navegador confirmou o erro antes e renderização depois, em PC e celular.

O proprietário revogou a exclusão editorial da questão 154 do amarelo 2022. Usar o gabarito oficial E na correção e os parâmetros existentes na TRI, sem filtro editorial. A solução salva explica 10.000 gemas, 500.000 moedas totais e acréscimo de 400.000 sobre o pacote básico. Não restaurar a anulação anterior.

## Resoluções originais salvas Enem, 22/11/2026

Publicação de lotes: `py -3.12 scripts/publish-enem-solutions.py LOTE.json --year ANO --day DIA`. Usa `docs/research/enem-official-key-audit.json`, catálogo e índice de páginas para validar a correspondência; preserva estatísticas. Conteúdo novo tem origem `ai-authored-official-key-checked`, sem inferir revisão humana. Por solicitação do proprietário, conferência, data e referências ficam nos metadados e não aparecem abaixo das resoluções. Justificativas precisam explicar os erros e as evidências, não apenas repetir letras. Ao aprofundar conteúdo existente, preservar os parágrafos da resolução e substituir apenas `alternatives`. Estatísticas reais usam mapeamentos independentes da disponibilidade de parâmetros TRI e cobrem 2.960 entradas de 2010 a 2025. Progresso de importação em `tmp/enem-statistics-progress.json`; cobertura editorial parcial em `docs/research/enem-review-coverage.json`. Não anunciar acervo completo ou inventar estatísticas de 2026.

## Abas de redação e vestibular, 19/11/2026

Catálogo ganhou abas acessíveis Redação/Vestibular, botões de madeira e oito ícones SVG recortados próprios (duas áreas e seis tópicos). Sessenta propostas autorais, dez por categoria, preservam ids dos trinta temas anteriores e seus rascunhos. Vestibular oferece links aos acervos oficiais Inep e Fuvest, sem simular provas internas. Navegação por setas/Home/End nas abas. Testes de abas, catálogo e recuperação de texto, prévia desktop escura conferida; claro e mobile específicos das abas não verificados.

## Catálogo de redações por tópico, 19/11/2026

TypewriterDesk passa a exibir seis categorias e trinta propostas autorais de treino, cinco por categoria. Não havia acervo de propostas no código; não se afirma que a lista contém todas as provas oficiais. Não foram copiadas coletâneas da referência. Proposta e três textos autorais aparecem ao lado da folha pautada no desktop, empilhados no mobile. Contagem de palavras, cronômetro e rascunho por id de proposta usam materiais existentes; debounce de 600ms e gravação ao voltar. Concluir marca treino concluído sem nota automática. Rascunhos legados são preservados no workspace.

Testes verificam 30 ids únicos, seis tópicos, entrada, recuperação do texto e isolamento entre temas. Prévia escura desktop conferida, contraste da folha corrigido contra herança de campos escuros, mobile 390px sem overflow. Claro e teclado completo não verificados. Orientações oficiais consultadas: https://www.gov.br/inep/pt-br/areas-de-atuacao/avaliacao-e-exames-educacionais/enem/outros-documentos .

## Máquina de escrever na biblioteca, 17/11/2026

O + abre escolha visual entre pasta e máquina recortada. kind opcional em libraryCollections distingue a máquina, limitada a uma, das três pastas. Campo validado e persistido pela estrutura existente. Biblioteca abre TypewriterDesk para rascunho manual, sem prometer correção ou geração de redação. Arte SVG original com animação de carro e teclas inspirada na referência Uiverse de Nawsome; movimento reduzido respeitado. Prévia desktop escura verificou criação, entrada própria e bloqueio da segunda máquina; demais temas e mobile desta composição ainda não verificados.

## Fontes nas miniaturas das pastas, 17/11/2026

LibraryFolderSources substitui papéis decorativos por miniaturas vetoriais de PDF, vídeo, Goodnotes, documento ou imagem presentes nas fontes, um por tipo. Ignora materiais gerados, arquivados e outras pastas; vazia não renderiza miniaturas. Estante e inspeção usam o mesmo componente. Novas importações Goodnotes recebem source-goodnotes; PDFs antigos sem essa marca continuam identificados como PDF, sem adivinhar a origem. Prévia desktop escura conferida com PDF real e duas pastas vazias.

## Formatos distintos das pastas, 17/11/2026

Seis silhuetas recortadas independentes da capa. libraryFolderShapes resolve legadas sem repetir; collection-saved fixa shape opcional no workspace, preserva formatos em edições e bloqueia a quarta criação sem apagar coleções legadas. Importação valida shape. Testes cobrem unicidade, ordem, edição, remoção/reposição e persistência. Prévia desktop escura conferida e geometria 390px sem overflow. Claro e inspeção visual individual das seis variantes ainda não verificados.

## Quizzes, simulados e revisão única, 17/11/2026

Biblioteca (pastas): resumo, flashcards, quiz e simulado são gerados SÓ pela Olena (IA, Cloudflare Workers AI) desde 19/11/2026, com créditos (neurons) por dia por pessoa, com conta de verdade; o texto vai ao servidor só depois do clique, com aviso. Fluxo, limites e modelo de ameaça em docs/BIBLIOTECA_IA.md. A extração de PDF/OCR continua no aparelho. Sem dependências novas. Simulados têm capa, cronômetro, entrega manual ou automática, correção com fonte, assinatura e carimbo da Olena. Nome usa username do perfil; download direto em PDF paginado reutiliza notebook-export com nome de arquivo opcional. Quizzes e flashcards revisam erros somente uma vez.

Provas: testes focados de geração, revisão, cronômetro, branco, apelido e download; TypeScript e lint dos arquivos passaram. Fluxo desktop escuro e geometria mobile conferidos na prévia; PDF real baixado e página inspecionada. Claro, teclado completo e E2E amplo não verificados. Geração heurística por lacunas, sem perguntas interpretativas. Verificação completa iniciada, publicação antecipada solicitada pelo proprietário; CI fica para Claude.

## Seta de próxima folha visível, 14/11/2026

O botão à direita da navegação usa a mesma seta original tanto para avançar quanto para criar a próxima folha na última página, preservando os respectivos rótulos e ações. Cores recebem prioridade suficiente para permanecer visíveis nos dois temas. Dois testes verificam ícone e callbacks; PNGs reais claro/escuro e cores computadas confirmam a seta visível.

## Configurações e atalhos editáveis do caderno, 14/11/2026

Editor e perfil usam os mesmos campos em cartões de papel, ícones originais, títulos recortados e seções de atalhos recolhíveis. Seleção ganhou preferências reais de encaixe e guias. Avanço da janela de escrita saiu da lista principal; os antigos toggles dos botões da caneta foram substituídos por seletores de ação. Valores antigos continuam legíveis e migram para as novas ações sem apagar escolhas anteriores.

O catálogo único define atalhos e padrões de ferramentas, inserção, histórico, seleção, copiar/recortar/colar, estilo, zoom, mão temporária, setas e ciclo de itens. Cada combinação pode ser capturada novamente ou removida com Backspace. Conflitos são recusados junto ao controle; Esc cancela a captura. Botão Restaurar atalhos padrão redefine teclado e ações lateral/traseira da caneta. Tab e setas usam o mesmo despachante editável, sem prender o foco dos controles; a mão temporária retorna ao soltar a tecla configurada ou perder foco. Campos de texto conservam a edição nativa.

helena.notebookShortcuts.v1 integra a lista já existente de armazenamento sincronizado. As telas leem alterações locais e snapshots aplicados. A validação cobre padrões para dados ausentes, rejeição de valores inválidos, conflitos, migração, propagação entre instâncias e redefinição persistida. Não houve mudança de regras Firebase ou validação com mesa física; a referência de botões da mesa explica que o driver deve enviar as teclas ao navegador.

Provas locais: testes React e de dados, build e tipos. E2E em desktop/celular emulado e claro/escuro troca T por Q no perfil, usa Q no editor e confirma que T não insere; detecta conflito, troca tabela para F8, persiste as escolhas no perfil, redefine teclado/caneta e confere o padrão após recarregar. Capturas PNG do modal e dos atalhos da caneta revisadas. Sincronização remota com conta real e hardware físico não foram exercitados nesta prova.

## Uso dos objetos por clique e marca da exportação, 14/11/2026

Clique sem arraste sobre um texto, tabela ou post-it já selecionado entra em edição e foca o campo sob o ponteiro. Arraste continua no gesto global; objetos sem seleção recebem primeiro a seleção. Duplo clique permanece disponível. Movimento real cancela a intenção de editar. Alças externas continuam reservadas ao redimensionamento.

Tabela gerida pela seleção distribui linhas e colunas com grid e escala fontes, bordas e espaçamentos conforme a folha, evitando rolagem vertical causada pelo tamanho mínimo das células. Ações de linha/coluna usam cor de texto do tema. E2E cobre clique e digitação nos três tipos, arraste, adição de linha, contraste e ausência de overflow da grade, nos quatro cenários de desktop/celular emulado e claro/escuro. PNG da tabela revisado visualmente.

Exportação compartilhada usa os recortes originais de PAPER_LETTER_PATHS, favicon à esquerda da marca superior, sem polígono roxo ou nome repetido no rodapé. Conteúdo e dimensões da folha preservados, assim como a legenda inferior. Teste verifica posição do favicon, vinte preenchimentos das dez letras e ausência dos desenhos e textos removidos. PNG real gerado e inspecionado.

## Posição fixa dos grupos superiores do caderno, 14/11/2026

Em larguras de desktop a partir de 1051 px, ferramentas principais, histórico/porcentagem, arquivos/configurações e ações de fechar usam colunas explícitas na primeira linha. Opções de ferramenta e propriedades de seleção ocupam linhas próprias abaixo. A presença de seleção não altera a posição dos grupos superiores. Em telas intermediárias a ordem flex mantém os grupos de histórico e arquivos antes das opções contextuais; comportamento móvel preservado. Regressão E2E mede alinhamento dos três grupos e compara suas posições antes e depois de selecionar texto, com janela de 1126 px nos dois temas.

## Texto criado com seleção global, 14/11/2026

Texto agora segue exatamente a inserção de post-it e tabela: nasce selecionado, com corpo disponível para arrastar e barra flutuante presente. Criar texto não ativa mais edição automaticamente. Duplo clique entra em edição; escolher seleção ou Escape encerra a edição. Isso substitui a exceção anterior de criação de texto e elimina a necessidade de desselecionar e selecionar novamente.

Regressão React verifica estado inicial somente leitura, seleção global e barra flutuante; os testes de edição entram explicitamente por duplo clique. E2E cria texto, arrasta pelo corpo imediatamente antes de qualquer troca de ferramenta, edita com duplo clique e valida redimensionamento, estilo e persistência. Arraste imediato exercitado nos dois temas de desktop; celular emulado verifica a seleção inicial e edição, sem reivindicar prova de arraste por toque neste caso.

## Primeira seleção de texto e barra responsiva, 14/11/2026

Ações antigas permanecem desativadas mesmo durante a edição, independentemente da visibilidade da barra flutuante. Retângulo e laço encerram a edição antes de selecionar; o canvas não pinta alças enquanto o texto está em edição, evitando dois controles concorrentes na primeira seleção. Post-its geridos pela seleção também não recebem o estado visual selecionado durante edição.

Recortar usa nova tesoura facetada em SVG separado, sem alterar os símbolos monocromáticos aprovados. Em desktop e tablet, os grupos da barra superior quebram linha em vez de comprimir as ferramentas; controles de seleção também quebram linha. Validação inclui janela de 1126 px, ausência de overflow horizontal e das ações antigas, três transições diretas de edição para seleção em testes React e regressão E2E nos temas claro/escuro, desktop/celular emulado.

## Arraste unificado e barra flutuante, 14/11/2026

Post-its e tabelas entram selecionados. O corpo usa o gesto global da seleção, com edição por duplo clique e Escape para concluir; clicar na ferramenta selecionada mantém a seleção em vez de mudar para Mover. A mão continua rolando a folha, mesmo com objetos selecionados. Os widgets geridos pela seleção não expõem o antigo arraste pelo cabeçalho, alça de resize ou menu próprio. Checklist e cores estão no menu flutuante; ações de objeto duplicadas saíram da barra superior.

Menu flutuante usa a largura da barra, quebra textos, não rola horizontalmente e escolhe abrir acima ou abaixo conforme a viewport. Ícones reaproveitam a arte original com azul, verde, rosa e roxo. Animação respeita movimento reduzido. Validação: 91 testes focados aprovados. E2E aprovado nos quatro cenários desktop/celular emulado e claro/escuro, com inspeção de PNG, ausência dos controles antigos, exportação, desfazer/refazer, persistência e adição de linha; desktop também cobre arraste pelo corpo e edição da tabela por duplo clique. Build e tipos aprovados.

## Seleção contextual do caderno, 14/11/2026

Prioridade segue edição ativa, alças e corpo do objeto superior; Tab percorre objetos visíveis. Guias usam tolerância de seis pixels da tela e calculam os alvos uma vez por gesto. Movimento real registra uma entrada de histórico. A barra flutuante respeita viewport, rolagem e zoom; alças e barra somem durante transformação.

Texto aceita tamanho opcional persistido: lateral reflui sem mudar fonte, canto escala proporcionalmente. Copiar estilo transfere tinta e tamanho, preserva fundo e permite Shift para repetir; Ctrl+Alt+C copia. A seleção pode ser exportada como PNG recortado. Texto e tabela selecionados recebem propriedades contextuais, reutilizando os controles de linhas e colunas. A pintura separada atualiza somente as camadas alteradas. Controles móveis de salvar e fechar ficam no dock.

Validação: suíte completa com 412 arquivos e 2.653 testes aprovados; controles finais com 55 testes aprovados; build aprovado. Fluxo E2E aprovado nos quatro cenários desktop/celular emulado e claro/escuro, incluindo redimensionamento, estilo, exportação, zoom, rolagem e persistência após recarregar. Temas escuros também exercitam movimento reduzido. Medições de quadros variaram sob concorrência, com pico de 306,7 ms no celular emulado; não constituem garantia de 60 fps nem validação em aparelho físico. Expectativas antigas de controles removidos e duas referências SVG foram alinhadas aos ícones ativos.

## Teco e personalização de Inglês, 09/11/2026

Integração autorizada pela proprietária: Teco usa a imagem aprovada do guaxinim com boina, exportada em WebP 512x512 com alpha. Avatar livre, sem requisito de progresso. Cosméticos ingleses usam o ID english, com header panorâmico, moldura octogonal de abertura circular transparente e fundo opaco que cobre a superfície inteira. Paleta britânica azul, vermelho e branco, livros e conversa, sem raios. SVGs nativos implementam a composição aprovada e mantêm os mesmos caminhos e proporções de Matemática.

A moldura Guardião das palavras requer concluir todas as oito partes da ilha de Inglês (english-parts-8). Header Horizonte das palavras e fundo Guardião das palavras requerem 100 acertos ingleses (english-correct-100). Não aceitar conquistas de Matemática como substituto. O cálculo usa atividades aceitas e o livro inglês sincronizado, preservando conquistas registradas no perfil. O seletor recebe o workspace atual e verifica novamente o livro e as conquistas ao salvar. Nada concede XP ou progresso pela decoração. Os catálogos compartilhados permitem os mesmos IDs no perfil, visita, prévia e PNG; não há nova chave Firebase ou mudança de regras.

Preparação: sintaxe TS/TSX, diff sem espaços inválidos, fixture estrutural dos streaks e limiares isolados dos cosméticos passaram. Rasterização dos SVGs confirmou fundo totalmente opaco e abertura transparente; Teco conserva quatro cantos transparentes. Verificação completa, React e provas reais de claro/escuro em PC/celular serão conferidas no CI desta PR. Não interpretar esses checks isolados como execução do aplicativo. Detalhes em ENGLISH_PROFILE_COSMETICS.md.

## Ofensivas agrupadas no perfil e sino, 09/11/2026

ProfileStreakValues agrupa duas ou mais ofensivas ativas em details/summary nativo, inicialmente recolhido. O resumo usa os ícones originais sobrepostos e a quantidade de sequências, sem somar dias. Abrir revela nome e dias de cada sequência. Uma sequência conserva a inspeção anterior; zero não monta indicador. Mudança no conjunto ativo recria o grupo recolhido. Escape recolhe e devolve foco ao resumo. Sem mudança de progresso, sincronização ou contrato público.

Verificação local: sintaxe TS/TSX pelo Babel disponível e git diff --check aprovados. Fixture estrutural com runtime JSX mínimo cobriu zero a quatro sequências, contadores independentes, artes, Escape e troca de identidade do grupo. Isso não substitui React/Vitest. npm run verify foi tentado e parou em eslint ausente; teste unitário parou em vitest ausente; test:e2e não iniciou por ausência do runner do projeto. Chromium instalado também falhou ao iniciar no isolamento, com Operation not permitted no crashpad. Claro/escuro, PC/celular, teclado/toque e integração real permanecem não verificados. Casos em profile-streaks.test.tsx e e2e/grouped-streaks.spec.ts foram adicionados para executar em ambiente completo. PR deve permanecer em rascunho até validar esses pontos.

## Porto das Vozes e Inglês introdutório, 02/11/2026

Primeiro percurso inglês com seis partes e conteúdo original. Reutilizar eventos de prática, merge por ID, motor de baús/cartas e XP; separar o registro inglês de recompensas para preservar abas antigas de Matemática. Não representar o percurso como A1 completo ou tutor generativo. Apenas vozes inglesas locais, acionadas pelo aluno, com alternativa textual. Respostas de diálogo incluem intenção explícita para evitar alternativas genéricas igualmente plausíveis. Pesquisa, operação Firebase e limites em VOICES_PORT.md. Verify integral final aprovado: 389 arquivos e 2.524 testes; lint sem erros e 27 avisos existentes; tipos/API/idiomas/formatação/build/desempenho verdes. Aplicação 1693,3 KiB de 1704 e entrada 220,6 KiB. O teto total foi ajustado sob autorização vigente do proprietário para crescimento de funcionalidades, sem alterar o teto da entrada e sem dependências novas. Dez E2E Edge/Chromium de Inglês e Matemática passaram em PC/mobile claro/escuro, sem skips; a matriz inglesa usa 320 × 568. Logs externos voices-final-verify.log e voices-final-browser.log. Ainda não afirmar publicação de regras ou sincronização real.

## Renovação explícita da política, 02/11/2026

Contas com aceite antigo recebem diálogo original sem logout. Entendi continua só leitura; checkbox e confirmação atualizam o aceite, com erro se a gravação falhar. Adiar/X/Escape não aceitam. Evento local inicia presença imediatamente, sem enviar token de sessão anterior. Nenhuma alteração de regras/serviços/segredos ou da versão da política. Contrato e provas em PRIVACY_RENEWAL.md.

Verify integral aprovado: 388 arquivos, 2514 testes, lint sem erros (27 avisos existentes), tipos/API/idiomas/formatação/build/performance verdes. Aplicação 1673,1 KiB, entrada 220,6 KiB, sem alterar limites. Quinze testes focados passaram; quatro cenários de navegador com componentes reais e sessão simulada, PC/mobile320 claro/escuro, e dez E2E de acesso/retorno passaram. Não houve autenticação real ou envio ao Discord. Logs privacy-renewal-verify.log e privacy-renewal-regression-browser.log fora do repositório.

## Fundos completos abaixo do header, 02/11/2026

Direção corrigida: as doze bandeiras e Matemática cobrem toda a superfície, em vez de pequenos recortes nas margens. SVG opaco com preserveAspectRatio=none elimina letterbox no perfil largo; posicionamento abaixo do header mantém todas as faixas visíveis. Claro usa papel tingido, escuro usa composição multiplicada com base ajustada, e card/PNG conservam as mesmas artes. IDs, desbloqueios, molduras e sincronização intactos.

Teste de cobertura em navegador verifica cada pixel do canvas largo para as 13 artes, exigindo alpha 255; a primeira execução detectou transparência nas junções antialiasadas, resolvida com base opaca. Quatro E2E de personalização PC/mobile claro/escuro passaram. Verify integral aprovado: 388 arquivos, 2509 testes, lint sem erros e 27 avisos existentes, formatação/API/idiomas/tipos/build/desempenho verdes. JS aplicação 1671,5 KiB e entrada 220,6 KiB, sem alteração de limites ou dependências. Rodada final de personalização e inspeção: 10 E2E Edge Chromium PC/mobile claro/escuro aprovados, sem skips. Capturas de dados fictícios em b/previews-full-profile-backgrounds-2026-11-02; logs full-background-verify.log e full-background-final-browser.log fora do repositório.

## Fundos e superfícies de perfil, 02/11/2026

Correção dos fundos: doze bandeiras e Matemática, com desbloqueio correct-100. Mesmas artes locais no perfil, visita e card/PNG. Card próprio combina campos atuais com a projeção social. Dados publicados continuam validados por allowlist, sem novas chaves ou serviços.

Provas focadas: 19 testes de componente, incluindo composição e caminho de exportação, e quatro E2E Edge PC/mobile claro/escuro, com decodificação das 13 artes. Preview do componente real de compartilhar com dados fictícios em servidor local: quatro combinações PC/mobile claro/escuro e quatro downloads PNG concluídos. Não houve login ou sincronização de contas reais. Evidências fora do repositório em b/previews-profile-surfaces-2026-11-02. Verify integral aprovado: 388 arquivos, 2509 testes, lint sem erros (27 avisos existentes), tipos/API/idiomas/formatação/build/desempenho verdes. Aplicação 1671,5 KiB, entrada 220,6 KiB, sem alterar limites. Matriz final com personalização, visitas e diretório: 14 E2E aprovados, sem skips, PC/mobile claro/escuro. Logs cosmetic-surfaces-verify.log e cosmetic-surfaces-final-browser.log fora do repositório.

# OlenaStudy: Second Brain

## Cartas e widget Matemática

Cartas do perfil leem a mesma coleção dos baús. cardFavorites fica no perfil sincronizado existente, máximo três IDs válidos/obtidos; array vazio não recebe fallback. revealedAt é lista opcional por posição em MathChest, gravada somente na revelação; null/ausente significa sem data, não usar unlockAt como data de aquisição. Merge da mesma recompensa preserva a menor data conhecida. Inspeção é a original em 3D, nunca recriar outra. Miniaturas usam a própria OliverCard com thumbnail para baixar somente WebP pequeno.

O Espaço não mostra mais WorkspaceSearch; a busca da Biblioteca continua. Oliver aprovado fica em public/oliver-peeking-widget.webp, sem raios amarelos, apoiado na base do widget. Não colocar a ilha novamente dentro do convite; tema matemático usa diagramas e formas de papel. A pose nova tem rig Rive próprio (2026-10-27), nunca reaproveitar o rig da pose antiga. DESIGN_SYSTEM.md registra geometria, tamanhos, temas e interação.

## Gestos da folha e intervalo da Agenda

`useMiddleMousePan` captura somente mouse com botão auxiliar pressionado na viewport do editor. Não altera ferramenta, seleção ou documento; usa scrollLeft/scrollTop e libera captura no fim, cancelamento ou perda do botão. Clique primário, caneta e toque continuam nos manipuladores existentes. O ícone do menu de post-it mantém tinta escura mesmo no tema escuro, pois sua superfície é clara.

Na grade mensal, arraste de intervalo exige 350 ms de pressão. Movimento maior que 8 px antes desse tempo cancela a tentativa; wheel, scroll, blur, segundo ponteiro e pointercancel também cancelam. Não capturar nem impedir rolagem no pointerdown. Toque continua com pan-y/pinch-zoom; touchmove não passivo impede rolagem somente após a pressão longa. Cliques, Shift + clique e o botão Selecionar intervalo preservam alternativas sem arraste. Referências: [buttons do mouse](https://developer.mozilla.org/en-US/docs/Web/API/MouseEvent/buttons) e [touch-action](https://developer.mozilla.org/en-US/docs/Web/CSS/touch-action).

## Acesso: logout, senha e remoção de provedor

Logout mantém helena.accountAccess.v1 para o mesmo UID; exclusão/troca direta limpa. providerData pode omitir senha e conservar provedor removido: methods consulta o usuário Firebase com o token dele e retorna booleanos, nunca hash. Remover Google/Discord passa pelo servidor, sessão recente, guarda do último método e trava por UID. Não usar somente estado visual, contagem no cliente ou timestamp histórico de senha para autorizar remoção. Reutilizar LibraryDialog, createMathSound e tokens claro/escuro. Detalhes e cotas em AUTHENTICATION.md.

Segurança e acesso: não deduzir Discord de providerData custom. POST account-auth/step=methods confere JWT, origem, conta ativa, índice reverso e binding ready ao mesmo UID; desconhecido não é não associado. Nome Discord é o username verificado no OAuth, mantido no índice privado; vínculos antigos sem nome aguardam nova autorização. Google/senha vêm do SDK com reload e observador de token. Após associar senha, esconder formulário e mostrar oito asteriscos fixos, nunca recuperar/guardar senha ou comprimento.

account-access-preferences é cache não sincronizado por UID para consentimento explícito e cooldown de reset (60s), apagado pela limpeza pessoal. Não reutilizar aceite entre contas nem migrar um aceite antigo que não foi registrado. Popup após sendPasswordResetEmail resolver informa solicitação e orienta Spam, não promete entrega. SVG Google compartilhado em AccountProviderIcon. Toda UI nova/alterada exige prova claro/escuro PC/mobile em AGENTS.md e DESIGN_SYSTEM.md. OAuth lento recebe HelenaLoading; não cortar validação/state/PKCE para fingir desempenho.

Direção vigente de acesso: Apple não é mais oferecido na entrada nem na associação, por pedido do proprietário em 26/10. Preservar tratamento de vínculos antigos na exclusão/reautenticação. Proprietário decidiu não adicionar Microsoft. Métodos oferecidos: email/senha, Google e Discord.

Acesso visual: auth-paper.css contém ação principal email, provedores por ícones e formulário compacto. Manter o consentimento explícito antes de abrir email; onOpenChange recolhe a política, não concede aceite. Checkbox universal nativo com className paper-checkbox, contrato em DESIGN_SYSTEM.md e desenho em paper-controls.css. Medidor/composição local em data/password-strength.ts, nunca enviar digitação. Exigir também política equivalente no Firebase, pois cliente não substitui servidor. Discord status=false confirma configuração indisponível, não corrigir isso fingindo um redirecionamento.

Canvas de escrita: sizePageCanvas altera width/height e apaga o bitmap quando a escala muda. O efeito de dimensionamento do HandwritingStudio deve repintar também liveStrokeRef na camada viva, no mesmo efeito, para preservar a ponta pressionada após ajuste de resolução. Esperar mais quadros no E2E não resolve bitmap apagado; manter verificações originais de tinta, borracha, desfazer e rascunho.

Autenticação: consultar AUTHENTICATION.md antes de alterar login, associação ou exclusão. E-mail/senha e Apple passam pelo Firebase SDK, nunca pelo backend próprio para senhas. getFirebaseAccountServices compartilha inicialização e retorno OAuth; não consumir getRedirectResult em consumidores paralelos. GoogleLogin precisa preservar o código Discord na URL até concluir a gravação, além de compartilhar a troca por código para remontagens/StrictMode. App respeita login=1 mesmo com onboarding concluído. Cadastro/recuperação ficam em email-auth-form; verificação e associação em account-access-panel. Reautenticar com o método da sessão atual, não com o primeiro provedor vinculado. Não presumir Google na exclusão.

Discord: /api/olena?action=account-auth, runtime exclusivamente servidor. state/cookie, issuer, consumo CAS, escopo identify, códigos intermediários curtos e quotas compartilhadas em room-limits. Vínculos em privateAuthDiscord e índice reverso por hash de UID, sem associação automática por e-mail. Cadastro administrativo REST usa accounts:signUp com API key pública, bearer cloud-platform e targetProjectId, conforme descoberta oficial v1, nunca um endpoint /projects/PROJECT/accounts inventado. O ID Firebase é reservado por ETag; sessões concorrentes completam a mesma reserva. Após exclusão, limpar índice por token assinado de antigo dono somente se o usuário já não existir. Conta desativada nunca recebe token customizado. Configurações Apple/Firebase/Discord são passos da dona, sem segredos VITE_ novos.

Retorno: data/returning-visitor guarda apenas olena.returning.v1=1 no navegador, sem identidade e sem sincronização. GoogleLogin registra após sucesso e useCloudSync na saída; a marca sobrevive à limpeza dos dados pessoais. Não usar IP para reconhecer conta. Onboarding oferece Já tenho uma conta; login direto passa answers vazio e não escreve conclusão, deixando a conta recuperar sua própria configuração. Conta nova continua no questionário após hidratação. Criar conta reabre onboarding. Preservar consentimento e os caminhos popup/redirect/convidado.

Arte do retorno: public/helena-welcome-back.webp, pose nova transparente baseada nas Olena do onboarding, acenando com a outra pata no peito. Usar somente quando returning=true; cadastro mantém helena-login-peeking.png. Não aplicar o clip-path das patas apoiadas à pose nova. WebP de aproximadamente 112 KB preserva transparência, sem dependência no runtime.

E2E de geometria: aguardar Animation.finished da entrada responsável antes de comparar boundingBox. A contagem regressiva começa em scale(0.4) e student-space-shortcuts usa translateY; medir durante esses efeitos gera resultados transitórios no Chromium móvel. Preservar animações, limiares e verificações de contenção, sem sleeps fixos.

Decisão vigente de navegadores (25/10): proprietário removeu WebKit dos testes. Playwright permanece com browserName chromium explícito em desktop e mobile; descritor iPhone conserva somente emulação/viewport/toque. Preview da Olena herda essa configuração. scripts/ci-scope.mjs tem Chromium nas três entradas, com nomes, escopo, shards e gates intactos. Instalar somente chromium; nenhum download local de WebKit. Não exigir WebKit para mesclar as novas revisões, mas continuar exigindo todos os checks Chromium, inclusive mobile e gates. Histórico e correções de compatibilidade Safari não significam cobertura ativa desse motor.

Recuperação de startup em WebKit: build.modulePreload.resolveDependencies no Vite exclui apenas JS da lista de preload do chunk app-* de bootstrap, mantendo CSS e todos os demais preloads. O app continua importado dinamicamente; isso evita a entrada de preload em erro descrita no bug WebKit 270357, que pode sobreviver ao reload. Não voltar a usar a contagem de requisições como prova de recuperação: simular 503, liberar rede, clicar Tentar novamente e exigir onboarding aberto. Não mudar timeout/expectativas para esconder falha e não instalar WebKit local; confirmação real pelo CI.

Onboarding preparado pela API: ONBOARDING_OPTIONS em domain/onboarding-configuration é fonte única das nove escolhas PT canônicas, compartilhada com a view e o validador. POST action=onboarding version=1 somente calcula configuração, sem modelo, identidade ou banco. Cliente valida resposta contra as mesmas regras; dez segundos, cancelamento ao voltar, retry e saída explícita sem configuração automática. GoogleLogin guarda configuração opcional no mesmo helena.onboarding.v1 e no mesmo registro de redirect, lendo também arrays legados. App aplica onboarding/configured de modo atômico e novamente após cloud.ready se necessário; onboardingSetupId estável impede reaplicar depois de edição manual. Reutilizar disciplinas por ID/nome, preservando renomes e programação existente. Campos novos opcionais de StudyPreferences são validados por local-workspace, conservam versão 7 e entram no merge já existente do objeto. Meta aparece no Espaço; edição em Estudo e foco. Foco prioriza sessão e modo retomados. Praticar respeita ilha inicial, mas o atalho explícito para Matemática tem prioridade e não libera ilhas futuras.

Preparação após autenticação: configurationOwner vem do credential/redirect do Google ou guest, não da API; configurationPending é consumido somente pelo dono com conta pronta. useCloudSync conserva preparação válida pendente da própria conta mesmo salva antes do GET, sem dar prioridade à de outro dono. App só marca concluída depois de ver o ID aplicado no workspace. Esse marcador evita reativar configurações antigas depois de restauração ou edição. LoginOnly sem nove respostas chama onFinish sem setup, nunca defaults vazios. Não sobrescrever longBreaks nem os minutos de pausa ao preparar a duração.

Recuperação: useAppView devolve null para caminho desconhecido; AppContent apresenta NotFoundView antes do onboarding, preservando raiz com convite, /habitos e projetor validado. PaperRecoveryPage não depende dos módulos do app nem de catálogo pronto, para funcionar também no catch de boot em main. Falha de inicialização usa Ops e tentar novamente, nunca 404 falsa. public/404.html é independente de React, usa os mesmos assets e paper-recovery.css, segue o mecanismo estático da Vercel sem catch-all em APIs/arquivos. paper-recovery.js apenas lê tema/idioma e traduz os três rótulos estáticos, com fallback legível sem JS/armazenamento. Manter esses rótulos equivalentes aos catálogos PT/EN, cobertos por teste. Rodapé React e estático: favicon da Olena primeiro, Oliver depois, ambos antes do texto. Não limpar dados ou repetir login ao recuperar; Voltar ao início é link para /.

Onboarding: respostas permanecem canônicas em português, inclusive Japonês e Chinês como preferências de estudo; a interface continua PT/EN. Todas as seis matérias de PRACTICE_ISLANDS precisam estar nas escolhas, sem liberar ilhas futuras. Ícones exclusivos ficam em onboarding-journey.svg, referenciados por journey-* no OnboardingPaperIcon, sem mudar o sprite compartilhado antigo. Marca usa PaperCardTitle e rodapé withOlena acrescenta favicon antes da Galeria.Oli. No móvel, só a pergunta atual aparece; desktop conserva o histórico com rolagem interna, sem scrollIntoView na página. Registre-se apenas abre GoogleLogin; Google e convidado existem somente nesse último card centralizado. Consentimento explícito continua obrigatório para Google. Tamanhos normais de 320x568 e 360x640 devem caber sem rolagem, preservando alvos de 44 px; conteúdo ampliado deve poder crescer, nunca ser cortado com overflow hidden.

Biblioteca conectada: flashcard-study concentra agendamento adaptado de SM-2, fila diária e TSV com quoting. Nunca apagar facilidade/contadores ao editar o texto. Limite de novos usa firstReviewedOn de todos os baralhos da conta, incluindo quando o filtro muda; revisões conhecidas não são bloqueadas. dueFlashcards reutiliza a fila em Praticar/rota; legado com intervalo positivo não consome novos na atualização. library-flashcards contém gestão/importação local e confirmação. NoteFlashcardTools guarda noteId e fonte reversível; LibraryLinks grava materialIds opcionais em notas/tarefas/eventos sem excluir material. Edição de evento conserva vínculos. workspace-sync-merge precisa incluir libraryCollections, não apenas materials. LibraryDialog importa seu próprio CSS para entradas diretas por Notes. Prova final: verify 345 arquivos/2230 testes e 48 execuções Edge desktop/mobile aprovadas, com seis skips previstos na bateria principal.

Tutora: selecionar material de texto não autoriza envio. Prévia corresponde ao trecho máximo de 8.000 caracteres; checkbox exigido por pergunta e resetado no envio. Binários e links não viram conteúdo extraído nem são buscados silenciosamente. WorkspaceSearch é busca local do Espaço. Imagens locais são PNG/JPEG/WebP até 5 MB, bytes e MIME no mesmo IndexedDB; PDF mantém ArrayBuffer e leitura Blob legada. Não permitir SVG/HTML como imagem. startCreate só herda editingId ao editar material, nunca ao criar flashcard do trecho. Contrato completo em LIBRARY_DESIGN.md.

Biblioteca e WebKit: gravar bytes ArrayBuffer no IndexedDB, não Blob/File, pois sessões efêmeras do WebKit rejeitam esses registros (https://bugs.webkit.org/show_bug.cgi?id=286561). libraryFile devolve Blob application/pdf e continua lendo Blob legado sem migração destrutiva. Não mudar nome, versão ou chaves do banco. O E2E de persistência de flashcard deve abrir Criar flashcard e preencher o diálogo antes de visitar Matemática.

Biblioteca: seguir LIBRARY_DESIGN.md. Metadados opcionais em StudyMaterial e libraryCollections preservam a versão do workspace. Filtro/validação em domain/library; PDFs em data/library-files, IndexedDB por conta/material, hash SHA-256 e sem envio de binário à conta. PDF.js/worker sob demanda. Outro aparelho pede o original novamente. Dialog nativo, capas SVG próprias, PaperChoice com tokens do tema e NotebookSpread original. Fonte acompanha folhas e flashcards. Foco recebe materialId e conserva sessão recuperada sem início automático. Testes library de domínio, view e E2E. Discord em SettingsFooter não amplia as redes pessoais do editor de perfil.

Teste de diálogo social: esperar findByRole pelo dialog aberto antes das verificações de conteúdo. A legenda de nível pode aparecer no DOM antes do efeito showModal, sem que a ficha esteja acessível ainda. Não substituir essa espera por remoção de expectativas. Biblioteca não descarta anotações antigas para impor um limite silencioso; os limites de armazenamento existentes continuam responsáveis por avisar falhas.

Correção PR 513: createMathSound compartilha um AudioContext por módulo entre donos que o desbloquearam; somente o último dispose fecha a saída. Não voltar a criar um contexto independente para a celebração e o arraste. Avisos de conquista aguardam a saída de handwriting-studio, mantendo fila, som e prazo pausados, pois até botões de um aviso não modal podem interceptar alças da folha. MutationObserver acompanha montagem e desmontagem do editor sem alterar a geometria da seleção. undici transitivo do jsdom atualizado no lockfile para 8.12.3 após auditoria alta; não foi adicionado como dependência direta.

Conquistas interativas: useAchievementDrag captura ponteiro somente sobre a arte obtida, usa placeAchievementFavorite para até três IDs e mantém favorito como alternativa de teclado. Fantasma fica dentro do dialog da galeria, pois o top layer oculta portais externos. AchievementArt mantém miniatura sob a imagem completa; exportador remove essa prévia antes de rasterizar. Cenários por assunto são SVGs locais em achievement-badges/cards; PNG usa favicon e alfabeto original. Papéis estáticos novos têm baseline em achievement-svg-original.json, além das fixtures de orçamento existentes.

ProfileVisitDialog separa a visita da busca sem perder estado de conexões e confirmações. ProfileLevelBadge aceita nível público, sem trocar o selo visual. AchievementAnnouncer mantém fila da sessão, celebração não modal, dez segundos com pausa por foco/inspeção e sinais sonoros por raridade no motor existente. Nunca capturar o foco ao celebrar nem repetir objetivos reconhecidos ao renderizar. Preferências de som e movimento continuam sendo as mesmas do app.

Não substituir títulos de recursos importados por Node por chamadas numéricas durante a inicialização sem catálogo. O E2E de cartas usa esses títulos antes do bootstrap do navegador. Descrições longas de recursos exclusivamente visuais são resolvidas por getter após o catálogo. SVGs de calendário e mini Saturno também são cacheáveis; o grupo bingo-mini-core permanece no JSX para preservar animação. Clarear somente svg.paper-editor-icon em ações sem placa no escuro, nunca o img colorido de fechar. Regra de alinhamento do cabeçalho da visita precisa superar social-directory header.

Artes gerais aprovadas: cada ID de GENERAL_ACHIEVEMENTS possui WebP transparente próprio em achievement-badges/general, com evolução de cena por material. Não reutilizar PaperEditorIcon nem colocar gerais na ilha matemática. Horta do Foco bronze/prata/ouro/esmeralda é a referência de acabamento, não um cenário universal. Placas vazias recebem PaperDigits em y=109; matemática mantém y=115. Brilho por data-tier usa cobre, prata frio, dourado ou verde, máscara alpha da arte e redução de movimento. IDs, metas e histórico permanecem inalterados.

Orçamento das conquistas gerais: mensagens do catálogo usam IDs numéricos existentes, sem duplicar traduções no JavaScript. SVGs estáticos de Agenda, marcadores, planetas, ferramentas e atributos ficam em navigation-icons/paper; baús mantêm o grupo animado da tampa e brilho dentro do componente. paper-budget-sprites.test.tsx compara a geometria original e catalog-budget.test.ts prova equivalência bilíngue com interpolação. RoomPointsIcon continua inline. Não extrair componentes fora do grafo do produto como tentativa de reduzir o bundle. X decorativo dos destaques deve ficar em achievement-feature-remove, nunca como filho direto do botão, para não ativar a regra global de fechar.

Conquistas: catálogo matemático preservado, GENERAL_ACHIEVEMENTS define 56 metas gerais. achievementFamilies agrupa níveis sem perder etapas. useMathAchievements combina recibos reais e achievementHistory da própria conta. achievementFavorites aceita até três IDs obtidos, com lista vazia persistente e sem união durante reconciliação. API social publica apenas metadados e oculta-os após bloqueio. Inspeção de insígnias é estática; contrato em ACHIEVEMENT_DESIGN.md. Aviso de desbloqueio é não modal: pointer-events none na decoração e auto nos controles, para não bloquear a criação de folhas no celular.

ProfileStreakValues e ProfileNetworks são compartilhados com a inspeção de amigos. Ícones de amigos/contatos/busca/QR e flor conservam a arte original em navigation-icons/paper, evitando repetir paths no JavaScript. O resumo público é atualizado na apresentação do próprio perfil, sem leituras adicionais do estado de contas visitadas. Resumo ausente não implica nível 1.

Foco sem tempo fantasma: readFocusSession pausa snapshots sem heartbeat por mais de 120 s. FocusView detecta o mesmo intervalo antes de calcular tempo ou percorrer ciclos, preservando o último progresso. pagehide salva a sessão pausada; abas em segundo plano continuam contando com execução viva. Não apagar sessões concluídas antigas automaticamente. Widget do Espaço usa AnimatedPomodoroTomato com sound=false.

Inspeção de amigos não renderiza atividades, que continuam no sino. useProfilePresentation publica somente nível, contadores de streak e links reconhecidos junto da apresentação da conta confirmada. O servidor valida, normaliza links e carimba updatedAt; visita não recebe workspace nem registros privados. Metadados de exibição não concedem XP ou plano. Streaks com resumo de mais de 24 h não são exibidos. ProfileLabels mantém somente BETA TESTER para o @bizzok exato.

Pop-up corrigido: PomodoroControls só recolhe com collapsible=true no portal; no Foco fica aberto sem seta. loadRiveRuntime(owner=window) mantém cache WeakMap por janela: Rive do pop-up não escuta visibilitychange da origem. Timer instante também usa a janela dona. PaperDigits mantém seu SVG original; a chave por posição/caractere recria apenas o glifo alterado. Duplicar símbolos na janela foi descartado por distorcer seus recortes. Fundo vermelho-claro com tomatinhos só na miniatura, sem rolagem. API PiP não oferece transparência nativa; clique chama requestWindow real, sem simular permissões.

Miniatura acompanha o tomate da PR #495 (ocioso e minhoca no Rive). AnimatedPomodoroTomato aceita sound=false somente no portal: o Foco original continua sendo a fonte do som de mordida. Não criar outra trilha ou outro contador para o pop-up.

PomodoroDial compartilha arte, minhoca e relógio entre Foco e portal. Mensagens usam IDs do catálogo já carregado, sem duplicar os textos no JavaScript. Formato do Pomodoro reutiliza o formatador do cronômetro, com horas somente a partir de uma hora.

PomodoroFloating recebe stage de useDisplayedTomatoStage do Foco e usa AnimatedPomodoroTomato com minhoca, sem uma segunda lógica de progresso. Canvas escuta resize no ownerDocument.defaultView para funcionar no documento flutuante.

Canvas em outra janela não passa no instanceof interno do Rive. AnimatedPomodoroTomato dimensiona o buffer com a janela dona e usa resizeToCanvas nesse caso; ResizeObserver acompanha o layout. Não corrigir distorção mudando proporções da arte.

Miniatura compacta: 320 por 340 px, somente tomate, dígitos e controles recolhíveis. Resumo semanal fica no Foco principal, não é enviado ao portal. Fundo CSS transparente remove a decoração, mas não oferece transparência da janela sobre o sistema operacional.

Mini Pomodoro: PomodoroFloating é portal no documento retornado por pomodoro-window.ts. Recebe relógio, progresso e PomodoroControls de FocusView, nunca roda outra sessão. Uma seta original roxa girada para baixo expande os três botões em linha na aba e na miniatura. PiP nativo mantém a janela no topo; fallback window.open pode ficar atrás de outras janelas. Fecha na desmontagem da aba Foco e conserva o contador ao fechar só a miniatura. Notificações: pomodoro-notifications.ts pede permissão durante clique de início e avisa transições recentes. Não é bloqueio de notificações externas. Testes: pomodoro-floating.spec.ts, pomodoro-controls.test.tsx, pomodoro-window.test.ts e pomodoro-notifications.test.ts.

SVG de avatar exige width/height explícitos de 512 px, além de viewBox. Sem eles Chromium/WebKit podem assumir tamanho intrínseco de 150 px. e2e/profile-avatars.spec.ts verifica o contrato e a transparência.

Segurança, 2026-10-19: /api/account-devices registra/lista acessos autenticados, não revoga sessões Firebase. Registro por navegador/conta em room-limits/account-devices-<hash>, até 30 e 90 dias, limpeza existente por expiresAt. useAccountDevice registra ao entrar e a cada 30 minutos visíveis; configurações consultam sob demanda. Dispositivos anteriores à atualização não são recuperáveis até novo acesso. Sem IP/localização. Saída remove somente o registro deste navegador; excluir conta apaga o conjunto. Não confundir remover registro com encerrar autenticação remota.

Pomodoro: focusPreferences aceita pomodoroMinutes numérico, shortBreakMinutes/longBreakMinutes opcionais com defaults 5/15. pomodoro-duration.ts centraliza limites 1..5999 e formato h/min. Perfil usa RoomStepSlider existente e relógio editável. Sessão recuperada conserva duração e histórico. Testes: pomodoro-duration, pomodoro-duration-picker, account-devices-handler, connected-devices e e2e/pomodoro-custom.spec.ts. Avatares Nicolas=raposa e Guilherme=gato cinza atualizados sem trocar URLs.

Em 2026-10-19, o urso do catálogo passou a se chamar Ninho. O arquivo jairo.webp permanece igual para compatibilidade com avatares já salvos. A única fonte do nome exibido é src/domain/profile-avatars.ts.

Espaço aprovado em 2026-10-19: grade CSS de duas colunas, Foco/Ilha empilhados à
esquerda e NotebookSpread à direita abrangendo duas linhas, também no mobile.
Sem montar StudentFavoritesShelf. Dados de favoritos permanecem preservados.
Prioridades só com pendingTasks; Agenda Hoje só com todayEvents. Regressão:
e2e/student-wide-notebook.spec.ts e e2e/student-resume.spec.ts.

Favoritos móveis: homeFavorite em StudyNotebook, ação notebook/favorite-toggled e helpers
em notebook-shelves.ts. Cap de três itens no total e uma pasta, também após merge/importação.
StudentFavoritesShelf carrega sob demanda só em largura até 760 px. Não montar no desktop.
Prateleira com capas compactas; preview aberto tem largura própria, não o mini preview
do trio desktop. O + seleciona favoritos e nunca cria folhas. Notes/pastas usam arte existente.

Miniaturas do Espaço: readOnly bloqueia personalização, enquanto compactPreview
permite navegar à capa sem montar o inventário. Outros previews continuam sem capa.
Livro com proporção 1.4, max-width 210px e altura automática. Não deformar páginas.
Foco e miniatura compartilham focus-art.tsx e focusFlowerState; ilha usa AnimatedPlace
com fallback otimizado. Só o cartão Hoje abaixo é clicável, não o indicador numérico.
Três previews na mesma linha no mobile, sem textos visíveis e com nomes acessíveis.
Notificações: centralizar contêiner interno, não o main que herda o deslocamento do rail.

XP de salas: recibos canônicos em profile.xpLedger (helena.profile.v1); cache local não
é fonte exclusiva. Mesclar por recibo, nunca somar totais de snapshots nem reduzir o piso.
Não adicionar chave de sync sem allowlist. Curva de nível: 100 + 50 por nível concluído.
Resume notebook/focus fica em profile.studentResume, vencendo timestamp mais recente.
Versão global: número em app-version.json, gerado com system-updates.json; não usar
package.json para rótulo público nem manter versão manual em cada componente.
Sino é rota /notificacoes, Atividades por padrão. Publicar módulos oficiais e agregados
diários estáveis, não respostas individuais; atualização preserva curtidas e leitura.

Matemática: contar somente práticas math/mathematics válidas, nunca futuras. Chama
azul some em 24 h sem prática. Flor: somente Cronômetro positivo salvo cuida da rosa;
conta sem histórico começa murcha. Não congelar Date.now na montagem desses widgets.
Privacidade social: activitySharing ausente significa ativo; false explícito impede publicação.
O carrossel de Oliver substitui o cabeçalho antigo e abre diretamente Matemática.

Configurações: link Termos de uso em Privacidade e dados aponta para TERMS_OF_USE_PATH,
não para o rascunho. Manter o caminho centralizado e preservar a navegação ao abrir.

Saída: SignOutButton sempre permite tentar; useCloudSync valida envio antes do Auth signOut.
Somente descarte explícito pode limpar pendências não confirmadas. Nunca desligar sync
antes de Auth confirmar a saída. Requests com prazo e erro recuperável.

Haptics global inicializado uma vez em main.tsx, não duplicar handlers em telas. Usar
areHapticsEnabled e preferência local haptics de acessibilidade. Sem vibração em digitação.

Conquistas: study-activity-summary lê apenas registros salvos no servidor; cliente não
manda texto de post nem pontuação. ActivityPrivacy confirma consentimento servidor.
SocialActivityPublisher agrega mudanças após upload; profile-social-handler faz CAS,
limites, curtidas e revogação. Não expor UIDs/hashes ou conteúdo privado no feed.
Avisos usam stream existente e socialNoticeId distingue follow, atividade e curtida.

Pronomes: profilePronounsLabel traduz apenas os três valores predefinidos. Nunca aplicar
uiText ao campo livre nem regravar helena.profile.v1 ao mudar idioma. Settings haptics usa
eventos confiáveis de interação, com captura de clique para ações e de change para escolhas,
evitando duplicar a vibração do checkbox. Cabeçalho tem marcador de tratamento próprio.

Preview Helena: o HTML independente também precisa aguardar initializeLanguage antes de
importar a interface. Não comparar títulos traduzidos para identificar a aba Agenda.
Fixtures de retomada de Foco devem ser instaladas por addInitScript no próximo documento,
não adulteradas antes de reload enquanto o documento atual ainda pode salvá-las.

2026-10-18, idiomas: runtime em src/i18n, catálogos estáveis em public/locales.
uiText para interface confiável, nunca dados pessoais ou texto livre. useLanguage atualiza
componentes sem remontagem; localizeLabels evita congelamento no escopo de módulo.
Não traduzir IDs, valores canônicos do onboarding ou respostas. Datas manuais variam entre
dia/mês e mês/dia, armazenamento ISO permanece igual. Manutenção e testes em I18N.md.

2026-10-18, futura ponte de atendimento: contrato server-only em support-integration.ts,
desativado e sem runtime Discord. Plano e modelo de ameaça em SUPPORT_DISCORD_PLAN.md. Decisão de 25/10/2026: bot por requisição (REST para enviar, interações assinadas para receber), sem processo ligado; ver a seção da decisão no mesmo arquivo.
Não ligar um envio externo direto depois do salvamento: implementação futura exige outbox
atômica, revalidação de exclusão e autorização própria dos IDs de atendentes do Discord.

2026-10-17, nomes em conexões móveis: Person coloca Segue você dentro da coluna de identidade, abaixo do @. Min-width zero na coluna, avatar/ação sem encolher e nomes/@ em linha única com ellipsis e title completo. Evita a quebra letra por letra provocada pela relação na terceira coluna do botão.

2026-10-17, CI de notificações: hideBell em SystemUpdates omite details/painel do DOM, não o componente inteiro. Mantém feed, toast e SocialVisitListener ativos no Perfil, preservando contrato dos E2E notification-panel e profile-privacy-header sem alterar suas asserções.

2026-10-17, latência de contagens do Perfil: useSocialFeed compartilha promessa e último resultado em memória por UID confirmado entre sino e Perfil, sem nova chave de armazenamento. Perfil deixa de serializar essa consulta após useProfileHandle. Eventos sociais invalidam cache uma vez por evento, enfileiram atualização quando necessário e rejeitam resultado anterior à invalidação. Falha conserva números já confirmados; logout/troca de UID limpam o cache. Sem resposta inicial, contagem fica ausente, não é zero inventado nem reticências. ProfileStreaks apresenta zero imediatamente quando não há sequência no workspace carregado.

2026-10-17, refinamento do Perfil: profileLevel passa a usar XP do ledger de RoomRewardNotice, não pontos das ilhas. Custo por nível 500 + 250 por nível já concluído, sem alterar recibos ou total. Evento ROOM_XP_CHANGED atualiza a barra. Ledger existente continua sem sincronização remota, não prometer continuidade entre aparelhos. NotebookSpread tem readOnly para prévia do Perfil; Cadernos aceita folha apenas se pertencer ao caderno no próprio workspace. SystemUpdates mantém feed sem sino no Perfil e revela aviso temporário somente para novos eventos recebidos, nunca histórico inicial. Botão QR abre SocialDirectory com initialSharing.

2026-10-17, rótulos de @pranksterbrain: ProfileLabels reutiliza as placas CREKS e BETA TESTER a partir do identificador confirmado, sem DEV, GALAXIA ou privilégios extras. Teste parametrizado junto a @eito cobre ficha e barra compacta, sem aceitar cache divergente.

2026-10-17, integração de XP no perfil compacto: gap móvel de profile-cover__details é 6 px para conservar a ficha abaixo de 520 px com bio/rede no teste profile-covers, sem diminuir avatar ou alvos de toque.

2026-10-17, rótulos públicos: ProfileLabels mostra GALAXIA e BETA TESTER para o identificador confirmado dreyxnn, incluindo ficha, barra recolhida e perfil visitado. Não concede CREKS, DEV ou permissões. Cache de nome de usuário não autoriza rótulos. Regressão em profile-showcase.test.tsx cobre cache divergente e a grafia distinta dreyxn.

2026-10-16, revisão móvel: ProfileShowcase separa profile-toolbar sticky de profile-chrome; no celular a ficha usa fluxo natural e avatar 112 px, enquanto desktop mantém o recolhimento. ProfileCoverArt carrega cinco SVGs estáticos de public/profile-covers, sem imagens remotas ou arte dentro do JavaScript. Fonte vetorial em scripts/profile-cover-art.tsx, regeneração por node scripts/build-profile-covers.mjs. ProfileCoverDialog grava apenas cover permitido em helena.profile.v1 via writeSyncedStorage, mesclando com readStoredProfile no instante de salvar. Tipos/fallback em domain/profile-covers. Seguidores/Seguindo voltam como indicadores de zero inicial a pedido do proprietário, substituindo a ocultação da etapa anterior. Ícone settings é compartilhado no PaperEditorIcon com os cadernos.

2026-10-16, trajetória real: ProfileOverview combina focusSessions, practiceActivities e quizAttempts, ordena por instante e limita a cinco no conjunto, sem mutar workspace. Chaves incluem a origem para evitar colisões. Sem grafo social, ProfileShowcase não mostra Seguidores/Seguindo; mantém streaks reais. Esta decisão substitui os zeros de protótipo descritos abaixo.

2026-10-15, ficha do Perfil: tema só em Aparência e acessibilidade; PageHeader mantém useTheme ativo sem botão visual, no mesmo ponto de aplicação anterior. ProfileEditor usa diálogo nativo e helena.profile.v1 existente. name é Apelido; username minúsculo não é identificação pública única; bio/pronouns/socialLinks são opcionais. Validar links em domain/profile-identity, sem fetch/credenciais. Preservar extras ao trocar avatar e mesclar a foto atual ao salvar rascunho. Não migrar nem limpar perfis antigos na leitura. Seguidores/Seguindo são apenas indicadores visuais sem contagem: não existe backend social. E2E profile-editor cobre cancelar, erro, foco, pronomes personalizados e redes nos dois temas; theme-setup prepara temas de cenários não relacionados sem depender do botão removido.

2026-10-15, protótipo visual do Perfil: ProfileShowcase mantém uma identidade/avatar que se recolhe em barra sticky por variável CSS atualizada via requestAnimationFrame. Usar useStoredProfile e respeitar Guest, sem nova persistência. ProfileOverview reutiliza ProfileProgress e cinco focusSessions recentes; nunca inventar rede social ou duplicar IDs do progresso ao abrir configurações. Capa compartilhada profile-people.webp documentada em PROFILE_COVER_ART.md: humanos pequenos facetados, sem boca, com bigodes dos rapazes. Não incluir fotos pessoais de referência no repo. Respeitar reduceMotion do app e do dispositivo. E2E profile-showcase.spec.ts cobre scroll reversível, temas e controles PC/celular.

2026-10-15, ajuste visual: Configurações é ação somente de ícone no cabeçalho do Perfil, via PageHeader.leadingAction, à esquerda do tema e com placa creme. HelenaMascot usa exclusivamente arte do mesmo Rive: star-rive.png/helena-rive.png exportados por scripts/export-helena-poses.mjs. Imagem e canvas compartilham geometria; runtime sem atraso inicial e ciclo começa em ready, não antes da carga. Falha e movimento reduzido conservam o quadro original. Não substituir esses quadros por favicon/PNG de outro modelo.

2026-10-15: Perfil abre a central pelo botão Configurações (PaperEditorIcon.settings); manter a seção atual ao recolher. Avatares só em Conta, não no cabeçalho. PageHeader.showUpdates é true somente em TodayView. PrivacyNotice aparece após entrada no app, guarda leitura versionada em helena.privacyNotice.v1 (local, limpa com dados pessoais) e pode ser consultado em Privacidade e dados. Não é consentimento para IA/voz/integrações. HelenaMascot preserva o Rive 2D original e seus ciclos. Somente fallback: favicon-star.svg e helena-2d.png, sem as imagens antigas 3D.

2026-10-14, central do Perfil: profile-view organiza sete seções em navegação local, com estilos uniformes em profile-view.css. Profile-preferences reutiliza os estados existentes de identidade, tema, cadernos e conta; NotebookPreferenceFields é compartilhado com o editor. useTheme observa eventos locais, remotos e de outra aba para manter os atalhos coerentes. ACCESSIBILITY_KEY mantém leitura dos booleanos antigos e acrescenta soundEffects (padrão true); a preferência é deste dispositivo e não silencia conteúdo falado. Perfil exporta somente dados carregados e chaves sincronizáveis, sem tokens. Hábitos não tem mais tela, catálogo, métrica ou ações; o campo habits permanece somente como leitura legada do workspace, para compatibilidade/rollback. /habitos resolve para profile. Não apagar registros nem inventar conversão automática em agenda. Cursores paper-text/paper-grab são SVGs nativos de 32 px, usados somente por mouse, preservando ferramentas e cores forçadas.

2026-10-14, Poeira cósmica: math-place-rewards mantém o formato v1 e o sorteio anterior; novo unlockAt nasce em Date.now()+10000. unlockMathChest usa o menor prazo, permitindo preparar legados sem reiniciar contagem. MathPlaceTreasure prepara pendências antigas e apresenta um único CosmicDustArt; kind/arcana continuam como compatibilidade de conteúdo. OliverCardBooster revela a raridade em quatro toques sem reroll, passa diretamente à OliverCardInspection compacta e fecha com animação idempotente. X/Escape não abrem coleção nem disparam voo de armazenamento. Oliver-rarity define identidade visual fixa das cartas e cores semânticas; chances continuam transparentes. Cosmic-dust.css concentra efeitos e movimento reduzido. MathIslandJourney interpola a porcentagem visível e seus recortes por 750 ms, sem gravar valores intermediários. Rollback preserva v1, conteúdo e prazos de 10 s; não apagar pendências nem renomear a chave. Testes: arcane-chests.spec.ts para legado/fechamento/arraste e cosmic-dust.spec.ts para cores, temas e movimento reduzido.

2026-10-14, notação legível: formatMathNotation pertence apenas à apresentação de MathArcade, inclusive aria-label. Não normalizar o banco compartilhado para não alterar contratos publicados ou identidades. Inteiros usam sobrescrito; expoentes não representáveis mantêm delimitadores; derivada avaliada em ponto recebe descrição explícita, distinta de valor da função. Texto ambíguo não é adivinhado. Regressões: math-notation.test.ts e final de Cálculo I em math-finals.spec.ts. Testes de Agenda devem delimitar a região quando há dois botões legítimos com o mesmo nome e aguardar geometria pós-animação; instalar relógio antes das animações, mas pausar só depois de carregar a página.

2026-10-14, matemática v5: math-mastery-progress.ts possui confirmed, final parcial de cinco respostas, finalSeen, cooldown e recuperação com resolução persistida; math-mastery-engine.ts seleciona variantes diferentes por família de erro e exige 4/5 na final. Treino v4 não perde crédito; conquistas v3/v4 são reconhecidas. math-game-learning.ts escreve somente helena.mathGame.v5 e une os legados sem modificá-los. Finais usam índices 48..71 de challengeQuestion e sementes 289..432, sem alterar treino 0..47. API version=5 compartilha motor local e mantém contratos anteriores. Sem LLM ou HTTP por resposta. Regra stateV2 publicada com guarda de presença v5, conferida contra candidato: aba antiga que omite a chave precisa recarregar. Rollback conserva chave/leitor/escritor v5. Testes novos: math-mastery.test.ts e math-finals.spec.ts, com seis lugares, finais parciais, offline, teclado, temas, celular e recuperação. Reserva de variantes não equivale a banco pedagógico validado; revisão humana continua pendente.

2026-10-13, alternativas e consistência: math-choice-errors.ts possui candidatos por cada um dos 144 formatos originais; math-challenge-bank.ts aplica limites de grandeza, filtra colisões e publica revision 3 sem mudar IDs/gabaritos. Formatos extras mantêm candidatos próprios. nextChallenge intercala retomadas de acertos a cada oito tentativas, respeita quatro IDs recentes e usa quantidade vista para rotacionar inéditas, sem crédito duplicado. Novas etapas mistas precisam de 20 IDs, oito formatos e quatro variantes difíceis; conquistas existentes e crédito v3 são preservados. challengeCompletion é dono dessa regra, mergeChallengeProgress deve unir os bits mastered para preservar desbloqueios antigos. Sem nova chave/campo nem dependência. MathArcade usa mínimo entre reserva e prazo individual no relógio principal, mas só expira uma questão quando o prazo individual vence. Testes: math-choice-errors.test.ts e math-arcade.test.tsx, mais os fluxos e2e existentes. Não confundir dificuldade editorial, 100% do minigame ou alternativas autorais com validação pedagógica/certificação.

2026-10-13, minigames v4: math-challenge-bank.ts conserva as 864 entradas originais por bankQuestion e acrescenta 864 variantes autorais, em quatro formatos novos por etapa. São 48 entradas/oito formatos por etapa, não 1728 modelos independentes. ID extra separado, revision 2 nas alternativas; v3 continua congelado para API/abas antigas. math-challenge-engine.ts alterna formatos e dificuldades, usa 4 IDs recentes e fila de erros com atraso de 4 outras respostas, sem HTTP por resposta. Nota review é metadado editorial de auditoria, não aula mostrada no jogo. math-challenge-progress.ts é dono das máscaras extras, validação, merge e percentuais. math-game-learning.ts passa a ler v4 unido com v3 e a escrever só v4. Não trocar nomes/semânticas de slots publicados. API v4 e SYNCED_STORAGE_KEYS têm chave nova, com regras Firebase existentes. A placa da porcentagem usa seis recortes roxos por etapa, sem texto de falta nem loading amarelo. Manter testes math-quality.spec.ts e math-challenge-quality.test.ts junto dos fluxos anteriores. Revisão pedagógica humana e calibração continuam pendentes.

2026-10-13, minigames e progressão v3: MathArcade usa requestMathGame/assessGame/gameQuestion, com banco fechado em math-game-bank.ts. Quatro formatos por etapa, seis variantes fixas por formato, 24 entradas por etapa, seis etapas por lugar. Vinte IDs acertados por etapa completam o lugar em 120 acertos distintos e liberam o próximo. Erros/repetições não apagam/inflam conclusão. math-game-progress.ts é dono das invariantes, validação, porcentagem, bloqueio e merge. Máscaras solved/seen pertencem a helena.mathGame.v3, sincronizada automaticamente; sync-conflict usa união por identidade. Histórico v1/v2 preservado, sem equivaler seis acertos antigos à regra nova. API action=math&version=3 compartilha o motor offline, sem HTTP por resposta; v1/v2 continuam compatíveis. A placa acima do avatar mostra concluído/falta. Manter futuras aulas fora das ilhas. Primeiro banco inclui 861 variantes autorais e três adaptações de Thompson com procedência; ainda sem revisão pedagógica humana nem dificuldade calibrada. Não alterar IDs/semântica de entradas publicadas sem versionar máscaras e contrato. Ver docs/MATH_BANK_IMPLEMENTATION_PLAN.md.

2026-10-13, revisão do rail: proprietário rejeitou a expansão automática. Sidebar voltou ao único estado de abertura manual; navigation-refinements mostra dicas pequenas de papel nos rótulos existentes por hover/focus-visible, mantendo 84 px. Validar claro/escuro, Perfil, item ativo, teclado e abertura manual no teste agenda-task-navigation. Não reintroduzir sidebar--preview ou reposicionar o conteúdo ao inspecionar ícones.

2026-10-13, tarefas e navegação: StudyTask.color é opcional e validado como hex de seis dígitos, persistido e sincronizado no mesmo workspace dos eventos. AgendaColorPalette aceita rótulo para reutilização em tarefas. AgendaCalendarViews dimensiona faixa compartilhada para até três itens sem cortar bases de papel e ajusta o eixo horário. Sidebar reutiliza o menu expandido para alargar temporariamente a barra de 84 para 260 px por hover sobre ícone ou foco, sem etiqueta solta, deslocamento do conteúdo ou mudança na navegação móvel. Regressões: task-color.test.ts e agenda-task-navigation.spec.ts em desktop/mobile.

Matemática usa action=math&version=2 para consumidores das conquistas. version=1 mantém contrato e avanço legados. O catálogo geral continua v1. Respostas mais novas de abas v1 são reconhecidas na leitura, preservando conquistas v2 e reiniciando só a sequência parcial incompatível.

2026-10-13, Matemática: requestMath calcula imediatamente com o mesmo mathChallenge/assessMath da API, sem HTTP durante a partida. Domínio do desafio exige seis acertos seguidos por tema; mastered é máscara de seis bits, celebra uma vez e preserva conquistas ao recuar. Todos os temas completos encerram a rodada e sugerem o próximo lugar. MathArcade pausa a contagem no cartão de conquista e reutiliza papel, partículas e createMathSound. v2 amplia progresso e sincroniza pela conta; v1 é espelho compatível, fallback de leitura e não recebe os campos novos. Merge conserva máscaras e melhor pontuação; não somar contadores de respostas replicadas. Na Agenda, metadados úteis ficam visíveis sem summary Detalhes.

2026-10-12, teste de mover tarefa para hoje: não comparar data da conta com new Date() do runner UTC. Fixar relógio e fuso da conta no fixture e exigir datas literais antes/depois de meia-noite brasileira. Produto permanece inalterado.

2026-10-12, busca da Agenda: botão/Enter ativam Lista de resultados sem limite do mês aberto. agendaSearchDate escolhe uma ocorrência válida por série, sem materializar rotinas infinitas; filtros compartilham normalização de acentos/caixa/espaços. Limpar volta aos próximos 30 dias. loadPaperExportMascot carrega e reutiliza /olena-favicon.png original no selo, sem redesenhar Helena; erros permitem tentar novamente.

2026-10-12, exportação autoral: paper-export-art produz moldura de cópia, selo Helena/estrela e marca d'água; não usar no autosave. agenda-event-png gera cartão local e AgendaEventShare prepara prévia antes do clique nativo de compartilhar, com download alternativo. PNG restrito à Lista, sem e-mails/anexos/histórico; .ics da barra preservado. Paleta fixa mantém valores antigos sem migração. Grade mostra ghost do ponteiro, Escape cancela e alça de duração permanece dentro do bloco. Remoções de avisos e dicas não alteram contexto de Foco, sincronização ou acessibilidade da Helena.

2026-10-12, Agenda compacta: AgendaFilters reúne os dois filtros em popover. Grade salva movimento/redimensionamento ao soltar; rotinas destacam só a ocorrência via changeSeries, sem mover histórico. Alt/setas ajusta horário e Shift/Alt/setas muda dia. Cor opcional hexadecimal integra StudyEvent, validador local e merge por campo; marcadores coloridos mantêm texto neutro legível. Permissão de notificações aparece em aviso temporário de 6 segundos com sino, barra e cooldown, em vez de texto permanente. Desktop agrupa painel do dia abaixo de Meu estudo; mobile mantém ordem calendário/dia/estudo.

2026-10-12, prova de navegação responsiva: aguardar aria-current="page" antes de medir o ícone ativo após troca para Agenda. O carregamento sob demanda pode manter temporariamente a página anterior; não comparar a posição de ícones em estados diferentes nem remover a animação para esconder a corrida do teste.

2026-10-12, detalhes da Agenda: marcador de estado confirmado descarta stream/GET anterior a PUT recente, evitando remoção falsa de eventos; PUTs do mesmo cliente são serializados. Fuso brasileiro automático sincroniza por helena.agendaTimeZone.v1, não usa geolocalização nem cadastro inexistente de cidade. AgendaDurationClock/agenda-duration controlam ponteiros, teclado, virada de hora e limites. AgendaMetadataField expande campos com resumo. RoomStepSlider recebe formatValue e ID único fora dos controles da sala, reaproveitando arraste para lembretes. AgendaAttachmentPreview mostra imagens reais em todas as visualizações; drop/seleção compartilham validação existente. Toolbar mantém placas creme, textos e os ícones cloudUpload/download da escrita.

2026-10-18, arte do Oliver animada em Rive: OliverHeroArt (usado por MathPracticeHero) toca public/oliver-math-islands/oliver.riv sobre a imagem estática, que segue como elemento acessível e primeiro quadro. O arquivo é gerado por scripts/oliver-rive (slice.cjs fatia a arte em 25 camadas, generate.cjs monta o binário, saída determinística, README com o rig e a verificação). Máquina "Oliver": camadas Base (ambiente de 12 s), Reacao (clique 1 a 3: pulo, aceno, ânimo) e Olhar (olharX de -1 a 1). Reaproveita o runtime do Rive de src/data/rive-runtime.ts; movimento reduzido não baixa nada. Comandos: node scripts/oliver-rive/slice.cjs (se a arte mudar) e node scripts/oliver-rive/generate.cjs. Teto do arquivo em performance:check: 512 KiB.

2026-10-13, mascote do assistente em Rive: HelenaMascot desenha a Helena num canvas com o
runtime oficial do Rive (@rive-app/canvas 2.43.0, MIT), vendorizado em public/helena-assistant
(rive.js, rive.wasm) e carregado sob demanda por src/data/rive-runtime.ts, fora do bundle. O
arquivo public/helena-assistant/helena.riv é gerado por scripts/helena-rive (slice.cjs fatia o
favicon, generate.cjs monta o binário, saída determinística). Máquina "Helena": entradas aberta,
arrastando, lado, atenta, olharX e clique. O componente passa só estado visual (aberta, arrasto e
inclinação, ponteiro por perto); nada da conversa ou da conta. Recolhida, alterna estrela por
2,8 s e Helena por 13 s, segurando a Helena com o ponteiro por perto; ao recolher a conversa volta
a ser estrela na hora. Interação em outras telas pausa o desenho por 1,5 s; modal aberto e aba
oculta também pausam. Movimento reduzido não baixa nada e mostra as imagens estáticas. O span
expõe data-ready, data-form, data-state e data-behavior para os testes. O three.js e o modelo
3D foram removidos. Orçamento próprio em npm run performance:check.

2026-10-12, publicação Firebase: validação de users/$uid/stateV2 aplicada e relida no projeto appstudyoli, instância appstudyoli-default-rtdb. Apenas o novo filho foi acrescentado às regras obtidas do servidor; todos os demais nós e permissões foram preservados. Não publicar o arquivo completo do repositório sem comparar com as regras atuais, pois contém validações legadas que não estão em produção. Cliente novo ainda precisa ser implantado.

2026-10-12, transporte da conta: Realtime Database rejeita pontos nos nomes de filhos. cloud-state-codec converte só nomes sincronizados para base64url k_, sem mudar valores/chaves locais. Cliente escreve em users/{uid}/stateV2 (version 2), lê state como fallback de migração e não o altera. Isso impede clientes antigos de receber um formato desconhecido e apagar o cache. Publicar regras expandidas antes do cliente, atualizar abas e manter codec v2 em rollback. Detalhes em ACCOUNT_SYNC_SETUP.md.

2026-10-12, Foco e Agenda pela conta: histórico concluído de Foco é aditivo por ID, dias Pomodoro são unidos e a primeira carga preserva registros pendentes antes do reload. useWorkspace atualiza IndexedDB ao receber dados e impede hidratação tardia após edição/conta. olena.focus-session.v1 passa a sincronizar snapshots válidos mais recentes; deviceId opcional pausa recuperação em outro aparelho até ação explícita. Snapshot vazio inicial não apaga sessão da conta; compartilhamento por controles/intervalos de 30 segundos. Conexão recuperada repete GET inicial. AgendaToolbarIcon aplica símbolos sem texto em papel creme; data muda no seletor existente. Regra de conta e limites em AGENTS.md e docs/AGENDA.md.

2026-10-12, agenda interna ampliada: agenda-calendar concentra recorrência, fuso, projeção e escopos; agenda-ics valida intercâmbio sem duplicar UID; agenda-grid-layout distribui conflitos na grade. Planner confirma movimento antes de dispatch event/series-changed. AgendaReminders é carregado sob demanda, guarda fila local por conta e não oferece push fechado. Eventos/tarefas usam merge por campo com reconciliação existente. Metadados opcionais mantêm workspace v7; clientes antigos precisam atualizar para editar recursos avançados. Google bidirecional e colaboração remota ficam para etapa posterior. Fluxo e limites em docs/AGENDA.md.

2026-10-12, cursor autoral: paper-cursor.css usa SVGs locais de seta e mão facetadas com hotspots explícitos e fallback nativo. Somente mouse fino com hover e fora de forced-colors; sem JavaScript. Texto e ferramentas mantêm cursores semânticos, mobile não muda. Sem alterações de persistência ou sincronização.

2026-10-11, layout responsivo da Agenda: overview em duas colunas a partir de 1200px; calendário e painel do dia agrupados à esquerda, Meu estudo à direita. No celular, sete indicadores de Foco e três ações permanecem em uma linha compacta. Textos auxiliares solicitados e widgets Google/Listas removidos somente da tela, preservando armazenamento e sincronização.

2026-10-11, Agenda compacta: removido o widget Uma semana possível. Painel do dia passa a compartilhar largura máxima/centralização de 860px com calendário e Meu estudo. Cabeçalho da data é texto comum e mantém foco programático sem efeito amarelo; controles continuam com foco visível. Demais números do calendário preservados. paper-controls.css bloqueia seleção de controles/ícones, preservando texto comum e campos editáveis. Sem alteração de armazenamento, sincronização ou dados.

2026-10-11, último acabamento antes do merge da Agenda: AgendaActionIcon inclui edit com asset SVG de lápis de papel; tarefas e compromissos mostram só o ícone, mantendo aria-label/title e o editor existente. Editar e check ficam em grid centralizado de 44px, com cantos e padding uniformes. Sem dependências ou mudanças de estado.

2026-10-11, correção dos dados da Agenda: agendaDashboard não trata subjectId padrão do Foco como seleção de matéria; pizza por dia. Estante distingue cadernos, pastas e Notes, mostra títulos e conta cada notebook uma vez, sem duplicar a página da Note. AgendaIslandProgress recebe seleção controlada, limita cursos às atividades positivas do período e filtra os gráficos ao navegar. overdueTasks exige prazo válido vencido e tarefa não concluída. Widget duplicado de matérias/metas removido sem apagar dados; semana mostra sete dias clicáveis com pendências reais. Ano sem PaperDigits, menus com contraste explícito no hover/foco. Não altera persistência ou merge.

2026-10-11, formulário original da Agenda: botão Adicionar do topo removido, ações nos dias. AgendaActionIcon serve SVGs próprios (study/appointment/once/weekly) somente na rota. PaperChoice, PaperDateField e PaperTimeField substituem menus/pickers nativos por popovers de papel; máscaras numéricas e validação preservam datas/horários. Matérias derivam de PRACTICE_ISLANDS, reaproveitam IDs e adicionam IDs estáveis subject-island-<id> somente no salvar; reducer ignora ID já existente, merge continua por ID. Legacy personalizado permanece na edição. X coloridos sem placa globalmente em paper-controls.css; PaperEditorIcon grafite/creme é exceção documentada em AGENTS.md. Check existente amarelo/grafite com encaixe, seleção de dias, barras, rosca e popovers animados com movimento reduzido. Nenhuma migração destrutiva ou dependência nova.

2026-10-11, Agenda e atualização beta: Adicionar/dia abrem folha contextual com ações para tarefa, estudo ou compromisso. Formulário reutiliza workspace/reducer/merge por ID; data, horário e marcação do calendário sobrevivem à recarga. Feriados nacionais usam brazilian-holidays.ts (Computus e datas fixas); não inclui feriados locais nem pontos facultativos. Ilhas com arte centralizada de 80px, sem texto de sequência ou instrução visual; categorias vazias explicam a falta de registros. SystemUpdates é lazy no cabeçalho antes da aparência. Feed próprio gerado no build Vercel a partir de PRs mescladas na main até aquela revisão, versões beta.<PR>. Leitura usa chave sincronizada helena.systemUpdates.read.v1, união de IDs no login/merge, atualização por eventos e limpeza por conta. Ver docs/SYSTEM_UPDATES.md para limites e fallback. Sem dados do aluno no GitHub, serviço pago ou dependência nova.

2026-10-11, Agenda: Praticar usa somente practiceActivities do dia/intervalo selecionado. Sem respostas positivas, oculta gráficos, prévias e indicadores. Progresso legado sem data continua salvo em Matemática, nunca atribuído ao calendário. Um par de gráficos por período/ilha, sem recordes acumulados duplicados. Prévia compacta com arte de até 110px e respostas/acertos filtrados, seis ilhas, setas roxas, teclado e arraste. Sequência matemática usa acertos datados por rodada. Semanas de flores/tomates continuam visíveis sem minutos, conforme exceção solicitada. Inspeção em itálico; sem botões Abrir. Bingo presencial usa papel creme e texto grafite em ambos os temas. Sem mudanças no esquema ou treinamento.

2026-10-10, professor Helena: api/helena.ts monta handler autenticado e limites
Firebase compartilhados. Chat real exige consentimento por sessão, envia nome
da tela e histórico curto, sem gravação ou treinamento de conversas. Preview
continua local. CloudflareTeacher usa credenciais privadas e timeout; a Olena
avaliada pode assumir capacidades via createProgressiveProvider sem chamada
externa no sucesso. Scripts olena-learning.mjs e train-olena.py separam rascunho,
revisão por hash, exportação e treinamento LoRA explícito. Não existe modelo
treinado ou job automático nesta entrega. Configuração, ameaças, avaliação e
rollback em docs/OLENA_LEARNING.md. Testes do pipeline: node --test
scripts/olena-learning.test.mjs.

2026-10-10, integração Helena: AppContent monta HelenaChat por lazy import fora
do Suspense das abas. Estado sobrevive à navegação. Arquivos compartilhados agora
são helena-chat.tsx/css/test.tsx; preview reutiliza o componente com preview=true.
Não aparece no onboarding/projetor e fica oculto sob diálogos modais. Breakpoint
de 900px evita conflito com a barra móvel. Respostas ainda são demonstrativas,
sem API ou armazenamento. Prova no app real: e2e/helena-app.spec.ts.

2026-10-10, preview local Helena: preview-helena-chat.html demonstra chat com
estrela original RoomPointsIcon, sem IA/API, sincronização ou persistência.
HelenaChatPreview captura mouse/toque, limita a posição e encaixa na borda;
limiar de 6px separa clique de arrasto. Estados de movimento controlam flutuação,
inclinação, abertura, fechamento, arrasto e pouso. Fechamento aguarda 220ms,
exceto com movimento reduzido. Testes focados cobrem conversa, toque, teclado,
fechamento e arrasto/encaixe em desktop e viewport móvel. Não integrado ao app.
Prova do preview: npx playwright test --config playwright.helena.config.ts.
Servidor Vite separado do smoke de produção, sem adicionar a demo ao bundle.

2026-10-10, tempo das questões: MATH_COURSES define initialQuestionSeconds por etapa
(14, 16, 18, 20, 22 e 24 s do fundamental ao cálculo III). mathQuestion soma 3 s
por tópico e mantém a aceleração existente. mathResponse valida budget e drain
contra a questão regenerada, evitando uma fórmula fixa divergente. Reserva total
da partida permanece em 60 s, sem alteração de recompensas ou progresso.

2026-10-10, contador dos lugares: MathIslandJourney conserva o último número exibido
entre montagens de MathPlaceTreasure. A interpolação de 900 ms parte desse número
para o saldo do lugar selecionado, incluindo descida até zero. Trocas rápidas
retomam do valor intermediário; movimento reduzido aplica o alvo sem interpolar.
Somente exibição, sem modificar pontos/baús salvos ou manter booster de outro lugar.

2026-10-10, feedback matemático: MathArcade mantém acertos por 650 ms e erros/timeout
por 1300 ms após a API confirmar, sem descontar latência. Som e pontuação usam o
mesmo resultado confirmado; não há loading por resposta. Reserva pausa durante a
requisição e feedback, duplicatas são bloqueadas e falha pode ser reenviada sem
premiar antes da confirmação. Provas: math-arcade.test.tsx e math-answer-feedback.spec.ts.

2026-10-10, encaixe compacto: removida a altura mínima rolável de math-journey-content.
Uma viewport fixa; posições da ilha, baús e legenda derivam de math-scene-size.
Margens e slots menores reservam a ação sem scroll. Prova: math-journey-fit.spec.ts.

2026-10-10, correção: MathIslandJourney preserva a escala original dos lugares,
com math-journey-content rolável em telas baixas. OliverCard usa draggable=false
nas artes e bloqueia dragstart; CSS impede seleção e callout apenas nas cartas.
Booster e inspeção previnem o comportamento nativo no início do gesto. Provas:
e2e/card-integrity.spec.ts (todas as onze cartas) e escala em arcane-chests.

2026-10-10: MathChestArt desenha comum e arcano no padrão de papel. MathChest mantém
cards comuns e acrescenta kind/arcana à chave v1; chestCards unifica apresentação
e coleção, mergeMathRewards conserva identidade e acusa diferenças. Arcano 5%
por rodada elegível, uma A Estrela, mesmos três slots e minuto. CHEST_REWARDS.md
documenta política, compatibilidade e extensão. Booster oferece inspeção imediata;
tarot tem película óptica e arte sem recorte. Feedback do minigame, corrigido após
regressão por latência, dura 650/1300 ms após confirmação, sem loader por resposta.
API continua obrigatória.

2026-10-10, documentação e ambiente: README, ARCHITECTURE, PRODUCT_MIND_MAP, IMPLEMENTATION_ROADMAP e
ROOM_SETUP foram atualizados para o estado real (Praticar, Matemática, cartas do Oliver, Modo Sala
com remoção e fechamento de entrada, Olena API, funções de `api/`, orçamentos de bundle atuais). O
catálogo `src/product/module-catalog.ts` ganhou `handwriting` e `room` como disponíveis, e `ocr`
continua planejado só para digitalizações, pois o OCR local existe apenas na seleção de traços. O
arquivo `.env.example` foi removido do repositório por decisão do dono: a lista de variáveis agora
vive nos guias de configuração (`ROOM_SETUP.md`, `ACCOUNT_SYNC_SETUP.md`, `GOOGLE_CALENDAR_SETUP.md`)
e no painel da Vercel. O e2e do CI roda um projeto por job (desktop e mobile).

2026-10-10: PaperCardTitle reutiliza símbolos SVG do alfabeto monocromático com acentos. OliverArtworkId separa a vitrine do tarot XVII, A Estrela, dos dez OliverCardId comuns. OliverCardInspection atende ambos, sem alterar chances ou inventário. Arte WebP nova em public/oliver-cards; detalhes de geração em TAROT.md.

2026-10-10, revisão visual: baú comum madeira/cinza, prêmio tocável voa ao slot
no retorno do minigame. Espera salta, barra roxa e pronto avisa uma vez. Booster
permite arraste livre; Guardar anima todas as cartas e abre coleção com flip das
recebidas. OliverCardInspection gira frente/verso em 360 com CSS, mouse/toque e
setas. Ícones autorais compactos nos atributos; título acima da lore, raridade
na moldura. Sem nova dependência. Persistência e sync anteriores preservados.

2026-10-10, sincronização: mathPlaceRewards.v1 agora é uma chave de conta.
writeSyncedStorage agenda envio; math-rewards-sync une rounds por ID, baús e
revelações. Importa dados locais se nuvem antiga não tem a chave. Totais legados
e sorteios concorrentes ambíguos geram backup/conflito. Três slots visíveis,
extras concorrentes preservados em fila. Troca de conta limpa e fecha a partida.
Ver docs/MATH_REWARDS_SYNC.md para migração, reversão e limites de segurança.
Substitui descrições de persistência somente local abaixo.

2026-10-10, cartas do Oliver: MathPlaceTreasure agora mostra três espaços sob a
arte. Toque no baú destranca em 60s e abre um booster de uma ou duas cartas,
verso Olena, flip por toque/arraste, sons e contador restante. OliverCardCollection
mostra cópias, atributos ficcionais, lore e chances. Dez cenas independentes em
public/oliver-cards (WebP responsivo, prompts no README). drawOliverCards usa
crypto: 80% uma, 20% duas; pesos individuais somam 100%. Tudo comum.
math-place-rewards adiciona cards/revealed opcionais no schema local v1; sorteio
salvo antes de mostrar, retomada parcial sem rerrolagem e coleção derivada das
revelações. Baús abertos antigos preservados sem itens retroativos. Limite três
pendentes por lugar para novas recompensas, pontuação continua acumulando quando
cheio. Não confundir com economia de conta remota ou bônus no minigame.

Matemática agora guarda pontos por lugar e baús comuns locais em
helena.mathPlaceRewards.v1. Uma partida com 100+ pontos concede um baú; destrancar
aguarda 60 segundos por prazo persistido, então abrir anima a tampa. Não há itens
internos definidos nem recompensa remota. MathPlaceTreasure reaproveita ícone e
dígitos de pontos; SVG facetado próprio para o baú. XP zero não exibe aviso.
Reserva inicial cheia após 3-2-1, imagens 34% menores e prioridade responsiva,
setas de Praticar/Foco e arraste coexistem. Entrada: Explorar Matemática.

Matemática: lugares horizontais de uma única ilha, em math-islands/places/. Cada
cenário é reconstruído inteiro com elementos da arte original, sem cortes de um
panorama. O clique na arte de disciplina ou de lugar também abre a etapa.
entryOrigin mede a foto antes da troca de tela e preserva sua posição no início
do voo. Moldura com largura/altura iguais, sem avatar no feedback de resposta.
Olena recua um assunto após dois erros consecutivos. MathProgress.errors é
opcional para manter dados antigos; um acerto zera o contador, sem perder recordes.

Refinamento da Matemática: usar a foto do usuário, sem corpo ou Oliver. Ilhas
centrais clicáveis e troca por arraste, roda ou teclado, sem botões de setas.
Tempo esgotado custa coração e quatro segundos extras, com mensagem própria.
Reutilizar RoomRewardNotice para XP de prática local, uma unidade por cinco
pontos, recibo único da partida e aviso depois da contagem. Não chamar de XP
competitivo de servidor. math-sound mantém áudio exclusivo até sair, sem TTL.
O aviso de XP usa o X recortado do handwriting, não o caractere ×. Ícones estáticos
da Matemática são SVGs cacheáveis em public/math-islands, com o mesmo desenho.

2026-10-09, atualização: Matemática agora abre MathIslandJourney, carrossel vertical
de seis cursos com artes próprias, e depois MathArcade. Olena gera e avalia desafios
por POST action=math, sem IA externa. Acertos e rapidez promovem assuntos; retry
preserva domínio por curso em helena.mathLearning.v1, integrado ao synced-storage.
Pontuação pedagógica, não XP competitivo ou recompensa confiável de servidor.
As anotações do protótipo abaixo registram o estado anterior, já substituído.

2026-10-09: usuário suspendeu as trilhas. PracticeHub começa na ilha de Matemática
e bloqueia as outras cinco, mantendo seus dados. A entrada abre MathArcade, não
PracticeSubjectTrail nem o piloto Pixi. Protótipo de aritmética rápida com 60s,
três chances, combo e respostas via teclado/toque. Pontos não concedem XP nem
alteram progresso salvo. Trilhas e seus cenários são preservados para retomada.

Piloto PixiJS: preview-matematica-pixi.html monta MathPixiTrail com oito níveis.
math-pixi-renderer é importado sob demanda e desenha terreno contínuo. Canvas
decorativo e botões HTML compartilham coordenadas de math-pixi-pilot.ts. Sem ticker
ocioso, ResizeObserver redesenha, cleanup destrói app. Não aplicado em produção
até aprovação visual e expansão. Não confundir o piloto com minigame pronto.

BASIC_MATH_CHAPTERS define dez capítulos básicos com cinco objetivos específicos
por capítulo. BasicMathArtifact usa capítulo e passo para desenhar objetos temáticos
de papel; teste garante 50 variantes reais de SVG. O minigame de contas ainda não
está implementado. Evitar adicionar matemática avançada nesta primeira ilha.

Matemática básica tem 50 posições exploráveis em BASIC_MATH_LEVELS, sem exercícios
nem progresso inventado. MATH_SCENE_COUNT organiza trechos do cenário aprovado,
com sobreposição de bordas e câmera por scrollIntoView. Fundos de todas as trilhas
usam variantes -fast-desktop/-fast-mobile, WebP comprimido, originais preservados.
Lazy loading nos trechos fora da tela; prioridade alta apenas no cenário inicial.

api/olena.ts expõe handleOlena, somente GET de catálogo/ilhas/metodologias, versão 1.
src/domain/olena.ts deriva metadados de PRACTICE_ISLANDS, agora com IDs estáveis.
Registro de metodologias vazio até a etapa pedagógica. Nada de IA simulada ou voz:
textGeneration not_configured, voice not_supported. Sem dados privados ou escrita.
Consultar docs/OLENA_API.md antes de acrescentar execução, fornecedor ou atividades.

Praticar usa useStoredProfile, compartilhado com o cabeçalho, e PracticeUserPortrait.
A foto paira no carrossel. Entrada em Idiomas mede origem e destino após enquadrar
o nível atual e usa Web Animations; cópia decorativa temporária tem cleanup ao voltar
ou desmontar. isMotionReduced evita o voo. Apenas Idiomas tem trilha disponível.

Praticar: PracticeIslandCarousel exibe atual e vizinhas sem painel nem abas de matérias.
A ilha Picos dos Padrões (Matemática) é animada por AnimatedIsland, carregado sob demanda
(React.lazy): canvas por cima da arte, com análise por componentes de alfa em worker
(island-analysis.worker.ts, com fallback na thread principal) e lógica pura em
domain/island-motion.ts. A imagem parada continua no DOM como texto alternativo e
alternativa, e só fica transparente após o primeiro quadro. O avatar acompanha a ilha via
onShift. Movimento reduzido (preferência do app ou do sistema, useMotionReduced) mantém
a imagem parada, sem baixar a arte nem montar canvas.
Os seis lugares da ilha (Pátio, Oficina, Torre, Ponte, Porto, Mirante) usam o mesmo motor por
AnimatedPlace, carregado sob demanda por MathPlaceScene (prop animate, só na jornada e no
emblema de entrada; o fundo do jogo fica parado para não distrair). data/place-rigs.ts lista as
partes de cada arte (semente de cor, região, movimento); domain/place-rig.ts recorta cada parte
da própria arte, preenche o que a saída dela revela e calcula a pose. Trocar a arte pede revisar
as sementes. O avatar não se mexe nesses lugares (group falso). O Porto tem reflexo ondulante
na água.
Pointer Events compartilham mouse/toque, pan-y preserva rolagem vertical; teclado/setas
continuam disponíveis. FocusPaperArrow é compartilhado com Foco.
WebPs de ilhas têm 800/480 px em srcset; montar somente atual e vizinhas, sem
baixar todas as seis antecipadamente. Artes aprovadas e minigames preservados.

Sala: Voltar apenas usa browsingRoom, sem reset/leave nem trocar credenciais.
Retomar sala retorna ao mesmo estado transmitido, inclusive durante partida.
Confirmação de encerramento somente em Sair da sala para host ativo.
level é metadado de progresso Solo, enviado no join/host-player e limitado no
servidor; nunca usar para pontos/XP. Convidado inicia em nível 1.
RoomPresenceEffects observa mudanças de ids/online; snapshots iniciais e
batimentos sem alteração não animam. Timers terminam mesmo com novos snapshots.
Todos os starts usam ROOM_START_COUNTDOWN_MS. Bingo bloqueia advance antes
de questionStartedAt e limpa countdownStartedAt no primeiro sorteio.
Artes da sala usam referências quadradas na ponta direita, sempre visíveis.
Não reintroduzir opacity por hover nem fundos ilustrados no botão inteiro.
Bingo presencial usa grafite e base dourada, não preenchimento amarelo.

PRACTICE_ISLANDS define seis cenários com caminhos de assets fixos.
Idiomas preserva SoloLevels; as outras cinco ilhas têm navegação e temas,
sem exercícios novos nesta etapa. Programação mostra Python, JavaScript,
HTML e CSS. Atalhos e carrossel compartilham worldIndex em PracticeHub.
Artes e prompts estão documentados em PRACTICE_ISLAND_ART.md.
As três solo-world originais são referências diretas para as seis novas artes.
Não simplificar em SVG nem usar textura realista de papel. traveler em cada
ilha define a posição do sprite sobre o terreno, não repetir a mesma âncora.
Visuais aprovados, paletas próprias sem roxo nas ilhas. subject mantém nomes de
matérias; title dá identidade a cada ilha, sem mudar rotas ou progresso.

Bingo presencial usa settings.bingoPhysical. Não gerar ou mostrar cartela digital;
não aceitar marcação de número digital. A pessoa anuncia Bingo após um sorteio,
e o host verifica a cartela de papel antes de confirmar. No modo online,
hasNumberBingo continua obrigatório tanto no anúncio quanto na confirmação.

bingo-review finish confirma o anúncio e finaliza; bingo-finalize finaliza somente
vencedores já confirmados depois de Continuar partida. Ambos exigem host.
Bingo limita vencedores a três, em ordem de confirmação, sem ordenar por pontos.
A terceira confirmação finaliza automaticamente. BingoWinners reutiliza Podium
com variante solar (Saturno, Júpiter, Terra). Reabrir não deve duplicar XP.
Resultado sem fundo verde ou retrato avulso. RoomSolarTrophyFrame reaproveita
anel de room-trophies.svg e cria coroas planetárias e ramos facetados.
Lista ordenada usa RoomAvatar também, com nomes, pontos e XP.
Marcação confirmada reage perto da própria bola: WOW! +pontos, confete e som.
Não mostrar contador ou aviso pairando no topo. Reação dura 1,5 s, posicionada
dentro dos limites da cartela. Resposta recusada ou duplicada não cria reação.
Cada marca digital verificada vale 2 pontos. Bônus confirmado: cantos 30;
linha, coluna e diagonal 40; cartela cheia 100. Presencial recebe só bônus,
pois não há prova digital das marcações. Vencedores não continuam pontuando.
XP final por esforço: Bingo arredonda score * .35; escuta score * .5.
Não há mais teto fixo de 100 XP. Recibos e normalização aceitam até 10000
como limite defensivo, com identidade estável por geração/rodada/pessoa.

BingoParticipant é o palco sem Canvas dos participantes: mini Saturno em CSS/SVG,
aviso, revelação e histórico. Não montar o motor físico nos clientes participantes.
Reentrada não reproduz o histórico e mudanças de rodada cancelam a sequência.
O host mantém BingoSaturn; seu atlas de bolinhas é local, invalidado ao carregar
fontes e descartado ao desmontar. Não substituir física por animação em quadros fixos.

paperBallStyle mantém a paleta comum no voo e no histórico de host e participante.
A janela de conferência rola somente o corpo: não mover os botões com translate
de hover, pois o cursor na borda podia criar uma oscilação permanente do alvo.
Resultados importam seus estilos sem depender de visitar a etapa playing.
RoomRewardNotice também recupera XP de bingo na fase finished, com o mesmo recibo,
para quem perdeu o evento results e reconectou depois de Encerrar sala.

O teste de continuidade instala o observador RAF antes do sorteio e mede desde
o foco da revelação até o pouso. Não iniciar a medição depois das capturas de tela:
WebKit pode consumir a maior parte da janela de exibição durante a captura.
A prova de vitória marca também após o 75º sorteio e espera a contagem confirmada
do backend e data-remaining do globo, não apenas um botão momentaneamente habilitado.

No bingo numérico, bingoDrawCount começa em zero. questionIndex continua zero na
primeira bola para compatibilidade com o protocolo. next envia também a contagem
para deduplicar dois pedidos da primeira bola. Salas antigas sem a contagem usam
o índice anterior, sem apagar um sorteio já em andamento.

Uma vitória válida só vira bingoClaim quando a pessoa aperta Bingo. Não finalizar
a sala, conceder XP ou usar o pódio da escuta. Pausar sorteios e novas marcações
até bingo-review, protegido pela credencial de host. reject limpa o anúncio sem
registrar vitória; continue confirma o vencedor e mantém as outras cartelas e
sorteios; restart chama startRoom, troca baralho/cartelas e zera marcas e sorteios.
O claimId impede que uma decisão repetida resolva outro anúncio. Remover o receipt
de Bingo ao resolver a conferência permite anunciar novamente após Foi engano.
roundId público dá a chave do componente numérico: reiniciar desmonta a animação
anterior, em vez de reaproveitar marcações otimistas ou avisos locais da rodada.

Poliana aparece na seleção de bingo e segura o QR apenas no bingo. SVG funcional
fica separado da ilustração; convites da escuta continuam com Helena. Prompts,
referências e arquivos estão em BINGO_POLIANA_ART.md. Convites da página inicial
usam ícones coral e turquesa; colapsam com opacity/altura e ficam inert ao escolher
uma modalidade. Expandir Modalidades coletivas restaura os convites.

Globo mantém RAF e física em passos de 120 Hz. Descartar pares afastados pelas
distâncias ao quadrado antes da raiz e reutilizar seno/cosseno por quadro/faceta
reduz trabalho, sem reduzir quantidade de bolas, resolução ou duração da viagem.
BingoReview celebra cada claim uma só vez e mostra a cartela somente ao host.
O som reaproveita o contexto já desbloqueado pela interação, respeitando autoplay.
e2e/bingo-review-live.spec.ts exercita host e dois participantes com canal real
de estados do handler e store em memória. Isto não é prova de Firebase publicado.

As bolinhas imprimem letra e número na mesma malha de Canvas e SVG, sem selo vazio.
No voo, o último transform fica inline antes de cancelar cada animação. travelling
oculta a cópia no histórico enquanto a mesma bola termina a revelação e pousa.
Não animar a escala do destino enquanto sua caixa está sendo medida.
BingoPlanet aceita number opcional e reutiliza as formas dos cinco planetas com
os símbolos de paper-digits.svg dentro do SVG. A cartela índigo/lavanda tem buraco
negro facetado e não muda de identidade com o tema. As cinco artes de Poliana ficam
em public/room-art/poliana-bingo-*.webp; prompts e referências em BINGO_POLIANA_ART.md.
number-bingo.spec.ts também percorre sorteios reais até vitória nos quatro cantos,
sem adulterar o deck ou a condição de vitória, usando handler real e store local.

BingoSaturn aceita a cartela como children para compor duas colunas sem duplicar
o histórico que recebe a bolinha animada. Sua comparação memo inclui children,
para as marcas atualizarem sem reiniciar a viagem. A ação Bingo fica após o painel.
Ícones de modos e vitória vivem em public/room-icons/bingo-*.svg.

bingo-paper-geometry.ts compartilha as facetas das bolinhas entre Canvas e SVG.
bingo-paper-ball.tsx desenha a pele no voo e no histórico; bingo-planet.tsx fornece
os cinco planetas da cartela. Não alterar a geometria só em um dos renderizadores.
Áudio do bingo permanece habilitado, desbloqueado por interação e liberado ao sair.

Bingo de números entra pela modalidade da sala, não pelo HTML de estudo.
number-bingo.ts concentra cartela 5 × 5, faixas BINGO e padrões de vitória.
bingoMode identifica novas salas e preserva salas legadas sem o campo.
number-bingo.tsx é lazy, mostra modos em papel, Saturno e cartela solar.
bingo-saturn-engine.ts porta geometria e física do HTML aprovado para Canvas.
bingo-saturn.tsx apresenta só os IDs sorteados pelo servidor, com cancelamento
de voo, timers, RAF, observador e áudio ao sair. Reconexão não repete a sequência.
A viagem da bolinha (sobe com brilho, cai pelo portão e rola o funil) é medida no relógio
pelo motor, que avisa a chegada uma única vez (beginExit com callback, EXIT_TIMING). A bolinha
sai do recorte do globo ao passar para o funil e a troca para a bolinha da página ocorre no
mesmo quadro. O globo só redesenha quando o sorteio muda (memo) e o pouso solta confete.
bingo-saturn-sound.ts sintetiza os efeitos localmente, sem acesso remoto.
Sorteio é controlado pelo host via next, sem expiração por pergunta.
normalizeRoomState precisa manter drawnIds no bingo de números (sem bingoWords): o estado
do canal em tempo real é a fonte do globo, do histórico e da cartela.
answer aceita marca já sorteada ou bingo, com validação da cartela no servidor. A cartela
marca na hora, confirma em fila e desfaz com aviso se o servidor recusar; a casa só é
liberada depois que a bolinha aparece (onReveal do globo).
Repetição e retorno ao lobby preservam o modo e geram novas cartelas ao iniciar.

Fundo de papel usa paper-sky-pattern-light.svg no tema claro e
paper-sky-pattern.svg no escuro, na regra compartilhada de paper-controls.css.

Preparação do bingo é independente dos controles da escuta. Cartelas são individuais;
a seleção da modalidade define teams: false e shuffle: true.

Seleção aleatória usa public/room-icons/helena-word-choice.svg, ícone exclusivo
do rostinho da Helena em papel recortado, sem cartas ou patinhas. Não reutilizar modalities.svg.

Entradas por código/QR ficam abaixo das modalidades antes da criação. O leitor
room-qr-scanner é lazy, usa jsQR e câmera local sem upload, encerra tracks ao
desmontar e só extrai códigos de convites confiáveis. Falha mantém entrada manual.
helenaWords é uma fonte alternativa exclusiva da escuta; helenaWordCount escolhe
5 a 50. Servidor sorteia o banco pronto ao iniciar, sem repetição nem preview.
host-player na escuta exige essa configuração, inclusive pela API; bingo permanece.
Não permitir editar settings fora do lobby. Autoplay verifica isOrganizer também,
pois isHost vira false enquanto o criador participa. Fundos escuros usam o SVG
paper-sky-pattern, sem imagem nova de mascote ou dependência gráfica.

Preparação móvel da sala usa overrides até 600 px em paper-controls.css, sem
centralização vertical: modalidades 2 por 2 e palavras em duas colunas.
answerInputRef verifica o foco atual no pointerdown de Ouvir novamente. Apenas
toque com resposta focada cancela o foco padrão do botão, preservando o teclado
sem forçar refoco. Teclado físico e saída deliberada continuam livres.

Reprodução de áudio da sala usa questionStartedAt e serverNow como trava, tanto
no botão quanto na função. Tentativa antecipada não inicia o cooldown de replay.
participantAudio ativa todos os participantes, sem opção individual no lobby.
O gesto de Entrar libera o RecordedRoomPlayer; o navegador continua controlando
autoplay em sessões restauradas. Sprites da Helena têm máscara lateral de 2%
no viewport, sem regenerar as poses aprovadas.

Feedback de resposta utiliza RoomAnswerHelena com sprites WebP de 12 quadros,
em grade 4 por 3. Poses completas preservam a anatomia da Helena aprovada.
A chave da sala/pergunta controla a remontagem, sem reiniciar a animação por
heartbeat. Movimento reduzido conserva a pose final. RoomSpeedNotice remove
o aviso após 1200 ms, limpa o timer ao desmontar e não ocupa espaço no fluxo.
A arte inglesa continua nas palavras selecionáveis, não nos resultados.

Moderação da sala: o anfitrião remove participantes (ação `kick`) e fecha ou reabre a
entrada (ação `lock`), ambas por token de anfitrião. `locked` e `removedParticipantIds`
(últimos 30) vão no estado público; o participante removido percebe pelo stream e volta
à tela inicial com a explicação. Remover não bane: quem foi removido entra de novo se a
entrada estiver aberta. A conta logada que já estava na sala volta mesmo com a entrada
fechada.

Recuperação da sala: SSE saudável mantém heartbeat de presença a cada 15 segundos;
stream com erro ou prazo vencido usa fallback de 1 segundo, serializado. Resposta
válida da API limpa reconectando; visibilitychange busca imediatamente. Revisão
impede rollback de snapshots. A conexão ainda depende da rede e não elimina
latência real nem restrições de suspensão de navegadores móveis.
Fallback admite até 2400 heartbeats/IP/minuto e 90 por credencial/IP, mantendo
App Check e autorização. Outros limites não mudam. Chaves de limite são hashes;
o limite por endereço continua sendo uma barreira independente do cliente.

host-player é ação autenticada por hostToken e restrita ao lobby. Cria/remove
hostParticipantId privado e token próprio; resume só devolve esse token ao dono.
isOrganizer mantém avanço de rodada; isHost controla a interface administrativa
e fica falso durante a partida se hostPlaying. O dono não perde sua autoridade
no servidor: este é um modo de interface, não proteção antitrapaça contra ele.

participantAudio é booleano opt-in. RecordedRoomPlayer.unlock libera Web Audio
por gesto; participantes têm ação no lobby. Áudios automáticos usam o horário do
servidor. Decodificação e fontes são canceladas por requestId/stop/dispose; sons
do relógio usam somente contexto previamente liberado e deduplicam por pergunta,
tipo e segundo. Arte em public/room-art/english-study.webp gerada com referência
visual de listening.webp; ícone de modalidades continua SVG nativo.

Pódio: frames temáticos externos em room-trophies.svg, inscrições claras sobre
as bandeiras. PodiumPlace conta pontos com requestAnimationFrame e easing cúbico,
dependendo somente de score/place, não da identidade de cada snapshot da sala.
Cancela callbacks ao desmontar; placar e recompensa continuam autoritativos.
Movimento reduzido elimina contagem e celebração. Som de vitória é um arpejo
Web Audio local. O gesto de responder habilita o contexto, que é reaproveitado
na vitória e fechado ao terminar ou após 3 minutos de inatividade. Fontes e ganhos
de cada resposta são desconectados ao terminar. Contextos suspensos na vitória
são fechados, sem tentativa de contornar a política de autoplay.

Sala: lastAnswer publica somente pergunta e acerto, nunca tradução. Scoreboard usa
deslocamento animado da posição anterior à atual, com fallback estático e movimento
reduzido. Qualquer erro de escuta desconta 5 pontos sem saldo negativo; Bingo não.
Repetir valida online e lastSeenAt com a tolerância de presença de 120 segundos no
servidor e reinicia só com presentes. Voltar limpa a sessão e retorna às modalidades,
não ao Home. Pódio de eclipses e classificação ficam lado a lado no PC, empilhados
no celular. Som de resposta é síntese Web Audio local; não usa microfone nem rede.
Notificação individual de XP fica no topo por 6 segundos ou até fechar pelo X.

Salas usam pontos na partida, não XP. roomAnswerPoints usa o relógio do servidor
para acertos entre 100 e 20. XP nasce somente em completeRoom: 100/75/50 no top 3,
40 no quarto, decrescendo 5 até 10. Empates compartilham colocação. Ausentes sem
respostas não recebem recompensa e encerramento antecipado não concede XP.
O recibo inclui geração, roundId e participante, impedindo duplicação ao reabrir.
room-xp grava recibos e saldo SOMENTE no dispositivo. Não chamar isso de carteira
global nem incluir essa chave no sync. Próxima etapa: carteira autenticada no
backend com reivindicação idempotente e saldo exibido no Perfil, sem confiar em
XP enviado pelo cliente. A notificação atual informa falha de armazenamento.
Lado Lunar/Solar são rótulos; IDs de transporte continuam Roxo/Amarelo.
Um next antecipado retorna o estado inalterado sem erro, mantendo auth e fase.

Sala: seleção de palavras é individual e imediata, sem Selecionar exibidas.
PaperActionIcon plus mantém o desenho da Agenda; alfabeto monocromático usa
variáveis de cor do Foco. Modos de resposta são botões ilustrados com aria-pressed.
Histórico semanal do Pomodoro persiste localmente e sincroniza. Sessão em andamento
usa olena.focus-session.v1 somente no dispositivo e retoma pausada depois de 24 horas.
Pomodoro calcula prazo com Date.now, recuperando callbacks suspensos e transições.
Não publicar eventos síncronos de armazenamento dentro de atualizadores de estado React.

No lobby em equipes, API action=team permite ao participante mudar só a si mesmo,
ou ao anfitrião mover qualquer participante ativo. Credenciais são verificadas no servidor.
Não reembaralhar equipes ao iniciar. RoomTeamBoard oferece puxador de arraste com Pointer
Events e botão Mudar de lado para teclado/toque. Placar aparece somente após o lobby.
Modalidades coletivas recolhe a grade com inert e transição; palavras removidas deixam
uma cópia visual desabilitada por 220 ms, enquanto a seleção funcional muda imediatamente.

Rotas SPA precisam de rewrite na Vercel além do History API. /sala tem regra exata
para index.html, coberta por room-hosting-route.test.ts. Validar HTTP em produção
após deploy; sucesso no servidor local não prova o roteamento da hospedagem.

Banco da sala abre pela opção Inglês; seleção imediata permanece ao recolher.
Slider usa --room-slider-progress para comunicar o passo atual. Foco de teclado
é interno e discreto, não desativado. Convite do anfitrião não tem Entrar com código,
mantém Helena e QR sem cartão de fundo e usa ícones de copiar turquesa.

Artes de public/room-art usam referências diretas do onboarding 1, 2 e 4.
Preservar corpo compacto e facetas limpas, sem textura fibrosa carregada.
As quatro poses são distintas; conferir membros e cauda ao gerar substituições.
Prompts e ações estão documentados em docs/ROOM_ART.md.

Modo Sala começa sem minigame selecionado. A seleção revela a configuração e a
criação. Banco mantém 100 palavras com aplicação imediata, sem importação de lista.
Uma nova fala só é adicionada após completar palavra, tradução e arquivo de áudio
da anterior. Autoplay pertence ao criador da sala, não aos alunos nem ao projetor;
alunos podem reproduzir manualmente, com repetições ilimitadas e cooldown preservado.
PaperCheckIcon e paper-controls.css unificam o confere de papel. Artes da Helena
ficam em public/room-art e os briefs em docs/ROOM_ART.md.

Bloqueio de rolagem local-room-active é controlado por LocalRoomFullscreen e só
ocorre no modo modal. Preparação usa rolagem normal da página, sem cabeçalho
redundante nem Voltar. As 100 opções do banco não foram removidas; seleção é
automática. Testar alcance por wheel evita falso positivo de scrollIntoView.

Preparação do Modo Sala mantém a navegação desktop e móvel. A seleção no banco
de palavras já integra o rascunho, sem confirmação adicional. Depois de criar,
somente convite, participantes e início ficam visíveis; minigames e controles
não se repetem. Falhas no envio dos áudios oferecem nova tentativa na sala.
O ícone usa três pessoas em papel recortado, com figura central maior.

Modo Sala tem rota `/sala`, independente de Praticar. A configuração inicial é um
rascunho local reutilizando os controles existentes; criar a sala persiste esse
rascunho antes de exibir o convite. Arquivos preparados permanecem em memória até
a criação, quando recebem IDs da API privada. Participantes entram com o nome da
conta e não escolhem outro nome no formulário. A espera do App Check participa do
timeout da conexão para não deixar a tela de entrada presa indefinidamente.

Transição da folha: `NotebookPageJourney` sempre libera o editor, inclusive quando
a animação falha ou não termina. O prazo de quatro segundos cobre espera pelo canvas
e movimento; movimento reduzido pula a animação. Ao desmontar, cancela observador,
frame, animações e prazo sem executar a conclusão da tela antiga.

Segurança de dependências: o override de `@firebase/firestore` fixa somente seu
`@grpc/grpc-js` em 1.13.6. Firebase 12.19.0 e os módulos web permanecem iguais.
Não usar `npm audit fix --force`, que sugeria downgrade incompatível para Firebase 9.
Conferir `npm ci` e `npm audit --audit-level=high` ao atualizar esse override;
removê-lo somente quando o Firestore oficial não depender de uma versão vulnerável.

No lobby desktop, `local-room-lobby__main` agrupa convite/QR e participantes
na coluna esquerda; a configuração dos minijogos fica na direita sem expandir
o espaço entre esses cartões. No celular, os blocos continuam empilhados.
O convite usa `helena-room-invite.webp` (840 px, 41 KB, transparente). O PNG
original permanece como fonte. O SVG do QR não muda.
`pendingActivity` dá seleção otimista e loading até `updateSettings` concluir,
com bloqueio de cliques concorrentes e retorno ao estado confirmado em falha.
O join envia `avatarUrl` opcional do perfil local, validado por `sanitizeRoomAvatar`
no cliente e backend. A lista usa seis linhas por coluna e mantém nome de exibição,
avatar e prontidão juntos. Não introduz autenticação nem verificação de identidade.

O convite do lobby usa a Helena sozinha erguendo uma placa, com fundo externo
transparente. `RoomQrCode` sobrepõe um SVG grafite funcional dentro da placa,
com margem branca de quatro módulos, nunca um QR gerado por imagem. O encaixe
percentual mantém a proporção no mobile; no convite compacto do projetor a arte
é ocultada para priorizar a leitura do código. O card selecionado mantém roxo no hover.

`createFirebaseAccessTokenProvider` compartilha o token OAuth em memória entre
o guard, o armazenamento e o publicador Firebase durante a vida da instância
serverless, reduzindo trocas sequenciais com o endpoint OAuth na criação. O
token renova antes de expirar; App Check do cliente e a proteção do servidor
permanecem ativos. O foco ou ponteiro no botão de criar antecipa a preparação
do App Check, e o loading da Helena permanece visível durante a criação.
No projetor, o cabeçalho não repete o código exibido abaixo nem o status Online;
participantes e tela cheia usam `PaperEditorIcon` com cores da paleta do editor.
`local-room-fullscreen` é um portal fora de `.app-shell`. As regras compartilhadas
de `paper-buttons.css` incluem esse contêiner para manter acabamento, foco e toque.
`public/room-icons/` contém as artes vetoriais de Escuta, Flashcards, Quiz, Bingo,
Projetor e Play. A saída reutiliza `PaperEditorIcon` com `exit` e as cores do editor.
A navegação Praticar usa `gamepad`, sem alterar o ícone `learn` de outros contextos.

`confirmNotebookSave` compara o documento normalizado com o armazenamento após
o evento de gravação ou a verificação inicial. O editor só confirma salvamento
manual após esse reconhecimento, sem prometer sincronização em nuvem.
`StudyNotebook.coverStyle` é opcional, mantendo a capa Helena como padrão para
dados antigos. A ação notebook/organized também altera a capa em Personalizar.
O inventário de capas fica à esquerda do preview fechado e usa dois botões com aria-pressed,
miniaturas dos assets existentes e a ação notebook/organized para selecionar.
A regra específica de transição de paper-folder-book protege a animação contra
o shorthand global de botões; não alterar o tamanho aprovado das pastas.

Pastas não exibem mais o painel inferior de guardar, retirar e desfazer. Abertura
pelas miniaturas e arrastar continuam; a seleção da vitrine inclui pastas, também
em Selecionar tudo. Excluir a pasta conserva os cadernos conforme o reducer.

`useNotebookShelfDrag` controla o movimento de cadernos. `data-folder-drop` resolve
o destino, `notebook/stored` preserva os limites e a persistência. O gesto suprime
somente o clique que nasce ao soltar. `NotesView` conserva as pastas abertas entre
preview e vitrine; suas miniaturas usam `data-notebook-drop` para a mesma viagem
animada dos livros soltos. A barra pertence ao grid, posicionada pela altura dos
objetos, não pela altura variável do painel de uma pasta.

`NotesView` mantém a colaboração no caderno, acima do editor de cada folha.
`useNotebookCollaboration` seleciona documentos por `pageId`, filtra cursores e
isola filas offline. O endpoint `pages` mescla somente o índice, preservando tinta
atual no servidor. `update` exige uma folha existente nas salas com `pages`.
Não reconciliar eco SSE próprio contra uma edição mais recente enquanto o envio
está em andamento: a resposta HTTP informa a base exata que foi confirmada.
`mergeNotebookPages` também protege alterações locais de índice contra heartbeats.
`NotebookPageThumbnail` renderiza assets com `SHARED_PAGE_PLACEHOLDER` sob demanda.

`NotebookFolder` usa `collection` (não confundir com `folder`, legado de notas).
`notebook/stored` limita três livros por pasta; `notebook/added` limita três pastas
por shelf. Não apagar conteúdo ao desfazer pasta. O teste de persistência cobre
coleções e folhas recebidas sem miniatura local.

`HandwritingInkOptions` mapeia 0..100% para largura 0,5..40. A borracha guarda
tamanho independente e usa raio três vezes essa largura. `flushErase` processa
a fila uma vez por frame e a escoa em pointerup. Testar mouse, pen e touch em
`handwriting-area-ink.spec.ts`; percentuais, pastas e tema em
`notebook-folders-ink.spec.ts`. Nenhuma medição sintética promete latência física.

Estilo da linha: `HandwritingStroke.dash` (`dashed` ou `dotted`, ausente é contínua) vale só para a
caneta e é desenhado por `drawStroke` com espessura constante e o padrão de `dashPattern`. A
borracha e `strokeInkBounds` usam a mesma espessura. Teste em `handwriting-dash-style.test.ts` e
`handwriting-dash.spec.ts`.

Espaço vertical: ferramenta `space` (`HandwritingTool`). A regra de quem desce e de quanto dá para
mover vive em `handwriting-vertical-space.ts` (`itemsBelowLine`, `clampSpaceShift`); o editor só
captura o gesto e aplica com atualizações funcionais (`applySpaceShift`). Não grava campo novo na
folha. Teste em `handwriting-vertical-space.test.ts` e `handwriting-vertical-space.spec.ts`.

Reconhecimento de formas (`recognizeShape`): retas e cabos de seta a até 5 graus do eixo encaixam
nele (`snapToAxis`, pivô no início do traço); retângulos usam a caixa dos eixos até 5 graus e o
menor retângulo girado acima disso, só se os quatro cantos tiverem tinta (barra elipse inclinada).
Teste em `handwriting-shapes.test.ts` e `handwriting-axis-snap.spec.ts`.

Curva: ferramenta `curve`. `handwriting-spline.ts` (`splinePoints`, `dedupeControls`) gera o traço
por Catmull-Rom centrípeta; o editor guarda os pontos de controle (`curveControls`), marca por
toque ou por Enter e conclui por toque duplo ou Shift com Enter, gerando um traço comum. A tecla
Espaço é do atalho global de mão temporária e não deve ser usada nesta ferramenta. Teste em
`handwriting-spline.test.ts` e `handwriting-curve.spec.ts`.

Borracha de fundo: terceiro modo da borracha, que cria um traço com `cover: true` em vez de apagar
tinta. `renderPage` desenha o fundo importado à parte, fura com `destination-out` pelos traços de
cobertura e põe sobre o papel; a tinta não é tocada. Traço de cobertura nunca vai para a camada de
tinta. Teste em `handwriting-background-erase.test.ts` e `handwriting-background-erase.spec.ts`.

Formas com vários traços: `closeLines` (`handwriting-shapes.ts`) acha o triângulo, o retângulo ou o
quadrilátero que a reta nova fecha com as retas acertadas há pouco; `handwriting-multi-stroke.ts`
guarda essas retas (`pruneRecentLines`) e junta as de mesmo estilo (`combineWithRecentLines`). O
editor só registra retas que o "segurar para acertar" endireitou e fecha a forma no mesmo gesto da
última, para um passo de desfazer bastar. Teste em `handwriting-multi-stroke.test.ts` e
`handwriting-multi-stroke.spec.ts`.

`notebook-binding-finish.css` concentra os acabamentos da encadernação, depois das
regras estruturais de `notebook-spread.css`. A capa, o fecho aberto e sua cópia animada
compartilham as mesmas classes. A guarda decorativa é renderizada na folha direita
sem conteúdo; o bolso não é um controle. Não aplicar esse acabamento ao canvas do editor.

O snapshot de `NotebookJourney` congela largura, altura e tipografia na origem,
depois compensa a escala do transportador. A capa gira acima do miolo, com a folha
esquerda no verso e a direita fixa sob ela. Ao fim, a folha fixa coincide com o verso.
Não apagar a capa por opacity no último frame: isso causava o salto visual.
`NotebookPageJourney` preserva a folha escolhida, aguarda o canvas do editor e usa
o retângulo real dele como destino. Observador, frames e animações são limpos ao sair;
o limite de espera devolve o controle mesmo se o editor não montar.

`notebook-motion.ts` define tempo e curva compartilhados pelo giro de folhas e capa.
`animatePageEntry` em NotesView atende abertura e criação no preview; a criação usa
uma folha vazia e a mesma transição já existente.
`handwriting-eraser.ts` recorta a linha central da tinta contra a cápsula varrida
pela borracha, considerando a espessura e interpolando pressão e inclinação nos cortes.
Não altera o formato persistido: cada trecho restante é um traço com novo ID.
O último ponto da borracha conecta eventos separados dentro do mesmo gesto.
`pointerSamples` acrescenta a amostra principal quando o lote agrupado está atrasado.
O limite espacial do estabilizador atua na saída, preservando o estimador de velocidade.
Previsão especulativa da ponta foi retirada da renderização para evitar avançar e recuar.

A capa de fundo não cria mais o contexto que escondia marcas enterradas.
A ordem é capa, pilha de papel, marcas enterradas, folhas, marcas expostas.
O fecho é irmão da face giratória. `NotebookJourney` recebe snapshot inerte das
folhas e distingue retorno já fechado de fechamento antes de voltar à vitrine.
Personalizar mostra a capa; opções futuras de decoração não são simuladas.

`NotebookJourney` é uma camada visual temporária via portal. A navegação monta o
destino e a medição acontece no próximo frame, após o ajuste de scroll. Animações
nativas são canceladas no unmount. Busca e demais campos continuam utilizáveis
durante a viagem; o foco só retorna ao destino se o usuário não o moveu para outro campo.
Movimento reduzido e ausência da API de animação mantêm a navegação imediata.
Referência técnica: https://developer.mozilla.org/en-US/docs/Web/API/Element/animate
Títulos no preview usam `note/updated` somente no blur/Enter, sem alterar conteúdo.
`NotebookTab.motif` é opcional (moon/sun), validado no armazenamento local. Marcas
anteriores usam Lua sem migração destrutiva. Os dois ornamentos ficam na ponta inferior.

`NotebookPaperTools` posiciona cada marcação individualmente: sobre a folha quando
ela está aberta, sob o papel nas outras aberturas e durante viradas. Não criar um
contexto de empilhamento no nav de marcações, pois impediria camadas individuais.
O E2E verifica a oclusão real com elementFromPoint. `NotebookCover` compartilha
arte, etiqueta, costura, fecho e marcas entre vitrine e preview de capa.
`PaperMoonMark` desenha o marcador recortado completo; a ferramenta usa a versão
compacta de sua Lua. Ferramentas permanecem claras com texto grafite no tema escuro.
A fita móvel mantém o botão fora do centro da folha, deixando o preview abrir por toque.

Salvar manualmente no editor de escrita atualiza a linha de base de alterações.
Assim, fechar uma folha salva não abre o aviso de rascunho local; alterações ainda
pendentes continuam protegidas pela confirmação. A mensagem de saída não promete
sincronização sem confirmação. No preview aberto, fitas permanecem ancoradas no livro
entre as folheadas e atrás das páginas que passam à frente; suas pontas continuam
visíveis e acionáveis. Marcador tem motivo exclusivo de Lua papercraft, também usado
na capa fechada. Em celulares, o spread
expande pela área vertical disponível, e os cartões da vitrine mantêm capa, título e
trilho separados, sem sobreposição nem rolagem lateral involuntária.

O preview principal usa `NotebookSpread`: folhas em pares, virada pela lombada
acompanhando o ponteiro e papel amassado ao remover uma folha da prévia.
`NotebookPaperTools` permite arrastar divisórias à borda direita e fitas à folha
escolhida, saindo por baixo. Clique/toque também permite posicionar sem arrastar;
setas reposicionam uma marcação focada. Nome e cor usam um pequeno painel contextual.
`notebook.paperTabs` armazena tipo, folha, posição normalizada, nome e cor.
Tocar uma marca navega sem abrir o painel. O botão Editar marcas ativa a edição
por toque; criação e reposicionamento continuam abrindo os ajustes da peça.
A vitrine representa as mesmas marcações atrás da capa, com cor e posição salvas.
O inspector usa a cor de texto do tema, inclusive no modo escuro.
Na ausência desse campo, as marcações legadas são adaptadas sem apagar assuntos;
a primeira edição grava o formato novo. Divisórias navegam até a folha, sem filtrar.
Remover uma folha limpa apenas suas marcações. Animações respeitam movimento reduzido.
A capa `public/notebook-covers/helena-estrelas.webp` não integra as folhas abertas.
O editor mantém `NotebookPageBook`. Modelos sem data `weekly` e `calendar` são renderizados
por `handwriting-planner-paper.ts` através de `drawPaper`, inclusive nas exportações.
Testes: `notebook-spread.test.tsx` e `e2e/notebook-tabs.spec.ts`.

O editor usa canvasSize opcional no HandwritingDocument. Ausência em documentos
antigos mantém 1200x1600; quadro novo usa 3200x2400. Ao trocar para A4,
`fitHandwriting` reduz conteúdo proporcionalmente, preservando dados e limites
mínimos dos objetos. Não cortar pontos fora da página. O limite do bitmap continua em 9 milhões de
pixels por camada. Sobreposições e ponteiros usam dimensões lógicas, não pixels CSS.

NotebookPageBook substitui cartões de folhas na área do caderno e o antigo footer
do editor. A criação pelo + usa note/added com append para não inverter a leitura.
NotebookSettings controla preferências versionadas em notebook-preferences.ts,
incluídas no snapshot sincronizado. Teste de fluxo: e2e/notebook-workspace.spec.ts.
O livro adapta o exemplo CSS de anand_4957 (Uiverse.io) fornecido pelo proprietário,
com animação única na troca de página e respeito a prefers-reduced-motion.

Na colaboração, o UID autenticado identifica a pessoa, não o aparelho. Entrar pelo
mesmo UID reutiliza a participação; sair remove a conta da equipe em todos os aparelhos.
Sem heartbeat por 45 segundos, a pessoa fica offline, mas mantém sua vaga.
O login Google não recria o perfil/avatar: o perfil da nuvem prevalece sobre o backup
local na hidratação. Traços livres são desenhados diretamente no canvas durante o gesto
e entram no documento compartilhado somente ao levantar a caneta.

As APIs usam Node ESM em produção. Imports de valores, inclusive em módulos compartilhados
com o frontend, precisam da extensão `.js`. `npm run api:check` verifica o carregamento
do JavaScript emitido sem o resolvedor do Vite e faz parte de `npm run verify`.
`notebook-collab?action=create` aceita `document` opcional validado e salva a folha inicial
antes de devolver o código da sala, evitando convites para uma folha ainda não publicada.

O editor usa `NotebookFileActions` para salvar, exportar seleção e criar links de leitura.
`?notebook-view=<token>` abre `NotebookReader`, sem ferramentas de edição. A API
`notebook-collab` aceita `view-create` e `view-read`, guarda cópias por sete dias e limita
criação a seis pedidos por minuto por endereço. Desde 2026-10-17, `view-create` exige conta
autenticada (não anônima), confere a assinatura real do arquivo (PNG, JPEG ou WebP) e tem cota
de 5 por hora e 10 por dia por conta, mais 300 por dia no total. `view-read` continua público. O cron existente também limpa
`notebook-collab` e `notebook-views`; seus índices nas regras Firebase foram publicados
em 2026-10-02.

`HandwritingStudio` salva uma imagem fora do canvas visível e o documento editável no
workspace, usando um identificador estável durante a sessão. O workspace segue a
sincronização de conta já existente. `handwriting-draft` compara a versão-base antes de
recuperar rascunhos. `mergeHandwriting` concilia objetos distintos de participantes; não
é um editor colaborativo de texto por caractere. Os testes do editor podem executar no
Edge instalado com `$env:PLAYWRIGHT_SYSTEM_EDGE='1'` e
`npx playwright test e2e/handwriting-studio.spec.ts --workers=2`.

Os novos fluxos não adicionam dependências. O orçamento medido foi atualizado para
270 KiB de entrada e 780 KiB de JavaScript total, incluindo menus, PDF múltiplo,
reconciliação e leitor opcional. A leitura de documentos e o editor continuam sob demanda.

useCloudSync mantém dirty e changeRevision separados de lastItems. O snapshot só se torna confirmado depois de PUT bem-sucedido; falhas exibem offline e são repetidas no polling ou por Sincronizar agora. Antes de um PUT, o hook concilia chaves alteradas nos dois dispositivos: mudanças independentes são combinadas e conflitos preservam o local, guardando `helenastudy.sync-conflict.v1` para recuperação. O algoritmo é carregado sob demanda para não aumentar a entrada principal. Firebase Auth usa browserLocalPersistence. O estado público do hook abastece a seção Conta e sincronização do Perfil. `deleteAccount` (Perfil, zona de perigo) exige novo login do Google, apaga `users/{uid}` e o usuário do Firebase Auth e limpa o aparelho, na ordem de `deleteAccountEverywhere`. O logout explícito interrompe uploads e remove a cópia de conflito antes de limpar as chaves sincronizadas locais.

O hook useWorkspace grava até seis snapshots locais do workspace após alterações persistidas. A
chave `helenastudy.workspace.history.v1` usa entradas completas, deduplica estados consecutivos e
ignora snapshots acima de 1,5 milhão de caracteres para proteger o localStorage. O Perfil lista as
versões e restaura uma anterior pelo reducer existente; a restauração segue o fluxo normal de
persistência e sincronização, sem mudar o contrato do Firebase.

O exportador da folha também monta um PDF local de uma página a partir do canvas, com JPEG embutido
e download direto. A impressão permanece como caminho alternativo para o diálogo do sistema e para
o caderno inteiro.

A colaboração do caderno usa uma sala temporária em `/api/notebook-collab`, com até quatro pessoas,
presença por nome, histórico curto de ações e documento validado no servidor. A primeira etapa envia
atualizações do documento inteiro; CRDT por traço e comentários ficam para uma evolução posterior.

Post-its preservam `text` para notas antigas e aceitam `checklist` opcional com até 12 itens. Cada
item guarda `id`, `text` e `done`; o editor alterna entre nota e checklist, e o renderizador do
canvas repete título, caixas marcadas e texto no PNG/PDF/impressão.

A ordem dos post-its é a ordem de composição do canvas. Os controles Trazer para frente e Enviar
para trás reordenam o array, registram no histórico existente e mantêm a mesma camada em rascunho,
PNG, PDF e impressão.

O estojo de coordenadas calcula localmente `deltaX`, `deltaY`, distância euclidiana, inclinação e
ângulo a partir da origem, fim e valor de divisão. A prévia usa o gesto ainda não confirmado; após
salvar, Selecionar escolhe o eixo e reabre a leitura. Um eixo vertical informa inclinação vertical
em vez de dividir por zero.

O Assistente local aparece ao selecionar um eixo. Ele sugere `Δy = m · Δx` ou uma forma vertical,
permite revisão manual e cria um sticky de texto marcado como fórmula somente após o clique de
confirmação. Ao selecionar traços, o botão OCR local carrega Tesseract.js sob demanda, rasteriza
somente aquela seleção e preenche o mesmo campo de fórmula com uma sugestão editável. O motor é
adequado para texto simples, números e operadores latinos, não promete interpretar toda matemática
manuscrita e nunca substitui os traços originais. Reconhecimento avançado de símbolos e LaTeX exige
um provedor especializado, autenticação segura e consentimento explícito.

PageImport mantém a proporção da fonte no JPEG local, limitado a 500 mil caracteres. backgroundFrame opcional persiste posição e dimensões na folha de 1200 por 1600, incluindo histórico e exportação. Documentos antigos sem frame continuam preenchendo a folha. Novas imagens usam `HandwritingDocument.images`, uma coleção local de objetos com movimento, redimensionamento proporcional, rotação de 15° e remoção individual; cancelar fecha a importação sem alterar a folha. O painel Camadas permite subir ou descer coordenadas, texto, escrita e post-its; a ordem é normalizada para documentos antigos e entra no histórico, rascunho e exportação. A commandbar usa tokens claros por padrão e grafite em data-theme dark.

No editor, seletores de estado ativo incluem handwriting-commandbar para superar a especificidade do hover. Ícones de ação usam preto no claro e branco no escuro; instrumentos mantêm cores próprias. Paper picker, brush panel e footer compartilham tokens e facetas claras por padrão, com uma única substituição grafite em data-theme dark. Post-its usam ajuste de fonte na renderização compartilhada para não truncar a exportação.

PageImport carrega PDF.js e worker por import dinâmico somente ao escolher PDF; seleções de páginas cancelam render anterior. background opcional validado como JPEG base64 de até 500 mil caracteres faz parte de snapshot/document/rascunho; objetos em `images` seguem a mesma validação e limite total do documento. renderPage usa a imagem base e as imagens independentes em edição e exportação, com marca-texto composto antes da tinta/texto. rulerLength usa 21/1200 cm por pixel lógico. `domain/ruler.ts` concentra conversão de unidade e geometria dos seis instrumentos; esquadros encaixam a 45°/30°, transferidor a 15°, círculo fecha com 48 segmentos e curva francesa usa 32 segmentos suaves. O painel lateral mostra os estojos ilustrados da caneta e da régua. Importação nunca altera o arquivo original.

eraseAt centraliza a borracha para traços, pageText e caixas kind text. erasePageText usa a largura real de glifo monospace do canvas, margem 112/80, entrelinha 40 e raio 30 nas coordenadas do documento. Letras viram espaços para manter a posição; o snapshot existente inclui todo o texto. Caixas legadas recebem pointer-events none durante a borracha. Rótulos expansíveis do editor usam a mesma regra CSS em desktop e mobile.

HandwritingStroke.brush aceita fine, ink e soft, opcional para compatibilidade com folhas anteriores. O estojo seleciona o estilo para novos traços no canvas principal e na janela ampliada. drawStroke preserva largura/pressão/transparência em todos os caminhos de renderização.

Instrumentos do editor preservam cores próprias; ícones de ações herdam grafite/creme. Paletas de tinta e espessura substituem o seletor de traço nativo por amostras, preservando cor personalizada. rulerMeasure é transitório e usa pixels da folha para manter a medida independente do zoom. SVG sobreposto ao canvas mostra régua e medida somente durante o gesto, sem entrar na persistência/exportação.

Editor manuscrito: PaperEditorIcon centraliza os símbolos de papel. Tela cheia em NoteCaptureTools usa a API nativa e fallback CSS, com estado sincronizado no fullscreenchange. Rótulos móveis expandem via foco ou aria-pressed, sem depender de hover.

Entrada de cadernos mostra preview persistente, com Anterior/Próxima e clique direto na folha. A galeria abre somente por Ver todas as folhas. Rotação CSS na lombada adapta o exemplo fornecido de anand_4957, sem loop automático. pageText em HandwritingDocument representa escrita por teclado na página inteira. A área escala com o zoom e mantém quebras de linha na exportação. O limite visual de uma página exibe aviso para continuar em outra folha. Revisar texto usa regras locais conservadoras em domain/text-review.ts com histórico para desfazer; sugestões ortográficas e autocapitalização nativas dependem do navegador/teclado. Nenhum texto é enviado a um serviço de IA.

Pastas são guardadas por arraste sobre cadernos na vitrine, ou por espaço e Enter com teclado. Removido o seletor Guardar em dentro da pasta. Devolver à vitrine fica junto à pasta no caderno. O código FolderComponent fornecido orienta a aba inclinável e as três folhas animadas, adaptadas à paleta sólida. HandwritingSticky aceita kind text e ink para caixas de texto sem fundo no editor manual; reutiliza histórico e persistência dos objetos posicionáveis.

Crie abre a escolha Cadernos ou Anotações. Anotações são pastas (StudyNotebook.kind = folder), com parentId opcional para guardar dentro de um caderno. Guardar em também permite devolver à vitrine. O reducer valida o destino e preserva pastas ao excluir seu caderno. Notas antigas diretamente em cadernos continuam acessíveis na aba Anotações. Testes de vitrine verificam criação, edição, movimentação e persistência de pastas no desktop e celular.

Cadernos: vitrine de capas, nome livre, folhas internas e anotações gerais. O campo legado subjectId aceita string vazia para novos cadernos, preservando os dados existentes. HandwritingStudio oferece Régua para segmentos retos integrados ao histórico e à persistência de traços.

Perfil também é acessível pela navegação principal no desktop, com o mesmo componente de configurações do celular. Os ícones de captura nos Cadernos são SVGs de papel em `PaperActionIcon`, com tamanho explícito de 32px.

## Preferências de estudo

O onboarding coleta modalidades, organização, ritmo e interesse em programação. Esses dados vivem
no workspace local e podem ser corrigidos no Perfil. Eles são preferências editáveis, não um
diagnóstico. A evolução planejada está em `STUDY_PREFERENCES_ROADMAP.md`.

O rail desktop usa papel creme e texto grafite no claro, papel grafite e texto creme no escuro. O Espaço do aluno não renderiza a antiga mascote do cartão inicial.

No celular, Mais fica no cabeçalho ao lado do seletor de aparência e da foto circular. `MobileMenuContext` conecta esse acionador à gaveta; o quinto item inferior, Perfil, usa ícone próprio e fica desabilitado, reservado para configurações futuras de perfil, conta e aplicativo. O seletor de aparência é compartilhado com o desktop. Regressões de recorte e navegação são verificadas em `e2e/responsive-navigation.spec.ts`.

Quem não quer logar usa "Entrar como convidado" na mesma tela: aparece como Guest, os estudos ficam só neste aparelho (marca `helena.guest.v1`, sem sincronização) e o Perfil oferece entrar com Google depois. No Modo Sala o convidado pode escolher um apelido (`helena.guest-nickname.v1`, só neste aparelho e só ali); o Perfil continua como Guest. Configuração e modelo de ameaça do login Google: GOOGLE_LOGIN.md. O resumo abre uma etapa de autenticação com preparação antecipada do SDK.

## Onboarding de prévia e padrão visual

Consultar DESIGN_SYSTEM.md para papel recortado, marca e loading compartilhado. /?onboarding=1 abre a experiência aprovada; ainda não é uma barreira de entrada automática. O onboarding é uma conversa com a Olena (`src/views/onboarding-view.tsx`): balões de papel, respostas rápidas, reações e transição até o login com Google. O roteiro é local e fixo, sem IA nem rede; falas novas entram nos dois catálogos de idiomas. A integração com o Google Agenda foi removida. Estado atual, riscos e requisitos de configuração em CURRENT_STATE_AUDIT.md.

## Ícones de navegação, 14/09/2026

`NavigationIcon` carrega SVGs autorais de papel recortado em `public/navigation-icons/paper/{claro,roxo,escuro}/`.
Preservar as três variantes: roxo é um estado contextual real, não um terceiro tema.
Novos ícones devem ter viewBox 0 0 48 48, margem interna, fundo transparente e formas reconhecíveis em 24px.
Os SVGs de utilidades e a iconografia aprovada da sala são independentes desta família.

## Decisões do Modo Sala, 12/09/2026

A limpeza passou a processar múltiplos lotes com prazo de 45 segundos, timeout de
rede e indicação explícita de backlog. O CI da PR #98 validou Chromium/WebKit;
isso não substitui a validação física nem ativa App Check/cron em produção.

- Firebase REST usa ETags/CAS, revisões públicas monotônicas e recibos para operações repetidas; não há bloqueio apenas em memória no servidor de produção.
- Sessão temporária possui credencial privada distinta do ID exibido. Presença usa heartbeat e encerra após 2 minutos sem anfitrião; sala tem prazo absoluto de 4 horas.
- Quiz de escuta e bingo compartilham opções de rodada e equipes. A Escuta coletiva reúne até 30 arquivos de áudio e as 100 palavras prontas no Banco de palavras, sem solicitar microfone. MP3, WAV, OGG, MPEG, M4A e WebM mantêm o limite de 256 KB por fala e a validação do backend. Listas CSV, TXT e TSV de até 64 KB e 500 linhas selecionam termos que já têm áudio Kokoro, sem gerar voz nem enviar documentos a uma IA. Todas as palavras aplicadas entram na rodada, sem seletor de quantidade. Onboarding e sala compartilham a bandeira com 50 estrelas.
- O lobby flat mantém a arte aprovada da Helena no convite, usa os ícones existentes e apresenta atividades futuras desabilitadas. Somente Escuta coletiva e Bingo iniciam rodadas.
- O Quiz de Escuta prioriza uma lista personalizada de até 30 pares, aceita separadores comuns, explica erros por linha e não expõe a palavra na tela projetada. A resposta privada inclui correção, par esperado e XP por três segundos. A sala sincroniza limite de repetições e reprodução automática; a velocidade é fixa em 1×. O primeiro tempo de resposta começa após três segundos de contagem agendada no servidor.
- O modelo básico de cinco palavras continua disponível no quiz individual e não é usado na Escuta coletiva do Modo Sala. O catálogo próprio de 100 palavras da sala tem arquivos MP3 estáticos. A base local de 10 mil frequências e seu gerador Python foram removidos; classificação fora da sala usa cache, Datamuse e estimativa offline.
- SDK Firebase App Check é importado dinamicamente apenas se configurado. JWT é verificado com jose no servidor; `FIREBASE_APPCHECK_ENFORCE=true` confirmado na Vercel em 2026-10-02, com enforcement ativo (bloqueia de verdade, não só registra).
- Limpeza autenticada diária em `api/room-cleanup.ts` depende de CRON_SECRET e regras/índices em `firebase-room.rules.json`, publicadas em 2026-10-02 (todos os nós além de `rooms`/`private-rooms`/`room-limits`/`users` são `.read: false`/`.write: false`, então publicar não abriu acesso novo ao navegador). Monitorar se salas legadas sem `expiresAt` são varridas corretamente pela limpeza.
- `npm run verify` reúne lint, formatação, testes, build e orçamento. `PLAYWRIGHT_SYSTEM_EDGE=1` permite validar com Edge local quando os browsers Playwright não estão disponíveis; CI mantém Chromium/WebKit. E2E multiplayer usa transportes de teste, não produção. `npm run dev` e `npm run build` copiam antes o worker, o núcleo WebAssembly e o idioma do OCR para `public/ocr/` (`scripts/copy-ocr-assets.mjs`); o OCR não usa CDN. `vite preview` serve os cabeçalhos do `vercel.json`, então o e2e roda sob o CSP de produção.
- Estado e pendências detalhados em `CURRENT_STATE_AUDIT.md` e procedimento em `ROOM_SETUP.md`.

Na Escuta Coletiva, a chamada de áudio compartilhado agora envia a credencial
temporária da sala e o App Check quando disponível. O servidor verifica que a
pessoa pertence à sala ativa e que o texto é a pergunta atual, sem repassar o
segredo ao motor de voz. O componente principal da sala coordena a rodada;
convite e participantes, além de placar e projetor, têm arquivos de
apresentação próprios. Configuração externa de App Check deve ser verificada
antes de afirmar que há enforcement em produção.

## Proposta

O OlenaStudy é o segundo aplicativo da marca Oli. Ele reúne organização, foco, rotina e
aprendizado em um único espaço, preservando o planejador de aulas de inglês como uma ferramenta do
produto.

**Promessa:** Estude, organize e avance com a Helena.

## Público inicial

- estudantes que desejam organizar rotina e matérias;
- professores de inglês e professores particulares;
- pessoas que precisam reunir tarefas, foco, hábitos e anotações.

## Fluxo atual

1. Consultar tarefas, agenda, hábitos e minutos de foco no Espaço do aluno.
2. Criar matérias, tarefas e compromissos na Agenda.
3. Registrar sessões no cronômetro de Foco.
4. Criar e marcar Hábitos diários.
5. Escrever, desenhar ou anexar uma digitalização nos Cadernos.
6. Guardar links, textos e flashcards por matéria na Biblioteca.
   Na aba Resumo da pasta, "Gerar com a Olena" é o único caminho (IA); o "Resumo automático" no aparelho (`src/domain/pdf-summary/`) deixou de ser usado pela tela e está pendente de remoção.
7. Revisar flashcards, responder Quizzes, completar Bingos e acompanhar metas em Praticar.
8. Praticar escuta em rodadas curtas com voz natural (Cloudflare Workers AI) e fallback do dispositivo.
9. Criar uma Sala online e sincronizar lobby e rodada entre dispositivos.
10. Montar planos de aula pelo fluxo determinístico existente.

Os dados pessoais compartilham um workspace local versionado e não exigem conta. O Modo Sala usa
Firebase Realtime Database para estado temporário compartilhado. Na Escuta Coletiva, o professor
envia uma gravação por fala ou usa o catálogo de 100 palavras com áudio Kokoro estático; os participantes recebem o mesmo áudio. As gravações
expiram com a sala em até quatro horas e não treinam a Olena. Quiz individual e Bingo ainda podem
usar Cloudflare Workers AI com consentimento (`helena.listening.online.v1`). Sem aceite, o Quiz
individual usa a voz do aparelho. No Modo Sala não há voz do aparelho. Consulte `docs/AI_BACKEND.md`.

## Arquitetura atual

Cada aba tem seu caminho (`src/domain/app-routes.ts`, hook `useAppView` com History API), então recarregar ou compartilhar `/cadernos` mantém a tela. Novas abas precisam entrar em `VIEW_PATHS` e no rewrite do `vercel.json`.

- React 19 e TypeScript estrito;
- Vite para desenvolvimento e build;
- CSS próprio, mobile-first e Manrope e Nunito servidas pelo próprio domínio (`public/fonts`, licença OFL), sem chamadas ao Google Fonts;
- interface com hierarquia de próxima ação, cartões de progresso, ícones ilustrados preenchidos e
  movimentos curtos compatíveis com `prefers-reduced-motion`;
- Vitest e Testing Library para unidade/componente;
- Playwright para fluxos desktop e mobile;
- GitHub Actions para qualidade, auditoria, segredos, análise estática e CodeQL. O e2e roda em dois
  jobs paralelos, desktop (Chromium) e mobile (WebKit), e o check "Desktop and mobile smoke tests"
  agrega os dois.
- Cloudflare Workers AI (modelo MeloTTS) continua no Quiz individual e Bingo, sem expor o token no
  navegador; Escuta Coletiva usa áudio gravado pelo professor. Kokoro+Piper (`services/tts`)
  permanece fora de uso em produção por falta de hospedagem grátis viável;
- cache de áudio por texto e velocidade durante a sessão, com fallback imediato para a voz do
  dispositivo se o Cloudflare Workers AI falhar;
- Firebase Realtime Database como armazenamento temporário da Sala e Server-Sent Events para o
  estado público realtime;
- credenciais temporárias da Sala ficam em `sessionStorage`, permitindo retomar a atividade após
  recarregar a aba sem duplicar participantes.

## Mapa mental vivo

Este diagrama funciona como a rede de navegação do repositório: parte da experiência OlenaStudy e
liga cada área do produto à sua base técnica e às garantias de qualidade.

```mermaid
flowchart LR
  HS[OlenaStudy] --> UX[Experiência]
  HS --> DATA[Workspace local]
  HS --> STUDY[Estudo]
  HS --> ORG[Organização]
  HS --> QUALITY[Qualidade]
  HS -. evolução segura .-> INTEL[Helena inteligente]

  UX --> TODAY[Espaço do aluno]
  UX --> NAV[Navegação responsiva]
  UX --> BRAND[Helena e identidade visual]

  DATA --> DOMAIN[Domínio e reducer]
  DATA --> STORAGE[Persistência versionada]
  DATA --> ROOM[Sala online via Firebase]

  STUDY --> FOCUS[Foco]
  STUDY --> LIB[Biblioteca e flashcards]
  STUDY --> PRACTICE[Praticar]
  PRACTICE --> WORLDS[Mundos Solo com níveis progressivos]
  WORLDS --> MOTION[Um mundo por vez, artes aprovadas como cenário imersivo de trilha e Helena sobre o nível atual]
  PRACTICE --> LISTEN[Escuta com Cloudflare Workers AI e fallback do dispositivo]
  LISTEN --> CUSTOM[Lista personalizada com validação por linha]
  LISTEN --> FEEDBACK[Feedback individual antes da próxima pergunta]
  ROOM --> PROJECTOR[Projetor protegido sem controles administrativos]
  LISTEN --> ALIASES[Respostas equivalentes definidas pelo professor]

  ORG --> PLAN[Agenda e tarefas]
  ORG --> HABITS[Hábitos]
  ORG --> NOTES[Cadernos]
  ORG --> LESSON[Planos de aula]

  QUALITY --> UNIT[Vitest e Testing Library]
  QUALITY --> E2E[Playwright desktop e mobile]
  QUALITY --> CI[GitHub Actions e CodeQL]

  INTEL --> CONSENT[Consentimento por solicitação]
  INTEL --> BACKEND[Backend sem chave no navegador]
  INTEL --> SOURCES[Somente fontes escolhidas]
```

Ao alterar uma área, atualize o nó correspondente e os fluxos ligados a ele. Detalhes de produto
continuam em [`PRODUCT_MIND_MAP.md`](PRODUCT_MIND_MAP.md); este mapa serve como visão executiva do
sistema completo.

## Decisão de produto: rodada de escuta e projeção

A duração exibida soma o tempo de resposta e três segundos de feedback por pergunta. Quando todas
as pessoas conectadas respondem, o resultado fica visível por esse intervalo e uma barra mostra o
avanço. Respostas enviadas ficam bloqueadas até a confirmação do servidor e usam o loading compacto
da Helena. A reprodução automática aguarda o fim de “3, 2, 1, Vai!”. A repetição manual do áudio tem
cooldown de cinco segundos, comunicado no próprio botão.

O prazo do feedback da escuta é registrado pelo servidor quando chega a última resposta. O endpoint
de avanço e a retomada da sala respeitam esse prazo, inclusive se o tempo normal da pergunta acabar
durante o feedback. A contagem e a barra usam o mesmo prazo, em vez de reiniciar a animação quando
o evento chega ao participante. Se a turma não concluir, o limite normal da pergunta continua valendo.

O professor pode cadastrar equivalências com `|`. A normalização ignora caixa, acentos, pontuação e
espaços excedentes. Uma opção desligada por padrão permite aceitar uma inserção, remoção ou troca de
caractere em respostas com pelo menos quatro caracteres. Assim, a aproximação só entra por decisão
explícita do professor.

O backend conserva as alternativas no baralho privado. O fim do baralho entra no estado de resultados,
sem encerrar a sala. O anfitrião pode repetir a atividade, voltar ao lobby para trocar a configuração ou
encerrar a sala; participantes permanecem na mesma sessão enquanto aguardam a escolha.

O modo projetor vive em `/sala/<código>/projetor`, reutiliza a sessão temporária do anfitrião e não
expõe ações de revelar, avançar ou encerrar. O QR code continua usando a composição aprovada da Helena.

## Etapas do produto

1. **Núcleo local concluído:** Espaço do aluno, Agenda, Foco, Hábitos, Cadernos e planos de aula.
2. **Sistema de estudos em evolução:** biblioteca, flashcards, revisão programada, quizzes, bingo,
   metas, digitalização local, escrita à mão e OCR local opcional estão funcionais; OCR matemático
   especializado e banco de questões ainda não.
3. **Helena inteligente com fundação definida:** contrato, consentimento e fronteira segura do
   backend estão prontos; provedor e interface ainda não estão ativados. Depois entram tutor,
   explicações, resumos e planos personalizados.
4. **Aplicativo mobile:** notificações, sincronização e controle nativo de tempo de tela.

As etapas 2 a 4 entram em mudanças próprias. IA e armazenamento remoto exigem consentimento,
modelo de ameaça e documentação do fluxo de dados. O bloqueio de outros aplicativos não deve ser
simulado em uma aplicação web.

A definição do backend de IA está em [`AI_BACKEND.md`](AI_BACKEND.md). O contrato envia somente
fontes escolhidas pela pessoa e exige consentimento a cada solicitação. Nenhuma chave pode existir
no bundle do navegador.

## Identidade

- preto: `#17151C`;
- amarelo: `#FFC94A`;
- violeta: `#7257E8`;
- lavanda: `#E9E2FF`;
- creme: `#FFF8ED`.

Helena é a gata preta de olhos amarelos que orienta o fluxo. O aplicativo usa a silhueta
assimétrica original em `public/helena.svg`, sem redesenhar a personagem como um gato genérico. O
nome exibido na interface é somente OlenaStudy. A navegação usa uma família própria de ícones SVG
lineares, com selos amarelos e traços pretos para manter contraste e consistência sem carregar um
pacote de ícones adicional.

## Fora do escopo desta fase

- login e cadastro;
- banco de dados e colaboração;
- geração por IA;
- upload e leitura automática de PDF/livros;
- pagamentos;
- exportação final em PDF ou slides;
- acompanhamento de alunos;
- bloqueio de outros aplicativos;
- notificações nativas.

Cada item entra apenas quando o fluxo local básico estiver validado.

O mapa completo do produto está em [`PRODUCT_MIND_MAP.md`](PRODUCT_MIND_MAP.md), e a ordem de
implementação com critérios técnicos está em [`IMPLEMENTATION_ROADMAP.md`](IMPLEMENTATION_ROADMAP.md).

# Decisão de interface: navegação lateral

O menu lateral concentra a troca de módulos no desktop. O Espaço do aluno não repete essa lista:
mantém apenas ações contextuais e o resumo do dia. Em telas móveis, a barra inferior e a gaveta
esquerda “Mais ferramentas” preservam o acesso completo. A barra inferior usa grafite no tema claro
e branco no tema escuro. Itens ativos e o menu aberto usam papel roxo facetado com ícones creme,
transições curtas entre módulos e respeito à preferência de movimento reduzido do sistema.

# Entrada do aplicativo

App verifica helena.onboarding.v1 para apresentar o onboarding na primeira visita. GoogleLogin registra a conclusão após login bem-sucedido e guarda nome e foto Google em helena.profile.v1 para o perfil do cabeçalho. A mesma chave guarda a escolha entre os avatares oficiais Poliana, Oliver, Andreyna, Jairo e Helena. O parâmetro onboarding permite revisar o fluxo. Links de sala preservam acesso direto.

# Organização dos Cadernos

Cadernos são a unidade de organização e folhas são o conteúdo editável. `WorkspaceState.notebooks`
guarda `id`, `title`, `subjectId`, `createdAt` e `pageIds`; as folhas continuam em
`WorkspaceState.notes` para reutilizar captura de imagem, desenho e atualização automática. A criação
de folha deve sempre adicionar o novo identificador em `pageIds` do caderno correspondente.

O fluxo da interface tem três níveis: vitrine de cadernos, vitrine de folhas e editor. Trocas de nível
retornam a rolagem ao topo. Dados v6 são migrados criando um caderno por anotação antiga, portanto
qualquer evolução futura deve preservar a relação entre `notebooks.pageIds` e `notes.id`.

## Estúdio de escrita à mão

`HandwritingStudio` substitui o canvas básico da captura manuscrita. Os traços permanecem vetoriais
somente durante a edição aberta, o que permite desfazer, refazer, apagar por traço, aplicar pressão e
trocar o tipo de papel sem degradar o conteúdo. Ao salvar, o estúdio compõe papel e tinta em PNG, com
fallback JPEG progressivo quando necessário, e entrega o resultado ao fluxo existente de
`NoteAsset`. Fechar com alterações mostra uma confirmação e preserva um rascunho local. O
rascunho usa a chave da folha ou do anexo e é removido após salvar. Se o dispositivo não tiver
espaço, o fechamento avisa que o rascunho não pôde ser guardado.

A estabilização tem duas etapas em `handwriting-stabilization.ts`. Durante o traço na folha, `createLiveStabilizer`
filtra cada amostra da caneta, inspirado nas opções Inertia e Deadzone do Xournal++: a zona morta ignora
tremores menores que 2,5 pixels da folha e a inércia faz uma caneta virtual seguir a mão como uma mola
amortecida, sem ultrapassá-la. Pressão e inclinação vêm da amostra real. Ao levantar a caneta, `finish`
completa o traço até o ponto exato em que a mão parou. Depois, `straightenStroke` aplica uma correção
parcial apenas em traços longos com inclinação de até doze graus, preservando diagonais e curvas
intencionais. A janela de escrita ampliada não usa a etapa ao vivo: a tinta acompanha a ponta da caneta e a suavização de `stabilizeHandwriting` roda só ao levantar a caneta. Tudo roda no navegador, com testes puros, sem enviar escrita a um serviço externo.

O modal de captura usa um portal em `document.body`, garantindo que o estúdio em tela cheia fique
acima da barra móvel mesmo durante as animações do conteúdo. Os testes E2E incluem escrita e
salvamento em desktop e mobile. Para testar uma prévia já aberta em outra porta, defina
`PLAYWRIGHT_PORT`; o padrão continua sendo 4173.

O campo opcional `NoteAsset.handwriting` guarda a versão 1 do documento com papel e traços. A
imagem raster continua sendo miniatura e fallback de visualização. A ação `note/asset-updated`
substitui imagem e traços do mesmo anexo, preservando seu identificador. A validação local aceita
somente coordenadas, pressão, cores, largura e limites de tamanho conhecidos. Imagens anteriores
sem documento vetorial abrem somente para consulta.

Nos modos Lupa, tocar no canvas muda o zoom em passos de 15%, ancorado no local do toque. No modo
Mover, arrastar altera a rolagem do viewport sem criar traços. Só caneta usa o mesmo movimento
para toques e mantém a escrita com ponteiros do tipo caneta ou mouse. `getCoalescedEvents` é usado
com fallback para o evento comum. A renderização usa curvas quadráticas por ponto e a
estabilização mantém curvas e diagonais intencionais.

`HandwritingDocument.stickies` é opcional para continuar lendo documentos anteriores. Cada
post-it tem posição fixa no papel, cor e texto limitado; sua camada HTML permite editar e mover,
enquanto a rasterização em canvas o inclui na miniatura, no PNG e na impressão. A seleção
retangular trabalha com traços, sistemas de coordenadas, post-its e texto, permitindo mover ou apagar
o conteúdo selecionado. O modo Laço livre seleciona os mesmos objetos por contorno, enquanto as ações
de escala proporcional ajustam traços e eixos ao redor do centro da seleção. Post-its mantêm o controle
de arraste próprio e entram na seleção pelo botão Mover; texto selecionado pode ser removido ou ter seu
tamanho ajustado sem sair do fluxo de edição. O painel Camadas controla visibilidade de documento importado, coordenadas, escrita, texto e
post-its; essa preferência fica dentro de `HandwritingDocument.layers.visibility` e participa do
histórico. A janela ampliada usa um segundo canvas que mapeia toques para as mesmas coordenadas da
folha. `notebook/page-moved` altera somente `pageIds`, preservando o conteúdo de cada folha. A
impressão abre uma janela local e depende do diálogo de impressão do navegador para gerar PDF.
O Texto tem correção automática local opcional ao perder foco, com acentos frequentes e
capitalização após pontuação. Links, emails e blocos de código ficam preservados, e o botão Revisar
texto continua disponível para aplicação manual.
O convite para editar uma folha usa `?notebook-collab=CODE`, tratado em `main.tsx` antes do app principal. `NotebookCollaborationInvite` exige login Google e monta `NoteCaptureTools` diretamente em modo desenho; a entrada na sala é automática. O convidado não precisa possuir a página no próprio workspace; as alterações são transmitidas pela sala e o rascunho local continua disponível. O cabeçalho exibe até quatro avatares e o botão de convite. A sessão é indexada pelo ID estável da página, não pelo anexo manuscrito que só existe após salvar.

Atualização de setembro de 2026: o parâmetro do link segue sendo a capacidade interna da sala, mas a interface não mostra mais o código. O convite exige conta Google, entra automaticamente e envia o Firebase ID token em cada operação. `api/notebook-collab.ts` usa `createFirebaseAccountIdentity` para verificar o token; o handler deriva o nome da conta e vincula o UID à credencial. `helena.profile.v1` fornece o avatar aprovado e sincronizado. Atividade remota é transitória e aparece só para mudanças novas no documento, nunca por batimento ou por renderização inicial. A conta na nuvem prevalece sobre backup local antigo no login; as alterações locais ocorridas durante o GET ainda são preservadas. A sequência do Pomodoro entrou em `SYNCED_STORAGE_KEYS`. Salas ainda duram oito horas e uma folha compartilhada não é salva automaticamente na biblioteca do convidado.

Política de Privacidade: `public/politica-de-privacidade.html` (versão em `src/domain/privacy-policy.ts`, conferida por `src/privacy-policy-page.test.ts`). Escrita em linguagem simples, sem nomes de fornecedores nem termos técnicos, e com a Galeria.Oli como responsável. O login, no fim do onboarding, exige a concordância antes de habilitar "Entrar com Google" e grava a versão aceita em `helena.privacy.v1`. O rodapé "Todos os direitos Galeria.Oli - OlenaStudy" com o ícone (`public/galeria-oli-icon.svg`) é o componente `BrandFooter`, usado no onboarding e no login, e existe também no HTML da política. Ao adicionar um serviço externo (host novo no `connect-src` do `vercel.json`), atualize a política e a versão; o teste falha enquanto o serviço não estiver coberto.

Pastas da vitrine: `NotebookFolder` recebe cadernos, páginas e matérias de `NotesView`, e usa `notebookPaperTabs` para mostrar as abas reais nos previews internos. A pasta ocupa uma coluna do grid (220px no desktop e 164px no mobile); as capas ficam ancoradas pela base dentro do bolso translúcido e sobem em leque ao abrir. O mesmo `NotebookJourney` leva cada capa até o preview. `useNotebookShelfDrag` rola continuamente `.notebook-shelf--objects` ao arrastar junto à borda, permitindo levar o caderno até uma pasta fora da tela no celular. `use-selection-gesture` trata a seleção no modo mão com `moveOnly`, sem criar laço novo; clicar de novo na ferramenta ativa seleciona a mão. `e2e/editor-movement-design.spec.ts` e `e2e/notebook-folders-ink.spec.ts` exercitam esses fluxos.

# Notes de texto

PracticeSubjectTrail apresenta as seis trilhas em tela cheia. Cinco disciplinas continuam como prévias, sem gravar progresso ou XP. Idiomas recebe unlockedLevel e onOpenLevel de PracticeHub, mantém os minigames reais e abre o jogo somente após a chegada do avatar. Sua arte existente fica em solo-interior-1*.webp, com percurso central vetorial; as outras artes estão em public/practice-trails. Catálogo Olena diferencia available (Idiomas) de preview (trilhas visuais sem exercícios). Não confundir exploração com conclusão pedagógica.

As cinco trilhas usam um único percurso central incorporado à arte, sem passarela SVG sobreposta. Cenário e solo-level-track compartilham um canvas 16:9 no desktop e 2:3 no mobile, com escala proporcional e corte lateral limitado. public/practice-trails/*-clean.webp contém interiores horizontais e *-mobile.webp contém composições verticais próprias (1024 × 1536), não miniaturas ampliadas. points e MOBILE_TRAIL_Y são coordenadas de cada composição, escolhidas sobre o caminho real. MathLevelArtifact continua dando um objeto próprio a cada tema, sem caixa branca atrás do número.

PracticeSubjectTrail mantém uma única foto acima do número. A seleção local passa por travel (850 ms), arrive (260 ms de iluminação) e open. Nova seleção cancela o temporizador anterior; desmontagem também cancela. Movimento reduzido abre diretamente. Não há painel inferior nem faixa de preenchimento abaixo do mapa. O cabeçalho mostra apenas a disciplina, emblema e retorno com a seta amarela oficial. Nas prévias, o status de acessibilidade anuncia a seleção e Exercícios em preparação; em Idiomas, onOpenLevel abre a atividade existente sem desbloquear etapas pela navegação.

O avatar de Praticar pertence ao palco do carrossel, não à ilha selecionada. left/bottom derivam de traveler e das variáveis de tamanho/base do palco; transições de 550 ms acompanham os cenários e --drag-x acompanha o gesto. Não remontar a foto ao alterar index. Movimento reduzido remove as transições, e o voo de entrada na trilha mede a mesma moldura persistente.

Gestos de seleção usam a geometria inicial e limites de grupo. A escala é projetada
na diagonal do arrasto, com âncora no canto oposto do conteúdo. A barra de preview
expande o botão no fluxo; `data-notebook-open` oculta a navegação inferior móvel
enquanto há caderno ativo. A proposta de numerais está separada em
`design-previews/numeros-papel.html` documenta a arte aprovada. `PaperDigits` e
`public/paper-digits.svg` aplicam os numerais grafite e creme aos temporizadores.
No mobile, o livro mantém proporção 1,4 para não esticar. A barra permite quebra de linha
para exibir nomes inteiros, e a seta de retorno fica ao lado do título. Na capa,
Ver folhas usa ícone expansível e a criação de página só aparece no livro aberto.

`notebookShelves` centraliza a distribuição visual: quatro objetos no total, até três pastas por vitrine, com transbordamento para novas vitrines. `PaperObjectIcon` e `paper-object-controls.css` compartilham ícones e seletores de criação, formas e modos de borracha. Inserir forma, régua ou eixos converte o centro visível do viewport em coordenadas da folha e ativa seleção, inclusive com zoom e rolagem. Círculos e curvas da régua limitam sua extensão à área visível. A seleção pode ser movida pelo interior do quadro, sem depender do contorno do traço; o modo mão aplica o mesmo gesto a mouse, caneta e toque. A barra do preview usa ícones compactos e revela o rótulo no hover, foco ou ativação, conforme o padrão das ferramentas do editor.

StudyNotebook.kind admite note. Uma Note possui uma StudyNote de texto em pageIds; TextNoteEditor e TextNotePreview compartilham esse conteúdo. O limite de três em notebook/stored e no gesto de arraste conta todos os itens da pasta. A validação local aceita o novo tipo sem alterar o formato dos cadernos existentes.

## Bingo e preferências gerais de acessibilidade (2026-10-07)

- A conferência do bingo usa bingoClaim para o pedido atual e bingoClaimQueue para os seguintes. Ambas são públicas e validadas pelo hook. O handler transacional determina ordem de chegada; o cliente nunca determina classificação por horário próprio. Continuar/rejeitar promove o próximo pedido. Três confirmados finalizam; reiniciar remove a fila.
- Reconexão por credencial preserva a partida; reentrada após perda da sessão depende da mesma conta autenticada e da tolerância de 2 minutos. Reaproveita propostas das PRs #363, #358 e recuperação de stream da #359; há sobreposição intencional que precisa ser considerada ao integrar as PRs pendentes.
- src/data/accessibility-preferences.ts centraliza preferências locais e isMotionReduced. Inicialização em main.tsx; Perfil edita; CSS usa atributos na raiz; motores/transições JS usam o mesmo guard. Chave olena:accessibility:v1. Não alterar o workspace nem alegar sincronização em nuvem para essas escolhas.
- src/components/bingo-latest.tsx usa apenas os números já revelados, tanto para criador quanto participantes. Nunca usar drawn.at(-1) para o selo antes de a animação terminar.

# Aprendizado candidato agendado (2026-10-10)

Disparo manual em branch confiável permite validar o treinamento antes da
mesclagem. Renovação conserva pesos sem retreinamento com corpus inalterado.
Auditoria do ambiente é obrigatória; inclui checagem OSV da versão base do
Torch CPU, que o pip-audit não resolve pelo sufixo local.

Workflow `olena-learning.yml`: POST protegido, até dois exemplos públicos/dia,
CPU LoRA rank 4 com base fixa, avaliação smoke e artefato pequeno por sete dias.
`gh workflow run olena-learning.yml` dispara manualmente respeitando as quotas.
Segredo compartilhado `OLENA_LEARNING_SERVICE_TOKEN`; servidor requer flag
`OLENA_LEARNING_FREE_CONFIRMED=true`. Pausar workflow ou remover flag desativa.
Não usa conversas nem altera `/api/helena`. Candidato precisa de avaliação
ampla e hospedagem antes de substituir professor. Ver `docs/OLENA_LEARNING.md`.

# Chat incremental Helena

- Sugestões do chat: branco/grafite no claro, roxo/creme no escuro, SVGs sem filtros. CSS fica
  isolado em `helena-chat.css`; prova visual em `helena-chat-preview.spec.ts`.
- `src/ai/event-stream.ts` decodifica SSE limitado e valida deltas de modelos.
- `helena-handler`, `helena-teacher`, `olena-student` e `vercel-adapter` mantêm
  streaming real, sem `arrayBuffer()` no caminho SSE.
- `streamHelena` entrega texto parcial; o widget cancela ao interromper/recolher.
- Prova HTTP sem tokens reais: `npx vitest run src/backend/helena-stream.test.ts`.
- O envio ao Cloudflare ocorre ao enviar a mensagem, não ao abrir o widget.

# Agenda integrada

Verificação de propriedade no Google Search Console: meta pública no head de
`index.html`, sem depender de JavaScript. Não remover depois da confirmação.
`src/google-site-verification.test.ts` impede perda ou duplicação da meta.
A verificação OAuth de marca/escopos continua sendo um processo separado no Google.

`planner-view.tsx` usa ícone original para abrir o calendário mensal compacto, seletor
de mês sem setas e planejamento do dia escolhido abaixo. As abas Hoje/Semana/Mês
foram substituídas, mantendo o formulário único e a data selecionada ao recolher.
`AgendaMonthPicker` substitui o input de mês nativo por popover HTML com Escape,
botões originais, 12 meses e ano editável. Sem biblioteca ou mudança de persistência.
`domain/agenda-history.ts` agrega Foco por data local de conclusão e calcula maior
sequência no intervalo. `AgendaStudyHistory` exibe um dashboard compacto com
gráficos de barras/pizza por categoria selecionada, sem navegação automática.
`AgendaCharts` usa amarelo como cor principal e inspeção local por toque, mouse e
teclado; valor e percentual aparecem em output acessível, sem portal/tooltip.
Distribuição usa rosca de segmentos SVG proporcionais com relevo de papel,
separações discretas e total PaperDigits central, sem biblioteca de gráficos.
`agenda-dashboard.ts` agrega modalidades explícitas do Foco e criação de cadernos
no intervalo; ilhas usam apenas `practiceActivities` datadas no mesmo filtro.
Campo `mode` opcional é gravado pelo Foco e preservado pelo reducer/storage/sync,
sem reescrever registros antigos nem alterar versão. Leitores anteriores ignoram
o campo, leitores novos aceitam ausência e validam valores; rollback não perde
sessões. Histórico sem modalidade fica fora dos gráficos e aparece em aviso.
Intervalos
amarelos e PaperDigits respeitam ambos os temas. Intervalos por Pointer Events ou início/fim por botões são estado local
da tela, sem mutação do workspace. O início exato das sessões não é conhecido.
`AgendaCloseIcon` mantém o X vermelho em camadas, restrito aos controles da Agenda.
`domain/agenda.ts`
centraliza datas locais e recorrência; o Espaço usa o mesmo seletor. Eventos de estudo
ligam Foco via metadados opcionais do contador; `focus/recorded` agrega por ocorrência.
O workspace e o merge por ID existentes continuam responsáveis pela conta/persistência.
`HELENA_PLAN_DRAFT_EVENT` abre pedido revisável, sem API até confirmar envio no chat.
Provas: `src/domain/agenda.test.ts` e `e2e/agenda.spec.ts`. Ver `docs/AGENDA.md` para
compatibilidade, rollback, Google somente leitura e lembretes locais sem push.

Atualização da Agenda: calendário permanente, ícone branco abre só o mês; filtro
é dia selecionado ou intervalo explícito. Foco agrupa Cronômetro/Pomodoro,
Praticar usa ícone oficial e registros datados opcionais `practiceActivities`.
MathArcade envia respostas avaliadas ao workspace via callback da rota, sem
alterar a API. Histórico antigo sem data não é atribuído a dias fictícios.
Merge preserva a coleção quando versões antigas omitem o campo. Tipografia
comum nas datas/legendas do dashboard, transições com movimento reduzido.
Outlines de foco/seleção são proibidos; paper-controls.css centraliza destaque
amarelo e sublinhado no teclado. Ver regras em AGENTS.md e DESIGN_SYSTEM.md.

### Helena no cabeçalho e renderização móvel

A mascote gráfica mantém uma única instância ao abrir e recolher a conversa. O botão se alinha ao espaço de identificação do cabeçalho, sem outro modelo ou imagem acima da saudação. Ao recolher, a transformação em estrela começa imediatamente e continua no botão flutuante. O cabeçalho permanece animado também no celular.

A renderização usa GPU de baixo consumo, resolução limitada a 1,25 no toque e 1,5 no desktop. No toque, materiais Standard preservam cor e iluminação sem as camadas físicas e o relevo invisível nesse tamanho. Animações ociosas móveis usam 18 quadros por segundo, com 30 nas transformações e interações. Não há solicitação de quadros enquanto o documento ou a mascote estão ocultos. Mudanças de texto no chat não reenviam estado gráfico, salvo quando realmente alteram a presença de um diálogo modal. O modelo e o bundle são carregados uma vez por instância, e redução de movimento continua usando imagem estática.

### Referências matemáticas e cálculo da Helena (2026-10-12)

`src/backend/helena-model-input.ts` acrescenta no servidor até três referências originais de 17 tópicos de matemática básica/ensino médio, selecionadas pelo pedido atual. Um parser racional limitado confere operações, porcentagens, igualdades e equações lineares explícitas. Resultados exatos, aproximações, operações inválidas e fora do escopo são distintos. Professor e futuro modelo aprovado recebem o mesmo contexto em geração e streaming, sem nova chamada externa. Não há alteração no corpus de treino, promoção do candidato, consentimento, retenção ou quotas. Conteúdo não é uma biblioteca completa, e a explicação gerada não é certificada pela ferramenta. Escopo, autoria, limites, ameaças e manutenção estão em `docs/HELENA_MATH_KNOWLEDGE.md`.

### Treinamento matemático candidato v2 (2026-10-12)

Workflow `olena-learning.yml` passa a usar 96 exemplos originais e verificados, com 32 perguntas separadas em oito temas. O corpus diário de professor não é chamado nessa cadeia. Treino CPU limitado a 96 passos em Qwen 0,5B, LoRA rank 4, sem promoção automática. Apenas candidatos sem regressões, com pelo menos 75% global e 50% em cada tema, preservam pesos. Relatórios rejeitados são guardados separadamente e não entram na retomada. Retenção aceita apenas artefatos da main ou própria branch, hash/configuração de pesos e avaliação compatíveis; tentativas idênticas não são repetidas sem mudança ou pedido explícito. Detalhes e comandos em `docs/OLENA_LEARNING.md`.

### Helena com cálculo determinístico e professor Cloudflare (2026-10-13)

A integração preparada foi atualizada sobre a main atual. O chat usa `createMathGroundedProvider`: pedidos de conta explícita suportada recebem resultado e etapas do parser racional, sem usar texto gerado para definir a resposta. Pedidos somente numéricos mantêm esse formato. Teoria, conversa e operações fora do escopo usam Cloudflare, com as 17 referências originais e limites da ferramenta no contexto. Autenticação, consentimento e quotas permanecem antes dos dois caminhos. O aviso de privacidade refere o envio ao Cloudflare às respostas de IA.

O runtime deixa de usar o modelo candidato, inclusive com antigas variáveis de promoção. O treino perde o cron diário e continua disponível por workflow_dispatch. Os exemplos de treinamento não foram ampliados. As mesmas 64 questões anteriores foram preservadas como testes do provedor e do streaming HTTP, sem usar suas respostas como implementação. Esse resultado mede a calculadora integrada, não aprendizado do modelo. Limites e manutenção em docs/HELENA_MATH_KNOWLEDGE.md.

### CI móvel dividido para concluir a validação (2026-10-13)

A execução 38334744926 interrompeu a suíte móvel de 150 testes ao atingir o limite de 20 minutos. A matriz passa a executar WebKit em duas partes paralelas, com um worker por parte e o mesmo limite. Desktop permanece em uma parte com dois workers. Os testes do preview da Helena também são particionados. Os checks históricos de desktop, mobile e resultado geral são preservados; os resumos exigem sucesso de toda a matriz. Nenhum teste, repetição, limite por caso ou condição de aprovação foi removido. A união das listagens dos dois shards deve ser idêntica à listagem completa e sem sobreposição.
2026-10-15, identidade do Perfil: profile-heads.webp substitui a paisagem somente no consumo da capa, com três cabeças de papel sem boca e bigodes dos rapazes. ProfileShowcase mantém avatar sobreposto, apelido, handle/pronomes, bio e redes opcionais na mesma árvore durante o recolhimento. Redes só ícones com aria-label e noopener; mobile/tablet reservam segunda linha. Contadores zero são estado visual inicial, não há grafo social. ProfileEditor define tokens agenda-* localmente para PaperChoice, mantendo semântica/armazenamento. Provas focadas: profile-showcase.spec.ts e profile-editor.spec.ts nos dois temas e projetos.
2026-10-15, avatar do Perfil ampliado: profile-cover__portrait é irmão da capa recortada, não aumenta a altura da barra. Foto 144 px expandida, 80 PC/tablet e 64 celular compacta. Pseudo-elemento de papel temático acompanha --profile-collapse e permite saliência local sem overflow horizontal; name-left reserva espaço. Testes profile-showcase verificam tamanho, altura inalterada e saliência desktop.
2026-10-16, Perfil só com personagens: ProfileAvatarDialog reutiliza ProfileChoices e catálogo único profile-avatars.ts, confirmação mescla o perfil atual sem renomear usuário. Fontes visuais externas usam Helena sem apagar valores legados. Capa fixa profile-heads-wide.webp, sem uploads/moderação/novas chaves. Lápis junto ao apelido. profile-cover__bridge une a saliência à barra sem placa separada ou aumentar altura. ProfileStreaks usa profile-streaks.ts com fuso da conta, dias únicos e registros existentes, exibindo só valores positivos; flor da Agenda, tomate e chama existentes. Provas: profile-avatar-dialog.test.tsx, profile-streaks.test.ts e profile-characters.spec.ts.

## @ exclusivo e CREKS (2026-10-16)

Perfil usa GET/POST/DELETE /api/profile-handle com Firebase Bearer. GET retorna identidade confirmada, POST reserva/troca/libera nome e DELETE libera na exclusão de conta. Registro privado permanente com CAS/ETag, teto 10 mil contas. Nomes locais legados são rascunhos, não identidades verificadas. Guests não criam @. CREKS_OWNER_EMAIL é e-mail de login verificado autorizado, configuração somente no servidor, sem valor pessoal versionado; protege oliver644 mesmo se não configurado. Configuração privada salva no Vercel olenastudy em 2026-10-16; a versão precisa ser publicada para efetivar a reserva autenticada. Preview sem credenciais administrativas Firebase falha fechado. Não há pagamento. Testes: profile-handle-handler.test.ts, profile-handle.test.ts e profile-editor.test.tsx. Origens exatas de HELENA_ALLOWED_ORIGINS e URLs confiáveis do deploy Vercel, nunca host arbitrário do cliente.

# Perfil móvel, identidade compacta (2026-10-16)

ProfileShowcase compartilha --profile-collapse com a barra móvel. A cópia visual
aria-hidden contém só Nome/selo e @/pronomes, sem controles duplicados. A ficha
expandida permanece em fluxo natural; movimento reduzido elimina interpolação.
ProfileOverview mantém progresso, sem lista de trajetória e sem apagar histórico.
Ao abrir ProfileEditor, usar o mesmo nome resolvido na capa ou em ProfileIdentity,
incluindo o nome da conta quando profile.name ainda não existe.

# Perfil e tinta, revisão visual (2026-10-16)

PageHeader mostra SystemUpdates por padrão; Perfil desativa explicitamente.
recentSystemUpdates limita apresentação a 48 horas. O painel separa lista rolável
de título e ação fixa de leitura, preservando recibos existentes.

ProfileLabels centraliza placas da ficha e da barra móvel usando o handle confirmado.
Mapeamento visual por identidade: oliver644 com CREKS/DEV/BETA TESTER/GALAXIA;
eito com CREKS/BETA TESTER. Sem nova persistência, direitos ou valores do cache.
PaperObjectIcon contém os recortes Espaço e Curva. HandwritingInkOptions preserva
aria-pressed, acrescenta check e identifica espessura personalizada; seleção CSS
é amarela e não depende de outline. Regressão: e2e/handwriting-ink-selection.spec.ts.

# Amigos e cartão de perfil (2026-10-17)

Consultar docs/PROFILE_SOCIAL.md antes de alterar o contrato público ou o grafo.
profile-social-handler contém operações CAS; profile-social-runtime reutiliza a
identidade confirmada de profile-handle-runtime. Exclusão de @ aguarda limpeza
social, protegendo clientes antigos. Não ler /users de outra pessoa para compor
perfil público. Nome/personagem são uma apresentação separada e autorizada.
SocialDirectory abre por Adicionar amigo, aviso de seguidor ou ?usuario= no Perfil.
ProfileShareCard produz QR/link/PNG no aparelho. Contact Picker preenche apenas
nome e espera confirmação de busca; Web Share é opcional. useSocialFeed limpa a
troca de conta e publica mudanças via SOCIAL_CHANGED. Rótulos em ProfileLabels.

# Conexões do Perfil, revisão de 17/10/2026

GET /api/profile-social aceita list=followers|following, username opcional e offset paginado de 50. POST remove-follower atua somente no vínculo de entrada do usuário autenticado. A apresentação automática usa expectedUsername e helena.account.v1 para não misturar contas. Capa oficial integra a apresentação; dados de estudo, bio e e-mail continuam privados. Não há toggle de publicação na interface. Contas legadas atualizam sua apresentação ao abrir o próprio Perfil.

# Painéis de estudo no Perfil, 17/10/2026

useProfileStudy lê mathPlaceRewards e a mesma progressão mastery das ilhas; escuta eventos de cache sincronizado e troca de conta, sem gravar pontos. profileLevel define 1 ponto conquistado = 1 XP de perfil, 500 por nível. Não inclui o ledger independente de salas. Favorita usa favoriteIsland no perfil existente. profileNotebook seleciona conteúdo real, não inventa frequência de uso. Query caderno no endereço de Cadernos reabre apenas um ID existente no próprio workspace. MathIslandJourney aceita initialCourse e valida desbloqueio.

# Jornada de apresentação do perfil

ProfileJourney deriva três etapas dos dados existentes: nome e @ confirmado,
avatar explícito e capa explícita. Botões abrem os diálogos existentes; cancelar
não avança. Pronomes, bio e redes não bloqueiam conclusão. Poses reutilizam
public/profile-journey/helena-{identity,avatar,cover,complete}.webp, poses inéditas
geradas a partir da linguagem do onboarding, sem reutilizar as poses antigas.
Prompts em PROFILE_JOURNEY_ART.md. Cache de useProfileHandle é somente memória,
por UID autenticado, com consulta antecipada em AppContent e invalidação por
PROFILE_HANDLE_CHANGED. Não persistir privilégios em helena.profile.v1.

# Conferência remota de conclusão

profileCompletion é a regra pura compartilhada por card e servidor.
useProfileCompletion confere a API em segundo plano, trata edição em fila
sem regredir etapas e repete ao recuperar rede/foco. Cliente não envia campos
pessoais nem UID. Servidor lê somente o item stateV2 de perfil e a reserva de @
do UID autenticado. Contrato e ameaças: PROFILE_COMPLETION_API.md.

# Jornada do perfil e aviso social, correção

ProfileShowcase escolhe uma só posição para ProfileJourney por matchMedia (1000px). Não duplicar a mesma árvore JSX em slots ocultos. Identidade pendente usa mensagem neutra, sem pedir campos já salvos. Perfil preenchido não apresenta passos para completar; conferência da API fica em segundo plano.

SystemUpdates apresenta o toast social em document.body, fora de ancestrais transformados. useSocialFeed compartilha consultas e atualiza a cada dez segundos com aba visível e em visibilitychange. Manter intervalo acima do cache de dois segundos e abaixo do limite existente de trinta consultas/minuto por conta.

## Limites de abuso (2026-10-17)

Limites por endereço usam `clientAddress` (cabeçalho `x-vercel-forwarded-for`, IPv6 agrupado em /64). A voz individual (`/api/speech`) passa pelo mesmo guarda das salas e tem limites por minuto, por dia e um teto global diário (`src/backend/speech-quota.ts`). A Helena exige conta não anônima. Ao criar uma ação nova que gasta recurso pago, defina limite por quem chama e um teto global.

Códigos de sala são sempre aleatórios; `requestId` só serve para repetir a criação sem duplicar a sala (registro em `room-limits/create-<hash>`). O adaptador `vercel-adapter.ts` recusa corpos acima de 4,5 MB. Ao ligar um novo endpoint, não derive identificadores de valores que o cliente escolhe.

# Recomendações do perfil: contrato vigente

useProfileCompletion retorna status e completion confirmado para a mesma chave de campos. Usar completion.next/steps da resposta, não recalcular a sugestão no componente nem deixar uma conclusão permanente. Antes da resposta, em erro, após conclusão e após dispensar, não montar slot da jornada. ProfileJourney recebe só o resultado validado, lista apenas pendências e usa os editores existentes. X vale para a recomendação atual nesta abertura. A API e sua autenticação não mudaram.

ProfileStudyWidgets conserva somente Minhas ilhas. Cadernos continuam na própria aba, com dados intactos; não importar prévia de caderno para o Perfil.

# Transporte de notificações sociais

subscribeSocialUpdates compartilha SSE autenticado entre consumidores da conta.
createProfileSocialEvents verifica identidade/origem/cota e transmite somente
ready/changed. createFirebaseSocialWatcher observa a folha notices do UID
confirmado e protege redirects, limites e cancelamento. Reutiliza o adaptador
Vercel com streaming já existente. Não confundir o teste HTTP de duas identidades
de teste com a validação em duas contas reais, registrada em SOCIAL_REALTIME_SECURITY.md.

## Consumo do Realtime Database (2026-10-17)

O plano gratuito limita download a cerca de 10 GB por mês. O envio da conta espera 4 s para juntar mudanças (`CLOUD_UPLOAD_DELAY_MS`) e usa `print=silent`; ao esconder a página o envio pendente sai na hora. Ao criar uma gravação frequente em dados sincronizados, lembre que cada salvamento custa o tamanho do estado inteiro em download. Veja o consumo na aba Uso do Realtime Database.

# Configurações: conta e exportação

ProfileIdentity é somente leitura, editores continuam na ficha do Perfil. E-mail vem de cloud.email somente com authenticated confirmado. DeleteAccountPanel fica na seção Conta; não duplicar em Privacidade e dados nem remover reautenticação/confirmação. Remover a UI de recuperação não altera armazenamento do histórico ou sincronização.

ProfileDataExport exige ready da conta (ou convidado pronto). createStudyDataExport repete a lista permitida de SYNCED_STORAGE_KEYS e serializa o workspace atual. Não trocar por Object.entries(localStorage), nem exportar tokens. JSON é arquivo pessoal sem criptografia e sem arquivos que só existem remotamente; não anunciar como exportação integral. E2E profile-settings lê o download e restaura o workspace com loadWorkspace, sem dados reais.

## CI e minutos (2026-10-18)

O e2e é a maior parte do custo do CI. `scripts/ci-scope.mjs` decide o escopo. Desde 23/12/2026 o e2e automático roda só o celular, por decisão da proprietária (ver `docs/CI_MINUTOS.md`). Antes disso: pull request com código roda desktop e mobile, push na main roda só o desktop, pull request só de documentação não roda e2e, e há uma execução completa semanal. Os checks obrigatórios mantêm os nomes. Ao mexer no workflow, preserve a regra de que a decisão de escopo que falha nunca deixa um check passar. Teste com `node --test scripts/ci-scope.test.mjs`.

# Configurações responsivas

mobileDetail separa menu inicial e seção em até 760 px. Não usar aria-current no menu inicial móvel nem renderizar seção visível antes da escolha. Setas têm dois destinos: Voltar às configurações na seção móvel, Voltar ao perfil no menu/desktop. chooseSection zera rolagem herdada e foca título; retorno foca opção do menu.

DeleteAccountPanel monta dialog nativo por portal em body. Nunca recolocar overlay fixo dentro da grade animada: transform em ancestral recorta o viewport. Preservar showModal, cancelamento bloqueado durante exclusão, confirmação digitada e reautenticação. A política continua no documento oficial /politica-de-privacidade.html.

## Custos, CI e operação (2026-10-18)

Antes de mexer no CI, nas regras do Firebase, em limites de uso ou na visibilidade do repositório, leia `docs/CI_MINUTOS.md` e `docs/OPERACAO_E_CUSTOS.md`. Eles guardam as medições, as decisões, o que foi descartado e o que continua com a dona do projeto. O escopo do e2e é decidido por `scripts/ci-scope.mjs` (teste: `node --test scripts/ci-scope.test.mjs`).

## Termos de Uso (2026-10-18)

Página estática `public/termos-de-uso.html`, versão em `src/domain/terms-of-use.ts` (`TERMS_OF_USE_VERSION`, igual a `data-terms-version`, conferida por `src/terms-of-use-page.test.ts`). Sem script nem recurso externo, sem travessões. A Política de Privacidade liga para ela no rodapé. Ainda não há link na tela de entrada nem aceite registrado por versão. Contato, CNPJ e foro seguem "em definição" e o texto precisa de revisão jurídica. Ver `docs/TERMOS_DE_USO.md`.

2026-10-19, tomate do Pomodoro em Rive: AnimatedPomodoroTomato (aba Foco) toca public/pomodoro-tomato/tomato.riv sobre o quadro estático estagio-N.webp, que segue como elemento acessível. A etapa (0 a 8) vem de tomatoStage(restante/duração), uma mordida por oitavo do tempo escolhido; useDisplayedTomatoStage segura a última mordida 2,6 s antes de brotar. Máquina "Tomate" com entradas etapa e instante. Gerado por scripts/tomato-rive (art.cjs desenha as camadas, generate.cjs monta o binário). Comandos: node scripts/tomato-rive/art.cjs e node scripts/tomato-rive/generate.cjs. Teto do arquivo em performance:check: 700 KiB. O relógio fica sobre public/pomodoro-tomato/minhoca.svg (minhoca de papel recortado, gerada por scripts/tomato-rive/worm.cjs). Movimento reduzido não baixa o .riv.

2026-10-19, animação parada do tomate: a camada Ambiente do tomate.riv anima o tomate (respira, balança) e a minhoca (onda, piscada, mastigada); a minhoca estática minhoca.svg fica como quadro inicial e para movimento reduzido. Comandos: node scripts/tomato-rive/art.cjs, node scripts/tomato-rive/worm.cjs e node scripts/tomato-rive/generate.cjs, nessa ordem.

2026-10-19, som das mordidas: AnimatedPomodoroTomato toca public/pomodoro-tomato/mordida.wav a cada etapa seguinte da sequência, se os efeitos sonoros estiverem ligados. Gerado por node scripts/tomato-rive/sound.cjs (síntese determinística).

2026-10-19, botões do Pomodoro: sons comecar/pausar/reiniciar em public/pomodoro-tomato (gerados por scripts/tomato-rive/sound.cjs) tocados por playPomodoroSound; efeito visual só em CSS (src/styles.css, bloco logo antes de .focus-aside): afundar do botão, pulinho do tomate e confete ao soltar, via :active e transições.

## Conquistas e segurança no perfil (2026-10-22)

Regressões pós-CI: card-integrity entra na coleção pelo fluxo de continuar/revelar/guardar Poeira cósmica, sem recriar o atalho removido. RoomPointsIcon mantém três paths originais inline para pontos e XP continuarem visíveis offline. Não externalizar essa estrela sem provar a geometria com navegador offline. paper-icon-sprites.test compara os paths/preenchimentos com points.svg e math-answer-feedback verifica estrela e dígitos offline separadamente. Badges aprovadas e catálogo de conquistas permanecem iguais.

Revisão visual aprovada: 57 badges WebP transparentes de 512 px em public/achievement-badges/math, uma por ID, inspiradas nas ilhas atuais. As onze raras preservam o Oliver original. Números de paper-digits.svg sobre placa creme, separados da arte. achievementPng incorpora a imagem do próprio objetivo e os dígitos antes de exportar. Dialogs por portal dentro de .app-shell herdam paper-buttons.css original. Preservar esse escopo e a proporção quadrada.

Refinamento: AchievementCollection usa prévia de três artes sem placas, galeria em dialog separado (três colunas mobile), inspeção 3D e exportação dinâmica achievement-png.ts. Arte WebP por ID em public/achievement-badges/math; raras têm cenas novas do Oliver aprovado e foil. mathAchievements deriva earnedAt de recibos cronológicos e deixa indefinido quando não há prova datada. Metadados públicos opcionais achievementDates aceitam somente IDs do catálogo e datas ISO; servidor filtra pelas conquistas publicadas e não emite datas entre bloqueados. Compartilhar usa Web Share por clique e download PNG alternativo; nenhuma plataforma social recebe dados ao preparar a prévia. Sprites room-icons/social-actions.svg, points.svg e solar-frames.svg mantêm os desenhos antigos fora do JavaScript para preservar orçamento.

Catálogo: src/domain/math-achievements.ts (57 objetivos). Derivação sobre MasteryProgress confirmado e PracticeActivity deduplicadas, sem novo armazenamento de saldo. UI: MathAchievements, AchievementCollection e IslandAchievementBook. AchievementAnnouncer monta após recuperação da conta, mostra avisos de novos desbloqueios e publica o resumo público pela sessão, não só na visita ao próprio perfil. Fila de avisos dura a sessão; histórico existente é reconhecido sem celebrar novamente. Categorias de raridade são editoriais, não percentuais globais. PaperArtInspection compartilha inspeção 3D com as cartas. Artes atuais em public/achievement-badges/math; prompts e referências no README dessa pasta. Ícones antigos extraídos para sprites preservam os desenhos e reduzem JavaScript.

Segurança: ProfileSafety confirma block/unblock em profile-social-handler, com mapa privado e remoção bilateral de vínculos. Denúncias entram no requestSupport existente e ficam disponíveis ao time, sem sanções automáticas. Bloqueio cobre o domínio social do perfil, não os participantes de salas. Conquistas públicas são metadados visuais limitados ao catálogo, nunca credencial de plano ou saldo de XP. publicProfileDetails normaliza socialLinks ausente por lista vazia para compatibilidade com Realtime Database. Testes: src/domain/math-achievements.test.ts, src/components/math-achievements.test.tsx, src/components/profile-safety.test.tsx, src/backend/profile-social-handler.test.ts e e2e/math-achievements.spec.ts.

## Cartas de arcano em preview

Contrato visual: docs/ARCANA_CARD_DESIGN.md. Preview Vite: /previews/arcana.html. ArcanaCardPrototype aceita back para o verso SVG; frente preserva a ilustração WebP aprovada e usa PaperCardTitle. Ainda não integrado ao catálogo de cartas ou à inspeção da coleção.

## Cartas: contrato vigente aprovado em 28/10/2026

Fonte de verdade: docs/ARCANA_CARD_DESIGN.md, reescrito para remover direções contraditórias. Referência mago-ink-v1.webp com moldura sólida amarela e título preto. Paleta preta/roxos/amarelo; sem cenário multicolorido, colagem de avatar ou moldura frontal de fios. Verso compartilhado SVG, luas opostas e estrela, mesma moldura. Preview isolado /previews/arcana.html; 78 no catálogo são planejamento, somente O Mago disponível. Continuar ilustrações novas individualmente, checando identidade e montagem real antes de expandir.

Preview arcano completo: 78 cartas em previews/arcana.html, manifesto com prioridade style-v3 > detail-v2 > anatomy-v2 > versões específicas > base. Miau conserva duas asas e silhueta de coruja. Não há migração da coleção de produção nesta entrega.
2026-10-27, Oliver espiando animado em Rive: OliverHeroArt (usado por MathPracticeHero) toca public/oliver-peeking-widget/oliver.riv sobre public/oliver-peeking-widget.webp, que segue como elemento acessível e primeiro quadro (classe .math-hero-peek, canvas por cima quando data-ready). Gerado por scripts/oliver-peek-rive (slice.cjs fatia em 14 camadas, generate.cjs monta o binário, README com o corte e a verificação). Máquina "Oliver": Base (ambiente de 12 s), Reacao (clique 1 a 3: pulo, balanço, coração) e Olhar (olharX de -1 a 1). Reaproveita o runtime de src/data/rive-runtime.ts; movimento reduzido não baixa nada. Comandos: node scripts/oliver-peek-rive/slice.cjs (se a arte mudar) e node scripts/oliver-peek-rive/generate.cjs. Teto do arquivo em performance:check: 512 KiB.

2026-10-28, caderno em 3D: NotebookSpread escolhe entre a vitrine 2D e o 3D com useNotebook3d (preferência `notebook3d` em accessibility-preferences mais suporte a WebGL em notebook-3d-support). O ramo 3D vive em src/components/notebook-3d: notebook-3d-model.ts (regras puras e testadas: estrutura de folhas, placeTab, física stepLeaf, peekFan), notebook-3d-art.ts (desenho das texturas em canvas, com textos por uiText), notebook-3d-scene.ts (three.js, câmera, arrastar, espiar, estrelas), notebook-3d-view.tsx (carrega a cena, miniaturas reais via notebook-page-preview, proxy da folha para a jornada ao editor) e notebook-3d-book.tsx (ferramentas, setas e atalhos de teclado). Tudo isso e os sons (src/data/notebook-sound.ts) são chunks preguiçosos: `npm run performance:check` os mede à parte (teto de 600 KiB) e não os soma ao total da aplicação. O editor 2D não muda: openPreviewPage clona o elemento `.notebook-sheet[data-page-id] .notebook-sheet-open`, e o proxy da cena imita essa estrutura. NotesView guarda returnedPageId (para o caderno reabrir na folha de onde a pessoa saiu, só no 3D) e pageJump (índice: folheia até a folha e entra). NotebookJourney leva a capa fechada até o centro da cena (notebook3dCoverRect) e a própria cena abre a capa. Capa única: NOTEBOOK_COVER_ART (src/components/notebook-cover-art.ts). Testes: `npx vitest run src/components/notebook-3d` e `npx playwright test e2e/notebook-3d.spec.ts`; as demais suítes de caderno rodam em 2D porque o playwright.config.ts grava `notebook3d: false` no storageState. Para depurar a cena sem WebGL de hardware, abrir o app com Chromium e `--use-angle=swiftshader --enable-unsafe-swiftshader`.

2026-10-28, desempenho do caderno 3D: NotebookScene (notebook-3d-scene.ts) não tem laço contínuo. `wake()` agenda quadros, `tick` marca `moving` quando algo muda (folha, câmera, foco, estrelas, arrasto) e dorme depois de dois quadros parados. Todo método público e todo evento de ponteiro que mude a cena precisa chamar `wake()`; quem esquecer deixa a tela congelada. Texturas por janela: `pageWindow`/`syncPages`/`releaseFar` mantêm textura e miniatura só das folhas perto da dupla aberta, e `assignPages` coloca o papel em branco nas demais. A frente e o verso de uma folha usam a mesma textura (o verso tem UV espelhado em geometria própria que divide posição e normal). Medição: `canvas.nb3dStats()` devolve quadros, chamadas, triângulos, texturas e geometrias; o e2e usa isso para provar que a cena dorme. O arquivo de teste de carga (24 e 120 folhas, métricas de CDP) não foi versionado.

2026-10-28, caderno 3D, design e interação: a arte da capa e da contracapa vive em `src/components/notebook-3d/notebook-cover-paint.ts` (sem imports, para rodar também no Node) e a capa da estante sai dela com `node scripts/notebook-cover-art/generate.mjs`. Na cena, `updateHover` decide o que o toque faz em cada ponto (abrir folha, virar, espiar, pôr marca, editar) e avisa pela callback `onHint`; o fantasma das marcas (`showGhost`) usa o mesmo `placeTab` que grava a marca. `setSelectedTab` acende a marca escolhida na edição. Entrar na folha é `liftPage` (a folha voa até a frente da câmera e devolve o retângulo para a jornada 2D); voltar é `returnPage`. A estante fecha o caderno 3D por `closeNotebook3d()` de `notebook-3d-support.ts`, que o `Notebook3dView` registra quando a cena fica pronta.

2026-10-28, barra do caderno 3D: `NotebookPaperTools` entrega ao filho em modo `scene` o `toolbar` (a caixa de ferramentas pronta) e `cancel`; `NotebookSpread3d` (`notebook-3d-book.tsx`) monta a barra de baixo com a seta, a bandeja de ferramentas e o "+", e os botões fora da vista para teclado. Texto das ferramentas fica escondido por CSS em `.notebook-3d-tray`. A dica do ponteiro (`.notebook-3d__peek`) é renderizada em portal no `body`, porque um ancestral com transform quebra `position: fixed` quando a página rola. Resolução: `maxRatio` 2; `watchSpeed` baixa o `ratio` só durante o movimento e `tick` o restaura ao dormir.

Arcano substitui Cartas do Oliver no runtime. public/arcana/catalog.json fornece 78 cartas sob demanda; IDs pequenos em src/data/arcana-ids.ts. Leitura de recompensas filtra cartas antigas e converte apenas oliver-star-tarot revelada para major-17, preservando o ledger histórico e o progresso. Detalhes e rollback em docs/ARCANA_INTEGRATION.md. Significados tarot-api com cópia própria e consulta pública cancelável. Não adicionar chave sincronizada.

2026-10-29, caderno de volta ao 2D: o caderno em 3D passou a ser opção experimental, desligada por padrão. A preferência agora se chama `notebook3dOptIn` em accessibility-preferences (padrão `false`; o campo antigo `notebook3d` é ignorado, então ninguém que o tinha gravado volta ao 3D sem ligar de novo em Perfil, Aparência e acessibilidade). Todo o código do 3D continua em src/components/notebook-3d, carregado só quando a opção está ligada. O playwright.config.ts não grava mais `notebook3d: false`; `e2e/notebook-3d.spec.ts` liga a opção pelo armazenamento com `notebook3dOptIn: true`. No 2D, divisórias e marcadores têm volume só por CSS (fim de src/components/notebook-spread.css): a divisória usa `transform: perspective(700px) rotateY(...)` com articulação à esquerda, e o marcador balança com a animação `notebook-bookmark-sway`; ambos param com movimento reduzido. Não usar `perspective` no `nav.notebook-attached-tabs`: ele cria contexto de empilhamento e o marcador passa para trás das folhas. Teste: `npx playwright test e2e/notebook-tabs-depth.spec.ts`.

2026-10-29, interface do caderno 2D: `NotebookSpread` (ramo 2D, fora de `compactPreview` e `readOnly`) cria `.notebook-2d-dock` depois da navegação e passa o elemento a `NotebookPaperTools` em `toolbarHost`; a caixa de ferramentas é desenhada ali por portal (`createPortal`), com o "+" de nova folha como `endControl` (só com folhas, para não duplicar o cartão de criar primeira folha). O cabeçalho da NotesView usa `.notebook-preview-heading.is-left` (seta absoluta no canto, `h1` com `visually-hidden`). Rótulos das ferramentas ficam escondidos por CSS em `.notebook-2d-dock`; o nome é o `aria-label`. Testes: `e2e/notebook-preview-controls.spec.ts`, `e2e/notebook-tabs.spec.ts`, `e2e/notebook-celestial.spec.ts`.

2026-10-29, X único e setas do caderno: todo botão de fechar usa `PaperCloseIcon` (src/components/paper-close-icon.tsx); ao lado de texto, `PaperCloseGlyph`. A regra `button:has(> .agenda-close-icon)` em src/paper-controls.css tira a placa e fixa 44 px; por isso um botão com texto não pode ter o X como filho direto com essa classe (use o Glyph). Virar folha no 2D usa `.notebook-flip-arrow` com `FocusPaperArrow`. No celular o 2D centraliza o conteúdo e desloca só o `.notebook-spread-shell` para a direita por causa das abas.

2026-10-29, abas e folheio do caderno 2D: o lado de uma divisória ou marcador vem da pilha da folha (`tabSide` em notebook-tab-stack.ts: folha `ceil(i/2)` até a dupla aberta é pilha da esquerda). NotebookSpread calcula `ridingTabs` (abas que trocam de lado entre `turning.from` e `turning.to`), esconde-as da camada fixa (`hiddenTabIds`) e as desenha dentro de NotebookTurnLeaf, que dobra a folha em 8 fatias; `landedTabIds` anima o pouso. A capa gira por `--cover-angle` (propriedade registrada) e a contracapa 2D é a jornada espelhada (`journey.side = "back"`, estado `showBack`). Estilos em notebook-spread.css. Testes: e2e/notebook-turn-realism.spec.ts.

2026-10-29, significados do Arcano em português: `useTarotMeaning` lê somente `/arcana/tarot-ptbr.json` (tradução integral das 78 cartas, chaves iguais às de `tarot-api.json`) e não chama mais `tarotapi.dev`; o resultado é `{ id, value? }`, sem `offline`. `OliverCardInspection` mostra o simbolismo em um parágrafo por quebra de linha, `lang="pt-BR"`, e a fonte como tradução de Waite. Para ajustar um texto, editar `tarot-ptbr.json`; `src/data/tarot-ptbr.test.ts` exige 78 entradas, título igual ao do catálogo e mesmos parágrafos do original. `tarot-api.json` é só registro da fonte em inglês.

## 29/10/2026, contagens e traduções Arcano

A inspeção lê apenas public/arcana/tarot-ptbr.json, tradução completa das 78 entradas de Waite. Não depende de tarotapi.dev para exibir significados. Os manifests público e de estudo usam variantes count-v3 para Cinco, Seis, Oito, Nove e Dez de Paus, mantendo IDs e recompensas. A revisão local está em artifacts/arcana-review/README.md: app na porta 4186, página de provas na 4187, screenshots reais identificados e ampliação. Aceite da amostra não autoriza merge; a PR e seu SHA precisam passar pelos gates e pela autorização explícita da proprietária.

## ACCOUNT no Discord, 31/10/2026

Implementação isolada em feat/discord-account-logs. Eventos de criação/entrada, saída informada e exclusão verificada, com método derivado do token. Requer aceite da política 2026-10-31, destino privado conferido antes de envio e flag de ativação desligada por padrão. Sem nomes/e-mails/estudos; referência pseudônima HMAC. CAS/nonce, cotas por origem/conta e globais, sem dependência nova. Script configura categoria LOG e filhos com everyone sem Ver canal e bot autorizado. IDs e instruções em docs/DISCORD_ACCOUNT_LOGS.md. Token indisponível nesta sessão: Discord real, permissões e envio ainda não executados. Entrega de melhor esforço, sem outbox nem detecção de fechamento de aba. Retenção manual de até 30 dias deve estar operacional antes da ativação. Validação local em andamento, sem alegar deploy ou funcionamento real.

Orçamento: o proprietário autorizou explicitamente aumentar o teto JavaScript em 31/10/2026. Ajustados orçamento e teto absoluto de 1608 para 1616 KiB, sem alterar escopo, tempo ou expectativas dos testes. A primeira medição foi 1608,7 KiB. A consolidação do emissor no módulo de autenticação e o reuso de oito IDs existentes do catálogo mantêm exatamente os textos PT/EN, cobertos pela fixture de equivalência. O aumento evita gastar trabalho desproporcional com diferenças pequenas; o teto inicial e os orçamentos opcionais permanecem iguais.

Validação final ACCOUNT: npm run verify saiu com código zero, 374 arquivos e 2426 testes, lint sem erros (26 avisos), formatação, idiomas, API, TypeScript, build e desempenho aprovados. Aplicação 1607,8 KiB de 1616 autorizados, entrada 220,6 KiB. Navegador Edge/Chromium: 16 E2E aprovados, 12 skips preexistentes da matriz de privacidade, incluindo formulários PC/mobile claro/escuro, larguras da política e contraste nos dois temas. Sem teste de OAuth real, mensagens reais ou alteração de permissões no Discord. Logs account-log-release-verify.log e account-log-browser.log fora do repositório. Emissor consolidado em account-auth.ts, sem módulo adicional, equivalência dos oito IDs PT/EN coberta pela fixture. Sem alterações no CI, dependências, regras Firebase ou telas do acesso; somente o teto total foi ampliado por autorização explícita.

### Preview local de perfil e Arcano, 2026-10-29

Worktree `.worktrees/profile-arcana-social`, branch `feat/profile-arcana-social`. Servidor de desenvolvimento na porta 4190. Revisão navegável: `/artifacts/profile-rewards-review/`, com componentes reais e fixtures identificadas. O app real continua em `/perfil`. `capture.mjs` registra capturas de PC/mobile claro/escuro e hash da fonte; `interactions.mjs` confere arraste; `radiance-check.mjs` confere revelação simulada e movimento reduzido. Executar esses scripts com Node dentro da worktree. Não usar captura do desktop ou controle nativo do mouse.

Destaques públicos e atividades seguem `PROFILE_REWARDS_CONTRACT.md`. Catálogo localizado é reutilizado por revisão do idioma; miniaturas da galeria são lazy, imagens completas continuam para inspeção. Painel de interpretação e categorias usam `ArcanaIcon`; brilhos de inspeção/revelação compartilham `ArcanaRadiance`, sem alteração nas artes, classificações ou chances. Direção da amostra aprovada pela proprietária; PNG e FX/áudio de conquistas finalizados e cobertos por validação local. A autorização posterior permite merge das duas PRs da tarefa somente com checks e gates verdes no SHA atual.

### Compartilhamento e inspeção de recompensas

ProfileShareCard inclui somente cartas públicas destacadas recebidas, até três. Export PNG usa arcanaThumbnailPng sob demanda, arte completa da mesma origem, sem serviços externos. Desabilita Salvar até o catálogo estar pronto. Conquistas inspecionadas usam PaperRadiance e sons do motor existente, mantendo arte estática e sem brilho em bloqueadas. UI social de prêmio é carregada sob demanda no feed. Rotina CI perfil e Arcano 5min acompanha PR547 e a PR dependente, uma consulta por disparo. A proprietária autorizou mesclar com tudo verde ao final. Dados entram primeiro; interface é retargetada para main e exige checks próprios, merge commit e confirmação no GitHub.

Compartilhamento individual: ArcanaShare fica ao lado da estrela na inspeção da galeria. arcanaSharePng gera PNG1080x1350 com carta completa, dono/data, OLENASTUDY no alfabeto original e favicon oficial, localmente. paperBrandImage é compartilhado com o export de conquistas e mantém a marca em data URL. Fontes explícitas, uma geração pesada por vez, descarte de resultado cancelado e cleanup das URLs. Card-share-check.mjs verifica quatro cenários e retorno do foco. Provas no portal da revisão, com fixtures identificadas. Autorização total da proprietária elimina novas perguntas de aceite, preservando checks/gates e confirmação do merge.

2026-10-30, documentação consolidada: docs/DOCUMENTACAO.md é a visão geral atual (produto, arquitetura, dados, segurança, operação, regras). SECOND_BRAIN e CURRENT_STATE_AUDIT continuam como histórico de decisões, com trechos antigos já substituídos (baús viraram Poeira Cósmica, Hábitos saiu da interface, e2e mobile usa Chromium). Em dúvida, valem o código e DOCUMENTACAO.md. Atualizar DOCUMENTACAO.md junto com qualquer mudança de fluxo, arquitetura, orçamento ou comando.

2026-10-31, sincronização com menos download: use-cloud-sync.ts lê só `stateV2/updatedAt` antes de salvar e baixa o estado inteiro apenas se a nuvem estiver mais nova; o stream escuta só `stateV2/updatedAt`, ignora o eco do carimbo em voo e dispara um único download quando outro aparelho publica; o envio é PATCH multi-caminho (`items/<cloudWireName(chave)>` e `updatedAt`) só das chaves alteradas; a sessão de Foco (`olena.focus-session.v1`) vai sozinha sem alterar `updatedAt`, então não aparece ao vivo em outro aparelho já aberto (aparece ao recarregar ou em "Sincronizar agora"). Primeira gravação, migração e falha do PATCH usam PUT do estado inteiro. `cloudWireName` é exportado por cloud-state-codec.ts. Testes: `npx vitest run src/hooks/use-cloud-sync.test.tsx` (servidor Firebase falso `firebaseServer`). PATCH multi-caminho não verificado no Firebase real. Detalhes em docs/OPERACAO_E_CUSTOS.md seção 2.

2026-11-01, proposta de backend próprio: docs/DESENHO_SYNC_BACKEND_PROPRIO.md descreve (sem implementar) a sincronização da conta em Postgres com API em api/, autenticação pelo token do Firebase já validado em firebase-account-identity.ts, migração com escrita dupla e limites por conta e globais. Decisão e contratação são da dona do projeto.

## Integração da PR553 com main c1ea388, 31/10/2026

Conflitos de documentação resolvidos preservando ambos os históricos. Main já usa teto total 1632 KiB para perfil/Arcano e sincronização, preservado em vez de rebaixar para os 1616 desta branch antiga. Autenticação, eventos ACCOUNT e otimização de sincronização mantidos. Verify da versão combinada passou, 379 arquivos e 2443 testes, lint sem erros e 27 avisos, idiomas/API/formatação/tipos/build/desempenho verdes. Aplicação 1631,6 KiB de 1632, entrada 220,6 KiB. Edge/Chromium novamente passou 16 E2E de acesso e política em PC/mobile e claro/escuro, 12 skips preexistentes. Logs account-log-main-verify.log e account-log-main-browser.log fora do repositório. Resultados antigos não substituem checks do novo SHA. Discord real e permissões permanecem não verificados.

## Teste manual ACCOUNT, 01/11/2026

Conta inclui controle de teste para responsável; account-log-test usa identidade Firebase atual, CREKS_OWNER_EMAIL verificado, origem aprovada, quotas compartilhadas e mensagem fixa. GET não envia; POST exige confirmação exata e valida ID retornado. Diagnósticos não expõem segredos. Procedimento em DISCORD_ACCOUNT_LOGS.md. Verify 2452 testes aprovado; quatro cenários visuais PC/mobile claro/escuro simulados. Mensagem real e hook Google continuam não verificados. Teto JS autorizado 1640 KiB, medido 1635,0 KiB, sem novas dependências.

## ACCOUNT e administradores, 01/11/2026

assertPrivateDiscordLogDestination permite entradas explícitas de owner_id e Administrator verificado por bit real, consultando guild/roles e membro somente quando necessário, com cache por requisição. Continua rejeitando acessos comuns e falha fechada. Não exige ativação Firebase nova. Diagnóstico externo e envio real pendentes de deploy.

## ACCOUNT com nomes e ausência, 01/11/2026

Removido account-log-test e componente de teste. Eventos usam nome verificado e cores por tipo; política 2026-11-01 exige novo aceite. account-activity no navegador envia evento activity sem mensagem imediata. createAccountInactivity persiste metadados mínimos privados e usa CAS; GET account-inactivity autorizado por CRON_SECRET faz varredura diária limitada a 50. Nova atividade rearma aviso de sete dias, exclusão remove, retenção privada 30 dias. Regras privadas e índice dueAt precisam ser publicados pela responsável. Procedimento, limites, rollback e limites de presença em DISCORD_ACCOUNT_LOGS.md. Não afirmar cron ou entrega dos novos embeds reais validados antes de operação.

Validação final desta entrega: verify 2456 testes/381 arquivos, 32 focados e 16 E2E Edge PC/mobile claro/escuro aprovados (12 skips preexistentes). App 1632,2 KiB de 1640. Regras recebidas do proprietário são semanticamente iguais às atuais; foi entregue arquivo com somente privateAccountActivity e índice dueAt adicionados. Publicação continua da responsável; cron e novos embeds reais não verificados.

# Matemática: corações e tempo (2026-11-01)

`MathArcade` não termina ao zerar a reserva. Expiração segue o fluxo normal de
timeout com uma chance perdida; reserva esgotada renova para 60 antes da próxima
pergunta. Três perdas encerram a rodada. O relógio ativo considera tempo oculto
ou suspenso e confere prazo no clique, em `visibilitychange` e `pageshow`.
`requestMastery` aceita `timeLimit` opcional, em segundos reais, limitado ao
prazo individual, para validar timeout por reserva menor. Sem esse campo usa
`budget / drain`. Feedback e domínio permanecem pausados. Regressões em
`math-arcade.test.tsx`, `math-mastery.test.ts` e `e2e/math-heart-timeout.spec.ts`.

### Oliver de revisão, amostra v5 de movimento (01/11/2026)

Amostra isolada em artifacts/math-oliver-review, branch feat/math-oliver-review. PaperSpeech revela palavras e emite eventos visuais, sem TTS. OliverReviewArt usa o runtime Rive existente e o rig próprio public/oliver-math-review/oliver.riv; boca com poses discretas e transições de 140 ms, reações temporais, repouso com recorte original, membros sem escala. Não pausar por interseção com viewport, pois isso congelava a reação ao rolar para responder. Aba oculta pausa; movimento reduzido usa PNG. Scripts de conferência validate-rig.mjs, validate-motion-ui.mjs e validate-interruptions.mjs geram provas locais em motion-v5. Ainda não integrado à coleta de erros da partida.

### Revisão de erros ao perder três corações (01/11/2026)

MathArcade guarda snapshots efêmeros das avaliações incorretas e expiradas da rodada.
MathMistakeReview reapresenta explicações de mathReviewExplanation e as mesmas choices,
sem chamar avaliação, progresso, atividade ou recompensa. A coleta não usa recovery
sincronizado como histórico. Revisão encerra no resultado já liquidado; não rearma playing.
RoomRewardNotice.deferPresentation adia somente a apresentação, preservando crédito
de XP mesmo saindo da revisão. Papéis e conta mantêm as mesmas regras de isolamento.

Validação da integração Oliver no SHA `0bf2680112742330b11267562cfb36e352baab5c`:
o e2e `e2e/math-mistake-review.spec.ts` percorre a entrada pública, captura as questões
originais e verifica as mesmas quatro opções, sem relógio, vidas, progresso ou prêmios
adicionais. A galeria `artifacts/math-oliver-review/integration` guarda capturas reais
nos quatro pares de viewport e tema, junto de `manifest.json`. O preview local usa
`npm run preview -- --host 127.0.0.1 --port 4197`; as imagens podem ser abertas em
`http://127.0.0.1:4196/`. Testes de navegador emulado não substituem aparelho físico.

Revisão Oliver compacta (01/11/2026): MathMistakeReview não usa mais PaperSpeech. A explicação é integral, filtrando apenas a linha técnica de fonte na apresentação; o helper conserva créditos. OliverReviewArt recebe speaking=false e mantém reações. As quatro opções usam o CSS nativo do minigame, sem estilos próprios de botão ou partículas da revisão. Questão única no balão, sem placa. Regresso em e2e/math-mistake-review.spec.ts e provas em artifacts/math-review-polish.

## Personalização e presença, 02/11/2026

Contrato em docs/PROFILE_CUSTOMIZATION.md. Quatro categorias no seletor, 12 bandeiras livres e dois exclusivos matemáticos por progresso. frame/background opcionais na chave de perfil existente e na projeção social. Online no Olena usa sinal privado por conta visível, TTL de 150 segundos, publicação agregada no canal 1566649923099689070 e trava de cinco minutos. Ativação requer regra privada, flag e agendador protegido operados pela responsável. Cron diário não mantém o zero atualizado após todos saírem. Não houve operação externa real.

## Porto das Vozes, hierarquia por assuntos (02/11/2026)

Fluxo confirmado: ilhas gerais > Porto das Vozes > Inglês/Espanhol/Japonês/Chinês > Inglês > seis ilhas de assuntos > seis partes por ilha. Inglês funcional, outros idiomas em preparação. A1 a C2 são metadados de dificuldade, sem navegação própria. Currículo versão 3 preserva registros anteriores sem atribuir domínio a questões reorganizadas. Mesmo ledger inglês, namespace por ilha; coleção Arcano compartilhada. Conteúdo próprio: 216 falas e 864 tarefas. Medição após inclusão das seis paisagens vetoriais e seleção de idiomas: 1708,6 KiB de JavaScript, entrada 220,7 KiB. Teto total ajustado de 1704 para 1720 KiB sob autorização vigente do proprietário para crescimento de funcionalidades; entrada, dependências, cotas e workflows intactos. Validação final será registrada após conclusão.

### Correção da estrutura de Inglês

A direção anterior de seis ilhas de assuntos foi rejeitada pelo proprietário. Estrutura vigente: uma Ilha de Inglês com bandeira britânica, seis partes internas e 144 tarefas. Apenas um percentual da ilha e um registro de recompensas inglês. Navegação dos idiomas usa a apresentação existente de Matemática, setas roxas, porcentagem sobre avatar, pontos e poeira nas posições compartilhadas. A arte é derivada visualmente do Porto das Vozes. Não reutilizar provas do protótipo com 36 partes como validação desta revisão.

Validação da estrutura corrigida: verify integral aprovado em 389 arquivos e 2528 testes, lint sem erros e 27 avisos existentes, API/idiomas/formatação/tipos/build/performance verdes. Aplicação 1697,6 KiB de 1704, entrada 220,7 KiB. O teto experimental 1720 não foi mantido. A composição de Inglês é britânica e própria; o padrão facetado vem de Matemática/Porto, sem copiar a composição do Porto. Revisão final de arte em andamento, não declarar aceite visual do proprietário.

Validação final: 14 E2E de Inglês e Matemática em PC/mobile, claro/escuro, passaram sem skips após as transições. A revisão final da arte e contraste passou mais 4 cenários nos mesmos temas e dispositivos, incluindo leitura da imagem, seis partes, bloqueios, recuperação 503 e ausência de overflow. A porcentagem usa dígitos escuros sobre papel também no tema escuro. Build com a arte final e performance aprovados, 1697,6 KiB de 1704; entrada 220,7 KiB. Logs externos voices-single-release-verify.log, voices-single-transitions-browser.log e voices-final-visual-proof.log. Arte ainda depende do aceite visual do proprietário; PR permanece rascunho.

## Ilhas de idiomas com identidade própria

Espanhol, Japonês e Chinês ganham artes individuais e continuam bloqueados, inclusive após completar Inglês. Não reutilizar Porto como imagem provisória de um idioma. O acabamento vem exclusivamente do Porto das Vozes; cada idioma precisa de silhueta e arquitetura próprias, não apenas trocar a bandeira da ilha inglesa. Espanhol: moinho e praça de arcadas; Japonês: pavilhão aberto, ponte vermelha e árvore facetada; Chinês: portal circular e pavilhão de dois telhados. Os bloqueios são aplicados pelo componente, sem pintar cadeados nas imagens. O botão de explorar usa HelenaRoomIcon play, o mesmo de Matemática, e a descrição das seis partes foi retirada abaixo do título inglês. Validação desta revisão será registrada ao concluir.

Validação das três ilhas: verify integral aprovado, 389 arquivos e 2528 testes, lint sem erros e 27 avisos existentes; formatação/API/idiomas/tipos/build/performance verdes, aplicação 1697,6 KiB e entrada 220,7 KiB, sem alteração de limites. Doze E2E Edge/Chromium PC/mobile claro/escuro passaram sem skips, incluindo imagens próprias carregadas, três botões e ilhas bloqueados, ícone play compartilhado com Matemática, ausência da descrição inglesa e regressões de progresso/recompensas. Screenshots com visitante fictício em b/previews-voices-language-islands. Logs externos voices-language-islands-verify.log e voices-language-islands-browser.log. Nenhum conteúdo, conta real, regra Firebase ou configuração externa foi alterado nesta revisão. Arte ainda sujeita à revisão do proprietário, sem mesclagem.

## Contrato visual de Idiomas e interior de Inglês

VOICES_DESIGN.md passa a ser a referência vinculada em AGENTS.md e DESIGN_SYSTEM.md. Nomes próprios, cadeado compartilhado das ilhas gerais e interior fullscreen com a arte inglesa existente; seis partes internas, sem seis novas ilhas. IDs, registros de conta, questões, pontos e recompensas preservados. Validação e provas desta revisão serão registradas ao concluir.

### Decisão final sobre as seis partes, 02/11/2026

Proprietário confirmou: seis cenários navegáveis por setas, como Matemática, cada um abrindo seus próprios materiais. A proposta de lista lateral de tópicos foi rejeitada. Fluxo: mundo de idiomas > idioma > carrossel de cenários/partes > materiais. Cenários derivados da mesma ilha inglesa, sem seis mundos de idioma novos. Percentual por cenário, média de seis no idioma, pontos/poeira compartilhados. Ver VOICES_DESIGN.md para o contrato e nomes dos seis lugares.

### Inglês: cenário antes do material

A navegação vigente é Porto das Vozes > idioma > seis cenários por setas > material específico. VoicesLanguageMap reutiliza a apresentação de Matemática com catálogo regional; VoicesPortJourney guarda o cenário ao voltar dos materiais e separa as instâncias do mapa de idiomas e do mapa de partes. EnglishIslandJourney recebe initialPart e não oferece outra lista de seis tópicos. Contrato em VOICES_DESIGN.md, artes regionais em public/languages/english-parts/. Prova: 18 E2E PC/mobile claro/escuro sem skips, incluindo Matemática; verify final aprovado com 2528 testes, aplicação 1699,8 KiB e entrada 220,7 KiB, sem alteração do teto.

### Idiomas gerais e prática ampliada

Navegação vigente: ilhas gerais > Cais dos Encontros > seis cenários por setas > materiais. Os outros três idiomas permanecem bloqueados nas ilhas gerais. Porto das Vozes fica só como referência histórica de arte. Banco 120 tarefas/parte, alvo 100 + final 4/5; 720 tarefas e quatro guias por parte. englishAttempt currículo4 é aditivo, languageAttempt preserva histórico. Não colocar IDs novos no campo antigo. API action=english usa planejador compartilhado e fallback local, sem modelo/provedor; não confundir seleção adaptativa com avaliação de pronúncia ou antifraude. Regras e rollback em VOICES_PORT.md.

Trail-Code 0.28.1 disponível como ferramenta local em b/tools/trail-code, fora das dependências do produto. Usado build estrutural apenas em .ts/.tsx, sem init/deep, importação de conversas, integração a terminais ou credenciais. DO_NOT_TRACK=1 nas invocações. Cache graft/ local ignorado pelo Git. Usar skeleton/callers/ask com limite e sem refresh repetido quando a árvore não mudou; não afirmar economia real de tokens só pela estimativa do CLI. Documentação privada não entra na seleção de extensões.

Recompensas inglesas são reconciliadas por settleEnglishRewards: respostas preservadas imediatamente e conclusão com recibo idempotente sem pontos adicionais. Não usar cada resposta isolada para decidir elegibilidade de baú. Teste vermelho/verde cobre rodada incompleta, completa, recarga, coleção comum, limite de espaços e raridade.

Partidas de Inglês compartilham arcade-clock.ts com Matemática. Revisão de erros somente no fim; não usar data.guide pelo formato como correção de qualquer questão. Usar teaching[scene] no conteúdo para a pista e regra específicas. englishFinalFailure é marcador aditivo de confirmação interrompida por três erros: leitor novo exige quatro acertos de revisão, sem alterar o contrato histórico final de cinco perguntas. Recibos english:arcade esperam todos os índices antes do marcador de conclusão para não perder baú após sync fora de ordem. Última ilha lembrada em cache de UI por proprietário, sem alterar progresso na conta.

## Ampliação A1 e contratos do CI, 03/11/2026

Conteúdo e compatibilidade em ENGLISH_A1.md. Primeira parte com seis assuntos internos, 120 situações novas, doze guias, cobertura de doze acertos por assunto e cem no total antes da confirmação. Preservadas as 720 tarefas e evidências anteriores. Curriculum 5 separado no workspace e recibos ingleses idempotentes. Sem dependências ou API didática externa.

CI da PR566 anterior apontou contratos E2E desatualizados para nove matérias e arte inglesa, além do cache de ilha prevalecendo sobre mudança explícita da preferência. Contratos corrigidos preservando teclado e navegação; cache agora inclui contexto da preferência e mantém isolamento por proprietário. Gitleaks marcou nome público helena.practiceIsland.v1, não segredo; constante renomeada ITEM e somente o fingerprint histórico exato documentado. Não houve supressão de regra ou arquivo inteiro. Validação final em andamento.

Retomada adicionada ao perfil privado já sincronizado, por parte/modo, com guarda de proprietário e posições de confirmação. Mantém o último erro após três corações, a pergunta pendente após sair/recarregar e a última parte praticada; corações, relógio e contagem reiniciam. Merge por cursor não revive posição limpa e preserva identidade/XP. Doze testes focados aprovados, incluindo conta trocada, perfil inválido e armazenamento bloqueado. Quarenta E2E Edge PC/mobile claro/escuro aprovados, sem skips, incluindo retomada de confirmação sem duplicar registro e regressões de Matemática. Logs externos english-resume-focused-final.log e english-resume-final-browser.log.

Verify final aprovado em 03/11/2026: 397 arquivos, 2564 testes, lint sem erros e 27 avisos existentes, formatação/API/idiomas/tipos/build/desempenho verdes. Aplicação 1719,8 KiB de 1720, entrada 220,7 KiB. Log externo english-a1-release-verify.log. Gitleaks 8.30.0 verificou os 991 commits anteriores sem vazamentos, com o fingerprint público histórico exato; o commit final é conferido antes do push.

Quatro E2E adicionais confirmaram reabrir a terceira parte previamente praticada, em vez da sexta escolhida por progresso legado completo, com o mesmo ID pendente em PC/mobile claro/escuro. Log english-resume-part-selection.log. O arquivo E2E teve lint específico aprovado após fortalecer essa prova.

## Resultado inglês e foco global, 03/11/2026

Causa reproduzida: :focus-visible global decorava títulos tabindex=-1 após navegação de teclado, e Inglês ainda forçava sublinhado local no título de revisão. Quatro cenários vermelhos capturaram o efeito; seis E2E de acessibilidade passaram após exceção global restrita a marcos informativos, mantendo foco dos controles e preferência Realçar seleções.

Removidas da interface as telas de material solicitadas, preservando banco/guia em JSON e evidência do aluno. Entrada compacta e resultado compartilhado ArcadeResults com Matemática, pontos/XP reais, poeira/entrega e recibos existentes. Frase na revisão em papel amarelo original. Validação completa e visual em andamento.

Correção de XP confirmada pelo proprietário: somente notificação original, sem linha de XP no resultado. RoomRewardNotice usa apresentação do saldo já liquidado em Inglês; teste garante saldo e recibos idênticos antes/depois e aviso oculto quando recompensas estiverem desativadas. A notificação herda superfície/tinta do tema, inclusive quando renderizada dentro do conteúdo do minigame. Os 17 testes focados passaram. E2E cobre pontos100/XP20/uma poeira, entrega sem novo recibo, partida zero sem poeira, retomada, revisão e confirmação. Previews com visitante fictício em b/previews-english-a1, PC1280x720 e mobile320x568, claro/escuro. Nenhum OAuth ou envio Firebase real executado.

Validação final: npm run verify EXIT0, 397 arquivos e 2565 testes, lint sem erros e 27 avisos existentes, tipos/API/idiomas/formatação/build/performance aprovados. Aplicação 1718,1 KiB de 1720; entrada 220,7 KiB. Última matriz focada passou 14/14 E2E Edge, incluindo papel interativo preservando foco, aviso XP com contraste nos dois temas, entrega de poeira e resultado sem pontos. Logs ../../english-results-release-verify.log e ../../english-results-release-browser.log. Banco de tarefas e dados de progresso não foram alterados.

## 03/11/2026, fala de Inglês

Fluxo e pesquisa em ENGLISH_SPEAKING.md. Reconhecimento nativo opcional das tarefas de ordenação com dificuldade >=1 em todas as seis partes. Consentimento na sessão, texto ditado só em memória, alternativa equivalente, mesma API e persistência. Pausar somente configuração/processamento/erro técnico, não fala/conferência. Não enviar áudio ao backend do Olena nem contar tentativa de captura como acerto/erro. Política 2026-11-03 passa a explicar microfone opcional. Sem Whisper/modelos/dependências novas, pois o custo móvel não se justifica com alternativa nativa. Limites e provas documentados no audit.

Entrega de fala validada com verify 399 arquivos/2575 testes e matrizes Edge em todas as partes. JS 1725,2 KiB (teto1730), entrada220,7. Caveat obrigatório: motores simulados provam fluxo, não precisão; tentativa nativa com áudio sintético não confirmou transcrição positiva. Conferir microfone real após deploy. Permissão de produção microphone=(self), sem delegação externa e sem alterar geolocalização/câmera. Atualização integra a PR567 para não separar a fala dos resultados já corrigidos. Autorização de mesclagem ao final reiterada pelo proprietário em 03/11; exigir checks verdes do novo SHA, sem admin/squash/auto-merge.

## PR567, diagnóstico do primeiro shard móvel

Consulta de novidades agora preserva um refresh solicitado durante fetch pendente, com prova RED/GREEN e sem paralelismo de rede. Asserção do relógio de fala usa auto-retry do DOM, mesmos1000ms e expectativa. Medição de agenda espera animação de entrada terminar antes de exigir44px. Nenhum tempo, valor ou comportamento do minigame alterado. Logs pr567-refresh-red/green e pr567-ci-fix-browser;14cenáriosmóveis verdes. Exigir verify e CI do novoSHA antes de merge.

Correção PR567 validada: verify399arquivos2576testes EXIT0, JS1725,2KiB/1730, entrada220,7;14E2Emóveis focados verdes. Atualização de novidades tem regressão determinística de focus durante consulta pendente. Aguardar CI do novoSHA, sem reutilizar resultados anteriores.

## Voz de Inglês no Brave, 03/11/2026

Contrato atual em ENGLISH_SPEAKING.md: MediaRecorder e Whisper tiny.en local, @huggingface/transformers 3.8.1, worker sob demanda, revisão de modelo fixa. Build/dev executam scripts/copy-speech-assets.mjs usando o pacote já instalado. Não baixar pesos em build ou CI. Primeiro preparo explícito pode baixar cerca de 65 MB; cache do navegador não é garantia permanente. Não usar SpeechRecognition como prova de suporte. Nenhuma gravação no storage, conta ou servidor. Política 2026-11-03.1, novas origens CSP apenas para arquivos do modelo. Alternativa de palavras mantém questão/progresso. Validação física e sotaques permanecem não verificados.

### Interação atual de fala

A pedido do proprietário, Enviar resposta foi removido. AudioWorklet alimenta PCM local; Whisper produz prévias a cada 2 s, sem inferências simultâneas. Verde/vermelho representa correspondência textual, não sotaque. Silêncio de 1 s encerra captura e a frase correta completa avança automaticamente com crédito único. Divergência pede nova gravação sem erro registrado; o cronômetro ainda corre durante a fala. O contrato anterior de confirmar manualmente foi substituído por esta seção e ENGLISH_SPEAKING.md.

2026-11-04, fala em inglês: english-speech-audio.ts prepara o áudio antes do Whisper (corta silêncio nas pontas, tira desvio contínuo, normaliza com ganho máximo de 30 dB); english-speaking-words.ts aceita uma palavra de conteúdo com uma letra de diferença (nunca números, negações ou palavras curtas, exceto a/of), ignora [BLANK_AUDIO], hesitações iniciais e "Thank you" no fim, e speechAccepted é a única regra de aceite (cores e envio). Medição e limites em docs/ENGLISH_SPEAKING.md; trocar para base.en depende da proprietária e de fixar a revisão do modelo. Revisão "Vamos entender juntos?" no celular tem a Olena à direita.

2026-11-04, voz de Inglês: english-voice-memory.ts guarda no aparelho (localStorage, não sincroniza) a marca de voz preparada e confere os pesos no Cache API; english-speaking-input.tsx prepara sozinha a partir do cache, sem pedir o download de novo, e volta ao consentimento se o cache sumiu. Constantes do modelo em english-asr-model.ts. Microfone segue com autorização por sessão. Detalhes em ENGLISH_SPEAKING.md.

2026-11-04, privacidade e fala: aceite explícito salva backup mínimo em accountAccess por UID, sobrevive ao logout e não é herdado por outra conta; PrivacyNotice escuta storage/evento local. EnglishIslandJourney solicita microfone antes da contagem, liberando trilhas imediatamente, e preserva consentimento próprio de download. LocalEnglishSpeech e worker emitem prévias por WhisperTextStreamer, com crédito só no resultado final. Silêncio de 1,4 segundo, captura de até 12 segundos, nenhuma API paga nova. Provas e limites em ENGLISH_SPEAKING/PRIVACY_RENEWAL/CURRENT_STATE_AUDIT. Amigos usam voltar só com seta e nível acima da moldura. Progresso validado com 23 acertos distintos, reload e merge, sem evidência de perda na conta real.

2026-11-04, fala de Inglês: o microfone é pedido uma vez no início da partida e o fluxo aberto (sem gravar) é reaproveitado pela atividade via LocalEnglishSpeech.adoptMicrophone; solto ao fim da partida. A caixa de autorização da atividade só trata do download do modelo. Prévia de palavras em laço contínuo. Detalhes em ENGLISH_SPEAKING.md.

2026-11-04, fala de Inglês: o botão do microfone grava enquanto segurado e termina ao soltar (pointerdown/up com captura); toque curto liga o modo de toque e o teclado alterna. Silêncio não encerra a fala segurada. Detalhes em ENGLISH_SPEAKING.md.

2026-11-04, conquistas: a celebração (.achievement-notice) usa z-index 1700 para aparecer acima das partidas em tela cheia (z-index 150) e do painel de novidades (1600). Detalhes em CURRENT_STATE_AUDIT.md.

2026-11-04, amigos e fala: moldura do avatar na lista de conexões tem regras próprias em profile-customization.css (124% do avatar, centrada); nota de contatos oculta até 600 px; botão de segurar para falar não é desabilitado enquanto o microfone abre. Detalhes em CURRENT_STATE_AUDIT.md.

2026-11-04, Espaço do aluno: o atalho de ilha usa a última prática entre Matemática e Inglês (arte do cenário de Inglês com a parte praticada) e abre direto o Inglês via sessionStorage olena:enter-english. O destaque do topo segue de Matemática. Detalhes em CURRENT_STATE_AUDIT.md.

2026-11-05, fala de Inglês: o worklet envia blocos de 100 ms e responde a flush; LocalEnglishSpeech.warm() mantém contexto e worklet prontos entre perguntas (fechados em releaseMicrophone); soltar o botão grava mais 300 ms; a tentativa que falha mostra "Ouvimos: ...". Detalhes em ENGLISH_SPEAKING.md.

2026-11-05, fala de Inglês: microfone circular sem texto, secundários lado a lado, instruções só para leitores de tela; LocalEnglishSpeech reaproveita a última prévia como resultado final quando ela já cobriu toda a voz (voicedEnd). Detalhes em ENGLISH_SPEAKING.md.

2026-11-05, Espaço do aluno: lastIslandOf (src/data/last-island.ts) escolhe a ilha do widget entre a última entrada (helena.lastIsland.v1) e a última prática; arte de Inglês dentro do recipiente quadrado student-island-art. english-speaking-words.ts tem grupos de palavras de mesmo som (SOUND_ALIKE). Detalhes em CURRENT_STATE_AUDIT.md e ENGLISH_SPEAKING.md.

2026-11-05, oito partes de Inglês: english-part-order.ts define apresentação [0,1,2,3,6,4,7,5] e preserva portões históricos. ID6 é Mercado dos Encontros/B1, ID7 é Arquivo das Entrelinhas/C1. englishBankSize deriva o banco da tabela de dificuldade. Contador geral usa oito partes; mapa converte posição visual para ID persistente. Cliente antigo precisa atualizar antes de interpretar atividades e cursores novos. Detalhes e rollback em VOICES_PORT.md.

## Inglês, aprendizado por habilidades, 05/11/2026

Camada pura src/domain/english-learning.ts reúne prontidão para novas confirmações e amostragem de cinco contextos distintos. english-skills.ts cobre todas as oito partes. english-adaptive.ts limita dificuldade antes de diversidade e intercala revisão de evidência antiga quando elegível. A1 mantém o seletor e a cobertura próprios. Estudo recolhível em english-study-guide.tsx e escrita opcional no componente existente, sem nova dependência, armazenamento ou serviço. english-answer.ts expande apenas contrações inequívocas. Não mudar formato do ledger nem reavaliar confirmações antigas. Provas e limites em VOICES_PORT.md; validação final será registrada no audit.

2026-11-06, app Android: o site é empacotado como TWA (docs/ANDROID_PLAY_STORE.md). Arquivos: public/manifest.webmanifest, public/android/ (ícones), android/twa-manifest.json (pacote olenastudy.app, o do app já criado no Play Console), android/store/ (ícone da loja), scripts/android/render-android-icons.mjs e make-assetlinks.mjs. O assetlinks.json só entra com a impressão digital real da Play. Teste: src/android-twa.test.ts. Nada foi gerado nem publicado ainda.

## Conquistas inglesas, 06/11/2026

Reutilizar ALL_ACHIEVEMENTS e a coleção existente para os 74 objetivos ingleses, agrupados em 22 famílias. Derivação usa recibos aceitos de englishProgress, agrupados por rodada; preserva histórico sincronizado e datas comprovadas. Oito confirmações específicas usam Olena como nível máximo, após 25 e 50 atividades distintas por parte. Cada parte também oferece 20 e 100 acertos. Artes por nível são resolvidas por achievementArtPath, preservando IDs anteriores. profileStreaks inclui inglês aceito, expiração de 24h e fuso da conta; perfil e sino compartilham ProfileStreakValues. O perfil público valida e publica streaks.english opcional, aceitando metadados antigos. activity publisher acompanha metadados de recompensas após share para não perder o aviso no sino. Transporte achievementWire mantém v1 e usa v2 (token.offset em base 36) quando v1 também excede 4096 bytes, sem aumentar o limite nem mudar dados armazenados ou respostas. O leitor v2 deve permanecer no servidor durante rollback. Contrato e rollback em ACHIEVEMENT_DESIGN.md; prompts em achievement-english-art-prompts.json.

## Feed de atividades de Inglês, 06/11/2026

studyActivitySummary aceita recibos ingleses atuais e legados através de englishProgress, sem publicar conteúdo privado. Agrupa dez ou mais respostas por dia/fuso na modalidade english e publica confirmação aceita de cada uma das oito partes como module, com o ID estável module:english:parte. Preserva janela de 24 horas, doze resumos, cotas, consentimento, leitura, curtidas, bloqueio e retenção existentes de Matemática. profile-social.ts reconhece course english e níveis 0 a 7, conservando 0 a 5 para Matemática. SocialActivityCard usa os nomes oficiais das partes e distingue Inglês de Matemática. rewardLedgerKeys detecta languageAttempt, englishAttempt e englishA1Attempt, mantendo no máximo os dois ledgers já permitidos. Conquistas inglesas publicadas pelo perfil continuam no mesmo fluxo achievementActivities, com IDs conhecidos e datas comprovadas; v2 evita falha de tamanho no compartilhamento da coleção ampliada.

### Artes inglesas com resolução nativa, 07/11/2026

O pipeline scripts/achievement-art/english_art.py substitui a ampliação dos atlas antigos. Executar `python scripts/achievement-art/english_art.py --plan docs/achievement-english-art-sources.json` com os PNGs originais presentes nos caminhos do manifesto. Cada recorte precisa ter pelo menos 512 px; exportação atual reduz 627 para 512 e gera thumb de 256. O manifesto registra SHA256 de fontes e saídas. O comando também gera src/data/english-achievement-plates.ts para centrar PaperDigits nas placas reais. As URLs inglesas carregam revisão de cache em achievementArtPath.

Regressões: `python -m unittest discover -s scripts/achievement-art -p 'test_*.py'` impede ampliação e sobrescrita parcial; english-achievement-art.test.ts verifica 74 imagens, dimensões, hashes e mapa de placas. Evidências de comparação em escala igual e oito poses estão em artifacts/english-art-quality-review.

### Espaço do aluno: widget inglês, 06/11/2026 (Recife)

MathPracticeHero passa a alternar manualmente entre Matemática e Inglês. TodayView fornece onEnglishPractice, usando o mesmo sinal olena:enter-english e a navegação learn já existentes para abrir diretamente o percurso. englishStreak e englishProgress fornecem somente recibos aceitos, no fuso da conta, com a mesma expiração de 24 horas; um recibo inglês inválido não adia o aviso. Não cria dados ou progresso paralelos.

Arte inglesa escolhida pela responsável, sem os dois balões, em languages/olena-english-widget.webp; fonte e hashes em artifacts/english-student-widget/art-source.json. Seletores, teclado e toque testados em math-practice-hero.test.tsx; entrada direta coberta por app.test.tsx e e2e/english-student-widget.spec.ts. Capturas em artifacts/english-student-widget. Textos novos acrescentados aos catálogos pt-BR/en-US sem renumerar os anteriores.

### Widgets: decoração e preparação da Olena, 07/11/2026 (Recife)

MathPracticeHero prepara a imagem inglesa com Image/decode em idle e por intenção no seletor, respeitando saveData durante idle. A imagem visível tem fetchPriority high e não espera o efeito de entrada. Arte e Rive usam revisão v2.

Oliver: generate.cjs publica somente as seis imagens do personagem; nós e trilhas dos sinais foram retirados. O corpo foi limpo do fragmento amarelo remanescente. Exportar o primeiro quadro com `node scripts/oliver-peek-rive/export.mjs http://127.0.0.1:4176 /tmp/oliver-widget-rest.png` após gerar o Rive, mantendo 900 × 600. slice.cjs e camadas de sinais ficam como histórico da decomposição inicial, não devem refazer a arte atual. Manifesto e capturas em artifacts/student-widget-cleanup.

practice-hero-priority.ts deriva os dois resumos da regra compartilhada practiceStreak e de englishProgress aceito, no fuso da conta. Prioriza expiração em até uma hora, depois mais dias; datas futuras, recibos ingleses inválidos e ofensivas vencidas não ganham prioridade. MathPracticeHero mantém seleção manual separada da recomendação, inclusive quando chega histórico depois da primeira renderização.

## Atualização por gesto e selos, 07/11/2026

`PullToRefresh` acompanha toques no topo nas telas Espaço, Perfil e Notificações. A partir de 80 px de deslocamento amortecido, soltar recarrega o endereço atual. Puxada curta, cancelamento, multitouch, rolagem interna e gesto horizontal não recarregam. Campos, controles e diálogos ficam protegidos. O componente é desmontado nas telas de prática, sala, cronômetros e edição, preservando seus gestos. A contenção de overscroll é aplicada somente enquanto ele está montado. Não substitui indicadores que pertençam ao sistema operacional fora da página.

A apresentação usa `HelenaLoading` com variante `refresh` e SVG original de livro/estrela em papel. O lápis existente foi extraído para um arquivo SVG com a mesma animação CSS, reduzindo JavaScript; movimento reduzido continua desativando a animação. SVGs são recursos do próprio app, sem biblioteca nova. A arte inglesa mantém 900x600, WebP de 49.232 bytes e revisão `v=3` tanto na preparação quanto na imagem exibida.

`profileLabelNames` mantém somente BETA TESTER para o nome confirmado `bizzok`, removendo DEV e GALAXIA em todos os consumidores, incluindo os cartões públicos. As permissões dos outros nomes não mudam.

## Ícone Android e onboarding, 10/11/2026

O questionário usa palco central, uma pergunta visível por etapa e a mesma configuração da API. A arte Android de referência é android/store/play-store-icon-512.png. Rode node scripts/android/render-android-icons.mjs para gerar os ícones do manifesto. A troca no pacote instalado depende de gerar um novo APK/AAB assinado.

## Entrada e feedback de autenticação, 10/11/2026

Título da capa reutiliza PaperCardTitle e botão acompanha sua largura. Cadastro exige oito caracteres sem composição adicional local; Firebase continua autoritativo. Validação de email e senha no modal usa a notificação de papel compartilhada. OAuth externo mantém formulário acessível, cancelamento Google libera controles e pageshow restaura estado ao retornar do Discord. Sem alteração de configuração externa.

Validação: 30 testes de autenticação passaram; capa e modal conferidos em Edge 1280 e 390 px, claro/escuro, sem overflow. OAuth real não verificado. Primeira tentativa integral bloqueada por erros react-hooks em app.tsx e onboarding-view.tsx; a correção posterior da transição removeu esses erros, sem declarar o gate integral aprovado.

## Conta existente entre métodos, 10/11/2026

Proprietário confirmou uma única conta no Firebase; Google substituiu método manual e onboarding piscou por cerca de um segundo durante sincronização. App decide retorno de forma síncrona quando conclusão já chegou e OnboardingView aguarda conta após autenticação. Nenhuma fusão ou remoção de usuário. Google com colisão exige autenticação original antes de linkWithCredential; OAuth fica em memória. Discord consulta e-mail retornado pelo provedor e só associa automaticamente se único e verificado nas duas pontas; demais casos entram pela conta original para vínculo explícito. Configurações leem os provedores reais e o vínculo privado. Ver AUTHENTICATION.md para limites do Firebase em senha de e-mail não verificado. Testes locais com serviços simulados, OAuth e contas reais não verificados.

## Teto de JavaScript autorizado, 10/11/2026

Proprietário pediu explicitamente subir o teto após a medição de 1761,1 KiB. Orçamento total e teto rígido passam de 1748 para 1764 KiB, com 2,9 KiB de margem na medição atual. Entrada, dependências, outros orçamentos, workflows e tempos permanecem iguais. Ampliação cobre a entrada visual e a associação/retorno de contas; não foi alegada redução de tamanho nem de custo.

Validação final desta correção: 108 testes focados de entrada, associação Google/Discord, estados das configurações e política aprovados; um teste adicional do hook real recupera onboarding e progresso do mesmo UID ao voltar com Google. Quatro E2E de entrada em Edge PC/mobile claro/escuro passaram. TypeScript e build passaram; orçamento após autorização também passou (1761,1 de 1764 KiB, entrada 219,5 KiB). A tentativa integral anterior registrou treze falhas: doze expectativas antigas de onboarding/ícones/isolamento e uma redação técnica da política, esta última corrigida e revalidada no conjunto focado. Não foi alegado verify integral verde. OAuth/contas reais não exercitados, sem alterações externas e sem publicação/merge nesta revisão.

## PDF e fórmulas na folha, 12/11/2026

PDF entra pelo Upload da folha. Importar todas aceita uma ou várias páginas e descarta resultado tardio ao cancelar. Não mover esse fluxo para o + da estante.

Fórmulas usam notebook-formula-format.ts: parser limitado a 240 caracteres, layout compartilhado por notebook-formula-preview.tsx e handwriting-canvas.ts. Fonte permanece em sticky.text com formula=true. Suporta frações, raízes, expoentes, índices e símbolos comuns, sem compilador TeX externo. Testes: notebook-formula-format.test.ts e e2e/notebook-formula.spec.ts.

Botões físicos da caneta usam penBarrelErases/penTailErases em notebook-preferences.ts, defaults false/true. Preferências sincronizadas existentes, sem cadastro de dispositivo novo. Testar hardware antes de afirmar compatibilidade física.

## Editor da estante, 12/11/2026

NotebookShelf concentra a estante e seu rascunho de edição. Nome/remoções só entram no reducer ao salvar; seta cancela. Remoções individuais e da prateleira exigem confirmação, avisando sobre páginas. Campo opcional notebookShelfName, máximo 40, preservado pelo merge e pelos leitores legados. Não salvar o nome em preferência global solta, ele pertence à conta/workspace.

LibraryDialog foca o título ao abrir; não simular foco de teclado no X em aberturas por clique. Manter a indicação de teclado e o realce opcional de seleção como comportamentos distintos. Ferramentas e modais da estante compartilham madeira, ícones recortados coloridos e movimento reduzido. Datas da inspeção usam DD/MM/AAAA em português (ordem local em inglês) com PaperDigits, incluindo separadores.

Atualização de realce global, 12/11/2026: amarelo de foco agora depende de data-highlight-selections=true, por instrução explícita do proprietário. Desligado mantém foco de teclado com brilho neutro e campos sem sombra amarela. Não reintroduzir amarelo incondicional. Fundo da estante fixo na composição escura aprovada para ambos os temas; não misturar com --surface, que clareava o fundo no tema claro.

2026-11-13, estado vigente dos cadernos: o renderizador experimental 3D foi retirado por pedido do proprietário. As notas históricas de outubro sobre NotebookScene e notebook3dOptIn não descrevem mais código ativo. Permanecem o caderno 2D, as animações de capa/folhas e retorno à mesma posição da prateleira. NotebookPaperTools não tem modo de cena. A capa original foi preservada em src/components/notebook-cover-paint.ts; Three.js e sons exclusivos foram removidos. Preferências antigas são ignoradas sem perder som/movimento/realce/vibração.

Capas conquistadas: NotebookShelf mantém rascunhos por ID, confirma no Salvar prateleira e descarta pela seta. notebook-covers.ts descreve três opções (original gratuita, Matemática e Inglês por 100 acertos). cosmetic-achievements.ts compartilha o cálculo já usado pelo perfil. notebookCoverArt resolve capas/versos; data-cover-theme coordena lombada, contracapa, fundo da encadernação aberta e jornada animada. Fontes raster sem personagens em scripts/notebook-cover-art/sources; gerar WebP com node scripts/notebook-cover-art/generate.mjs. Mais detalhes em docs/NOTEBOOK_COVER.md. Publicar após validação local; deixar CI e merge para o Claude, conforme instrução atual.

## 13/11/2026, fechamento direto e lacre integrado

A capa fechada deixa de ser uma parada intermediária no fluxo da prateleira. Fechar pela seta Capa, pelo arraste da primeira folha ou pelo fim do caderno chama o retorno existente à posição original da prateleira. Removidos o título ao lado da seta, o total de folhas guardadas e os controles superiores Ver folhas. O índice da barra inferior continua disponível.

O lacre permanece preso à borda direita. O recorte visual fica em sua própria face, enquanto o suporte preserva a transformação espacial dos filhos. O medalhão amarelo é filho do lacre, acompanha seu giro e não aparece através do verso aberto. Não há animação independente do medalhão. PC e celular, temas claro e escuro, são cobertos nos testes de capas; o teste celeste cobre abertura, fechamento, arraste e retorno com foco restaurado.

## 13/11/2026, Todas as cores e fases do lacre

A capa LGBT Todas as cores é livre para todas as contas, sem conquista. Usa seis faixas da bandeira em papel facetado, costura creme, cantoneiras amarelas e a encadernação original. Fonte nativa paintPrideArt em notebook-cover-paint.ts, exportada pelo mesmo gerador para capa, verso e lombada WebP. O ID pride é validado e sincronizado no coverStyle existente, sem mudar páginas ou requisitos das capas de disciplinas.

O lacre permanece à direita com o medalhão preso à própria peça. Seu giro dura 420 ms com a curva de suavização do caderno. Na abertura, destrava após o transporte e antes de virar a capa. No fechamento, a capa encosta primeiro, depois o lacre trava e só então o caderno vira de lado e desliza para a prateleira. Movimento reduzido continua sem viagem animada.

## 13/11/2026, inspeção das ferramentas e marcações

As cinco ferramentas da barra inferior mostram a legenda de papel por hover ou foco visível, usando as cores e transição do rail desktop sem deslocar os botões. O nome acessível continua em aria-label. Lua e Sol usam o botão creme original e confere explícito.

Divisória e marcador agora abrem o modal original antes da colocação. A peça real é usada na prévia, em dimensões contidas, sem os transformadores exclusivos de folheamento. Cor e motivo atualizam o rascunho da prévia; confirmar fecha com animação e só então permite posicionar na folha. X/Escape cancelam a configuração nova. Campos, paleta e confere usam os elementos existentes do editor. O nome da divisória permanece horizontal.

Retirados os títulos sobre as folhas e o contador visível entre setas, preservados os dados e os rótulos de leitura de tela. PaperDigits renderiza os números com 11 px, como os antigos. Folheamento em 680 ms com dobra reduzida e sem balanço forçado de pouso das marcações.

O teste de encaixe reproduziu diferença de 2,88 px entre lacre animado e parado. A geometria final agora é medida no elemento real. O giro foi invertido para sair da capa, em vez de atravessá-la, com medalhão e aresta no componente NotebookClasp compartilhado. A aresta preserva a espessura na passagem de perfil.

Prova local: quatro E2E Edge passaram, PC/mobile e claro/escuro, incluindo tolerância de encaixe de 2 px, modal contido no viewport, dimensões das duas prévias, texto reto, troca de cor/motivo antes da colocação, fechamento animado, duas marcações na folha em movimento e retorno à prateleira. Capturas dos dois modais e do fechamento conferidas. TypeScript passou. CI completo não executado nesta etapa.

Encadernação, 13/11/2026: NotebookJourney mantém marcações em notebook-journey-marks, separadas do recorte do papel e da capa giratória. Não recolocar tabs na capa da viagem, pois duplica e faz aparecer no fim. book-cover__clasp-anchor cobre a espessura até a contracapa, com profundidade acima da folha frontal. Regressão: e2e/notebook-binding-continuity.spec.ts, quatro combinações PC/mobile claro/escuro.

### Propostas: infográficos motivadores e textos associados

As 60 propostas usam infográficos editoriais brancos com dados ou esquemas explicativos, seguindo as referências de textos motivadores, sem o estilo de papel recortado dentro do gráfico. Não voltar às fotografias genéricas nem aos pictogramas sem contexto. Cada proposal.id possui texto factual adaptado, discussão autoral, figura, fonte, período, abrangência, unidade e observação de leitura em scripts/data/essay-infographic-briefs.json. São 29 gráficos quantitativos e 31 esquemas qualitativos. Não atribuir estatísticas a esquemas nem transferir um indicador de domicílios para estudantes, de diagnóstico para prevalência total ou de denúncias para todas as ocorrências. As fontes são institucionais e os recortes históricos permanecem identificados. scripts/generate-essay-visuals.mjs gera os 60 SVGs locais e src/data/essay-visuals.ts sem consultas externas. O gerador usa o Prettier já instalado. O Texto 2 e seu crédito usam a mesma referência do gráfico; o Texto 3 contém a discussão autoral específica. A figura oferece link para ampliar e conserva a referência se o arquivo falhar. A leitura funciona sem API ou chave. Prévia temporária direta do catálogo: /tmp/essay-photo-preview.html, somente para desenvolvimento.

Hierarquia editorial da proposta: Texto I (contexto da fonte + figura) na coluna esquerda; Textos II e III na direita. Não recolocar a figura ocupando as duas colunas. Em celular, a mesma ordem se empilha em uma coluna. Limites da figura: 340 px de largura, 440 px de altura; manter o acesso à ampliação.

Textos motivadores ampliados: context (Texto I), authorText (Texto II) e discussion (Texto III) são textos de dois parágrafos separados por duas quebras de linha no brief editorial. Renderizar cada parágrafo separadamente. authorText substitui o uso direto de proposal.support na folha, removendo a orientação genérica repetida; o tema e o catálogo permanecem estáveis. Não gerar complementos genéricos por categoria nem acrescentar estatísticas sem nova verificação.

## Redação: revisão ortográfica após entrega

`EssayProofreading` só inicia ao entregar, sem modo assistido nem revisão nativa durante escrita. `essay-proofreading.worker.ts` carrega Hunspell WASM e VERO do próprio domínio; `domain/essay-proofreading.ts` preserva offsets UTF-16 e valida snapshot antes de aplicar. Cópia da entrega usa tag `essay-submission`, rascunho segue `typewriter-draft`. Nenhum serviço pago ativado. Licenças publicadas em `/third-party/essay-spelling.txt`. Próximas etapas, custos e gate de tamanho pendente: `docs/ESSAY_REVIEW.md`.

## Pesquisa de avaliação local de redações

A decisão do proprietário é não usar a API do Olena nem uma API com cota para corrigir redações. Pesquisa e benchmark reproduzível: docs/research/ESSAY_LOCAL_EVALUATION.md, scripts/evaluate-essay-topics.mjs e scripts/check-essay-evaluation.mjs. Runtime/modelos ficam apenas em tmp/essay-model-evaluation, fora das dependências do produto. MiniLM/E5 servem como candidatos para pertinência, não para atribuir nota. Não ativar classificação sem gate de qualidade, licenças e medição mobile.

## Triagem temática integrada, opcional após entrega

EssayTopicReview inicia essay-topic.worker somente por pedido explícito, com aviso de download. MiniLM fixado + perfis public/essay-topics/profiles.json (60 propostas) são comparados em domain/essay-topic.ts; textos curtos/repetidos e margens pequenas geram abstenção. Comparação é por bloco, parágrafo e conjunto, com offsets preservados; não produz nota. CSP permite downloads de huggingface.co e subdomínios de cdn.hf.co, texto permanece local. Worker formato ES para divisão de código, WASM single-thread, sem blob. Qualidade/limiares ainda experimentais e gate de tamanho pendente, conforme docs/ESSAY_REVIEW.md.

### Resultado de redação em tela própria (2026-11-20)

A entrega agora alterna o editor para uma tela de resultado com a arte existente da Olena. Não abre LibraryDialog; controles e botão flutuante do editor são ocultados. Retornar à folha preserva o rascunho e o histórico. A revisão ortográfica exibe contexto e distingue possíveis alterações de acentuação. Diagnósticos objetivos apontam parágrafos duplicados, bloco único e períodos longos, sem inferir qualidade ou nota. A triagem temática apresenta os parágrafos mais próximo e mais distante do tema, mantendo abstenção e consentimento para o modelo local. Não há nota pedagógica atribuída nem serviço pago ativado.

Arte do resultado: Poliana ensinando na lousa e Olena sentada aprendendo, fundo transparente, sem brilhos ou risquinhos decorativos; ilustração compacta no cabeçalho, adaptada a mobile. Asset public/essay-art/poliana-teaching-olena.webp.

### Viabilidade de notas locais (20/11/2026)

Cinco classificadores USP auditados e executados em laboratório isolado, com hashes de pesos fixados. Comparação exploratória: 24 avaliações públicas de 23 redações, C1/C4 mais próximas das notas humanas nesta amostra; C2/C3/C5 com maiores desvios. Entradas inválidas receberam notas positivas, e o limite de 512 tokens cortou textos. C1 convertida para ONNX Q8 (109,75 MB), funcionando em Transformers.js Node CPU; 22/24 previsões iguais ao FP32. Não houve teste em aparelho físico nem integração de notas no app. Licença explícita dos pesos não localizada, e licença do dataset tem divergência de metadados. Nenhuma API paga usada. Resultados e condições de integração em docs/research/ESSAY_GRADING_FEASIBILITY.md.

### Primeiro treinamento próprio (20/11/2026)

Corpus Essay-BR de revisão fixa e licença MIT declarada: 4.570 ocorrências, 4.568 retidas após exclusão de duas conflitantes. Divisão por IDs de proposta: 60 temas/3.122 redações de treino, 13/792 de validação e 13/654 de teste. Encoder local congelado leu integralmente 1.855.114 tokens; treino de cinco regressões com seleção apenas na validação, controles estrutural/lexical e mediana do treino. Cabeçalho semântico exportado com 166.691 bytes, reprodutível e com paridade aritmética em JS, sem pesos do encoder incluídos. MAE total semântico 119,51/1000, maior erro 680; C3 piorou em relação à mediana e não houve ganho consistente nas cinco competências. Portanto, notas continuam desativadas. Cache privado ignorado, nenhuma API paga ou dependência nova do app. Evidências e limites: docs/research/ESSAY_OWN_GRADER.md.

### Análise automática e marcações (20/11/2026)

Por pedido do usuário, a análise de tema inicia ao abrir o resultado da entrega, sem botão de download ou análise manual. Não inicia durante a escrita; cancelamento, retry e invalidação por texto/tema continuam. O primeiro uso pode baixar o modelo local automaticamente; nenhuma redação é enviada. As observações de tema, ortografia e organização foram reunidas em Marcações, com trechos do texto e marcadores facetados, mantendo apenas diagnósticos disponíveis e sem inventar notas ou avaliações de competências. Erros e resultados inconclusivos continuam explícitos.

Resultado de redação: Pontuação/Em breve substituem o rótulo pedagógico; contador de palavras removido do resultado. Revisão ortográfica e critérios recolhíveis com FocusPaperArrow roxa compartilhada; critérios mostram Em breve. Rodapé apenas Continuar para propostas. Sugestões do dicionário filtradas por validade e proximidade, com preferência por plural preservando radical (cidadões → cidadãos), sem alegar compreensão contextual.

Resultado: botão Veja aqui sua redação e a proposta exporta dois PNGs locais, com favicon, marca OlenaStudy e rodapé Feito por OlenaStudy. Redação usa snapshot entregue; proposta contém instruções, textos motivadores e infográfico com fonte. Geração via Canvas, fontes do app, sem dependências ou upload.

Entregas de redação agora são reabertas no resultado final, sem edição ou nova entrega; rascunhos não entregues continuam editáveis. Aba Minhas redações com ícone facetado verde próprio lista entregas da máquina atual. Propostas concluídas mostram Ver resultado. Continuidade e reabertura verificadas em PC e celular.

Compartilhamento de redação: ação ao lado do download com ícones monocromáticos próprios. Modal original apresenta prévia PNG 1080×1920 transparente, proposta × redação e tempo, com opção Incluir proposta. Compartilha arquivo via Web Share quando disponível; fallback de download PNG, sem upload ou link público. Prévia e alternância verificadas em 1366/390; canal alpha conferido. Tempo da entrega persistido em tag para reabertura; entregas antigas sem duração permanecem sem recuperação retroativa do tempo.

Máquina de escrever: entrada pela biblioteca integrada ao mecanismo View Transition existente, com aproximação e deslocamento leves; saída usa transição de retorno à estante. Movimento reduzido preservado, fallback sem bloqueio em navegador sem suporte. Fluxos verificados em 1366/390 e com reduced motion.

Folha de redação: painel recolhível no contador de palavras, com caracteres e opções 50/65/85 caracteres por linha (grande/média/pequena). Ajusta tamanho visual pelo espaço disponível e métricas da fonte, sem alterar conteúdo; fonte proporcional torna o número uma referência de capacidade. Fecha por clique externo ou Escape e mantém linhas da folha. Verificado em PC e celular.

Máquina de escrever agora participa da inspeção e personalização da prateleira como pastas: modal com detalhes, prévia e quatro skins (clássica, LGBT, Matemática, Inglês), preview imediato e aplicação pelo salvamento compartilhado. Usa collection.style existente sem migração ou alteração dos limites. Fluxos e quatro previews/salvamento verificados em 1366/390; 15 testes da biblioteca passaram.

Skins de prateleira: pastas, máquinas e cadernos ganharam Lua Sangrenta, Eclipse Solar e Eclipse Lunar gratuitos; LGBT e padrão permanecem gratuitos. Objetivos por item: Inglês 1/5/10 acertos; Matemática rodada 1/10 acertos/etapa 1. Integração às conquistas reais e preservação de desbloqueios legados de 100 acertos. Preview, bloqueio no seletor e validação no salvamento compartilham regras. Novos IDs aceitos no carregamento persistido.

### Créditos da Olena na pasta — 2026-11-21

Reutilizados orçamento, API autenticada e medidor das PRs 686/688/689 na main. Cabeçalho da pasta mostra saldo real à direita da seta, com PaperDigits amarelos; nenhuma conversão para dois usos ou dois créditos. Custo variável em neurons, reserva/acerto e limites do servidor preservados. O hook consulta ao abrir, após geração e na renovação. Sem conta/saldo disponível não inventa número. Testes de orçamento/servidor e 25 testes de UI aprovados; layout conferido a 390/1366px com fixture isolada de saldo, sem chamar IA.

### Gerações da pasta — somente Olena (2026-11-21)

Removida geração automática local de resumo, flashcards, quizzes e simulados na pasta. Reutilizados library-ai.ts, extração de fontes e generateWithOlena da main. Custo estimado para todas as categorias; tamanho altera custo de quiz/prova. Sem saldo desabilita, saldo insuficiente avisa sem bloquear tentativa. Backend mantém orçamento/reserva/acerto da main. 49 testes aprovados; conferência de cada modal em PC/mobile com fonte textual e saldo de teste sem gerar IA real.

### Acervo oficial Enem — 2026-11-21

Vestibular abre Enem dentro do app. Removidos título Provas anteriores e parágrafo sobre acervos; Fuvest permanece como link oficial. Grade original com 34 cartões (2010–2026, dias 1/2), 479 links de cadernos e gabaritos publicados, capas reais extraídas dos PDFs do Inep. Todos os links de prova encontrados nas páginas anuais estão indexados. Filtros ano/dia/progresso, salvos/conclusão e histórico de leitura neste dispositivo; não se apresentam tentativas ou notas fictícias. Seleção de variante e leitor PDF reutilizado com URL oficial; CSP permite somente download.inep.gov.br para esses arquivos. PDFs completos carregam por demanda; capas locais totalizam cerca de 2,4 MB. Scripts de atualização em scripts/fetch-enem-*.py, cache em tmp. TypeScript/ESLint focados e 8 testes aprovados; grade, filtros, variantes e renderização oficial conferidos em Edge 1366/390. Sem publicar nesta etapa.

### Ampliação Enem 2000–2026 — 2026-11-21

Acervo ampliado para 45 cartões e 498 versões oficiais. Edições 2000–2008 identificadas como Dia único (day=0); 2009–2026 mantêm dias 1 e 2. Cabeçalho mostra limites derivados do catálogo; filtro inclui Dia único. Capas reais das 11 edições adicionadas extraídas de PDFs oficiais. Os 498 links de prova publicados nas páginas anuais foram indexados, sem lacunas. Nove testes aprovados; geração do catálogo mantém IDs anteriores e histórico.

## 22/11/2026: conteúdo salvo da revisão Enem

- `src/data/enem-question-review.ts`: carregamento por caderno e validação contra gabarito oficial, fontes, justificativas A a E e consistência de contagens. A revisão não usa a API da Olena.
- `src/components/enem-question-explanation.tsx`: resolução e justificativas salvas, fonte/data, taxa observada, distribuição A a E, denominador, marcações inválidas, retry e anulação. Mantém navegação fixa e PDF da página isolada no resultado existente.
- `public/enem/reviews/README.md` documenta cobertura, proveniência editorial, limites e regeneração. Dez comentários iniciais de inglês (2022/2026) e 185 estatísticas de 2022. Não misturar número de questão entre cores ou idiomas nem apresentar referência publicada como aprovação humana do app.
- Reproduzir estatísticas: `py -3.12 scripts/build-enem-question-statistics.py CAMINHO/PARTICIPANTES_2022.zip --year 2022`. O arquivo de entrada vem da redistribuição CC BY 4.0 em https://doi.org/10.5281/zenodo.20130840 e não deve ser publicado no app. O script preserva as soluções existentes.
- Provas focadas: `py -3.12 scripts/test_enem_question_statistics.py`; `npx vitest run src/data/enem-question-review.test.ts src/components/enem-question-explanation.test.tsx`. A auditoria de cobertura evita anunciar o acervo inteiro como comentado.

## 22/11/2026: índice de páginas Enem

- `enem-question-pages.ts` reconhece cabeçalhos fragmentados, caixa mista e idiomas. Índice por caderno/URL em `public/enem/page-index` resolve 3.145 entradas dos 34 cadernos padrão de 2010 a 2026; não confundir com os 479 PDFs de variantes do catálogo.
- `build-enem-page-index.mjs` usa PDF.js e OCR Tesseract/Poppler local. Rodar `node scripts/copy-ocr-assets.mjs` antes, com PDFs oficiais em `tmp/enem-acervo`. Uso normal: `node scripts/build-enem-page-index.mjs`. O cache de texto/imagens fica em `tmp/enem-ocr-cache`. Argumentos opcionais `SHARD TOTAL` dividem a preparação; a auditoria completa deve ser consolidada após todos os grupos.
- `LibraryPdfReader` recebe `questionKey` e `indexVariantId` na revisão; valida o índice contra a URL e mostra somente aquela página. Cadernos sem índice usam localização/OCR no aparelho, sem IA generativa. Regressão da questão 9 cobre página sem texto e um único canvas.
- Abertura das páginas e conteúdo editorial são coberturas diferentes. Pedido do proprietário continua sendo todas as questões. Sem acervo próprio ou banco humano autorizado, a curadoria completa está pendente. Não anunciar o índice de páginas como se fossem 3.145 resoluções comentadas.

Redação com a Olena: capacidade essay de /api/helena (helena-essay.ts, essay-output.ts), mesmo orçamento de créditos, nota numérica atrás de OLENA_ESSAY_SCORE (desligada até medir). Ver docs/REDACAO_IA.md.

## 26/11/2026: anima??o da notifica??o do Foco

- BalloonArt.bitmap cont?m s? o tomate. notification_balloon sobrep?e balloon_worm, com notification_worm_motion no Android 28+ e quadro est?tico no modo reduzido/Android 26 e 27. AnimatedImageDrawable anima no host, sem atualizar notifica??es por quadro.
- Regenerar arte com node scripts/tomato-rive/notification-worm.cjs (sharp). Movimento e cores v?m de scripts/tomato-rive/worm.cjs e generate.cjs.
- Provas focadas: FocusPressEffectTest, FocusBalloonNotificationPreview*, FocusPressDeviceTest e NotificationWormDeviceTest. Os testes de aparelho usam callbacks isolados; n?o alteram sess?es reais.

- ?cone pequeno global: R.drawable.ic_stat_olena, branco com recortes transparentes. BalloonNotification e FocusAlarm compartilham a mesma arte; o sistema aplica a cor adequada da notifica??o.

## 27/11/2026: cron?metro notificado e navega??o persistente

- TimerNotificationCoordinator, iniciado pela OlenaApplication, observa FocusController e app resumed. TimerNotificationService mant?m s? notifica??o, sem overlay. TimerActionReceiver usa o mesmo controlador, com guarda para PendingIntent antigo. O cron?metro do sistema conta para cima sem atualizar a notifica??o a cada segundo.
- focusNotificationBuilder centraliza favicon, abertura do Foco, sil?ncio e exibi??o imediata dos servi?os. Timer e Pomodoro t?m canais/ids distintos e usam o mesmo layout de controles.
- NavigationTabs persiste a aba principal localmente. O destino inicial do NavHost deve continuar rememberSaveable para n?o quebrar retorno de telas internas ao recriar a atividade. BackHandler da raiz ? registrado depois do NavHost; ao retornar de fora, reabrir pelo lan?ador, n?o apenas pedir ActivityScenario.moveToState(RESUMED) com a tarefa fora de frente.
- Provas focadas: FocusSwipeDeviceTest, TimerNotificationDeviceTest, TimerLiveNotificationDeviceTest, TabPersistenceDeviceTest, AppNavigationTest e AppLinks/AppLinkColdStart. O teste real exige sess?o zerada e restaura modo/tempo/registros, sem concluir estudo.

## 27/11/2026: preferência global de realces e arte diária da rosa

- LocalRippleConfiguration em OlenaTheme é null quando Realçar seleções está desligado, inclusive para Foundation e Material. Não corrigir cada seta isoladamente nem pintar sublinhado preto como fallback. PaperButton só desenha a linha com a opção ativa. A regra permanente também está em AGENTS.md.
- FocusFlower usa o dia local para murchar a rosa em 0/60, sem tempo ao vivo; não usa mais 24 horas desde a última sessão.
- FocusRose.kt possui drawFocusRose compartilhado por tela e bitmap da notificação. Não voltar aos PNGs legados de rosa: as variantes exportadas eram idênticas e não representavam o estado murcho.
- Provas focadas: FocusFlowerTest, FocusRoseTest/360/411, GlobalHighlightsDeviceTest e FocusTimerNotificationPreview*. O teste de toque em área rolável deve avançar o relógio Compose para respeitar o atraso da indicação; não ampliar o comportamento do produto para contornar esse atraso do teste.

## Perfil Android e conta, integração 27/11/2026

- Coleções: ProfileScreen recebe ArcanaCollection/AchievementCollection, abertura inicial por id e callbacks de favoritos. AccountUi disponibiliza coleções/XP/contagens da conta via LocalAccountRuntime; prévias sem runtime não fazem rede.
- AccountRuntime é único em OlenaApplication; MainActivity restaura a sessão e oferece o runtime às telas. AccountDialogs implementa entrada por e-mail/senha, listas/busca paginadas e confirmações sociais. Escrita real não foi exercitada.
- Configuração de build: olena.firebase.apiKey/projectId/databaseUrl no gradle.properties do usuário. Nunca incluir valores no repositório. Modelo de ameaça e limitações em Shared/olenastudy-conta-android.md.
- Validação local: gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest; :app:testDebugUnitTest com filtros da camada alterada; :app:verifyPaparazziDebug com filtros de ProfileVisualParityTest/ProfileWideCoverTest/ArcanaParity/AchievementsParity.
- Prova física de coleções: olenastudy.app.ui.collections.CollectionsDeviceTest, fixtures só em memória. O pacote de instrumentação debug é olenastudy.app.debug.test. Escolher espaços de destaque pelo testTag exato, nunca pela ordem dos nós de acessibilidade.

## Fonte dos streaks da conta, 27/11/2026

AccountProfileStreaks projeta workspace, dias Pomodoro legados e fuso de três leituras autenticadas do mesmo uid. valuesFor exige uid atual e relógio; English exige atividades aceitas pelo motor curricular. Integração futura via AccountSnapshot/Runtime, sem unir o FocusStore global à conta. Ver docs/ANDROID_ACCOUNT_STREAK_AUDIT.md para API, isolamento, prova JVM e limites.

## Callback curricular English, 27/11/2026

Usar EnglishStreakAcceptance::accepted no parâmetro englishAccepted de AccountProfileStreaks.parse. O helper mantém ledger vazio, como o Perfil web; não filtra futuro, pois isso pertence ao relógio do adaptador. Corpus diferencial reproduzível por scripts/generate-english-streak-fixtures.mjs, sem instalação/rede. API, fronteira ISO/colação e prova em docs/ANDROID_ENGLISH_STREAK_ACCEPTANCE.md. Integração nas telas/conta ainda separada.

## Identidade autenticada no Android, 27/11/2026

AccountSnapshot.identity lê o mesmo item do XP. AccountIdentity converte campos web em ProfileInfo/ProfileLook e mantém baseline somente de identidade. rememberAccountIdentity usa uid da sessão e snapshot correspondente; preferências globais só servem sem conta. AccountIdentityActions é único por processo, reutiliza AccountIdentityEdits/CAS e fila poruid, reserva username antes de mudar, distingue pendência/conflito e expõe retry explícito. Não confundir Sent da gravação privada com publicação social. Teste físico de leitura: AccountIdentityReadDeviceTest; não escreve dados.

## API de workspace para streaks Android, 27/11/2026

AccountWorkspaceStreakApi(config, session).read() retorna AccountResult<String?> com projeção somente para AccountStreakItems.workspace. Não usar para cache/escrita do workspace completo. Autenticação e isolamento continuam em AccountStateApi/withToken; outros itens usam o transporte geral. Limites, prova pura e cuidados de integração em docs/ANDROID_WORKSPACE_STREAK_STREAM.md. Nenhum polling ou wiring de runtime incluído.

Perfil Android: AccountServices monta leitor dedicado AccountWorkspaceStreakApi para AccountDataRepository e CAS de favoritos por uid. UI AccountFavoritesUi expõe estado, nova tentativa e rebase por nova escolha explícita. Gates locais: testDebugUnitTest --tests '_data.account._' --tests '_WorkspaceStreakTransportTest_', assembleDebug e assembleDebugAndroidTest. Prova física pendente: AccountReadDeviceTest, ArcanaInspectionDeviceTest e ProfileCustomizerFooterDeviceTest (inclui fonte200%).

Conexoes Android: SocialFeedParser filtra perfis publicos invalidos apenas em connections.people, como requestSocial da web; envelope de ate50 e next0..1000 continua validado. SocialConnectionsReadTest usa fixture sintetica e cobre uid/owner/kind e TooLarge sem elevar1MB. Para distinguir listas, favoritos privados e filas locais no aparelho, executar AccountReadDeviceTest (4 testes). Restauram apenas session, sem AccountRuntime.start e sem replay de edicoes; o repositorio e lido diretamente. A string generica account_err_invalid tambem e usada para favoritos/identidade: sua aparicao no Perfil nao identifica o endpoint que falhou. No Samsung,4/4 passaram no app anterior e no candidato; a causa do alerta da imagem nao se reproduziu. Nao contornar certificado nem ampliar transporte a partir somente do texto do alerta.

Preflight Android de favoritos/identidade: ProfileStateReadTransport amplia somente GET HTTPS do stateV2 completo com X-Firebase-ETag:true para 8 MB, necessario ao CAS existente que preserva todos os itens. Outros endpoints e erros permanecem em 1 MB. AccountReadDeviceTest tem 5 casos e o preflight recusa qualquer PUT e para antes de escrever, sem flush/start/limpeza de filas. Diagnostico real: 1.162.617 bytes causavam TooLarge/InvalidResponse no transporte geral, embora listas e fonte privada passassem. 53 JVM e 5 leituras fisicas aprovados. Nao reenviar filas reais para validar este ajuste. Contrato e limites: docs/ANDROID_PROFILE_STATE_READ.md.

Preflight de perfil: ETag Firebase pode vir como hash base64 sem aspas. ProfileEditCas aceita esse formato e ETag forte entre aspas, ecoa o valor exato no If-Match e nunca usa wildcard/null_etag ou PUT incondicional. AccountReadDeviceTest tem6casos, incluindo comparacao de baselines e formato do ETag sem PUT nem alteracao das filas. Diagnostico de29/11: ambas as filas combinam com o remoto, mas o parser anterior descartava o ETag, gerando MissingEtag. Nao inferir Conflict pelo texto generico da UI. Nao iniciar MainActivity para uma prova somente leitura: ela tenta reenviar filas. Contrato/provas/limites em docs/ANDROID_PROFILE_ALERT_ETAG.md.

CAS do Perfil: nao combinar If-Match com print=silent, pois Firebase responde400. PUT usa somente auth na query e HttpRequest.discardSuccessfulBody=true para nao materializar o eco; os demais pedidos mantem leitura limitada. Erros412/400 continuam lidos com teto. ApprovedFavoriteReplayDeviceTest e opt-in, requer aprovacao real e approvedFavoriteReplay=true; AccountReadDeviceTest permanece somente leitura. Prova de29/11:2PUT200/Sent, filas vazias,6leituras e Perfil30s sem alertas. Capturas privadas fora do Git.

## Diagnóstico autorizado das galerias Android

`scripts/android-gallery-window-proof.py` coleta geometria e efeito do X via ADB. Exige janela física atual explicitamente liberada, serial informado e keyguard desativado. Interrompe se outro app estiver à frente; `profile` aceita também o Launcher Samsung. Não executar replay ou controles de favoritas na conta real. Executar uma ação por vez, conferir resultado e parar na primeira falha. Capturas reais em artifacts/arcana-window/real são locais e não devem entrar no Git ou em anexos sem revisão de privacidade. Ver docs/ANDROID_COLLECTIONS_PARITY_AUDIT.md.

## Diagnóstico e validação do Perfil Android, 30/11/2026

- AccountMissingDataReadDeviceTest: verifica publicação core/final/runtime usando leituras GET, sem iniciar filas de edição; depende de conta autenticada com conquistas publicadas.
- AccountProfileVisibleReadDeviceTest: inicia MainActivity, abre Perfil durante carga, confirma nome/contador e navega para Configurações por toque central. Não edita a conta; a inicialização normal do app mantém seu comportamento existente de filas.
- ProfileHeaderTouchDeviceTest: fixture com toque central na engrenagem expandida/compacta e edição sem salvar. Rodar com am instrument-e class, na ordem teste de fixture e depois os dois testes de conta. Exigir Samsung acordado/desbloqueado e reinstalar somente com-r.
- Capturas dos testes autenticados ficam no cache do dispositivo; provas locais e logs não entram no Git. Sincronizar Compose com waitForIdle antes de aguardar o estado de conta.

## Visita pública Android, 30/11/2026

AccountFriendsDialog e AccountConnectionsDialog passam a pessoa para AccountPublicProfileDialog. SocialProfileDetails valida a projeção pública; PublicProfileVisitContent reutiliza artes e coleções sem edição. PublicVisitSurface é compartilhada pela visita e pelas fixtures. Contrato e validação: docs/ANDROID_PUBLIC_PROFILES.md. Provas: artifacts/public-profile/RESULTADO.md. Testes de aparelho: PublicProfileTouchDeviceTest e PublicProfileReadFlowDeviceTest. Exigir tela acordada/desbloqueada, instalar com-r e não iniciar filas de gravação nos testes de leitura.

- Segurança pública: ProfileSafetyDialog/ProfileSafetyContent centralizam modal de bloquear, desbloquear e denunciar, sem rede no componente. ProfileSafetyModalDeviceTest valida toques e geometria; PublicProfileReadFlowDeviceTest cancela os dois modais no fluxo real. Cartas públicas: tile até130dp com padding4dp, arte até100dp, gap16dp, três itens na mesma linha, proporção348/598. Provas em artifacts/public-profile/SAFETY-CARDS.md.

## Validacao de publicacao no Windows

Criar checkout de validacao com git -c core.autocrlf=false worktree add e instalar dependencias proprias com npm ci. Nao reutilizar node_modules de outra versao. Para Paparazzi completo, usar um worker e renovar o processo entre grupos de classes para limitar memoria, sem alterar assercoes. Protocolo e limites em docs/ANDROID_PROFILE_PUBLICATION.md.

## Avatares, prévia modular

Executar node previews/avatar-editor/server.cjs e abrir http://127.0.0.1:8780/?cabelo=16. Catálogo e composição em previews/avatar-editor/editor.js. Ver detalhes de camadas, correção da coroa e limites em previews/avatar-editor/README.md.

Android, Matemática com a conta (06/12/2026): `MathAccountSync` envia só `helena.mathPlaceRewards.v1` (pontos, Poeira cósmica, cartas reveladas) com leitura e gravação condicionais (ETag e If-Match) do item, mescla em três vias igual à web (`MathRewardsMerge`) e mantém o registro do aparelho com dono por conta. Progresso das fases e XP continuam só no aparelho. Detalhes, modelo de ameaça e limites em CURRENT_STATE_AUDIT.md.

- Android: o XP (`helena.room-xp.v1`) sincroniza com a conta pelo `MathAccountSync`, gravando só o campo `xpLedger` dentro de `helena.profile.v1` (ver CURRENT_STATE_AUDIT).

## Android: build baixa a voz de Inglês, 06/12/2026

O build do app Android baixa na primeira vez, e confere por SHA-256, o AAR do sherpa-onnx (GitHub) e os três arquivos do Whisper tiny.en (Hugging Face, revisão fixa) para `android/app/build/`, e os coloca nos assets. Precisa de rede no primeiro `assembleDebug` ou `assembleRelease`; depois fica em cache até um `clean`. O app instalado cresce cerca de 104 MB e a fala por microfone não faz nenhuma requisição de rede. Só frases de até 6 palavras viram fala. Detalhes em `docs/ENGLISH_SPEAKING.md` e na auditoria.

2026-12-06, onboarding Android: avatar do onboarding é o montado por peças (só no aparelho) e a Olena das conversas usa Rive (res/raw/olena_reading.riv); código em android/app/src/main/java/olenastudy/app/{domain,data,ui}/onboarding. Regras, arte e catálogos vêm do site por scripts/android/export-onboarding-rules.mjs, export-onboarding-art.cjs e export-onboarding-catalogs.mjs (rodar de novo quando o questionário, a arte ou os catálogos mudarem). Testes: `./gradlew :app:testDebugUnitTest` e, no aparelho desbloqueado, `:app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=olenastudy.app.ui.onboarding.OnboardingFlowDeviceTest -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true`. As capturas ficam em getExternalFilesDir/onboarding-proof.

## Android: Agenda sincronizada com a conta, 10/12/2026

Fluxo: tela (`ui/screens/AgendaScreen.kt` e `ui/agenda/`) chama `AgendaAccount.change`, que grava no cache do aparelho e enfileira operações (`domain/agenda/AgendaOps.kt`). `AgendaAccount.sync` lê o espaço de estudos, aplica só a fila e grava com ETag. As regras de calendário ficam em `domain/agenda/` e espelham `src/domain/agenda*.ts`.

## Android: peças do avatar vindas da prévia, 11/12/2026

Para trazer peças novas da prévia (pasta natal-avatar): copiar de `preview/reconstruidas/` só as imagens que não estão em `retired` do `catalogo.json`, converter para WebP (bocas ficam em PNG) em `android/app/src/main/assets/avatar/`, atualizar `AvatarCatalog.kt` (contagens, nomes, ordem de exibição, peças retiradas) e `AvatarRender.kt` (ordem das camadas e `LayerFrame` dos cabelos largos). `AvatarCompositionTest` falha se faltar imagem de alguma peça. Depois rodar `recordPaparazziDebug` e conferir as capturas.

## Ponte de suporte Discord

Fluxo e configuração em SUPPORT_DISCORD_SETUP.md. Núcleo: support-discord.ts; REST: support-discord-transport.ts; ativação e resposta diferida: support-discord-runtime.ts. O endpoint existente discord-interactions delega só depois da assinatura e do servidor permitido. Web usa SupportChat e Android SupportApi/SupportSettingsContent. Outbox fica no próprio ticket; GET tenta pendências. Retentativa com app fechado e exclusão da cópia Discord dependem do agendamento protegido support-delivery, não ativado automaticamente.

## Suporte, encerramento, 12/12/2026

Atendimento aceita POST com operation close/reopen, restrito ao dono da conversa ou equipe autorizada. closedAt é opcional para compatibilidade e mantém o histórico. Discord tem Fechar atendimento ao lado de Responder, com a mesma validação de administrador, servidor e thread. Mensagens para conversa encerrada são recusadas. Consentimento passa a aviso visível junto ao envio, sem checkbox. Android não foi alterado, recompilado nem instalado nesta entrega; integração pelo Claude em trabalho separado.

## Atendimento: abrir, fechar e reabrir

O usuário abre o ticket antes de escrever. POST em action=support aceita open, close e reopen, e cada mudança vira aviso no thread do Discord. Detalhes em docs/SUPPORT_DISCORD_SETUP.md.

## Espaço e notificações Android, 14/12/2026

Continuidade local em `helenastudy-support`, `fix/perfil-app-dados`, ainda sem commit. `HomeScreen.kt` mostra apenas saudação e primeiro nome em `PaperLine`, com `MilestonesButton` abaixo; a saudação atualiza no ciclo de vida. `NotificationsHeader` fica junto da seta e o sino não duplica o atalho dos marcos. Autocurtida continua bloqueada, agora com explicação visível e semântica desabilitada.

`NoticeNotifier.allowed` verifica permissão, bloqueio do app e do canal. `openSettings` aponta para as configurações do canal quando ele está bloqueado; a tela relê o estado ao retomar e trata a recusa da permissão. Eventos novos usam `NoticeDelivery` em primeiro plano e `NoticeJobService` em segundo plano. Este último consulta periodicamente, pode atrasar e não substitui um serviço de push.

Validações: `NotificationRulesTest`, `ProfileSocialApiTest`, 8 capturas Paparazzi revisadas e `NoticeDeliveryDeviceTest` no aparelho. O teste nativo publica apenas fixtures locais e limpa os próprios avisos. Detalhes, comandos e limites no registro de 14/12/2026 em `CURRENT_STATE_AUDIT.md`.

Ajuste posterior do Espaço: saudação com vírgula de 28 dp, nome de 52 dp logo abaixo, ambos à esquerda. `PaperLine` recebeu alinhamento opcional (padrão continua centralizado) e `PaperGlyphDraw` inclui vírgula. Capturas clara/escura e `PaperGlyphsTest` conferidos.

## Convite à prática no início Android, 14/12/2026

`HomeScreen` agora inclui `HomePracticeInvitation` abaixo de Seus marcos. A ilustração é Canvas com coordenadas comuns aos recortes originais do onboarding; respeita a largura útil, com limite de 340 dp para a arte e 440 dp para título/CTA. `AppShell` passa `onPractice` que usa a navegação existente para Learn. Não alterar a navegação inferior para ligar esse CTA. Capturas em `HomePracticeInvitationTest` cobrem 360/411/840 dp nos dois temas, junto das capturas completas do Espaço. Não instalar APK sem avisar o proprietário para ele coordenar com Claude.

Revisão de 15/12/2026: o bloco abaixo dos marcos é `HomeDiscoveryInvitation`, sem ligação com Learn. Callback `onDiscover` opcional em HomeScreen; CTA Vamos lá! desabilitado até a criação da experiência, conforme resposta do proprietário. Arte nova art_olena_discoveries.png, título amarelo e texto amplo sobre curiosidade. Detalhes da geração em OLENA_DISCOVERIES_ART.md.

Pose ativa do convite revisada em 15/12/2026: art_olena_meditating.png, com meditação de pernas cruzadas. Lettering NOVAS DESCOBERTAS novamente roxo. As demais decisões do convite permanecem.

Arte ativa do convite após nova direção do proprietário em 15/12/2026: art_olena_widget_welcome.png, derivada diretamente da Olena orgulhosa dos widgets, abraçando estrela e com pequeno aceno. Substitui as poses de meditação. Tamanho de 125 unidades, proporção preservada; título roxo e callback pendente mantidos.

Arte ativa do convite: art_olena_discovery_peeking.png, composição nova gerada a partir da identidade dos widgets, com cabeça inclinada e duas patinhas apoiadas na trilha. Tamanho 118 unidades. Substitui a edição da pose que abraçava a estrela.

Posição vigente da Olena no convite: art_olena_button_rest.png, deitada sobre o PaperButton real, fora da trilha. Box compartilhado mantém a imagem acima do rótulo, sem interceptar o botão. As propostas anteriores de personagem na trilha foram substituídas por pedido explícito do proprietário.

Layout vigente do Espaço após teste no celular: HomeScreen usa fillMaxSize sem scroll; convite ocupa o restante com weight e a trilha se adapta proporcionalmente à altura livre. Removidos texto pequeno e Olena sobre o botão por pedido do proprietário. HomePracticeInvitationTest.espaco_sem_rolagem captura a página completa em altura realista de 750 dp, com header e navegação. Não restaurar a imagem ou o espaçador antigo de 144 dp do CTA.

Olena nova sobre o círculo amarelo do convite: art_olena_discovery_balance.png, posição 166/145 e tamanho 105 dentro da base 310x290 da trilha. Não aumenta altura, não altera o layout sem scroll aprovado e não repõe personagem no CTA. Pose e identidade documentadas em OLENA_DISCOVERIES_ART.md.

Arte escolhida explicitamente pelo proprietário para o círculo amarelo: art_olena_widget_pleading.png, cópia exata de 04-implorando dos widgets, sem redesenho. Posição 166/145, tamanho 105. Substitui art_olena_discovery_balance, mantendo todo o layout sem rolagem.

## Xadrez: conta e partidas com amigos (2026-12-22)

- Conta: `ChessIslandStore` (aparelho) -> `ChessAccountSync` -> `stateV2/items` (`olena.chess.device.v1`).
- Amigos: `ChessOnline.kt` -> `ChessMatchApi` -> `/api/profile-social?chess=list|match|waiting` -> `chess-match-handler.ts` -> `privateChess`.
- Novos desafios: `CHESS_PUZZLES=arquivo CHESS_PART=n ./gradlew :app:testDebugUnitTest --rerun --tests '*DailyPuzzleFactory'`.
