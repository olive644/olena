# Perfil e Amigos: proposta isolada para revisão

Base63872483, branch review/profile-friends-parity. Não inclui nem reaplica a proposta geométrica7b5cf742/d5283966/cff6731a. Nenhum arquivo do worktree de integração foi modificado.

## Referências reais

- Perfil web: Transfers/66ea4efd-5fd8-412c-b16c-3defa402fb00/image-2.png.
- Perfil Android instalado: Transfers/a2f5fd48-e2d5-4567-8615-cdfa2053f0d1/image-8.png.
- Amigos web/Android: Transfers/66ea4efd-5fd8-412c-b16c-3defa402fb00/image.png e image-5.png.
- image-6 é inspeção de conquista, fora desta alteração e na frente de Jairo.

## Alterações propostas

- CompactProfileHeader recebe as etiquetas derivadas do mesmo nome de conta confirmado já usado no compartilhamento. Nenhum papel é inferido do nome editável do perfil. Preserva a tabela original profileLabelNames e o recorte/cores de profile-labels.css. Em fonte ampliada a barra cresce, sem reduzir fonte nem introduzir a geometria larga pendente.
- ProfileHighlights reúne o wrapper realmente usado no perfil. Remove o inset lateral16dp, mantém os Rows de Jairo e usa gap20dp após o header Conquistas (gap10 + margin10 CSS mobile), top36dp (overview24 + section12) e rodapé118dp. Mantém54dp entre o fim do primeiro grid e o header Arcano (section12 + overview24 + section18). Header responsivo permite quebra e conserva alvo44dp. Contador adquirido/total usa as mesmas artes e proporções originais: .8rem, largura.66em/altura.98em/gap.025em.
- A raiz do Perfil cobre as quatro estrelas aproximadas globais. Uma estrela extraída de paper-sky-pattern-light.svg é posicionada atrás da primeira conquista, preservando os caminhos originais. O posicionamento é proposta visual baseada na captura, não prova do fundo completo da web.
- Avisos continuam reais e visíveis, agrupados com sua ação, sem botão inerte quando não há callback. accountIdentityNotice() pode representar carga, salvamento, pendência ou falha; a presença isolada de "Tentar novamente" na versão antiga não provava falha de rede, porque a ação era desenhada sempre que qualquer aviso existia. Sem logs daquele instante não confirmo que a causa específica foi o celular offline. Nenhum dado de conta ou regra de recuperação foi alterado.
- ConnectionsDialog mantém o prefixo da busca e ações, como SocialDirectory original. AccountConnectionsDialog encaminha pesquisa ao fluxo de busca já existente com o texto informado, preservando sessão, consultas, confirmação de remover/deixar de seguir e callbacks. Compartilhar abre o fluxo existente; não envia nada automaticamente. Escolher nos contatos continua desativado porque não há implementação nativa, sem fingir seletor.
- Seta reutiliza paper-arrow.svg espelhada. Aba selecionada não recebe ✓ quando o amarelo está habilitado. A preferência global continua obrigatória: com Realçar seleções desligado o fundo amarelo não é pintado e a indicação textual permanece. Texto selecionado fica legível no tema escuro.
- PersonRow usa papel com borda/base/faceta, avatar36dp mobile, gap8dp e divisor entre linhas. Texto pode quebrar com fonte ampliada. Não cria molduras individuais ausentes no contrato SocialPerson.

## Prova prevista

ProfileFriendsParityTest:360/411, claro/escuro, fonte100/200%, quatro estados por combinação. Perfil com3 favoritas por coleção, topo/fim do diálogo e aviso de sincronização. Dados de exemplo em memória, sem conta. Coleções seguem os IDs das referências; lista social usa nomes sintéticos e avatares originais, sem copiar dados pessoais para testes versionados. São componentes e wrappers reais da produção em fixture colapsada, sem AppShell/status/navigation bars ou conta conectada.

Antes utiliza fontes63872483 com extração mecânica do bloco antigo do perfil para acesso do teste e injeção do estado de rolagem, sem mudança visual. O prefixo do diretório continua ausente, e as etiquetas são ignoradas, como na rota anterior. O candidato é preservado e restaurado automaticamente. Logs/capturas antes/depois devem ser lidos junto a BASELINE.txt.

## Limites e integração

A comparação não comprova paridade de pixels de todo o aplicativo, execução dos callbacks no Samsung, contatos, molduras recebidas de outras contas, som audível ou geometria larga. Não executa ADB, instalação, publicação, operação remota ou concessão de itens. O integrador deve manter dados reais/callbacks ao resolver conflitos e atualizar o registro central de auditoria; esta frente não edita documentação compartilhada.

Todo resultado visual segue para aprovação explícita do proprietário antes de aplicação. As capturas do renderer não aprovam o design por si mesmas.

## Verificação concluída nesta retomada

- Antes/depois: 32 pares (360/411dp, claro/escuro, fonte100/200%; perfil, topo/fim Amigos e aviso de erro), manifesto SHA256 e oito pranchas em review/.
- verifyPaparazziDebug --tests '*ProfileFriendsParityTest*' --no-daemon --max-workers=1: BUILD SUCCESSFUL em59s; XML32 testes,0 falhas,0 erros. Log final-verify-resumed.log. O shell retornou1 por avisos Java em stderr; Gradle e XML concluíram com sucesso.
- Revisão visual final confirmou etiquetas inteiras, nomes das3 cartas no fim da rolagem200%, lista Amigos com texto quebrável e botões abaixo dos cartões200%. Perfil200% mostra o fim rolado; por isso as conquistas saem acima do viewport, não é prova do topo. Capturas adicionais do topo200% em after-profile-top-200/.
- Largura amarela primeira carta: web28,75% do viewport; Android instalado25,97%; candidato29,20%. Diferença residual0,45 ponto percentual: não afirmar igualdade exata.
- Caminhos da estrela conferidos contra SVG original por check-art-origin.py:2 caminhos idênticos. Nenhuma arte gerada.
- Contatos permanecem indisponíveis; molduras individuais da lista não existem no contrato atual. Testes são visuais, sem comprovar rede, busca, remoção ou compartilhamento no aparelho. Tema escuro deriva da paleta nativa; referência fornecida é clara. Tablet/desktop fora desta matriz.
- Seis snapshots antigos de outras suítes foram produzidos anteriormente nesta frente; não entram no commit porque não foram validados nesta rodada. Permanecem somente no worktree isolado, sem descarte.
- Entrega é candidato local para revisão do dono; não integrar antes da aprovação visual explícita. Sem instalação, ADB, push ou publicação.
