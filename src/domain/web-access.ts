// A versão web está pausada: o site mostra só a capa e o foco é o app Android.
// VITE_WEB_OPEN=1 reabre o app (usado pelos testes de navegador). Os testes de unidade
// seguem exercitando o app completo.
export function webPaused(): boolean {
  return import.meta.env["VITE_WEB_OPEN"] !== "1" && import.meta.env.MODE !== "test";
}
