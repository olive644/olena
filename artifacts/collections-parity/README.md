# Coleções Android: correção candidata de paridade

Base: af2efca1. Branch: fix/android-collections-visual, worktree jairo-collections-visual/olena. Dependências já do Tecão: 86ab1d25 (rota de áudio) e eebe75fe (CuePlayer.ready), aplicadas localmente sem alterar seu contrato. Integrar somente o novo commit desta entrega; não reaplicar essas dependências.

## Diferenças corrigidas e referências originais

| Estado/região | Referência web original | Antes → candidato Kotlin |
|---|---|---|
| Galeria Conquistas, X | math-achievements.tsx:430-454; math-achievements.css:7-38 | X **já aparece** no baseline renderizado; alvo44/arte28 → alvo48/arte32. A ausência relatada no aparelho não foi reproduzida aqui. |
| Inspeção Conquistas, fechar/ferramentas | math-achievements.tsx:582-637; math-achievements.css:113-125,440-484 | Tela inteira, seta à esquerda/X à direita → painel de largura máxima560, margem12 mobile, X à esquerda, estrela e compartilhar à direita. Voltar do sistema fecha a inspeção; entrada direta devolve onDismiss. |
| Inspeção Conquistas, placa/data/texto | math-achievements.css:50-54,494-498,554-570; math-achievements.tsx:660-707 | Placa limitada pela coluna interna → min(270dp,65% da janela), margem vertical12; data com recorte e dígitos24; título20.8 e corpo16. A conquista usa achievement-static-art, não a regra de250/58vw do estágio giratório. |
| Estrela favorita/não favorita/bloqueada | room-paper-icons.tsx:2-15; profile-cards.css:96-128; math-achievements.css:113-125 | Ícone roxo de perfil → caminhos completos de RoomPointsIcon: favorita face#facc15/profundidade#a76b08/dobra#fff0b5; não favorita muted/line/soft. Ícone28; Arcano favorito escala1.1. Estrela de inspeção Arcano permanece visível e desabilitada quando não pode salvar. |
| Navegação Tarot | profile-cards.tsx:232-271 | Seta junto ao título, compartilhar antes da estrela → X externo preservado; seta na faixa interna à esquerda, estrela/compartilhar à direita. Voltar do sistema retorna à coleção. |
| Tarot bloqueado na inspeção | oliver-card-inspection.tsx:24-35 | Arte esmaecida → arte completa na inspeção, como OliverCard original. A galeria bloqueada continua esmaecida. |
| Dimensão/colunas Tarot | profile-cards.css:347-368,526-547 | Regra78% genérica → estágio min(270dp,viewport−80dp) mobile; min310 na metade disponível em duas colunas, gap32; breakpoint usa viewport600. |
| Interpretação e data Tarot | profile-cards.css:368-457; oliver-card-inspection.tsx:36-100; profile-cards.tsx:272-297 | Texto solto e data antes do texto → painel soft com recortes16, base roxa5, cabeçalho com linha3, tópicos surface e ícones originais de arcana-icon.tsx; data depois da interpretação. |
| Cartas nos três destaques do perfil | profile-cards.css:28-90,514-526,573-579 | Mesmo slot70/altura154.3 da galeria → contexto separado: teto110 mobile/150 largo, max-width700, gap clamp8..24 por viewport, altura natural e rótulo sem limite artificial de duas linhas. Editor da galeria permanece70. |
| Conquistas nos três destaques do perfil | math-achievements.tsx:342-405; math-achievements.css:148-156,337-380,660-667 | Slot80/arte64 sem nome → arte+nome, gap10, teto116 mobile/140 largo; vazio clicável mínimo110. Seletor mantém sua composição compacta. Não adicionada placa externa, que pertence ao wrapper do ProfileScreen. |
| Som de inspeção direta | math-achievements.tsx:186-212; profile-cards.tsx:82-110 | initialSelected não chamava cue → efeitos observam selectedId e cues.ready; Conquistas só toca item obtido, por raridade, com deduplicação existente. Clique e entrada direta usam a mesma seleção; gate global preservado. |
| Efeitos | arcana-radiance.tsx:6-39; arcana-radiance.css:1-104; achievement-motion.css:1-70; math-achievements.css:688+ | Preservados glints, foil, entrada e troca de etapa. Verificação temporal abaixo distingue efeitos realmente renderizados de apenas existir um hook. |

