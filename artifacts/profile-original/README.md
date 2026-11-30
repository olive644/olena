# Perfil: referências originais compacta e expandida

Proposta isolada para revisão do proprietário; sem instalação, ADB, push ou publicação. Base de integração 717e97ee, incluindo 7142c850. A proposta anterior a88cdabe foi reaplicada e revisada conforme as novas imagens. Este relatório substitui as medidas históricas do diretório profile-header-full.

## Referências e causas visuais

As duas novas imagens têm 720×1600px. Na compacta, a face da engrenagem fica aproximadamente em x588..704 e y84..172: 116×88px, compatível com 58×44dp na normalização usada pela fixture. A escala original do navegador não foi informada; tolerância de cerca de 2px nas bordas suavizadas. A nova foto é diferente da antiga face quadrada de 44px. A regra global de `paper-buttons.css:1184` confirma largura58, e a regra593 mantém altura44.

O brasão antigo desenhava um topo retangular e laterais verticais até72%, com número em Manrope18sp. O original usa o polígono `12% 0,90% 0,100% 70%,50% 100%,0 70%` e `PaperDigits` em24px (SVG66×98). O candidato usa esses contornos originais e as cores originais de face/profundidade/facetas. `digit-source-proof.json` comprova identidade das dez paths de contorno com `public/paper-digits.svg`.

O @ e as etiquetas do expandido eram blocos sucessivos. A web usa flex-wrap no mesmo fluxo, com intervalo10px. O candidato coloca @, grupo de etiquetas e pronomes nesse fluxo, com quebra quando necessário. Não concede etiquetas pelo nome exibido; a produção mantém a origem confirmada da conta.

A estrela de XP passa a usar as três paths exatas de `RoomPointsIcon`, com cores de `profile-study-widgets.css`, em vez de uma exportação raster. Intervalo entre estrela e texto corrigido de6 para4dp conforme `profile-social.css:29`. A fonte, os valores e o preenchimento proporcional continuam alimentados pelo XpDisplay da conta; não foram fixados nível, XP ou conquistas na produção.

## Matriz de paridade

| elemento web | Kotlin candidato | status | prova |
|---|---|---|---|
| Engrenagem58×44, ícone22 | Mesmas dimensões; borda1, sombra3 e facetas preservadas | Medida local; Samsung NÃO PROVADO | Novas fotos; CSS593/1184; ProfileFixedHeaderParityTest |
| Ação Configurações | Callback preservado no nó visível | Verificação local por ação semântica; toque físico NÃO PROVADO | ProfileOriginalReferenceTest.settings_callback_is_bound_to_the_visible_control; AndroidTest preparado |
| Compacto: avatar40, x56/y10; nome14,4 e @10,4 | Valores e artes originais preservados; linhas19/14 sem espaçamento extra Android | Fixture comparável; conta real NÃO PROVADA | Foto compacta; testes compactos100/200%, claro/escuro |
| Etiquetas compactas7px e gap3; placas12/19 com fonte100/200 | Correção anterior preservada | Medidas locais; web200/escuro NÃO PROVADO | ProfileAccountLabels; goldens de CompactProfileHeader |
| @ e etiquetas expandidas no mesmo fluxo | FlowRow com gap10, quebra e pronomes depois | Comparação local; composição autenticada NÃO PROVADA | Foto expandida; profile-showcase.tsx:234; ProfileOriginalReferenceTest |
| Capa azul, avatar urso e moldura original | Fixture usa mathematics/jairo/nonbinary do catálogo original | Artes presentes; recorte da conta real NÃO PROVADO | PNGs novos antes/depois |
| Nome e lápis expandido | Medidas anteriores preservadas: editar44, arte30, gap6 | Fixture; toque real NÃO PROVADO | CoverCard; AndroidTest |
| Lápis da capa | Original22 em alvo44 | Fixture; toque real NÃO PROVADO | CSS e CoverCard |
| Brasão NV, polígono assimétrico amarelo | Polígono original, sombra3, posição preservada | Proposta visual local | profile-study-widgets.css:202; ProfileLevelBadge; antes/depois |
| Número do nível com faces de papel | Paths originais do SVG, cores originais nos dois temas | Originalidade comprovada por paths; dados reais NÃO PROVADOS | digit-source-proof.json; snapshot de nível6 sintético |
| Estrela roxa de XP e gap4 | VectorDrawable copiado das paths originais; mesmas cores | Originalidade por código e comparação local | room-paper-icons.tsx; profile-study-widgets.css:6; ic_profile_xp_star.xml |
| Nível/XP e barra proporcional | Fonte existente da conta; sem alterações em AccountRuntime ou xpFill | Dados/carregamento reais NÃO PROVADOS nesta frente | XpDisplay e CoverCard; fixture explícita132/350 |
| Conquistas: contador ao lado do título | Renderizador existente preservado; teste deriva quantidade da coleção e total do catálogo | Renderização local; causa do sumiço na conta NÃO PROVADA aqui | SectionHeader; fixture2/catalogTotal; diagnóstico de dados assumido pelo Tecão |
| Números1 e7 nos brasões destacados | Desenho existente usa entry.target e paths originais; não é texto fixado no layout | Catálogo e renderização local | general-agenda.target=1, days-7.target=7; AchievementArtView.drawAchievementPlate |
| Transparência durante rolagem | Comportamento web mantido; não removido como fantasma | Código e fixture; animação física NÃO PROVADA | profile-view.css:752; testes de progresso |
| Fonte200%, estados pressionados, som e fluxos vizinhos | Sem mudanças globais; limites visuais descritos na revisão | NÃO PROVADO no Samsung | Sem ADB; não declara paridade integral |

## Provas e limites

A fixture é sintética e reutiliza CoverCard, CompactProfileHeader, SectionHeader e AchievementHighlightsRow de produção. O nível6/XP132/350 é uma entrada explícita do teste, não um dado obtido da conta. O contador deriva dos dois IDs obtidos da fixture, e o total é carregado do catálogo; não se fixa45/187. Os algarismos dos brasões vêm de entry.target no catálogo original.

O fundo geométrico da fixture é uma seleção sintética do catálogo e difere do fundo claro decorado da conta fotografada. Seguidores e Seguindo não recebem contagens inventadas. Esses elementos não são provas de reprodução da personalização autenticada; mantêm o mesmo estado antes/depois. Fonte200% ainda corta texto nos botões de amigos/conexões, defeito já existente e preservado fora desta proposta. O ornamento NV mantém o tamanho gráfico do CSS, enquanto a linha textual Nível/XP continua acompanhando a escala de fonte.

Baseline: código visual de717e97ee, com os mesmos pontos de injeção de XP/etiquetas e ScrollState usados pelo candidato; os valores padrão continuam lendo a conta. Viewport360dp, densidade2, temas claro/escuro e fontes100/200%, dados iguais antes/depois. Paparazzi reduz screenshots completas de720×1600 para450×1000; as pranchas ampliam1,6× por vizinho mais próximo. Os originais ficam intactos. Os screenshots de componente compacto permanecem720×840. A referência tem barra de status58px e navegação global que a fixture não simula.

A ação semântica verifica que o callback de Configurações responde no nó visível. Não substitui toque central nem navegação real no Samsung. O carregamento da conta e a causa do desaparecimento do nome/contador pertencem à investigação do Tecão; esta entrega não faz alegações sobre essa causa.

Resultados de execução, revisão visual e commit serão registrados em `RESULTADO.md` após a rodada. Não aprovar como paridade total sem a prova física coordenada e referências web equivalentes200%/escuro.
