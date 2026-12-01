# Leitura limitada de streaks do workspace Android

## Contrato e integração

Frente isolada sobre `a08f6249`, sem alterar a leitura geral da conta. A assinatura de
`AccountStateApi` usada pelo helper também foi conferida em `4b95e2e2`.

```kotlin
val workspaceStreaks = AccountWorkspaceStreakApi(config, session)
val workspace: AccountResult<String?> = workspaceStreaks.read()
```

Usar esse resultado somente no campo `workspace` de `AccountStreakItems`, junto dos
outros dois itens lidos com sucesso para o mesmo uid. Depois chamar
`AccountProfileStreaks.parse(items, deviceZone, EnglishStreakAcceptance::accepted)`.
O helper não captura o uid dos outros itens nem coordena a atualização da tela:
essa integração continua com o chamador. `valuesFor(currentUid, nowMs)` mantém a
checagem final de identidade e o corte temporal existentes.

`Ok(null)` significa item ausente. `Ok(texto)` contém um objeto JSON projetado,
somente com `focusSessions`, `practiceActivities` e os campos usados nos validadores
de Foco, Matemática e Inglês. Coleções ausentes ou de tipo incorreto permanecem
ausentes ou inválidas para o adaptador decidir, sem inventar histórico.

JSON interno ou envelope REST malformado e UTF-8 inválido viram `InvalidResponse`.
Recusa de limite usa `NetworkFailure.TooLarge`, convertido pelo mapeamento existente
em `AccountFailure.InvalidResponse`. Nunca se devolve projeção parcial, `null` ou
histórico vazio para disfarçar uma falha. A projeção é exclusiva de leitura:
**não pode substituir o workspace completo em cache, fila ou escrita remota**.

## Limites e proteção

| Recurso por leitura                                        |            Teto |
| ---------------------------------------------------------- | --------------: |
| Corpo de sucesso recebido, bytes UTF-8                     |     120.000.128 |
| Workspace após desembrulhar a string REST, unidades UTF-16 |      20.000.000 |
| JSON projetado retido, unidades UTF-16                     |       1.000.000 |
| Linhas de Foco e prática somadas                           |          20.000 |
| Texto projetado por linha, unidades UTF-16                 |           8.192 |
| Valores JSON retidos                                       |         100.000 |
| Profundidade, inclusive conteúdo descartado                |              64 |
| Corpo de erro retido                                       | 1.000.000 bytes |

O teto de bytes acomoda seis bytes por unidade UTF-16, caso o servidor represente
cada unidade como `\uXXXX`, mais envelope. Não é o tamanho habitual de download.
`Content-Length` acima do teto é recusado antes de abrir o corpo; comprimento
ausente ou falso não contorna a contagem durante a leitura.

Cada conexão tem timeout de conexão e de leitura limitado a 15 segundos. O orçamento
total de 30 segundos e o cancelamento da coroutine são conferidos nas fronteiras
das leituras, também para erros. Não é um prazo rígido para interromper uma chamada
bloqueante já em andamento: ela continua sujeita ao timeout do socket.

O transporte dedicado aceita somente GET sem corpo do caminho exato do item
workspace sob um uid válido. HTTPS e certificados do sistema continuam obrigatórios;
não segue redirecionamentos, não usa cache e não registra URL, token ou conteúdo.
`AccountStateApi` e `withToken` preservam montagem do uid, autenticação, renovação,
classificação HTTP e descarte de resposta após troca de conta. Nenhuma permissão,
regra Firebase ou proteção do transporte geral foi modificada. Outros endpoints
continuam no limite de 1.000.000 bytes.

## Memória e custo

O parser consome o envelope e o JSON interno em uma passagem, validando também as
partes descartadas. Notas, anexos e nomes desconhecidos grandes não são acumulados.
As chaves observadas guardam no máximo 128 unidades; buffers de leitura têm 8.192
unidades. A memória cresce com a projeção limitada, as cópias do envelope projetado,
os objetos da leitura posterior e a profundidade, sem crescer com o texto das notas.
Não foi medido um pico exato de RAM no Android nem provado que toda projeção máxima
cabe em heap de 64 MiB.

O Firebase guarda o workspace como uma única string. Cada chamada ainda baixa seu
corpo completo até o limite ou uma recusa; streaming reduz retenção de memória,
não tráfego nem cobrança. Não há polling, escrita ou repetição própria no helper;
a renovação de token existente pode repetir uma leitura. Quem integra deve evitar
leituras simultâneas/repetidas para o mesmo carregamento. Não há estimativa monetária
nem alegação de economia medida.

## Provas e limites verificados

29 testes JVM passaram com `java -Xmx64m ... org.junit.runner.JUnitCore`:
13 de projeção, oito de transporte dedicado, cinco da API e três do transporte geral.
Fontes novas compiladas com Kotlin local; APIs existentes de conta/autenticação
vieram das classes já compiladas, sem executar Gradle.

- Fluxo sintético de exatamente 20.000.000 unidades, quase todo composto por notas
  descartadas, retorna só a coleção; uma unidade além é recusada. O gerador não
  materializa a nota inteira em memória.
- Limites independentes de bytes UTF-8, unidades UTF-16, projeção, linha, quantidade,
  valores e profundidade, incluindo fronteiras exatas e recusa sem truncar.
- Envelope `null`, erros, JSON descartado malformado, escapes, duplicação de chaves,
  UTF-8 inválido, fechamento de recursos, timeout de sucesso/erro e cancelamento.
- As 12 famílias diferenciais de aceitação English mantêm as mesmas linhas após
  projetar. Um exemplo integrado produz os mesmos quatro streaks, preserva o corte
  de futuro e recusa uid diferente.
- API com caminho autenticado, negação de permissão e troca/saída da conta; transporte
  recusa operação/item indevido e não segue redirect. O limite geral continua igual.

Prova local reproduzível: `streak-stream-proof/run.ps1`, `compile-final.log` e
`junit-final.log` no workspace do agente. Avisos do compilador sobre `URL` e API
interna do JDK não impediram a compilação. Nenhuma rede, ADB, Gradle, publicação,
leitura de conta real ou alteração de dados reais nesta frente. Integração no
runtime, build Android, consumo real no Samsung e comportamento de servidor lento
continuam sem verificação nesta entrega. Não declarar paridade integral.
