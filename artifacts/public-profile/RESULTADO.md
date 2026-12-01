# Perfis públicos e descoberta de amigos

Concluído localmente e instalado no Samsung SM-G780G em 30/11/2026, preservando os dados com `install -r`.

## Resultado

- A pessoa na busca ou em seguidores/seguindo abre o perfil público.
- Visita exibe header, fundo, avatar, moldura, nível publicado, sequências recentes, contagens, conquistas, cartas destacadas, raridade e redes publicadas.
- Conquistas abrem a galeria e as inspeções sem editar os destaques. Cartas abrem inspeção sem mostrar slots de edição nem inventário privado.
- Voltar preserva a lista de origem ou a busca. Seguidores/seguindo do visitante navegam sem confundir a ação de seguir com remover um seguidor da própria conta.
- A descoberta mantém ações de contatos, buscar e compartilhar. Resultados da busca são cartões de pessoa como na web. Sugestões e amigos em comum vêm da projeção pública. E-mail e sair da conta foram removidos deste diálogo.
- Contatos usam o seletor individual do Android. Nenhuma permissão para ler toda a agenda foi adicionada.

## Provas

- 77 testes locais de dados/rede/runtime/conexões passaram na rodada `public-profile-final-check.log`.
- 16 verificações Paparazzi do perfil público passaram: 360/840 dp, claro/escuro, fontes 100%/200%, topo/fim.
- 32 cenários de `ProfileFriendsParityTest` também foram renderizados na rodada inicial. As baselines existentes das telas vizinhas não foram substituídas por esta mudança.
- Samsung: `PublicProfileTouchDeviceTest`, **19/19**, toques reais com fixtures, sem conta ou callbacks de rede.
- Samsung: `PublicProfileReadFlowDeviceTest`, **2/2**, busca e seguindo reais, abertura da visita, navegação para seguidores e retorno. Somente GETs e restauração da sessão; não inicia filas de gravação. Identidade e favoritos do dono comparados antes/depois.
- APK local e instalado têm SHA256 idêntico: `e326e7c3a0303c6ee22bf2a08252d2308bbc86a8880084b350bb46a9af0f886b`.
- Compilações do app e dos testes passaram. `git diff --check` passou. Ícone do cadeado conserva o traço e todos os paths do SVG original; o ícone já existente de amizade continua idêntico após a extensão do conversor.

## Matriz de paridade

| Elemento da web                 | Kotlin                                          | Status                  | Prova                                                                                  |
| ------------------------------- | ----------------------------------------------- | ----------------------- | -------------------------------------------------------------------------------------- |
| Abrir pessoa na lista           | Visita pública e retorno à lista original       | PROVADO                 | Teste real de seguindo + toque de fixture                                              |
| Abrir pessoa na busca           | Visita pública e consulta preservada            | PROVADO                 | Teste real de busca                                                                    |
| Header, avatar e moldura        | Artes existentes com escolhas publicadas        | PROVADO PARCIAL         | Header/avatar reais; moldura e composição visual em fixtures                           |
| Fundo escolhido                 | Renderer compartilhado de fundo                 | PROVADO NO JVM          | Imagens claro/escuro, celular/tablet; NÃO PROVADO visualmente no aparelho              |
| Nível                           | Brasão original com nível público               | PROVADO NO JVM          | Parser e imagens; NÃO PROVADO numericamente no aparelho nesta rodada                   |
| Sequências                      | Apenas positivas e recentes, inspeção ao toque  | PROVADO                 | Parser de validade + toque de expansão/recolhimento                                    |
| Contagens e listas públicas     | Seguidores/seguindo da pessoa visitada          | PROVADO                 | Fixture de ambos os botões e navegação real em seguidores                              |
| Conquistas, contador e galeria  | Coleção publicada sem edição                    | PROVADO                 | Imagens e toque do cabeçalho                                                           |
| Inspeção de conquista           | Inspeção existente, retorna ao perfil           | PROVADO                 | Toque na conquista e fechamento                                                        |
| Cartas destacadas e raridade    | Somente cartas publicadas, sem vagas vazias     | PROVADO                 | Imagens e toque de inspeção                                                            |
| X e voltar                      | X sem placa, seta e pilha de visitas            | PROVADO                 | Toques individuais e retorno real                                                      |
| Seguir/deixar de seguir         | Callback e confirmação de deixar de seguir      | PROVADO PARCIAL         | Toque de fixture; NÃO PROVADO envio real, deliberadamente não executado                |
| Segurança, bloquear e denunciar | Artes originais, confirmação e motivo           | PROVADO PARCIAL         | Toques de fixture e contrato de API; NÃO PROVADO envio real                            |
| Buscar por nome, campo e Buscar | Foco, consulta e resultados                     | PROVADO                 | Toques de fixture e busca real                                                         |
| Abas e voltar da descoberta     | Seguindo/seguidores com ações corretas          | PROVADO                 | Toques individuais de fixture                                                          |
| Escolher nos contatos           | Seletor nativo de uma pessoa                    | PROVADO PARCIAL         | Callback tocado; seleção real de contato NÃO PROVADA para evitar ler contatos pessoais |
| Compartilhar perfil             | Entrada compartilhada existente                 | PROVADO PARCIAL         | Callback tocado; compartilhamento externo NÃO PROVADO, não enviado                     |
| Sugestões e amigos em comum     | Projeção pública validada                       | PROVADO NO JVM          | Teste do parser; leitura do diretório real passou, sem garantir sugestão não vazia     |
| Redes sociais                   | Links reconhecidos pelo validador compartilhado | NÃO PROVADO NO APARELHO | Reuso do renderer existente; nenhum site externo aberto                                |

## Limites e falhas da investigação

A primeira rodada teve expectativas erradas de teste: o nome da conquista inclui o nível, o título da galeria é arte com descrição acessível, e a inspeção de carta contém mais de um texto com o mesmo nome. O fechamento da inspeção aberta diretamente pelo destaque já retorna ao perfil, portanto o segundo X esperado pelo teste não existe. As verificações foram corrigidas mantendo as asserções dos efeitos.

Uma execução combinada caiu ao destruir a atividade de teste. A leitura real isolada passou, e as rodadas finais de 19 e 2 testes passaram em processos separados. Não foi atribuída causa de produção nem alterada dependência Compose para contornar isso. O teste de sequências fecha seu popup antes de terminar. Também foi corrigido o retorno Unit exigido pelo JUnit no novo teste de busca.

Imagens em `visuals/` contêm **dados sintéticos**, não uma captura da conta. Não foram guardadas capturas de outros apps ou de perfis reais nesta rodada.

Não há paridade integral declarada, publicação remota ou envio de ação social real. `npm run verify` e e2e web não foram executados: a mudança é Android e não foi publicada. Código e comandos: `docs/ANDROID_PUBLIC_PROFILES.md`.
