# Conta Android e entrada Google

## Contrato

O aplicativo usa o mesmo projeto Firebase e a mesma conta da web. A entrada Google abre o Credential Manager do Android e troca o ID token Google por uma sessão Firebase via `accounts:signInWithIdp`. O fluxo de e-mail e senha continua disponível. Nenhum token é recebido por WebView, clipboard, deep link ou parâmetro de navegação.

O seletor só abre ao tocar em Continuar com Google. Cada pedido gera um nonce aleatório de 32 bytes. O aplicativo confere audiência, emissor e nonce da resposta antes de enviá-la ao Firebase; essa conferência local não substitui validação de assinatura. O Firebase verifica a credencial e o aplicativo confere o uid da resposta Firebase contra seu token. Cancelar não muda a conta existente.

O token Google e o ID token Firebase ficam apenas em memória. Somente o refresh token Firebase é persistido, cifrado no Android Keystore e associado ao uid. Não registrar corpos, URLs autenticadas, cabeçalhos ou credenciais em logs. Sair apaga a sessão deste aplicativo; não encerra a conta Google do aparelho.

## Configuração de Android

`olena.google.webClientId` entra no `gradle.properties` do usuário e gera `BuildConfig.GOOGLE_WEB_CLIENT_ID`. É o cliente OAuth Web do projeto, não um segredo de servidor. O valor foi encontrado na configuração pública do provedor já usado pela web. Não adicionar client secret ao aplicativo.

A consulta autenticada ao projeto `appstudyoli` em 27/11/2026 retornou zero aplicativos Android. Para testar o APK instalado, falta cadastrar `olenastudy.app.debug` e o SHA-1 da assinatura debug. O pacote de produção `olenastudy.app` precisa de cadastro e assinatura próprios quando for publicado. Não trocar a assinatura nem o pacote instalado para contornar essa configuração.

Cadastros no Firebase e mudanças de credenciais OAuth são ações externas ao repositório: dependem de aprovação do proprietário. Não alterar usuários, regras de banco, provedores existentes, faturamento ou domínios durante esse cadastro.

## Dependências

- `androidx.credentials:credentials:1.6.0`, API estável do seletor de credenciais.
- `androidx.credentials:credentials-play-services-auth:1.6.0`, suporte ao Google Play Services nos aparelhos anteriores ao Android 14.
- `com.google.android.libraries.identity.googleid:googleid:1.2.1`, opção explícita de entrada Google e leitura da resposta.

Versões conferidas no Google Maven em 27/11/2026. A consulta OSV das três versões diretas não retornou alertas conhecidos nessa data; isso não é uma garantia sobre todas as dependências transitivas. Não foi acrescentado Firebase Auth SDK nem plugin google-services, pois o transporte e o cofre existentes já tratam a sessão Firebase. Comparar o tamanho do APK e as permissões após compilar.

## Validação e limites

`GoogleSignInTest` verifica audiência/nonce/emissor, credencial inválida, envio exclusivo ao provedor Google, configuração ausente, restauração pelo refresh token e preservação da conta anterior em falha. Executar também `FirebaseAuthApiTest` e `AccountSessionManagerTest`.

Ainda é necessário provar no aparelho: cadastro Android aceito, seletor Google, entrada na conta já existente, fechar/reabrir e modo offline. Não usar senhas de exemplo nem a conta de outra pessoa para substituir esse teste. Inventário real, identidade/cosméticos e edição/favoritos da conta têm validação própria; a autenticação por si só não comprova paridade integral do perfil.

