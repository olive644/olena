# Perfil: auditoria completa do cabeçalho

Base b09e4540. Proposta isolada, não integrada, instalada ou publicada. Esta matriz não declara paridade integral nem correção comprovada no Samsung. O protocolo exige toque físico e conta real; esta tarefa proíbe ADB, portanto essas provas dependem da rodada física do responsável, sem gravação na conta.

## Referências e escopo das provas

- W1: `web-owner.png`,374x197px, foto original do proprietário, estado recolhido e tema claro. Hash idêntico à imagem já medida na proposta1167067e. Engrenagem aproximadamente44x44px, tolerância1px. Não existe foto web expandida, escura ou com escala de fonte controlada nesta entrega.
- K1: `installed-owner.png`,720x1600px, Samsung instalado, estado expandido com pequena rolagem. Não é o mesmo estado de W1. A faixa de status ocupa cerca de58px; a comparação de conteúdo deve descontar essa faixa, sem deformar proporções.
- S1: CSS original em `src/views/profile-view.css`, `src/components/profile-labels.css`, `src/components/profile-customization.css`, `src/paper-buttons.css`; componentes em `src/components/profile-showcase.tsx`. As três folhas principais são idênticas às já examinadas em1167067e. A inspeção pública de28/11 reproduziu58x44px; não determina os estilos da sessão fotografada.
- P1: `ProfileFixedHeaderParityTest`, fixture do componente compacto com as quatro etiquetas confirmadas da referência,360dp,100/200%,claro/escuro, progress0/0,12/1. Não é conta real.
- P2: `ProfileHeaderCompositionTest`, produção `ProfileScreen` inteira com as coleções sintéticas fornecidas por parâmetros e os callbacks reais de composição,360dp,100/200%,claro/escuro, estados expandido/parcial/recolhido. Usa ScrollState controlável; o padrão da tela preserva rememberScrollState. Não inicia AccountRuntime, rede ou filas. Consequentemente etiquetas confirmadas e XP real ficam ausentes/indisponíveis, sem inventar dados de conta. Não substitui AppShell/Samsung autenticado.
- P3: `ProfileHeaderBehaviorTest`, regras de progresso e movimento reduzido. Não prova uma animação vista no aparelho.

## Tabela obrigatória

