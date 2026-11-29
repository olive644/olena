# Perfil Android: dois alertas, duas recusas no preflight

## Estado verificado em 29/11/2026

A branch `feat/android-profile-parity` estava em `b09e4540`, com o parser de listas
`8af32ab8` integrado, mas sem `75f07ab9`. A branch desta entrega deriva de
`75f07ab9`, que deriva de `b09e4540`. Integrar ambos os commits desta sequência.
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
