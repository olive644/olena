# Perfil Android: paridade em andamento

Referência: web nesta árvore, `profile-showcase.tsx`, `profile-view.css`,
`profile-customization.css`, `profile-cards.tsx`, `math-achievements.tsx`.

## Streaks, 27/11/2026

- `ProfileStreaks` deriva Pomodoro e Cronômetro dos registros reais do controlador.
- Deduplica dias no fuso local, ignora registros futuros/sem duração e interrompe em lacunas.
- Pomodoro permite ontem como último dia. Cronômetro zerado hoje acompanha a rosa murcha.
- `ProfileClock` recalcula por minuto e imediatamente ao retomar a atividade, sem relógio de fundo.
- Uma sequência permite inspeção; várias usam o grupo expansível da web; zero não aparece.
- Flor e chamas vêm dos SVGs originais. Tomate deriva da geometria e cores CSS de `.streak-tomato`.
- Ilhas e Inglês recebem apenas atividades aceitas pelos respectivos módulos. Hoje não há
  produtor Android desses registros. Não são criados números, conquistas ou atividades fictícias.
- Nenhum novo armazenamento de histórico ou contador de dias foi criado.

Provas: seis testes JVM de calendário/regras passaram; duas prévias claro/escuro foram
geradas e inspecionadas; APKs compilaram; teste `ProfileStreakDeviceTest` passou no Samsung
(inspeção única, grupo, recolher e desaparecer sem dados). Teste usa composição isolada,
sem modificar preferências, registros ou progresso da pessoa.

## Frentes restantes

- Visual: posicionamento, avatar, moldura, header, fundo, compacto e responsividade.
- Coleções: galerias, inspeções, destaques e estados bloqueados.
- Social: seguidores, seguindo e distinção entre falta de conta e lista vazia.
- Integração: validar conjunto e registrar limitações da conexão com a conta.

## Visual integrado, primeiro lote, 27/11/2026

- Fundo móvel inicia em168dp, prévia do seletor em64dp; avatar não é recortado em círculo.
- Moldura original em124%, QR26dp, detalhes em fluxo responsivo, bio/redes após conexões.
- Slots vazios abrem galerias e cartões usam proporção348/598 com limite móvel110dp.
- Nível/XP/contagens desconhecidos são anunciados como indisponíveis, sem progresso fictício.
- Seleção manual no seletor e ações de perfil respeitam a opção global de realces.
- Matriz de24 prévias360/411/840dp claro/escuro gerada com sucesso, mais as7 prévias
  existentes de HomeProfile. Inspecionados perfil móvel com moldura/fundo e seletor escuro.
- Teste de personalização preparado para provar cancelar/confirmar sem alterar escolhas
  reais. Validação nativa integrada ainda pendente, Samsung bloqueado.
- Incremental solicitado para ícones sociais originais, cabeçalho móvel e colapso contínuo,
  medidas de texto e contadores com total do catálogo. Cabeçalho por limiar é provisório.

## Cabeçalho e Arcano integrados, 27/11/2026

- Ícones originais das redes em32dp com alvos44dp. Cabeçalho móvel fixo64dp, identidade
  contínua por scroll168dp, limitado à rolagem disponível; movimento reduzido salta após50%.
- Bio13,6sp e descrição do avatar pelo personagem. Não foi acrescentado logo ausente na web.
- Totais reais:78 cartas e187 conquistas individuais (57 matemática,74 inglês,56 gerais).
  O catálogo de59 famílias não é usado como total de conquistas. Numeradores de conta seguem desconhecidos.
- Arcano recebe catálogo/textos/artes atuais, inspeção por toque/arrasto, giro, recentralizar,
  significados e datas. Favoritas exigem coleção obtida e callback de persistência, sem concessão pela UI.
- Testes de regras, catálogo, glifos e cabeçalho passaram;11 novas prévias de Arcano e quatro
  existentes foram geradas, junto da matriz de perfil atualizada. Galeria móvel e inspeção
  escura foram inspecionadas visualmente. APKs principal e de testes compilaram.
- Teste nativo de giro/voltar preparado. O aparelho está desbloqueado, mas em uso em outro
  app; validação integrada será feita com janela de teste combinada, sem interromper o uso.
- Layout largo e galeria de conquistas ainda em entrega incremental. Vitrines precisam
  compartilhar os contratos de coleção com as galerias. Integração autenticada continua ausente.

## Social integrado, 27/11/2026

- `ConnectionsState` distingue falta de conta, carregamento, erro e lista recebida.
- Só uma lista recebida vazia afirma que não há seguidores/seguindo.
- Linhas, ações e paginação aceitam dados e callbacks; não enviam pedidos por conta própria.
- A busca está desativada sem conta. Seleção respeita a preferência global de realces.
- Sete testes JVM sociais passaram, além dos seis de streaks. Doze prévias sociais
  claro/escuro passaram e foram inspecionadas. App e pacote de teste compilaram.
- Teste nativo social preparado. Execução adiada para a validação integrada, pois o Samsung
  voltou a ficar bloqueado. Nenhum bloqueio foi contornado.
- Sem sessão autenticada, permissão INTERNET ou cliente de rede no Android, essas telas
  ainda não consultam seguidores reais. O contrato visual não substitui essa integração.

Android ainda não oferece a sessão autenticada e os contratos completos de progresso/social
da web. Galerias e apresentação existentes não provam integração com a conta. Não declarar
paridade funcional completa sem essa evidência.

Regerar ícones: `node scripts/prepare-profile-streak-icons.mjs`, com sharp disponível.
O caminho de uma instalação existente pode ser passado em `OLENA_SHARP_MODULE`.