| elemento web | Kotlin | status | prova (teste/captura) |
|---|---|---|---|
| Engrenagem: face quadrada aproximadamente44x44px em W1 | Candidato44x44dp; ícone original22dp; callback onSettings preservado | Medida-alvo reproduzível; **NÃO PROVADO no Samsung** | W1; P1 settings_uses_css_box; P2 expandido/recolhido |
| Papel da engrenagem: creme, borda1px, sombra inferior3px, facetas12%/14% | #fff9ef, borda#d7cbb7, base#c8baa4, duas facetas originais; cantos5/13/6/11dp | Proposta visual; **NÃO PROVADO toque/estado pressionado físico** | S1 paper-buttons.css:593/1184; P1; W1 tem suavização que limita medir cores exatas |
| Nome compacto: Manrope,14,4px,700; linha medida19px |14,4sp/19sp,700; caixa sem altura extra de fonte; uma linha com reticências | Verificável em fixture; **NÃO PROVADO AA/fonte física exata** | W1; S1 profile-view.css:771; P1 e P2 |
| @ compacto:10,4px, linha14px; menor Manrope servido600 |10,4sp/14sp,600 | Verificável em fixture; **NÃO PROVADO sessão real** | W1; public/fonts/fonts.css; P1 e P2 |
| Etiquetas compactas:7px, linha7, padding2/3/3, gap3, tracking0,21 | Mesmos valores; placa12dp a100%,19dp a200%; topo47dp a100% | Medidas do candidato anterior preservadas; **NÃO PROVADO em conta real integrada** | S1 profile-view.css:1296; P1; P2 não falsifica etiquetas sem conta |
| Etiquetas: CREKS,DEV,BETA TESTER,GALAXIA; recorte7%/25%/75%/93% e sombra interna3px | Artes geométricas, cores e ordem preservadas; CREKS inverte no escuro | Presença no componente; **NÃO PROVADO tema escuro contra foto web** | W1 só claro; S1 profile-labels.css; P1 quatro cenários |
| Avatar compacto40x40px, left56/top10, arte original |40dp, mesma arte jairo, escala0,85+0,15p | Verificável em fixture; **NÃO PROVADO desenho comparado no mesmo estado físico** | W1; S1 profile-view.css:742; P1 e P2 |
| Barra fixa: altura64px, cantos8/20/8/14, sombra4px; aparece opaca após32px | Altura mínima64dp, adaptada à fonte; mesmas condições/cantos/sombra |100% verificável por fonte; **NÃO PROVADO web200%**, sem referência equivalente | S1 profile-view.css:794; P1/P2 |
| Identidade esmaecida durante rolagem parcial; invisível em p0 | alpha=p, translateY=8(1-p); movimento reduzido muda após metade | Não remover: fonte web também contém o efeito; **NÃO PROVADO animação física** | S1 profile-showcase.tsx:101 e profile-view.css:752; K1 parcial; P1/P2/P3 |
| Capa mobile: altura168px; conteúdo da mesma arte original |168dp, ContentScale.Crop e arte original do projeto | Presença e medida por código; **NÃO PROVADO contra foto web expandida** | S1 profile-view.css:810; K1; P2 expandido |
| Avatar expandido: caixa112px, x16/y116; moldura124%, sem borda/sombra |112dp, x16/y116; moldura1,24; arte jairo e nonbinary na fixture | Presença/medidas por código; **NÃO PROVADO conta real/comparação web expandida** | S1 profile-view.css:816 e profile-customization.css; K1; P2 |
| Placa de nível junto ao retrato; dados reais da conta | Componente LevelBadge original; fixture mostra indisponível, não nível6 inventado | **NÃO PROVADO dado/posição contra web expandida** | K1 mostra nível6; W1 não mostra placa; P2 não usa runtime |
| Nome expandido24px, editar44px, intervalo6px; linha flexível | Nome24sp preservado, editar44dp; candidato adiciona gap6 e altura mínima44 em vez de fixa | Ajuste por CSS; **NÃO PROVADO no Samsung/web expandida** | S1 profile-view.css:843/890; K1; P2 100/200% |
| Lápis de editar perfil: SVG30px, sem placa/sombra | Arte original30dp em alvo44dp; callback abre edição | Presença/código; **NÃO PROVADO toque real e abertura** | S1 styles.css:3026; ProfileScreen CoverCard; P2 |
| Lápis de escolher capa: SVG22px, top112/right12, alvo mínimo44 | Antes30dp, candidato22dp; top112/right12, alvo44dp | Diferença nominal reproduzida no código; **NÃO PROVADO efeito físico** | S1 profile-view.css:97/898; K1; P2 antes/depois |
| @ e etiquetas expandidas compartilham fluxo flex-wrap em ProfileShowcase | Kotlin mantém @/pronomes e etiquetas em blocos sucessivos | **DIFERENÇA DE ESTRUTURA; NÃO PROVADO visualmente**. Listada, não alterada sem foto equivalente nesta proposta | S1 profile-showcase.tsx:237; CoverCard; W1 é compacto, K1 expandido |
| Fundo e base do cartão expandido: superfície, linha e sombra5px | Papel original com shift5dp; cores por tema | Presença e valores; **NÃO PROVADO cores/tema escuro web expandido** | S1 profile-view.css:47; P2; somente K1 expandido |
| XP/barra, adicionar amigo, QR, seguidores/seguindo abaixo da identidade | Componentes existentes preservados; dados sintéticos/indisponíveis em P2 | **NÃO PROVADO dados reais/toques/composição autenticada** | K1; P2; account/runtime não alterado |
| Engrenagem abre configurações; editar abre diálogo; retrato/capa abrem customizador | Callbacks existentes preservados, sem mudar dados/conta | **NÃO PROVADO toque central por adb input tap e performTouchInput** | ProfileScreen e AppShell por código; sem ADB nesta tarefa |
| Foco, pressionado, hover, sons e efeitos globais | profileAction e preferências globais preservados | **NÃO PROVADO** | Inspeção estática não comprova efeito; P1 usa realce desligado |
| Fluxos vizinhos: configurações, edição, customizador, amigos, galerias e inspeções | Elementos existentes identificados; alterações de Arcano/Conquistas seguem frente Jairo | **NÃO PROVADO nesta entrega** | Matriz complementar Shared/olenastudy-evidencias/arcana-close-jairo/MATRIZ-PARIDADE.md; não houve execução física ou nova prova desses fluxos |

## Divergência44/58 e limite das referências

Reaproveita-se a investigação documentada em1167067e: a regra44x44 é sobreposta pela largura global58px em paper-buttons.css:1184, fora de media query. Os wrappers completos reproduziram58x44, padding0, DPR1, escala1 e nenhum transform na produção pública de28/11. Não é44px mais padding, nem escala uniforme que explique a razão quadrada da foto. A origem dos estilos da sessão fotografada continua **NÃO PROVADA**. A foto tem prioridade para o candidato nativo44x44; não se alterou CSS web.

## Gate de entrega

Baseline, candidato e verify: 34/34 por rodada, zero falhas/erros. AndroidTest compilado; sem teste fisico. 56 PNGs originais e 12 pranchas. Medidas das etiquetas: 12/19dp e topo47dp a100%.

Limites da renderizacao e problemas visuais observados estao documentados no README.md desta pasta. A200%, placa de nivel excede sua face e botoes de amigos cortam texto, ja no baseline. Samsung, conta real, sons e estados pressionados: NAO PROVADOS. Nao ha declaracao de paridade integral.
