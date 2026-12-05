# Prévia modular dos avatares

Esta é a prévia web aprovada como referência visual para o port Kotlin. Ainda não está integrada ao aplicativo nem ao perfil autenticado. O botão de salvar grava somente o estado da demonstração no localStorage.

## Executar

Na raiz do repositório:

```sh
node previews/avatar-editor/server.cjs
```

Abrir http://127.0.0.1:8780/?cabelo=16 para conferir diretamente o rabo alto corrigido. O parâmetro cabelo aceita os índices do catálogo. O servidor usa apenas Node, sem instalação de dependências, e aceita PORT para outra porta.

## Arquivos para o Claude

- editor.js: catálogo, composição das camadas, filtros de pele, animações, histórico, aleatório e salvamento demonstrativo.
- index.html: estrutura, estilos de papel e fontes incorporadas.
- reconstruidas/: somente os PNGs utilizados pela prévia, com transparência preservada.
- scripts/: origem da correção do rabo alto e verificações geométricas. Usam sharp, já declarado no projeto.
- sources/rabo-alto-original.png: entrada imutável da correção, para evitar acumular deslocamentos ao repetir o script.
- evidence/: capturas reais e resultados da validação, inclusive os 18 tons de pele.

## Modelo visual

Cabeça e peças usam canvas 296 por 296. Pescoço e roupas usam 296 por 382. O rosto angular é fixo. Há 18 tons de pele, 26 opções de cabelo incluindo sem cabelo, 16 olhos, seis sobrancelhas, cinco narizes, duas bocas, seis roupas fechadas e dois estados de acessório. O índice 5 representa sem cabelo e não exige PNG de cabelo.

O busto não tem mãos ou braços. Pele é aplicada por filtro somente ao rosto, nariz, pescoço e orelhas. Cabelos e roupas mantêm suas próprias cores. Animações respeitam prefers-reduced-motion.

## Correção que motivou este commit

O rabo alto, índice 16, havia sido ancorado pela caixa total incluindo a cauda, deixando a parte que cobre o crânio baixa. A pele aparecia acima da coroa. A entrada original foi deslocada 14 pixels para cima e oito para a direita, sem cortar pixels opacos. A franja não usa mais o recorte retangular que interrompia a sobrancelha. Neste penteado a ordem é cabelo de fundo, rosto/nariz, franja, orelhas com o filtro de pele, olhos/sobrancelhas/boca e acessório.

Não basta verificar se o PNG carrega ou se os olhos estão livres: conferir também pele exposta acima da coroa, lacunas nas têmporas e ordem das camadas na prévia real.

## Verificações

```sh
node previews/avatar-editor/scripts/diagnosticar-coroa.cjs
node previews/avatar-editor/scripts/testar-sobreposicao-cabelos.cjs
```

A primeira verificação deve imprimir uma lista vazia. A segunda verifica as 400 combinações de cabelos com olhos, considerando a ordem real das camadas. As capturas foram conferidas em 360, 411 e 1024 pixels, e o rabo alto foi exercitado nos 18 tons de pele. A equivalência visual no Android ainda precisa ser implementada e validada no aparelho.
