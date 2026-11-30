# Galeria e detalhe de Conquistas — revisão das capturas Samsung

Base: feat/android-profile-parity 63872483, worktree isolada
C:/Users/User/.codex/worktrees/jairo-achievement-review/olena,
branch fix/android-achievement-gallery-review.

Referências: image-3.png (web galeria) / image-7.png (Kotlin galeria),
image-4.png (web detalhe) / image-6.png (Kotlin detalhe). O primeiro envio
trazia image-8, que é o perfil; image-6 foi localizado em Shared/Transfers/
66ea4efd-5fd8-412c-b16c-3defa402fb00 e aberto antes da correção.

## Alterações e evidência

| Região                    | Referência original                                                                        | Candidato                                                                                                                                                                                                                                                            |
| ------------------------- | ------------------------------------------------------------------------------------------ | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Slots do editor           | math-achievements.tsx:455-486; math-achievements.css:184-225; achievement-motion.css:26-28 | Altura mínima80, conteúdo em coluna: arte64, nome11.2sp, gap4, padding10, X18 no canto3. Preserva remover pelo slot inteiro, callbacks e arrasto.                                                                                                                    |
| Cabeçalho da galeria      | math-achievements.css:462-475; image-3                                                     | Header96dp em vez77: título desce9.5dp e seletor19dp, mantendo dimensões das artes. Isso reproduz os alinhamentos observados na captura, sem mudar o wrapper do perfil.                                                                                              |
| Aba selecionada           | achievement-motion.css:2-17                                                                | Sublinhado amarelo permanente em aria-selected, sem apagar os outros ícones com a preferência de realce extra desligada.                                                                                                                                             |
| Scrollbar                 | overflow:auto em math-achievements.css:452; image-3                                        | Indicador persistente4dp calculado por itens visíveis; aproximação visual do scrollbar, não um controle arrastável. A lista conserva seus gestos.                                                                                                                    |
| Janela e ferramentas      | AchievementsScreen/Dialog; image-6                                                         | decorFitsSystemWindows=true; barra de ferramentas fora da área rolável e altura mínima48. O recorte do Samsung não apareceu no Paparazzi de base: correção física ainda precisa ser confirmada.                                                                      |
| Largura do painel e chips | math-achievements.css:438-459,273-283; image-4                                             | Margem19dp reproduz a largura322dp observada na web360 (inferência compatível com limite nativo do dialog). Borda1dp passa a descontar largura útil: chips quebram4+3+1. Dígitos .66×.98em, gap .025em.                                                              |
| Meta selecionada          | math-achievements.css:246-251,283-285; achievement-motion.css:730-732                      | Meta100 amarela mesmo com realce extra desligado; etapas obtidas não selecionadas mantêm sublinhado verde.                                                                                                                                                           |
| Espaçamento do detalhe    | math-achievements.css:50-54,491-498,554-570,273-279                                        | Elimina gaps extras somados às margens já representadas; ferramentas continuam acessíveis enquanto o corpo rola.                                                                                                                                                     |
| Tipografia                | math-achievements.css:491-495,554-570; paper-digits.css:1-18                               | Título Manrope800, data com os contornos vetoriais originais, cores do tema, separadores800 e gaps por grupo de dígitos.                                                                                                                                             |
| Arte/fundo                | math-achievements.tsx:68-84                                                                | Reconstitui a miniatura sob a imagem completa, como data-achievement-preview, sem desenhar sombra branca arbitrária. Não há regra de sombra branca para uncommon no CSS consultado; a equivalência óptica desse contorno ainda depende da captura física.            |
| Estrelas roxas            | arcana-radiance.tsx:6-18,23-39; arcana-radiance.css:36-60; CollectionMotion.Glints         | Posições percentuais,8 estrelas, tamanho14×23.8dp, cor#b99aff e animação por raridade já correspondem ao original. Não deslocadas arbitrariamente para igualar dois instantes diferentes. Testes de movimento passaram; fase/efeito no Samsung permanecem pendentes. |

## Capturas e testes

AchievementGalleryReviewTest: largura lógica360dp, altura800dp, áreas equivalentes
às barras do sistema29/15dp, tema claro e detalhe escuro, movimento reduzido,
LocalHighlightSelections=false. O renderer salva450×1000px (escala1.25), em ambos
os lados; não são capturas do Samsung nem imagens redimensionadas manualmente.

Fixture em memória: favoritas rounds-50/general-agenda/days-7; correct-1/10/50/100
obtidas e correct-100 com data29/10/2026. Só os estados relevantes do topo/primeira
linha e do detalhe correspondem às referências: itens restantes são bloqueados,
não reproduz os45 itens reais da conta. Nenhuma concessão ou persistência real.

before/ contém3PNGs da base63872483; after/ contém3PNGs finais. Todos os seis
foram abertos para revisão. Galeria: nomes/X/aba e medidas alinhados com image-3.
Detalhe: ferramentas visíveis,100 amarelo,4+3+1. Em360×800, a base do último chip
fica parcialmente abaixo da viewport inicial: é preciso uma rolagem curta.
Não aprovada paridade total por pixel nem equivalência de fase animada; imagens
estáticas usam movimento reduzido e não comprovam som nem glints animados.

- before.log:3/3 renders da base, BUILD SUCCESSFUL.
- final-record.log:3/3 renders finais e compileDebugAndroidTestKotlin passaram.
- final-verify.log:26testes,0falhas,0erros:3render +4catálogo +10coleção +9movimento.
- Não repetidos os61testes da entrega anterior nem a suíte completa.
- Houve uma chamada intermediária rejeitada por --tests associado à tarefa de
  compilação; ordem dos argumentos corrigida, não foi falha de código ou memória.

Comandos em android/, sempre um worker, heap1536m, parallel=false, Kotlin in-process:

```powershell
.\gradlew.bat :app:recordPaparazziDebug --tests '*AchievementGalleryReviewTest' :app:compileDebugAndroidTestKotlin --no-daemon --max-workers=1 '-Dorg.gradle.jvmargs=-Xmx1536m -Dfile.encoding=UTF-8' '-Dorg.gradle.parallel=false' '-Pkotlin.compiler.execution.strategy=in-process'
.\gradlew.bat :app:verifyPaparazziDebug --tests '*AchievementGalleryReviewTest' --tests '*AchievementCollectionTest' --tests '*AchievementCatalogTest' --tests '*CollectionMotionTest' --no-daemon --max-workers=1 '-Dorg.gradle.jvmargs=-Xmx1536m -Dfile.encoding=UTF-8' '-Dorg.gradle.parallel=false' '-Pkotlin.compiler.execution.strategy=in-process'
```

## Prova física entregue, ainda não executada

AchievementGalleryReviewDeviceTest tem2testes preparados e compilados:

1. Mostra o nome da favorita e verifica que tocar o slot remove só esse ID da fixture.
2. Abre diretamente correct-100 no diálogo real, verifica fechar/compartilhar,
   rola até2500, volta à meta100 e verifica seleção/ferramentas ainda visíveis.

Tecão executa essa classe no Samsung e captura os mesmos estados. Também precisa
confirmar inset/statusbar, som audível, glints no mesmo instante e o contorno da arte.
Nenhum ADB, instalação, publicação, rede real ou preferência global alterados aqui.
ProfileScreen/AccountUi/runtime/CuePlayer não modificados.

Arquivos auxiliares: android/local.properties copiado da worktree principal apenas
para build local; logs e imagens em artifacts/achievement-review. Nenhum segredo
incluído nesta pasta de evidências. Gradle liberado à Andreyna após a verificação.
