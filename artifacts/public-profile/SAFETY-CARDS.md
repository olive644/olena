# Modais de segurança e medidas das cartas

Instalado no Samsung SM-G780G em 30/11/2026, com `install -r`, sem apagar dados.

## Mudança

- Bloquear, desbloquear e denunciar usam janela própria de papel, com cores, recortes, texto, campo e botões roxos da referência. Cancelar, X e voltar do sistema fecham sem enviar. Durante envio os controles ficam desativados. Denúncia só habilita Confirmar após pelo menos dez caracteres.
- As cartas públicas seguem o flex da web: três itens na mesma linha, espaço de 16 dp, tile com limite de 130 dp e padding de 4 dp, miniatura com limite de 100 dp e proporção 348/598. O tile encolhe igualmente quando necessário. Não existe quebra para uma segunda linha como no antigo FlowRow.
- Exemplo em janela de 360 dp: conteúdo de 258 dp, dois espaços de 16 dp, tile de aproximadamente 75,33 dp e arte de 67,33 dp. As cartas maiores da implementação anterior ocupavam 100 dp cada e forçavam a quebra da linha.
- Nenhum contrato de rede ou dado da conta foi alterado nesta correção.

Referências: três imagens do proprietário; `src/components/profile-social.css`, `.profile-safety-confirm`; `src/components/profile-cards.css`, `.public-profile-cards`, `.profile-cards__tile` e `.profile-cards__miniature`.

## Provas e limites

| Elemento da web                               | Kotlin                                  | Status             | Prova                                                                 |
| --------------------------------------------- | --------------------------------------- | ------------------ | --------------------------------------------------------------------- |
| Bloquear em modal original                    | Papel, texto, Cancelar, Confirmar e X   | PROVADO            | Fixture de toque e abertura/cancelamento no perfil real               |
| Denunciar em modal original                   | Campo, aviso e ações em janela própria  | PROVADO            | Fixture e abertura/cancelamento no perfil real                        |
| Motivo obrigatório                            | Confirmar desativado até dez caracteres | PROVADO            | Toque de fixture, sem rede                                            |
| Cancelar e fechar                             | Desfaz somente a abertura da janela     | PROVADO            | Testes individuais de X e Cancelar                                    |
| Confirmar bloqueio/desbloqueio/denúncia       | Callback existente preservado           | PROVADO EM FIXTURE | Nenhum envio real executado                                           |
| Três cartas na mesma linha                    | Row com redução proporcional de largura | PROVADO            | Bounds no Samsung: mesmo topo, mesma largura, três posições distintas |
| Proporção e limite de tamanho                 | 348/598 e no máximo 100 dp              | PROVADO            | Asserções geométricas no Samsung                                      |
| Claro/escuro, celular/tablet, fonte 100%/200% | Imagens com rolagem                     | PROVADO NO JVM     | 32 verificações visuais; não é prova visual física integral           |

- `ProfileSafetyModalDeviceTest`: **8/8**, APK final. Callbacks em memória, sem bloquear ou denunciar contas.
- `PublicProfileReadFlowDeviceTest`: **2/2**, APK final. Busca e retorno continuam funcionando; no perfil real os dois modais abriram e foram cancelados. Identidade e favoritos da conta permaneceram iguais.
- `PublicProfileTouchDeviceTest`: **19/19** na rodada de regressão anterior ao último ajuste cosmético dos cantos. Nenhuma mudança funcional posterior nessa tela.
- `PublicProfileVisitParityTest`: **32/32** na verificação visual final, após gravar as imagens aprovadas. Larguras 360/840 dp, claro/escuro e fontes 100%/200%.
- App e AndroidTest compilaram. `git diff --check` passou.
- SHA256 do APK final local e instalado, conferidos iguais: `9ae911f1e66d2403ab9b05c4720b3fa51bb23157c5701a3505028dba1a9c6c06`.

A última instalação esperou o proprietário desbloquear o aparelho, conforme o protocolo. A rodada final foi executada com tela acordada e sem bloqueio. Não houve envio de bloqueio, denúncia ou compartilhamento externo. Não há declaração de paridade integral do app.

Prévias anexadas usam **dados sintéticos**. Logs: `public-profile-safety-final-build.log`, `public-profile-safety-final-verify.log`, `public-profile-safety-device-final.log`, `public-profile-safety-regression.log` e `public-profile-safety-live.log` na raiz do worktree. Sem publicação remota.
