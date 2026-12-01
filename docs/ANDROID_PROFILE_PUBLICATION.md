# Publicacao do Perfil Android, 30/11/2026

## Escopo

A entrega preserva o historico de Foco, conta e Perfil acumulado sobre a main. As mudancas recentes incluem publicacao antecipada da identidade, cabecalho e brasao originais, visitas publicas, descoberta de amigos, modais de seguranca e tamanho das cartas. Contratos e provas fisicas anteriores permanecem em ANDROID_PUBLIC_PROFILES.md e artifacts/public-profile/.

Esta rodada corrige o isolamento do teste de recuperacao do catalogo Enem e conclui as referencias visuais pendentes. Nao altera codigo de producao, preferencias ou dados de conta.

## Causas da validacao interrompida

- O checkout Windows convertia arquivos LF para CRLF. O lint anterior registrou mais de 200 mil erros de formatacao. A validacao usa um worktree criado com `git -c core.autocrlf=false worktree add`, sem reformatar o produto inteiro.
- O node_modules compartilhado nao continha ts-fsrs, embora a dependencia esteja no lockfile. `npm ci` em uma copia isolada restabelece as dependencias exatas, sem atualizar pacotes.
- O Java configurado estava incompleto. A ferramenta de validacao usa um JDK Microsoft portatil, com checksum conferido, sem mudar a instalacao do sistema.
- O runner anterior usava heap de 256 MB para todas as classes Android. A verificacao local preserva todas as assercoes, com um worker, heap de teste de 768 MB e novo processo a cada dez classes. Esses ajustes pertencem apenas ao runner local.
- O teste de recuperacao do catalogo fornecia duas respostas globais de fetch. Uma busca de PDF pendente podia consumir uma delas. O mock agora separa o endereco do catalogo dos demais e exige exatamente duas leituras do catalogo, preservando a falha HTTP 500 e a recuperacao real do componente.

- A navegacao movel esperava um main generico em um segundo, durante a importacao assincrona da Biblioteca. O teste aguarda o botao real Crie, verifica sua presenca no main e mantem as seis ferramentas e o aria-current.
- O personalizador divergira somente no alpha do X no conjunto completo e passara sozinho. A fixture agora captura ProfileCustomizerContent diretamente, sem depender do foco automatico da janela nativa. A janela e os toques continuam cobertos pela instrumentacao existente.

## Referencias visuais

Sao 116 imagens atualizadas e oito referencias novas para cenarios de fonte ampliada ja existentes no codigo. Todas usam fixtures sinteticas. As dimensoes foram preservadas. As diferencas revisadas incluem os botoes de papel, brasao, cabecalho, cartas e colecoes alterados nos commits de produto. Nao foram aumentados limites de diferenca nem removidas verificacoes.

## Validacao e limites

O teste do catalogo falhou em conjunto, passou isolado e, apos separar as respostas por endereco, passou com os nove casos do arquivo. A validacao geral e a verificacao Android sao registradas no pacote local profile-publication.

Esta rodada nao reinstala o APK nem executa acoes sociais no aparelho. As provas fisicas de identidade, navegacao, toque e cancelamento dos modais sao as documentadas na entrega anterior. Paridade visual integral e ausencia de cortes em todos os textos a 200% continuam sem comprovacao. Nenhuma aprovacao de CI deve ser apresentada como prova desses limites visuais.
