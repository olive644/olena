# Atendimento do OlenaStudy pelo Discord

## Entrega de 11/12/2026

O usuário conversa nas configurações da web ou do Android. Após ler o aviso de encaminhamento e enviar, cada mensagem nova entra numa outbox no mesmo registro do histórico. O servidor cria um thread num canal privado da equipe e publica a mensagem com o botão **Responder**. O botão abre um formulário. O envio recebe uma confirmação imediata do Discord e a função termina a gravação com `waitUntil`. A resposta aparece no histórico do usuário e também no thread, para a equipe acompanhar o atendimento.

Não usa Gateway, conexão contínua, leitura de mensagens comuns ou login Discord do usuário. Texto digitado diretamente no canal não é encaminhado. O histórico do OlenaStudy continua sendo a fonte dos dados. A atualização do chat ocorre a cada 20 segundos enquanto a tela está visível, sem prometer notificações push.

## Configuração pelo proprietário

Não ativar antes de revisar o canal e testar com uma conta de teste. Variáveis exclusivamente do servidor:

| Variável                      | Valor                                                                                                                   |
| ----------------------------- | ----------------------------------------------------------------------------------------------------------------------- |
| `DISCORD_SUPPORT_ENABLED`     | `true` somente ao ativar; ausente deixa a ponte desligada                                                               |
| `DISCORD_SUPPORT_GUILD_ID`    | Padrão do servidor atual: `1562664412530085908`                                                                         |
| `DISCORD_SUPPORT_CHANNEL_ID`  | Canal escolhido: `1563026197078605834`                                                                                  |
| `DISCORD_SUPPORT_CATEGORY_ID` | Categoria escolhida: `1562664695339417672`                                                                              |
| `DISCORD_SUPPORT_ADMIN_ONLY`  | Padrão `true`: qualquer membro com a permissão Administrador pode responder                                             |
| `DISCORD_SUPPORT_ROLE_IDS`    | Não necessário no modo Administrador escolhido. Só usado se o proprietário mudar explicitamente para cargos específicos |
| `DISCORD_APPLICATION_ID`      | ID do aplicativo do bot existente                                                                                       |
| `DISCORD_PUBLIC_KEY`          | Chave pública existente, para validar as interações                                                                     |
| `DISCORD_BOT_TOKEN`           | Token existente, nunca no app, Git ou mensagens de suporte                                                              |
| `DISCORD_ALLOWED_GUILD_IDS`   | Precisa incluir o servidor escolhido                                                                                    |
| `CRON_SECRET`                 | Segredo do agendamento de novas tentativas, se configurado                                                              |

O endpoint de interações é o já existente: `https://www.olenastudy.com.br/api/olena?action=discord-interactions`. Não substituir a chave pública ou o token de outro aplicativo. As credenciais Firebase existentes continuam sendo usadas somente no servidor.

No canal, negar **Ver canal** ao `@everyone`. Conceder acesso apenas aos administradores e ao bot, conforme a escolha do proprietário. O transporte recusa permissões explícitas de leitura para outros cargos ou membros. Administradores e o proprietário do servidor têm o acesso administrativo próprio do Discord.

O bot precisa de Ver canal, Ler histórico, Enviar mensagens, Inserir links, Criar threads públicos, Enviar mensagens em threads e Gerenciar threads. São threads públicos dentro de um canal privado, herdando o acesso restrito desse canal. Não conceder Administrador. Gerenciar threads é necessário para remover a cópia do atendimento após exclusão da conta.

## Novas tentativas e exclusão

Falha no Discord não desfaz a mensagem já salva no OlenaStudy. A tela informa entrega pendente e tenta novamente durante as consultas seguintes. Para continuar tentando quando o usuário fechar o app, configurar pelo proprietário um agendamento autenticado de `GET /api/olena?action=support-delivery`, com `Authorization: Bearer <CRON_SECRET>`. O endpoint é limitado a uma execução por minuto e percorre até cinco conversas por execução, sem baixar todos os históricos. O agendamento não foi criado nem ativado por esta mudança. A frequência depende do serviço e plano escolhidos.

Excluir a conta remove a conversa, o índice e o vínculo de resposta. A remoção do thread do Discord entra numa fila persistente, processada pelo mesmo endpoint. Sem esse agendamento, a equipe precisa executar a limpeza autenticada ou apagar a cópia no Discord manualmente. Pedidos de exclusão e retenção devem incluir essa cópia externa.

