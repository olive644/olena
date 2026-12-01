# Giro da carta: alvo semântico e limites da conclusão

Base ced68d40, feat/android-profile-parity. Branch fix/android-arcana-stage-target,
worktree jairo-arcana-gesture/olena. Sem ADB, instalação ou execução física.

## Causa comprovada na árvore de interação

ArcanaScreen mantém um Column clicável envolvendo a inspeção. O palco definia
role, contentDescription e StateDescription, mas não estabelecia uma fronteira
de mesclagem. O rótulo usado pelos dois testes físicos resolvia para o ancestral
clicável, não para o Box que tem o detector e a graphicsLayer.

Isso reproduziu em três larguras no renderer atual, antes de mudar o produto:

| Largura lógica | ID pelo rótulo / ID do palco | Bounds pelo rótulo (px) | Bounds reais do palco (px) |
| -------------- | ---------------------------- | ----------------------- | -------------------------- |
| 360            | 6 / 27                       | 57,48–1023,2352         | 135,465–945,1857           |
| 411            | 67 / 88                      | 57,48–1176,2352         | 212,465–1022,1857          |
| 840            | 128 / 150                    | 57,48–2343,2472         | 165,465–1095,2063          |

ArcanaStageTargetTest falhou3/3 ao exigir identidade entre alvo pelo rótulo e
alvo pela tag. Depois de semantics(mergeDescendants=true) no próprio palco,
passou3/3: IDs e retângulos são idênticos. Não se alterou detector, coeficiente
do arrasto, arte, tamanho, layout ou animação. Os3PNGs antes/depois têm SHA256
idênticos; todos os três foram abertos para inspeção.

É o comportamento documentado do Compose: clickable mescla descendentes; um
filho que também mescla permanece uma superfície independente.
[Fonte oficial](https://developer.android.com/develop/ui/compose/accessibility/merging-clearing).

## O que o diff permite descartar

- ArcanaInspection conserva pointerInput(Unit)/detectDragGestures, consume e
  setAngle, sem mudança de fórmula: y+=dx×0.9 e x-=dy×0.25, com limite de tilt.
- Em360dp, o palco anterior era min(310,(360−72)×.78)=224.64dp; agora270dp.
  Em411dp era264.42dp; agora270dp. Portanto não encolheu nesses contextos.
  Em840dp continua310dp; weight divide o espaço e não remove seu size explícito.
- As22linhas acrescentadas em CollectionMotion são CollectionFavoriteStar.
  Não modificam CardGlints nem qualquer detector de giro.
- As imagens renderizadas mostram o palco sem sobreposição visual. Isso não
  substitui uma prova física de entrega/consumo dos eventos.

## Limite causal importante

Não está provado que esse erro de alvo explica sozinho as4falhas do Samsung.
Em360/411, o centro do ancestral ainda cai dentro do palco no renderer; em840
fica fora. Logo é incorreto afirmar apenas com esses números que o dedo passou
fora da carta no Samsung. A árvore semântica incorreta está comprovada; falha do
detector físico e regressão especificamente em0644aad4 continuam não confirmadas.
O ancestral clicável já existia em eebe75fe, então não atribuir a origem desse
erro à mudança de largura sem executar a comparação física proposta pelo Tecão.

## Experimento físico pronto

ArcanaStageTargetDeviceTest usa CollectionsTestActivity, major-01 bloqueada,
movimento reduzido e nenhuma conta/coleção real:

1. description_and_tag_are_the_same_input_surface compara IDs e bounds das duas
   árvores; a mensagem de falha contém ambos os retângulos.
2. raw_stage_receives_150px_drag_and_recenter injeta o mesmo swipe150px/500ms,
   mas na tag STAGE_TAG com useUnmergedTree=true. Lê o ângulo desse mesmo nó,
   exige mudança e verifica recentralização. Também exige palco com largura>150px.

Entregues dois commits: o primeiro contém testes/nota/goldens, permitindo ao Tecão
executar só os testes novos sobre ced68d40; o segundo muda apenas a linha de
semantics do produto. A prova JVM de identidade falha intencionalmente no primeiro
commit isolado, passando com o segundo.

Na base, raw-pass + teste antigo-fail isola erro do alvo/observação; raw-fail
significa que ainda é necessário investigar entrega/slop/cancelamento do gesto.
Depois da correção, executar os2testes novos e o antigo
CollectionsDeviceTest.swipe_changes_the_stage_state_and_recenter_restores_it.
Somente um resultado real no Samsung pode encerrar a causa do0° observado.

## Validação local

- before.log e before/TEST-*.xml:3testes/3falhas de identidade, sem erro de compilação.
- after.log:3testes/0falhas/0erros e compileDebugAndroidTestKotlin passaram.
- before/ e after/: mesmos3PNGs e XML de cada etapa.
- Um worker, heap1536m, parallel=false, Kotlin in-process. Sem suíte ampla.
- Gradle encerrado e liberado à Andreyna após essa rodada; nenhuma espera de
  aparelho nem processo de build deixado ativo.

Comando da rodada final, em android/:

```powershell
.\gradlew.bat :app:recordPaparazziDebug --tests '*ArcanaStageTargetTest' :app:compileDebugAndroidTestKotlin --no-daemon --max-workers=1 '-Dorg.gradle.jvmargs=-Xmx1536m -Dfile.encoding=UTF-8' '-Dorg.gradle.parallel=false' '-Pkotlin.compiler.execution.strategy=in-process'
```

Auxiliares locais: android/local.properties copiado para build e ui-classes.jar
extraído do AAR já em cache para consultar a API de teste; não entram na entrega.
Conta/runtime/ProfileScreen/ArcanaScreen/CollectionMotion permanecem intactos.
