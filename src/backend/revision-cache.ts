import { randomUUID } from "node:crypto";

/**
 * Registro grande do banco (amigos, nomes de usuário) lido por quase todo pedido. Cada instância guarda a última cópia e, antes de usá-la,
 * lê só a revisão, alguns bytes. O registro inteiro só é baixado de novo quando alguém gravou, porque o plano gratuito cobra download.
 *
 * A gravação continua condicional (if-match): uma cópia velha nunca apaga o que outro gravou. `maxAgeMs` limita o atraso se a revisão
 * não puder ser gravada ou se uma versão antiga do servidor gravar sem avançá-la.
 */
export function createRevisionCache<T>(options: {
  url: string;
  revisionUrl: string;
  token(): Promise<string>;
  empty(): T;
  maxAgeMs?: number;
  now?: () => number;
}) {
  const now = options.now ?? Date.now;
  const maxAge = options.maxAgeMs ?? 60_000;
  // Texto, e não objeto: quem lê altera o valor recebido, e a cópia guardada não pode mudar junto.
  let saved: { text: string; version: string; revision: string; at: number } | undefined;
  const auth = async () => ({ Authorization: `Bearer ${await options.token()}` });
  const parse = (text: string) => (JSON.parse(text) as T | null) ?? options.empty();

  return {
    async read(): Promise<{ value: T; version: string }> {
      // A revisão é lida ANTES do registro: se alguém gravar no meio, a próxima leitura percebe.
      const stamp = await fetch(options.revisionUrl, { headers: await auth() });
      const revision = stamp.ok ? await stamp.text() : undefined;
      if (saved && revision === saved.revision && now() - saved.at < maxAge)
        return { value: parse(saved.text), version: saved.version };
      const response = await fetch(options.url, {
        headers: { ...(await auth()), "X-Firebase-ETag": "true" },
      });
      if (!response.ok) throw new Error("read-registry");
      const version = response.headers.get("etag");
      if (!version) throw new Error("version");
      const text = await response.text();
      saved = revision === undefined ? undefined : { text, version, revision, at: now() };
      return { value: parse(text), version };
    },
    async write(value: T, version: string): Promise<boolean> {
      const body = JSON.stringify(value);
      // Nada mudou: a gravação devolveria o registro inteiro e faria todas as instâncias baixarem de novo.
      if (saved?.version === version && JSON.stringify(parse(saved.text)) === body) return true;
      saved = undefined;
      const response = await fetch(options.url, {
        method: "PUT",
        headers: { ...(await auth()), "Content-Type": "application/json", "if-match": version },
        body,
      });
      if (response.status === 412) return false;
      if (!response.ok) throw new Error("write-registry");
      // O registro já foi gravado: falhar aqui só atrasa as outras instâncias até maxAgeMs.
      await fetch(`${options.revisionUrl}?print=silent`, {
        method: "PUT",
        headers: { ...(await auth()), "Content-Type": "application/json" },
        body: JSON.stringify(randomUUID()),
      }).catch(() => undefined);
      return true;
    },
  };
}
