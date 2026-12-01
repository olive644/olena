# Perfil Android: dois alertas, duas recusas no preflight

Atualização da continuação: após desbloqueio e autorização explícita do
proprietário, foi encontrado e corrigido também um HTTP 400 no PUT. As duas
seleções foram salvas e o Perfil ficou aberto mais de 30 segundos sem avisos.
Os limites de somente leitura descritos abaixo pertencem à primeira rodada.

## Estado verificado em 29/11/2026

A branch `feat/android-profile-parity` estava em `b09e4540`, com o parser de listas
`8af32ab8` integrado, mas sem `75f07ab9`. A branch desta entrega deriva de
`75f07ab9`, que deriva de `b09e4540`. Integrar os commits desta sequência,
incluindo os ajustes de ETag e de PUT da continuação autorizada.
Não foram alterados os arquivos pendentes na worktree de integração.

## Origem dos avisos

`Resposta inválida de amigos.` não identifica a lista: `AccountFavoritesUi`
também usa `AccountFailure.messageRes()`, cujo `InvalidResponse` tem esse texto.
Na inicialização, `AccountRuntime.retryFavoriteEdits` tenta as intenções locais.
O GET do estado inteiro necessário ao CAS tinha limite de 1.000.000 bytes.
O estado real tem 1.162.617 bytes. A prova anterior e a fixture de
`ProfileStateReadTransportTest` reproduzem `TooLarge`, convertido em
`InvalidResponse`, enquanto listas e perfil privado passam. `75f07ab9` corrige
somente essa leitura, com teto de 8 MB e erros/outros endpoints em 1 MB.

`Não foi possível aplicar a alteração. Recarregue o perfil e tente novamente.`
é a mensagem compartilhada de qualquer `FavoriteEditStatus.Rejected`, não só
de `Conflict`. Nesta rodada, a evidência é `MissingEtag`: o GET real respondeu
HTTP 200, com ETag presente, 28 caracteres ASCII imprimíveis, sem aspas e sem
prefixo fraco. `ProfileEditCas` aceitava apenas ETags entre aspas e descartava
esse cabeçalho antes do PUT. O defeito afeta o CAS compartilhado de favoritos
e identidade; a fila de identidade está vazia e legível neste aparelho.

As duas intenções de favoritos continuam pendentes:

- Cartas: seleção desejada com 3 itens; baseline ausente, igual ao campo remoto
  ausente. Ainda não aplicada.
- Conquistas: seleção desejada com 2 itens; baseline com 3 itens, igual ao campo
  remoto atual. Ainda não aplicada.

Não houve divergência de baseline nem HTTP 412 real nesta rodada. O `Conflict`
retornado pelo teste de preflight é uma sentinela deliberada para parar antes
do PUT, não um resultado remoto. Elegibilidade dos IDs no reenvio completo
não foi avaliada pelo novo diagnóstico.

## Correção

`ProfileEditCas` preserva ETags fortes entre aspas e aceita também o hash
base64 de 28 caracteres retornado pelo Firebase. O `If-Match` recebe exatamente
o valor do GET, sem adicionar/remover aspas. Continuam recusados wildcard,
`null_etag`, listas, tags fracas, controles e cabeçalhos maiores que 1024 caracteres.
Outros formatos sem aspas continuam recusados. Não existe PUT incondicional.

