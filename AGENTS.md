# Regras de trabalho do OlenaStudy

Estas regras herdam o padrão de engenharia do OliQualidade e valem para todo o repositório.

## Fluxo Git

- Nunca desenvolver diretamente na `main`.
- Criar uma branch curta e descritiva para cada mudança.
- Entregar mudanças por pull request; não habilitar merge automático.
- Não mesclar uma pull request sem autorização explícita do proprietário.
- Preferir squash merge após CI verde e revisão concluída.
- Não misturar atualização de dependência com mudança de produto sem necessidade comprovada.

## Qualidade

- Manter TypeScript estrito; não introduzir `any`, `@ts-ignore` ou `@ts-expect-error` para contornar um problema.
- Não desativar opções estritas do compilador para fazer código novo passar.
- Toda correção deve ter um teste que falhe sem ela quando isso for tecnicamente viável.
- Componentes interativos precisam funcionar com teclado, toque e larguras móveis.
- Nenhuma ação essencial pode depender apenas de hover.
- Rodar `npm run verify` antes de publicar uma branch.
- Mudanças de fluxo principal devem passar também por `npm run test:e2e`.

## Segurança e privacidade

- Nunca versionar segredos, tokens, dados pessoais ou materiais didáticos privados.
- Arquivos enviados pelo usuário devem ser tratados como não confiáveis.
- Não enviar conteúdo a serviços externos sem consentimento claro e documentação do fluxo.
- Dependências novas exigem justificativa, auditoria e verificação do impacto no bundle.
- Autenticação, IA e armazenamento remoto só entram em mudanças próprias, com modelo de ameaça e testes.

## Produto e documentação

- Idiomas/Porto das Vozes: ler docs/VOICES_DESIGN.md antes de alterar nomes, artes, navegação ou partes; usar docs/VOICES_PORT.md para progresso e persistência.

- Toda interface nova ou alterada precisa ser validada nos modos claro e escuro, no PC e no celular. Conferir contraste, estados de foco/seleção/erro, carregamento e rolagem, registrando as provas e limites em docs/CURRENT_STATE_AUDIT.md.

- Progresso, agenda, histórico de Cronômetro/Pomodoro e recuperação da sessão de Foco pertencem à conta autenticada e devem sincronizar automaticamente. Armazenamento do dispositivo é cache e fila de recuperação offline, nunca um modo separado chamado sincronização local. Não substituir registros já concluídos por cópias antigas ou vazias após atualizar. Sem conexão, informar que o envio à conta está pendente; sem login, orientar a entrar, sem fingir que houve salvamento em nuvem. Preservar isolamento entre contas e não iniciar automaticamente em outro aparelho um contador recuperado.

- Seguir docs/DESIGN_SYSTEM.md: Olena, ícones e novos elementos visuais usam o padrão aprovado de papel recortado. Loadings usam HelenaLoading.
- São proibidas molduras de foco/seleção por outline e contornos automáticos roxos ou pretos. Usar a regra compartilhada de foco em papel: sublinhado e destaque amarelo, sem ocultar a indicação de navegação por teclado. Bordas estruturais dos cartões não são molduras de foco.
- Controles de fechar com X colorido usam o recorte aprovado sem placa, fundo ou sombra de botão. Preservar área de toque e sublinhado amarelo no teclado. Esse é o único X do app: todo botão de fechar ou remover usa PaperCloseIcon (ou PaperCloseGlyph ao lado de texto), nunca PaperEditorIcon name="close". Não editar os SVGs monocromáticos de PaperEditorIcon.

- É proibido usar travessões em textos da interface, documentação, comentários ou qualquer outro conteúdo do repositório. Reescrever a frase com vírgula, ponto, dois-pontos ou parênteses.
- Registrar decisões arquiteturais e mudanças de estado em `docs/CURRENT_STATE_AUDIT.md`.
- Atualizar `docs/SECOND_BRAIN.md` quando o fluxo, a arquitetura ou os comandos mudarem.
- Usar nomes honestos: recursos simulados ou locais não podem ser apresentados como IA, sincronização ou persistência em nuvem.
- Manter o Espaço do aluno como início da experiência e integrar novos módulos ao workspace
  compartilhado. O planejador de aulas de inglês permanece como ferramenta existente.

## Custos, CI e operação

Leia `docs/CI_MINUTOS.md` e `docs/OPERACAO_E_CUSTOS.md` antes de mexer em `.github/workflows/`, em regras do Firebase, em limites de uso ou em qualquer coisa que gaste recurso pago.

- Meça antes de propor economia e registre o que foi descartado e por quê. Não afirme o que não verificou: marque "não verificado" e diga como conferir.
- O escopo do e2e é decidido por `scripts/ci-scope.mjs`. Nunca deixe um check obrigatório passar sem o teste ter rodado quando ele era necessário, e não mude os nomes dos checks.
- Mescle com commit de mesclagem (não squash): o `.gitleaksignore` depende de um commit específico do histórico.
- Não leia nem versione `docs/CONTRATO_SOCIETARIO.md`. Não exponha chaves de servidor.
- Ações fora do repositório (publicar regras do Firebase, variáveis da Vercel, privar o repositório, planos pagos) são da dona do projeto: descreva o passo e confira o resultado, sem fazer sozinho.
- Todo recurso que gasta dinheiro precisa de limite por quem chama e de teto global.

## Foco informativo e realce global, 03/11/2026

Realçar seleções controla somente o reforço opcional de aria-pressed/aria-selected/input marcado, aplicado pela preferência global data-highlight-selections. Foco de teclado em controles é obrigatório mesmo com a opção desligada. Títulos e marcos de leitura com tabindex=-1 recebem foco programático para anúncio e continuidade, mas nunca sublinhado, filtro ou sombra de botão. A exceção global em paper-controls.css exclui botões, links, campos, summary, papéis interativos e edição. Não adicionar CSS local forçando sublinhado em títulos informativos. Testar após navegação por teclado, não apenas clique, pois :focus-visible muda com a modalidade.

## Realce amarelo configurável, ajuste solicitado em 12/11/2026

O proprietário pediu que os realces respeitem Realçar seleções. Quando desligado, não pintar quadros, fundos, ripples, sublinhados ou bordas automáticas de realce, pretos, amarelos ou de outra cor. A regra vale globalmente para toque, seleção e foco, inclusive controles Material e setas. Esses realces só aparecem com Realçar seleções ativado. Preservar foco de teclado sem placa ou contorno, por mudança discreta no próprio conteúdo do controle. Quando ligado, preservar o realce amarelo compartilhado. Marcos de leitura continuam sem decoração. LibraryDialog anuncia o título ao abrir, sem focar automaticamente o X.

- Botões de papel não podem ter contorno preto ou borda nativa do navegador. Usar facetas e sombra da própria paleta; preservar o foco acessível compartilhado.