Histórico, outbox e referências têm expiração lógica de 30 dias de inatividade. Isso não é limpeza física automática do Discord. O suporte conserva o limite existente de 100 mensagens por conversa; não implementa encerramento ou reabertura nesta entrega.

## Proteções e limites

- Aviso de encaminhamento junto ao botão Enviar; o envio confirma a escolha. Mensagens antigas sem consentimento não são reenviadas automaticamente.
- Nenhum UID, e-mail, token ou histórico de estudos no payload publicado. A referência do atendimento é aleatória; o texto livre pode conter dados pessoais e deve ser tratado como privado.
- Assinatura Ed25519 e janela de cinco minutos antes de aceitar qualquer interação. Servidor, permissão de administrador (ou cargo configurado) e thread conferidos também no envio do formulário.
- Reenvio do formulário usa o ID da interação para gravar a resposta uma vez. Escritas usam CAS para preservar mensagens concorrentes; não recriam uma conversa excluída.
- Outbox durável, lease de dois minutos e nonce estável no Discord. Não promete entrega exatamente uma vez no Discord: uma interrupção prolongada depois do envio e antes da confirmação local pode ultrapassar a janela de deduplicação do serviço.
- Mentions desativadas e conteúdo renderizado como texto. Sem anexos nesta entrega.
- Limites existentes por conta no chat. Ponte: dez operações por identidade/minuto, cem globais/minuto e duas mil globais/dia. Cada execução de entrega publica no máximo três mensagens; cada operação pode realizar mais de uma chamada REST. Isso limita abuso, não garante custo zero.
- A dependência de servidor `@vercel/functions` mantém a resposta diferida viva. Não entra no bundle do cliente. `cross-spawn` foi atualizado por override porque a dependência transitiva adicionada pelo SDK tinha alertas de segurança no Windows.

## Validação e ativação

Executar os testes de `support-discord`, `support-discord-transport`, `support-handler`, `discord-interactions`, cliente e componente do chat. Android: `SupportApiTest` e `SupportConversationComponentTest`. As capturas do componente são fixtures, não conversas reais.

Antes de ativar: dois usuários distintos, cargo autorizado e não autorizado, tentativa de responder por outro thread, Discord indisponível, reenvio, retomada pelo agendador, thread arquivado e exclusão da conta. Confirmar ida e volta entre conta de teste e servidor privado. Nenhum mock substitui esse ensaio nem confirma permissões de produção.

Referências: [interações do Discord](https://docs.discord.com/developers/interactions/receiving-and-responding), [threads e canais](https://docs.discord.com/developers/resources/channel), [waitUntil da Vercel](https://vercel.com/docs/functions/functions-api-reference/vercel-functions-package).

## Atualização de 12/12/2026

Na web, o consentimento deixa de ser checkbox: o aviso de encaminhamento fica junto ao botão Enviar. A ação de enviar aceita o encaminhamento. discordConsent antigo continua aceito como campo booleano opcional, mas não é exigido.

POST /api/olena?action=support aceita também corpo exclusivo {"operation":"close"} ou {"operation":"reopen"}. O histórico não é apagado, e ticket.closedAt opcional indica encerramento. Sem closedAt, a conversa está aberta. Usuário só altera a própria conversa; equipe web mantém a autorização existente. Discord oferece Fechar atendimento e recusa respostas posteriores ao fechamento. Reabertura é explícita pela web/app, mantendo o limite existente de 100 mensagens. Mensagens comuns digitadas no canal seguem sem encaminhamento.

## Abrir ticket e avisos no Discord

O corpo {"operation":"open"} abre um atendimento novo ou retoma um encerrado. Web e Android pedem a abertura antes de mostrar o campo de mensagem. A conversa publica avisos próprios: Ticket aberto, fechado ou reaberto, pelo usuário ou pela equipe. O aviso de fechamento não tem botões. Publicar o servidor antes de distribuir um app com o botão Abrir atendimento.

## Cada atendimento tem seu thread

Encerrar é definitivo. A próxima abertura cria referência e thread novos, e a exclusão da conta remove também os threads anteriores (até 30). O bot precisa de Gerenciar threads para trancar e arquivar. A operação reopen de apps antigos equivale a open.
