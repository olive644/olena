# Perfil Android: leitura do preflight de favoritos

## Causa comprovada em 28/11/2026

O aviso `Resposta inválida de amigos.` usa a mensagem genérica de `AccountFailure.InvalidResponse`.
Não identifica sozinho uma falha na lista de seguidores.

No Samsung, as leituras de seguidores/seguindo, fonte privada de favoritos, identidade e demais
seções passaram. As filas locais de cartas e conquistas tinham intenções pendentes.
Na inicialização, `AccountRuntime.retryFavoriteEdits` tenta processá-las. `ProfileEditCas` precisa
ler `users/{uid}/stateV2.json` inteiro com `X-Firebase-ETag: true` antes do salvamento condicional.
Essa leitura usava o transporte geral de 1.000.000 bytes, incluindo o workspace da conta.

Um diagnóstico físico executou somente esse GET e recusou a preparação antes de qualquer PUT.
Resultado anterior ao ajuste: `InvalidResponse; transport=TooLarge`.
Isso explica o erro no reenvio, embora as leituras pequenas e o cabeçalho do Perfil funcionem.
O patch anterior de perfis inválidos em `connections.people` é independente desta causa.

## Correção e contrato

`ProfileStateReadTransport` seleciona um leitor com teto explícito de 8.000.000 bytes somente para
GET sem corpo do caminho exato `users/{uid}/stateV2.json`, na URL HTTPS da configuração, com uid
alfanumérico de até 128 caracteres, único parâmetro `auth` e pedido de ETag.
Respostas de erro continuam limitadas a 1.000.000 bytes. Todos os outros endpoints, autenticação,
leituras de itens e respostas dos PUT usam o transporte anterior.

As fábricas de favoritos e identidade e a ligação de identidade no app usam o adaptador.
O CAS existente preserva versão, metadados, itens desconhecidos, XP, histórico e workspace completo;
continua exigindo `If-Match`, uid da sessão e revisão compatível. Não há fallback de escrita,
mudança de certificado, redirecionamento, regras do Firebase nem conversão de uma projeção de
streaks em workspace completo.

## Provas e limites

- Gradle aprovou 53 testes JVM (0 falhas, 0 erros), `assembleDebug` e
  `assembleDebugAndroidTest`, com `--max-workers=1`, heap de 1536 MB e Kotlin no processo.
- No Samsung, `AccountReadDeviceTest` passou 5/5 em 6,863 s. O GET do preflight respondeu
  HTTP 200 com 1.162.617 bytes. A rejeição deliberada `Conflict` comprova que o envelope e o
  perfil foram aceitos antes de interromper o fluxo sem PUT. Ambas as filas de favoritos
  continuaram pendentes; a fila efetiva de identidade em `filesDir` estava vazia e legível.
- Fixture sintética acima de 1 MB reproduz `TooLarge` no leitor antigo.
- Leitura dedicada, preservação integral em PUT condicional fictício, ETag, roteamento restrito,
  fila preservada em erro/troca de conta e fronteiras de 8 MB são cobertos por testes JVM.
- O teste físico de preflight recusa qualquer método diferente de GET e sua preparação sempre
  rejeita a edição. Não executa `AccountRuntime.start`, `flush`, `save` ou limpeza de fila real.
- A leitura materializa o envelope completo em buffer, String e árvore JSON. Consumo é O(n),
  limitado pelo teto de bytes; não é streaming com memória constante. O PUT já existente também
  materializa o estado. O pico de memória no aparelho para 8 MB não foi medido.
- Estados maiores que 8 MB, inclusive estados permitidos pelo Firebase, continuam recusados;
  a intenção permanece pendente. O teto de armazenamento remoto não foi aumentado.
- Não foi autorizado reenviar as intenções reais. Remoção visual do aviso após esse reenvio e
  gravação real permanecem sem validação. A instalação usa apenas `install -r`, sem limpar dados.

Os logs locais ficam em `android/profile-source-diagnostic.log`,
`android/profile-preflight-device-red.log`, `android/profile-state-green.log` e
`android/profile-preflight-device-green.log`. Registram somente status, tipo de falha e tamanho,
sem conteúdo da conta, identificadores, nomes, URLs autenticadas ou tokens.
