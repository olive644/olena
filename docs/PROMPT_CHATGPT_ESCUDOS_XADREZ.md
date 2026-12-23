# Prompt para o ChatGPT: escudos de Elo e troféus de vitórias do xadrez

Cole o texto abaixo no ChatGPT. Anexe junto 2 ou 3 imagens do pacote de conquistas de xadrez que você já recebeu (por exemplo `cavalo-etapa-3.png` e `coroa-etapa-4.png`) e um print da tela de partidas do app, para ele copiar o estilo.

---

Você é ilustrador de ícones de jogo. Crie duas coleções de ilustrações para o app OlenaStudy (aplicativo de estudos, tela de xadrez), no MESMO estilo das imagens anexas: **papel recortado facetado**, como se cada ícone fosse montado com folhas de papel grosso cortadas em polígonos, com facetas claras e escuras, bordas retas e cantos levemente chanfrados, sombra interna suave e uma borda grossa e limpa. Nada de gradientes suaves de pintura, nada de realismo, nada de brilho de vidro, nada de contornos pretos finos. Veja nas imagens anexas como as facetas são grandes, poucas e bem definidas.

## Paleta e identidade

- Cores de marca: roxo #6D28D9 (facetas claras #8D57E1 e escuras #4E1D9C), dourado #FACC15 (sombra #C9971A), creme #FFF9EF, tinta escura #292432.
- Cada nível usa um material diferente, mas sempre com o roxo e o dourado da marca como apoio.
- O fundo da imagem deve ser **transparente** (PNG com canal alfa), sem sombra projetada fora do ícone e sem moldura quadrada.

## Coleção 1: escudos de Elo (7 imagens)

Um escudo por rank, do mais simples ao mais nobre. O formato do escudo é o mesmo em todos (brasão alto, topo reto com duas pontas suaves, base em ponta), e o que muda é o material, o acabamento e o enfeite. No centro de cada escudo fica a silhueta da peça de xadrez do rank, em dourado ou creme, no mesmo corte facetado das peças do app (peças de perfil, vistas de frente, sem rosto humano).

| Arquivo                    | Rank                 | Peça no centro  | Material do escudo | Enfeite                                     |
| -------------------------- | -------------------- | --------------- | ------------------ | ------------------------------------------- |
| `rank-1-peao.png`          | Peão (Elo 0)         | peão            | bronze fosco       | borda simples                               |
| `rank-2-cavalo.png`        | Cavalo (300)         | cavalo          | prata              | borda dupla                                 |
| `rank-3-bispo.png`         | Bispo (500)          | bispo           | ouro               | pequenas asas curtas nas laterais           |
| `rank-4-torre.png`         | Torre (700)          | torre           | esmeralda          | ameias de torre no topo                     |
| `rank-5-dama.png`          | Dama (950)           | dama            | safira             | coroa pequena sobre o escudo                |
| `rank-6-rei.png`           | Rei (1200)           | rei             | ametista roxa      | coroa grande e louros                       |
| `rank-7-grande-mestre.png` | Grande mestre (1500) | rei com estrela | rubi com ouro      | coroa, louros, asas e uma estrela brilhante |

Cada escudo precisa ser reconhecido como "mais forte" que o anterior só de olhar: mais camadas, mais brilho e mais enfeites a cada rank, mantendo o mesmo tamanho e o mesmo ponto central. Faça também uma versão apagada de cada um? **Não**: o app apaga por conta própria. Entregue só as versões coloridas.

## Coleção 2: troféus de vitórias (13 imagens)

Um troféu por etapa de vitórias. O formato base é uma taça com duas alças; a cada etapa ela fica mais rica e muda de material. **Deixe uma placa vazia e lisa (cor creme #FFF9EF, sem nenhum texto ou número) na frente da base**, porque o app desenha o número por cima com a tipografia própria dele. A placa deve ficar sempre no mesmo lugar e no mesmo tamanho (retângulo arredondado, cerca de 40% da largura do troféu, centralizado na base).

| Arquivo         | Etapa (vitórias) | Material          | Enfeite                                   |
| --------------- | ---------------- | ----------------- | ----------------------------------------- |
| `trofeu-01.png` | 1                | bronze            | taça simples                              |
| `trofeu-02.png` | 3                | bronze claro      | alças maiores                             |
| `trofeu-03.png` | 6                | prata             | borda trabalhada                          |
| `trofeu-04.png` | 10               | prata brilhante   | estrela pequena na taça                   |
| `trofeu-05.png` | 25               | ouro              | estrela e base dupla                      |
| `trofeu-06.png` | 50               | ouro              | louros nas laterais                       |
| `trofeu-07.png` | 100              | ouro com roxo     | louros e uma gema roxa                    |
| `trofeu-08.png` | 200              | esmeralda         | louros e coroa pequena                    |
| `trofeu-09.png` | 500              | safira            | coroa e louros                            |
| `trofeu-10.png` | 1000             | ametista          | coroa grande e asas                       |
| `trofeu-11.png` | 2000             | rubi              | coroa, asas e gemas                       |
| `trofeu-12.png` | 5000             | ouro e rubi       | coroa, asas e raios de luz                |
| `trofeu-13.png` | 10000            | ouro, roxo e rubi | tudo anterior, mais um halo dourado atrás |

A evolução tem que ser visível de uma etapa para a outra, mas todas devem parecer da mesma família (mesma taça, mesmas alças, mesma base).

## Regras de entrega

- Tamanho 1024 por 1024 px, ícone centralizado com margem de 6% em todos os lados, fundo transparente. Entregue também uma cópia em 512 por 512.
- Formatos: PNG com alfa e WebP com alfa. Se puder, uma versão SVG também.
- Nomes de arquivo exatamente como nas tabelas.
- Mesmas proporções, mesmo ponto de luz (luz vinda de cima à esquerda) e mesma espessura de borda em todas as imagens de cada coleção.
- Nada de texto, números, letras, marcas d'água ou assinatura dentro das imagens, exceto a placa vazia dos troféus, que fica sem nada escrito.
- Não use travessões em nenhum texto que acompanhe a entrega.
- Antes de gerar todas, gere só `rank-1-peao`, `rank-4-torre`, `trofeu-01` e `trofeu-07` e me mostre, para eu aprovar o estilo. Depois gere o resto sem mudar o estilo aprovado.
- No final, entregue tudo num único arquivo `escudos-trofeus-xadrez.zip`, com as pastas `png`, `webp` e `svg`.