O contrato do Firebase exige repassar o ETag retornado no `If-Match` e preservar
o conflito quando o servidor responde 412:
[Firebase REST, solicitações condicionais](https://firebase.google.com/docs/database/rest/save-data#section-conditional-requests).

Não muda uid, autenticação, certificado, redirecionamento, limites de leitura,
XP, histórico, workspace, regras ou dados reais. Rebase por recarga e nova escolha
explícita já existe; não é necessário para os baselines observados nesta rodada.
Nenhum aviso foi ocultado para simular sucesso.

## Provas

- Baseline instalado: `AccountReadDeviceTest` antigo passou 4/4. Esses casos
  não verificavam o ETag do preflight nem reenviavam a fila.
- Novo diagnóstico antes da correção: ETag presente no transporte e descartado
  pelo CAS; as duas filas terminariam em `MissingEtag` antes do PUT.
- Regressões JVM falharam antes do ajuste: hash sem aspas recusado e lista de
  tags entre aspas indevidamente aceita. Depois, 52 testes passaram, zero erros:
  `AccountProfileEditsTest` 17, `ProfileStateReadTransportTest` 6,
  `AccountFavoriteRuntimeTest` 14 e `AccountIdentityEditsTest` 15.
- O caso de 412 usa hash sem aspas e comprova `If-Match` intacto, preservação do
  estado concorrente e da fila, sem segunda tentativa incondicional.
- APKs compilados com `--max-workers=1`, heap 1536 MB e Kotlin no processo.
  Instalações somente `install -r`. Seis leituras reais passaram em 8,229 s;
  ETag aceito no CAS, ambos os baselines iguais ao remoto, filas intactas.
- A verificação final tornou a aceitação do ETag uma asserção obrigatória e
  passou novamente, 1/1 em 2,396 s, sem PUT ou alteração das filas.
- O novo caso de aparelho recusa qualquer método diferente de GET, compara
  a fila antes/depois e nunca chama `AccountRuntime.start`, `flush` ou `save`.
  Registra apenas formato, tamanho, contagens e estados. Nenhum corpo, hash,
  identificador, nome, URL autenticada ou token é registrado.

Logs locais em `android/profile-etag-device-red.log`,
`android/profile-alert-device-green.log`, `android/profile-etag-red.log` e
`android/profile-alert-final.log`. A asserção física final está em
`android/profile-etag-device-final.log`.

## Limite da entrega

Não foi feita abertura do Perfil por 30 segundos nem captura antes/depois:
o aparelho permaneceu bloqueado (`dumpsys window policy`: `showing=true` após
`KEYCODE_WAKEUP`), e iniciar `MainActivity` executa automaticamente o reenvio.
Isso contrariaria a restrição explícita de não escrever na conta nem limpar
filas. Não se afirma desaparecimento visual dos avisos, sucesso de escrita
real ou ausência de outros motivos de rejeição.

Para concluir essa prova, é preciso desbloquear o Samsung e decidir sobre o
reenvio das seleções pendentes. Pergunta concreta para o proprietário:
"Posso reenviar as seleções pendentes de 3 cartas e 2 conquistas para validar o
Perfil, preservando XP e histórico?"

Até essa decisão, não iniciar testes que lancem `MainActivity` no aparelho com
a correção instalada. A seleção original da conta e as filas foram preservadas.

## Continuação autorizada: incompatibilidade no PUT

O proprietário confirmou no cartão de aprovação o reenvio das duas seleções
pendentes e a verificação do Perfil. Nenhuma nova seleção foi inventada.
O app instalado havia sido substituído por uma build sem
`ProfileStateReadTransport`; a build corrigida foi reinstalada somente com `-r`.

A abertura real ainda mostrou `Resposta inválida de amigos.`. O diagnóstico
opt-in `ApprovedFavoriteReplayDeviceTest` capturou, nos dois PUTs, HTTP 400 e o
corpo sanitizado de 130 bytes:

```
Mixing 'shallow', querying parameters or 'print=silent' and if-match or if-none-match requests is not supported
```

O CAS usava `If-Match` junto com `print=silent`. Portanto, havia três recusas
sucessivas: teto de 1 MB no GET, descarte do ETag sem aspas, e opção incompatível
no PUT. Os testes anteriores não enviavam PUTs reais e não comprovavam essa
última etapa. Não houve HTTP 412 real; a proteção correspondente continua testada.

### Correção e consumo de memória

O PUT condicional usa somente o parâmetro de autenticação e preserva `If-Match`.
`HttpRequest.discardSuccessfulBody`, desligado por padrão, é ativado apenas pelo
CAS para fechar o eco de sucesso sem decodificar/materializar outra cópia do
estado completo. O servidor ainda pode transmitir esse eco. Não se afirma
economia de tráfego, nem foi medido o pico de memória no aparelho.

Respostas de erro continuam lidas e limitadas, inclusive 412. Os demais pedidos
mantêm o comportamento anterior. O GET completo continua com teto de 8 MB,
outros endpoints/erros com 1 MB. Não há escrita sem `If-Match`, limpeza manual,
fallback após 412 ou alteração de regras/certificados.

### Provas finais

- 57 JVM passaram: os 52 anteriores e 5 de `HttpTransportTest`. A fixture reproduz
  a recusa de `print=silent` com `If-Match`. A resposta de sucesso fecha o stream
  sem lê-lo; erros e leituras normais continuam sujeitos ao teto.
- O teste de reenvio é ignorado por padrão e exige a opção explícita
  `approvedFavoriteReplay=true` após aprovação do proprietário. Nunca executar
  essa opção como parte de uma rodada somente leitura.
- No Samsung, os dois PUTs retornaram HTTP 200 e `Sent`. Só então o fluxo normal
  removeu as respectivas intenções confirmadas. Nenhum comando limpou as filas.
- `AccountReadDeviceTest` passou 6/6 depois do reenvio: ambas as filas vazias,
  identidade legível/sem pendência e seções da conta carregadas.
- O Perfil real foi observado desde 16:06:11 UTC por mais de 30 segundos, sem
  os dois avisos. Capturas locais `profile-after-start.png` e
  `profile-after-30s.png`; antes, `profile-before-replay-fix.png` mostra o erro.
  O cabeçalho permaneceu em nível 6, 132/350 XP, 8 seguidores e 10 seguindo.
- Logs locais: `android/approved-replay-device.log` (400),
  `android/approved-replay-device-green.log` (200 e Sent),
  `android/conditional-put-read-device.log` (6 leituras),
  `android/conditional-put-green.log` e `android/conditional-put-fixture.log`.

As capturas da conta ficam somente no workspace privado do agente, fora do Git.
Esta rodada valida a conta e o aparelho observados, não todas as contas,
formatos de ETag futuros, redes, temas ou estados de concorrência reais.
