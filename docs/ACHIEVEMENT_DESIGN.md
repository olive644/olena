# Conquistas do Olena

## Contrato visual

As conquistas pertencem ao mesmo universo de papel recortado das ilhas, não a um sistema de ícones genérico. Reutilizar PaperCardTitle, PaperDigits, PaperEditorIcon, PaperArrow e PaperCloseIcon. Widgets têm dobras, recortes e profundidade estrutural. O X colorido nunca recebe placa. Foco de teclado usa destaque amarelo, sem outline roxo ou preto.

As 57 artes matemáticas aprovadas ficam em `public/achievement-badges/math/`. Preservar composição, transparência, personagem Oliver e proporções quadradas. Não substituir Oliver por uma interpretação nova. A placa usa dígitos de `paper-digits.svg`, sobrepostos, nunca números desenhados na imagem ou fonte comum.

Gerais usam ilustrações inéditas, nunca ícones de navegação reaproveitados. A Horta do Foco aprovada define o acabamento de papel facetado, não um cenário a copiar. Cada família precisa de moldura e história próprias: estufa-tomate, lanterna de ofensiva, flor-relógio, biblioteca, oficina de escrita, pontes de amizade e outras cenas. Não colocar essas artes na ilha matemática: sem pedras cobalto, pilares ou diamante no topo. Cada família evolui a composição em quatro materiais: bronze, prata, ouro e esmeralda, não apenas a cor. Objetivos especiais podem existir sem material.

Artes gerais ficam em `public/achievement-badges/general/{id}.webp`, quadradas, 512 px, com alpha real e placa vazia centralizada entre 67% e 80% da altura. O app coloca PaperDigits na placa, sem números gerados na imagem. Prompts e referência precisam acompanhar os assets. A moldura e o interior mantêm o assunto da família; esmeralda é a versão completa, não uma troca de personagem.

## Galeria e perfil

- Três categorias: Matemática, Inglês e Gerais. Uma peça por família na galeria, mostrando o maior nível obtido ou a primeira etapa bloqueada. Todas as etapas continuam acessíveis na inspeção.
- Celular usa três colunas. As peças ficam sem fundo individual. O perfil destaca até três conquistas obtidas escolhidas pelo usuário, na ordem escolhida.
- Preferência ausente usa três conquistas obtidas como sugestão. Lista vazia significa que o usuário removeu os destaques; não repopular silenciosamente.
- Insígnias têm inspeção estática. Não adicionar rotação, verso ou controles 3D. O arraste na galeria apenas organiza destaques. Cartas do Oliver continuam com sua inspeção própria.
- Avisos de desbloqueio são não modais: a área decorativa não intercepta cliques. Somente os controles de inspecionar, fechar e a coleção aberta recebem eventos. O aviso não pode bloquear a criação de folhas ou outras ações do app.
- Matemáticas raras obtidas mantêm seu brilho aprovado. Gerais com níveis recebem reflexo do respectivo material: bronze cobre discreto, prata frio, ouro dourado e esmeralda verde. Reflexo sempre recortado pelo alpha da própria arte, nunca por uma máscara genérica. Bloqueadas não brilham. Respeitar redução de movimento, com informação de nível legível sem animação.
- Raridade tem texto e cor, nunca somente cor: comum turquesa, incomum roxo, rara dourado, com variantes legíveis no escuro.
- Data da inspeção usa PaperDigits e um nome acessível completo. Data desconhecida mostra informação explícita, nunca a data atual inventada.

## Compartilhamento

### Interações e carregamento

