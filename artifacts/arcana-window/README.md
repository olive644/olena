# Galerias Android: candidato parcial

Base: 474c4826. Branch: fix/arcana-window-touch.

## Resultado

- X do cabeçalho Arcano: NÃO REPRODUZIDO. No Perfil real da build já instalada, fechou duas vezes pelo centro906,229, bounds[840,163][972,295]. Conquistas fechou no centro966,244. Não houve instalação nesta janela nem alteração de favoritas. A coleta encerrou quando outro aplicativo assumiu o foco.
- Candidato: libera crescimento dos nomes dos destaques Arcano a200%; reduz padding dos nomes de Conquistas e restaura alvo próprio44dp para seus X. Não muda o cabeçalho Arcano nem refaz os X Arcano do Tecão.
- As16 capturas foram abertas em quatro pranchas. Nomes Arcano aparecem completos a200%. Compromisso fica inteiro a100%, mas continua quebrando dentro da palavra a200% em Conquistas.

## Validação local em30/11/2026

- assembleDebug e assembleDebugAndroidTest: BUILD SUCCESSFUL,3m57s.
- verifyPaparazziDebug: BUILD SUCCESSFUL,57s. XML:16 capturas,9 ArcanaCollectionTest,10 AchievementCollectionTest.35 testes,0 falhas,0 erros.
- ProfileGalleryWindowTouchDeviceTest e CollectionControlsTouchDeviceTest compilaram, mas NÃO EXECUTADOS. A nova instrumentação não substitui prova no aparelho.
- git diff --check passou.

## Evidência e privacidade

candidate-build-final.log e candidate-verify.log registram a compilação e verificação. proof/*.json contém somente coordenadas e efeito observado dos três toques reais. baseline-images contém16 imagens anteriores; snapshots/images contém as16 imagens do candidato. As pranchas *-matrix.png são do candidato.

Capturas reais da conta e dumps completos permanecem locais em real/, fora do commit e do pacote compartilhado. Não anexar sem revisão. Nenhuma publicação, push, instalação ou limpeza nesta retomada local.

## Limites e próxima rodada

Paridade completa, causa do deslocamento, sons, movimentos, conteúdo rolado das inspeções, comparação web/Samsung dos quatro modos e dupla prova de cada controle: NÃO PROVADO. A matriz completa está em docs/ANDROID_COLLECTIONS_PARITY_AUDIT.md.

Só retomar ADB após nova janela explícita do dono/Tecão. Antes de cada ação: KEYCODE_WAKEUP, showing=false e foco no OlenaStudy (Launcher Samsung permitido apenas para abrir o app). Parar ao primeiro app diferente. Install somente-r, nunca uninstall/pm clear. Não rodar ApprovedFavoriteReplayDeviceTest nem tocar em favoritas na conta real.

Na janela autorizada: preservar e diagnosticar a build instalada antes de substituir; abrir galerias pelo Perfil e coletar fechamento no centro do desenho. Depois instalar-r app/teste candidatos e executar apenas as duas classes de toque em fixtures, confirmando efeitos. Não afirmar correção do cabeçalho sem reprodução e prova antes/depois.