## Evidências e condições equivalentes

Dados apenas de exemplo em memória: cartas major-00/01/17 e cups-01; conquistas rounds-1/5, correct-1, general-streak-bronze; bloqueada rounds-10 com progresso7/10; listas vazias explícitas. Callbacks de teste não gravam conta. Antes e depois usam os mesmos testes/fixtures/tema/tamanho.

- Before: execução da UI af2efca1 (restauração dos cinco arquivos com backup em finally), 21 PNGs, mais2 PNGs novos da região de interpretação com rolagem480dp. Logs before.log e before-interpretation.log. A primeira chamada PowerShell tratou aviso Java como erro; a conferência posterior terminou com exit0 e tarefas em cache. Não se confunde essa falha do invólucro com falha de teste.
- After: 23 PNGs (galerias/inspeções360 e411, claro/escuro, e destaques isolados no Pixel5 padrão) e4 APNGs. Cada PNG foi aberto em pranchas de revisão antes de considerar o candidato; interpretação possui prancha própria antes/depois. Os destaques têm fundo transparente na fixture isolada: isso não comprova contraste no wrapper real do perfil.
- Rodada record:61 testes,0 falhas (27 de renderização,34 de domínio/movimento). Rodada verify final também passou61/61, zero falhas, em1m22s (final-verify.log).
- APNGs a4fps entre0 e1400ms:6 quadros por cenário. Arcano ligado6 hashes distintos/reduzido1; Conquistas ligado6/reduzido1. Isso comprova mudança visual no renderer e supressão com reduzir movimento; não comprova fluidez física nem áudio audível.
- Browser original React em fixture local: web-achievement-earned.png, web-arcana-locked.png e web-arcana-interpretation.png. Componentes/CSS reais importados; localStorage só deste localhost contém amostras. Nenhuma conta conectada. ts-fsrs ausente no node_modules compartilhado foi extraído do cache npm para artifacts, sem instalar/alterar dependências do projeto.
- Medida browser: largura útil345 em viewport360 com gutter15; estágio Arcano265×455.36, estrela28; painel de interpretação258 de largura. Conquistas: static-art224.25; estrela28. A montagem dos portais fora de app-shell altera a cascata de alguns botões (44 em vez da regra fonte48), portanto essa captura não é aprovação de equivalência por pixel.
- Medidas complementares de Andreyna: Shared/olenastudy-evidencias/profile-showcase-review/relatorio-final.md e revisao-composicao-pendente.md. Vitrine depende da largura útil do wrapper, não apenas do viewport. Não confundir espaçamento interno da placa com margem do grid.

Comandos: gradlew.bat :app:recordPaparazziDebug e :app:verifyPaparazziDebug, filtros ArcanaParity360/411, AchievementsParity360/411, ArcanaInterpretationParity, CollectionHighlightsParity, CollectionEffectsParity, CollectionMotion, ArcanaCollection, AchievementCollection, ArcanaLayoutAndMeanings; --no-daemon --max-workers=1, heap1536m, parallel=false.

## Limites de aprovação

Não alegada paridade total ou por pixel. Ainda cabem ao integrador: confirmar X/toques/retorno e som audível no Samsung, gate global, moldura externa dos widgets em ProfileScreen, três destaques preenchidos/títulos longos/fonte200% e dimensões largas/tablet na composição real. O brilho difuso da estrela selecionada do Arcano (drop-shadow CSS) não foi reproduzido; foram corrigidos desenho/cores/escala. Artedefault/layout de compartilhamento não alterados nesta rodada. Nenhum item real concedido; sem ADB, instalação, publicação, gravação remota ou alteração de preferências globais.

Arquivos locais auxiliares: android/local.properties copiado, junction node_modules para a instalação já existente, logs/backups/capturas/cache npm/fixture/servidor sob artifacts/collections-parity. Entrega seleciona somente fontes/testes/snapshots/este relatório; backups e dependências auxiliares não entram no commit. Servidor e aba local encerrados ao concluir.