- Destaques aceitam arraste de peças obtidas por mouse ou toque. Cada um dos três espaços é um destino explícito; soltar fora cancela. Reordenar não duplica IDs. O botão de favorito mantém a alternativa acessível por teclado.
- O arraste tem fantasma, realce do destino, encaixe e som próprio. Redução de movimento desliga balanço, partículas e transições, não a informação de destino.
- Categorias usam ícones facetados próprios, sem rótulo visível, com nome acessível e foco amarelo. Favorito, compartilhar, salvar, voltar, bloquear e denunciar são ícones sem placa; manter aria-label, title e alvo de toque de pelo menos 44 px.
- Entrada das peças ocorre uma vez ao entrar na área visível da galeria. Não ocultar conteúdo se IntersectionObserver estiver indisponível ou movimento reduzido estiver ativo.
- Miniatura WebP permanece sob a arte completa durante a decodificação. Antecipar as etapas da família inspecionada. PNG exportado usa somente a arte completa, nunca amplia a miniatura.
- Aviso de conquista ocupa o centro visual sem modal nem captura de foco. Raridades comum, incomum e rara têm sequências sonoras distintas pelo motor existente, respeitando gesto inicial, mute e aba oculta. Tempo de dez segundos pausa durante foco e inspeção. Não repetir conquistas já reconhecidas nesta sessão.
- Durante a edição da folha, aguardar o fechamento de handwriting-studio antes de mostrar o aviso ou tocar seu som. Preservar a fila e pausar o prazo; nem mesmo Inspecionar pode ocupar a área de uma alça do editor. Efeitos usam o AudioContext compartilhado do motor e só o último dono o encerra.
- Visita a outro perfil usa diálogo próprio, sem formulário de encontrar amigos. Nível público usa o mesmo selo sobre o avatar do perfil normal. Ações de segurança ficam centralizadas e mantêm confirmação antes da mutação.
- Cards de compartilhamento têm cenários SVG próprios por assunto e favicon antes do alfabeto facetado OlenaStudy. Voltar fica no topo direito, alinhado ao X. Exportação continua local e sem serviços externos.

PNG de 1080 por 1350, preparado no navegador, sem envio de dados a terceiros. Cada assunto usa sua paleta e motivos: matemática azul e amarelo, foco tomate e folha, cadernos roxo e papel, amigos turquesa, rotina dourado. A assinatura OlenaStudy usa o alfabeto facetado original, não texto comum. Arte, objetivo, dono e data precisam permanecer legíveis. Compartilhar, voltar e salvar usam somente ícones visíveis, com aria-label e title.

## Progresso e privacidade

Gerais derivam de registros reais do workspace e contagens públicas da própria conta. Tempo em aberto, suspensão e sessões inválidas não geram minutos. Ofensiva usa dias de estudo no fuso da conta. Contagens de seguir pessoas não podem ser chamadas de amizades mútuas. Metas já obtidas ficam no histórico sincronizado da conta, mesmo após excluir uma página ou deixar de seguir alguém.

O perfil público recebe apenas IDs conhecidos, datas comprovadas e até três favoritos únicos já publicados como obtidos. Bloqueio oculta esses metadados. Favoritos podem ser removidos; não mesclar listas antigas por união. Histórico de obtenção preserva a data mais antiga comprovada.

## Adicionar uma conquista

1. Definir objetivo observável e família no domínio correspondente. Manter IDs existentes estáveis.
2. Reutilizar motivo específico e material canônico. Não repetir a mesma peça na galeria para cada número.
3. Acrescentar nome e objetivo aos dois catálogos de idioma, mantendo índices append-only.
4. Testar limiar, ausência de progresso, datas e isolamento da conta. Testar favoritos públicos e bloqueio se alterar contrato social.
5. Conferir inspeção, PNG real, teclado e três colunas em celular, temas claro e escuro. Não baixar navegadores novamente se já houver limitação conhecida do ambiente.
6. Rodar verify e testes de navegador afetados sem aumentar limites de JavaScript ou enfraquecer CI.

## Inglês, 06/11/2026

