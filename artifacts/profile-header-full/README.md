# Proposta do cabeçalho do Perfil — base b09e4540

> Registro histórico: a referência quadrada de44px foi substituída pelas novas fotos do proprietário. A proposta atual e seus limites estão em `../profile-original/README.md`. Não usar as medidas ou scripts deste diretório para a rodada atual.

Proposta isolada para revisão do proprietário. Não integrada, instalada ou publicada. Sem ADB, alterações de conta ou AccountRuntime.

## Resultado

- Engrenagem: face 44×44dp, ícone original 22dp, sombra inferior 3dp, borda 1dp e facetas. A foto original mede 374×197px; a face ocupa aproximadamente x317..361 e y42..86, tolerância 1px. A proposta anterior de 58dp não foi usada.
- Etiquetas compactas: placas de 12dp com fonte 100% e 19dp com fonte 200%; topo 47dp a 100%. Nome e @ mantêm caixas de linha de 19sp/14sp sem o espaçamento adicional da fonte Android.
- Auditoria do expandido: lápis da capa ajustado de 30 para 22dp conforme CSS; edição junto ao nome com intervalo 6dp e altura mínima 44dp. Artes originais preservadas.
- A identidade parcialmente transparente durante a rolagem também existe no código web: alpha=p e translateY=8(1-p). Foi preservada; não se declarou esse efeito um erro exclusivo do Android.

## Divergência entre foto e CSS

`src/paper-buttons.css:593` define 44×44px. A regra global `.appearance-picker__trigger` em 1184 substitui somente a largura por 58px, fora de media query. A investigação anterior, preservada em `investigation.json`, reproduziu 58×44px com padding zero, escala 1 e wrappers web reais. Isso explica a reprodução CSS; não identifica os estilos carregados na sessão fotografada. A origem exata da foto permanece **NÃO PROVADA**. A foto do proprietário prevalece como alvo de 44×44.

## Provas

Baseline, candidato e verificação final: 34/34 em cada rodada, zero falhas/erros, sendo 28 testes visuais e 6 de comportamento. Compilação dos três testes Android de toque aprovada; execução física **NÃO REALIZADA**. Logs e XML estão no pacote compartilhado.

São 28 PNGs antes + 28 depois, 12 pranchas comparativas e manifesto SHA256. `package.py` verifica dimensões e geometria das etiquetas. Layout de 360dp confirmado dentro dos testes. Paparazzi reduz as capturas completas de 720×1600 para 450×1000px; as pranchas ampliam essas imagens 1,6× por vizinho mais próximo. Os PNGs originais permanecem intactos. As imagens do componente compacto permanecem em 720×840 e servem à medição de etiquetas.

A tabela completa **elemento web | Kotlin | status | prova** está em [MATRIZ-PARIDADE.md](MATRIZ-PARIDADE.md). Fotos originais e `photo-measurement.png` estão no pacote. Pranchas compactas claras 100% e escuras 200%, expandido claro 100% e escuro 200%, e rolagem clara 200% foram abertas e inspecionadas.

## Pendências observadas

- Samsung: toque central, abertura dos controles, estado pressionado, som e composição autenticada **NÃO PROVADOS**. Tecão conduz a rodada física; esta proposta não inicia MainActivity nem filas da conta.
- Fonte 200%: texto da placa de nível excede a face; Adicionar amigo, Seguidores e Seguindo cortam texto. Problemas presentes no baseline e ainda pendentes. Legendas de conquistas também ficam muito quebradas. Não se declara paridade integral.
- P2 usa a capa padrão original de montanhas/estrelas, diferente da capa azul da conta fotografada. Etiquetas reais, XP e contadores autenticados não são fabricados pela fixture. P1 cobre as quatro etiquetas com dados sintéticos.
- Faltam referências web equivalentes expandida, escura e com fonte 200% controlada. Foto web recolhida e Samsung parcialmente expandido não são estados equivalentes.

Para reproduzir: scripts `run-baseline.ps1`, `run-candidate.ps1`, `run-verify.ps1`, sempre em janela coordenada, 1 worker e heap 1536m. O baseline requer restaurar os arquivos visuais b09e4540 preservando o parâmetro de ScrollState usado pela fixture; o script não faz essa troca automaticamente. Não rodar baseline sobre candidato e tratá-lo como comparação anterior.
