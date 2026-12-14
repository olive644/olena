# Segurança da conta no app Android

Criado em 13/12/2026, quando a versão web foi pausada.

## O que o app faz sozinho

Associar e desvincular Google e Discord, sair de todos os aparelhos e excluir a conta, usando as
mesmas rotas do site. Antes de cada ação a identidade é confirmada: login com menos de quatro
minutos, senha, Google ou um novo login pelo Discord.

## Discord sem cookie

O Discord autoriza no navegador e o cookie do fluxo web não chega ao app. No fluxo do app:

1. O app gera um segredo e envia só o SHA-256 dele em `step=start&app=`.
2. O retorno do Discord volta por `olenastudy://discord?code=`.
3. A troca exige o segredo no cabeçalho `x-olena-app-secret`.

## Modelo de ameaça

- Outro app pode registrar o mesmo esquema e ler o código. Sem o segredo, o código não vale.
- Alguém pode enviar a outra pessoa um endereço de autorização iniciado por ele. O código volta
  para o aparelho de quem autorizou, não para quem iniciou, e o app de lá recusa porque não tem o
  segredo. O risco que resta é um aplicativo malicioso instalado no aparelho da própria pessoa que
  inicie o fluxo e capture o retorno: a tela do Discord ainda exige o consentimento dela, o estado
  vale dez minutos e o código, um minuto.
- Para associar, a troca precisa vir da mesma conta que iniciou o pedido.
- O app não envia o registro opcional de acesso (`account-log`), que ele já não enviava.