Inglês tem 74 objetivos em 22 famílias: seis famílias globais e duas famílias por parte, como a progressão de Matemática. Cada parte tem acertos (20 e 100), atividades distintas (25 e 50) e confirmação. Olena aparece somente na confirmação, etapa máxima da família de domínio da parte. IDs e datas das 42 conquistas anteriores permanecem estáveis. A galeria agrupa etapas, mantém três favoritas compartilhadas entre categorias, datas reais, inspeção estática, arraste e PNG local de 1080 por 1350. Não criar outro sistema de recompensas.

As seis famílias medem rodadas, acertos, dias distintos no fuso da conta, partes confirmadas, rodadas perfeitas com pelo menos cinco respostas e questões distintas acertadas. Recibos individuais da mesma rodada não contam como rodadas separadas. Repetir uma questão não aumenta a variedade. Apenas confirmações aceitas do currículo atual concedem conquistas das oito partes. Histórico conhecido é preservado; data desconhecida continua desconhecida.

Cada nível inglês tem arte própria e progressiva, sem repetir a mesma imagem para todos os alvos. Artes inglesas usam o porto de papel recortado: pedra creme, turquesa, roxo e amarelo, profundidade facetada, transparência real e placa vazia. Olena mantém anatomia e identidade do modelo aprovado, integrada em cada cena, não como avatar colado. WebP completo 512 px e miniatura 128 px. PaperDigits ocupa a placa, sem números gerados na imagem. Fontes e prompts estão em achievement-english-art-prompts.json. Brilho raro recortado pelo alpha e preferências globais de movimento e som continuam iguais às de Matemática.

A sequência de quatro acertos exibe VOCÊ ESTÁ INSANO com fogo facetado próprio de Inglês. Erro ou tempo esgotado zera a sequência. Nova rodada começa em zero. Não altera pontos, corações, tempo ou progressão.

Conquistas inglesas entram no mesmo sino e feed de Matemática: publicação consentida, data comprovada, IDs estáveis, deduplicação, leitura e bloqueio. O publicador observa também os metadados publicados de recompensas, pois o compartilhamento pode terminar depois do salvamento do workspace. Mantém o intervalo existente de 60 segundos.

O envio de perfil permanece limitado a 4096 bytes. Publicações maiores usam achievementWire v1, com tokens estáveis FNV32 dos IDs públicos e diferenças exatas de milissegundos. Colisões, IDs desconhecidos, datas inválidas, duplicações e mistura com campos literais são rejeitados. Clientes antigos e cargas pequenas continuam aceitos. Armazenamento e respostas mantêm IDs e datas literais. Rollback do cliente pode usar a forma literal enquanto couber; não remover a decodificação do servidor enquanto houver clientes usando v1.

Avisos de conquista aguardam toda a fase ativa do arcade compartilhado, incluindo preparação e revisão. A fila não expira enquanto oculta e o som só toca ao exibir. Resultado ou saída libera a celebração. Não resolver sobreposição com force-click, skips ou aumento de timeout. Regressão documentada no CI da PR584.

### Ofensiva diária inglesa, 06/11/2026

profileStreaks deriva inglês dos recibos aceitos por englishProgress, com dias únicos no fuso da conta e a mesma expiração de 24 horas de Matemática. A chama inglesa existente aparece no perfil próprio, no sino e no perfil público compartilhado. O campo público streaks.english é opcional para ler clientes antigos e validado como inteiro entre zero e 100000. Não confundir com a sequência de acertos dentro de uma rodada. Novos níveis por parte usam somente o currículo atual; recibos legados continuam contando nas famílias globais, sem confirmar novas partes.

### Transporte da coleção ampliada

A ampliação para 74 objetivos ingleses excedeu 4096 bytes no teste de coleção completa mesmo com achievementWire v1. Pedidos que ainda excedem esse limite usam v2: o mesmo token público FNV32, ponto e diferença em milissegundos codificada em base 36; sufixo vazio representa data desconhecida. A API continua lendo v1 e campos literais. v2 rejeita tokens desconhecidos, repetições, diferenças não canônicas, overflow, formatos misturados e campos extras. Não aumenta o limite da API. Publicar servidor com leitor v2 junto do cliente; não remover esse leitor em rollback. Dados armazenados e respostas continuam literais.

