# Perfis públicos e descoberta no Android

Referência: quatro capturas enviadas pelo proprietário em 30/11/2026 e `src/components/profile-social.tsx`, `profile-safety.tsx`, `public-profile-cards.tsx` e respectivos estilos.

## Fluxo

- Tocar na pessoa em busca, seguidores ou seguindo abre `AccountPublicProfileDialog`.
- A visita usa somente a projeção de `/api/profile-social?username=...&rewards=1`. Não lê workspace ou perfil privado do visitante.
- `SocialProfileDetails` valida capa, moldura, fundo, nível, redes e sequências publicadas. Sequências sem data válida ou com mais de um dia não aparecem.
- O cabeçalho, avatar, moldura e brasão usam as artes existentes. Contagens vêm do perfil visitado. Conquistas e destaques usam coleções separadas sem callbacks de edição.
- Cartas mostram somente os destaques publicados, sem slots vazios nem inventário privado. A inspeção reutiliza `ArcanaInspection` e a data publicada.
- Seguidores/seguindo navegam por uma pilha de visitas. Voltar preserva origem e consulta da busca. O X encerra a descoberta inteira.
- Listas de outra pessoa oferecem seguir/deixar de seguir, nunca remover um seguidor do dono. Bloquear, desbloquear e deixar de seguir exigem confirmação na interface. Denúncia exige motivo e envio explícito.
- As leituras públicas não substituem o snapshot da conta autenticada. Ações explícitas atualizam somente `self` vindo do servidor, sob o mesmo uid.
- O seletor de contatos usa `ACTION_PICK`, com acesso temporário somente ao contato escolhido, sem permissão para ler toda a agenda. Escolher preenche o nome, buscar continua sendo uma ação explícita.
- A busca não contém sair da conta ou e-mail. Compartilhar, campo de busca, ações e listas mantêm os componentes compartilhados de papel.

## Validação

- Testes de dados: `PublicProfileReadTest`, `SocialFeedTest`, `ProfileSocialApiTest`, `SocialConnectionsReadTest`, `SocialConnectionsTest`, `AccountDataTest` e `AccountRuntimeTest`.
- `PublicProfileVisitParityTest`: 360 e 840 dp, claro/escuro, fonte 100%/200%, topo e fim da rolagem.
- `ProfileFriendsParityTest`: descoberta e telas vizinhas em 360/411 dp, claro/escuro e fonte 100%/200%.
- `PublicProfileTouchDeviceTest`: fixtures sem conta, toques físicos nos controles e inspeções. Nenhum callback de rede.
- `PublicProfileReadFlowDeviceTest`: conta conectada, apenas restauração de sessão, GETs públicos e navegação por lista/busca. Não inicia filas de gravação. Compara identidade e favoritos do dono antes/depois.
- Ícones de bloqueio e denúncia são convertidos diretamente dos SVGs da web. O conversor suporta o traço simples do cadeado e continua recusando atributos desconhecidos.

Resultados e limites da rodada ficam em `artifacts/public-profile/RESULTADO.md`. Não há declaração de paridade integral da aplicação.
