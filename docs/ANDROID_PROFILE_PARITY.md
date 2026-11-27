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

Android ainda não oferece a sessão autenticada e os contratos completos de progresso/social
da web. Galerias e apresentação existentes não provam integração com a conta. Não declarar
paridade funcional completa sem essa evidência.

Regerar ícones: `node scripts/prepare-profile-streak-icons.mjs`, com sharp disponível.
O caminho de uma instalação existente pode ser passado em `OLENA_SHARP_MODULE`.