### Sino de atividades e progresso inglês

Prática inglesa usa o mesmo resumo diário de Matemática, a partir de dez respostas aceitas, com ID estável por modalidade e dia no fuso da conta. A confirmação real de cada parte usa module, course english e level entre 0 e 7. Não publicar conclusão só por abrir uma ilha, por percentual parcial ou por uma tentativa final recusada. Janela de 24 horas, teto de doze resumos, cotas de publicação, privacidade, leitura, curtidas, retenção e bloqueio permanecem compartilhados. Publicação não recupera histórico anterior ao consentimento. O cliente continua limitando módulos matemáticos a seis. A leitura de cartas inglesas reconhece os três campos históricos de tentativa e usa os dois ledgers existentes, sem leitura adicional.

### Resolução nativa e poses inglesas, 07/11/2026

As 74 artes inglesas usam recortes nativos de 627 × 627 px, reduzidos para WebP 512 × 512 e miniaturas 256 × 256. Nunca ampliar recortes menores que 512 px. O exportador english_art.py rejeita fontes insuficientes antes de sobrescrever arquivos. A geração usa folhas 2 × 2, com transparência real. O manifesto achievement-english-art-sources.json registra prompts, hashes, dimensões e recortes. Os atlas anteriores de 8 × 8 e 4 × 6 ficam aposentados.

Olena aparece somente no nível máximo de cada parte, com oito ações e silhuetas distintas: amarrar barco, tomar chá apontando o relógio, examinar cartões, usar telescópio, apresentar ideias, caminhar com lanterna, preparar mala e ler sentada. Preservar anatomia e identidade aprovadas.

A posição vertical de PaperDigits é calibrada pela placa de cada imagem no arquivo gerado english-achievement-plates.ts, mantendo tamanho e renderização compartilhados com Matemática. URLs inglesas usam revisão v=20261107 para invalidar o cache anterior de sete dias.

Direção visual confirmada pela responsável em 06/11/2026 (Recife): não usar grupos de três raios amarelos, marcas de atenção ou traços de som nas conquistas inglesas, inclusive junto dos balões e da Olena. Molduras inglesas permanecem turquesa; tentativas descartadas com azul não integram o manifesto publicado.

## Android: artes de 22/12/2026 (vale no lugar das regras de arte acima)

No app Android, as 235 artes de Matemática (57), Inglês (74), Xadrez (48) e Gerais (56) foram refeitas a pedido da responsável, em papel recortado plano. Nada de 3D: tudo é visto de frente, como os troféus e os ícones das abas. Cada peça tem cor chapada, metade esquerda clara, metade direita escura e a espessura aparecendo embaixo, sem perspectiva, sombra projetada, degradê ou IA de imagem.

Cada família é um objeto grande sobre um pedaço da própria ilha: pedra cobalto e piso creme em Matemática, pedra turquesa e água em Inglês, pedra roxa e tabuleiro em Xadrez, jardim verde com canteiro nas Gerais. O objeto evolui nos materiais dos troféus, e a ilha ganha árvore, enfeite do tema, filete dourado e losangos.

As artes são geradas por `node scripts/conquistas/gera.cjs android/app/src/main/assets`. `papel.cjs` tem a peça de papel, `base.cjs` as ilhas, `motivos.cjs` um objeto por família e `prancha.cjs` a folha de conferência. A placa é a mesma nas quatro abas, com `numberY` 112,1 no catálogo e dígitos de papel de 14 por 21.

A Olena aparece na última etapa de cada parte do inglês, com a silhueta aprovada dos troféus, sem olhos. O Oliver não aparece mais nas artes de Matemática do Android.