Referências oficiais: [Google no Firebase Android](https://firebase.google.com/docs/auth/android/google-signin), [Credential Manager](https://developer.android.com/identity/sign-in/credential-manager-siwg-implementation), [troca REST de credencial OAuth](https://firebase.google.com/docs/reference/rest/auth#section-sign-in-with-oauth-credential).

Validação de 27/11/2026: assembleDebug e assembleDebugAndroidTest aprovados. 34 testes JVM (17 sessão, 12 API Firebase, 5 Google) sem falhas. Samsung: duas apresentações Google, claro/escuro, e dois testes de rodapé/salvar/cancelar aprovados, sem abrir o seletor Google real. APK debug passou de 84.764.910 para 85.280.695 bytes (+515.785 bytes). Manifesto mesclado não inclui novas permissões perigosas. A primeira compilação esgotou memória nativa; a repetição com um worker, Kotlin no processo e heap 1536 MiB passou. Registro Android e login real continuam pendentes de autorização/execução.

Cadastro autorizado pelo proprietário e concluído em 27/11/2026: aplicativo Android de teste olenastudy.app.debug e assinatura SHA-1 do APK. A configuração foi relida: cliente OAuth Android corresponde ao pacote/certificado e cliente Web corresponde ao compilado. A criação da assinatura respondeu sucesso e encerrou com erro do processo Node; uma consulta posterior confirmou a assinatura, sem repetir a criação. Sem mudanças em usuários, regras ou faturamento. Falta a seleção da conta Google no aparelho para provar a autenticação real.

Validação posterior: usuário entrou com Google e AccountReadDeviceTest passou no Samsung, restaurando a sessão cifrada e lendo perfil social, XP, inventário e conquistas do mesmo uid, sem alterações sociais. Repetição após atualização do APK também passou. Novos testes do editor não alcançaram a composição com tela bloqueada (showing=true, SCREEN_STATE_OFF); não contam como aprovação nem como defeito visual. Reexecutar no lote integrado, após desbloqueio. O host de fixtures mantém a tela ligada apenas enquanto sua Activity está aberta, sem mudar preferências do aparelho.
Após desbloqueio, o mesmo APK passou os três testes no Samsung: dois do editor com dados em memória e leitura autenticada real. O corpus de aceitação de inglês também passou no Android (12 casos diferenciais, 241 atividades sintéticas). Nenhum teste alterou o perfil real. ProfileHandleApi tem seis testes JVM aprovados; seus callbacks de salvamento ainda precisam ser integrados à conta.

## Cadastro no aplicativo, 10/12/2026

Pedido do proprietário: criar conta dentro do app, ao fim do onboarding, sem nunca sobrescrever conta existente.

Chamadas novas, todas na API REST do mesmo projeto Firebase: `accounts:signUp` (e-mail e senha), `accounts:update` (só o nome, só na conta recém-criada), `accounts:sendOobCode` (confirmação de e-mail e redefinição de senha). Google continua em `accounts:signInWithIdp`, e o campo `isNewUser` diz se a conta nasceu agora. Nenhuma dependência nova.

### Modelo de ameaça

- Sobrescrever conta existente: `EMAIL_EXISTS` nunca altera nada. Com a senha certa a pessoa só entra; com a errada vai à tela de entrar. `AccountEntry.decide` só entrega respostas, nome e avatar a uma conta com `newAccount`, que só vem de `signUp` ou de `isNewUser`. O nome só preenche o perfil quando ele está vazio.
- Revelar quem tem conta: a entrada usa a mesma mensagem para senha errada e conta inexistente, e a redefinição de senha responde igual nos dois casos. O cadastro informa que o e-mail já tem conta, como o site.
- Senha fraca: mínimo de 8 caracteres no app, mais a política do projeto no servidor. A senha fica só em memória e não vai para estado salvo.
- Abuso de cadastro em massa: depende dos limites do Firebase Authentication. O app não tem captcha nem App Check. Não verificado quais limites o projeto tem; conferir no console antes de publicar na loja.
- E-mail de outra pessoa: o app envia a confirmação, mas, como o site, não bloqueia o uso antes de confirmar.
- Dados no aparelho: `olena_last_account` guarda nome, e-mail e método da última conta para a tela "Boas-vindas de volta", em armazenamento privado com `allowBackup` falso. Não guarda senha nem token. Continua lá depois de sair.

Testes: `AccountCreationTest`, `AccountEntryTest` e `OnboardingFlowDeviceTest`. Não testado com o Firebase real: criação de conta, e-mail de confirmação, redefinição de senha e Google.
