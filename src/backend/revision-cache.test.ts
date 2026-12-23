import { afterEach, beforeEach, expect, it, vi } from "vitest";
import { createRevisionCache } from "./revision-cache";

type Registry = { accounts: Record<string, number> };
let data: string;
let etag: number;
let revision: string;
let full: number;
let writes: number;
let now: number;

const response = (body: string, status = 200, headers: Record<string, string> = {}) =>
  new Response(body, { status, headers });
const cache = () =>
  createRevisionCache<Registry>({
    url: "https://db.test/registry.json",
    revisionUrl: "https://db.test/revision.json",
    token: async () => "t",
    empty: () => ({ accounts: {} }),
    now: () => now,
  });

beforeEach(() => {
  data = JSON.stringify({ accounts: { a: 1 } });
  etag = 1;
  revision = "null";
  full = 0;
  writes = 0;
  now = 0;
  vi.stubGlobal("fetch", async (url: string, init: RequestInit = {}) => {
    const put = init.method === "PUT";
    if (url.includes("/revision.json")) {
      if (put) revision = String(init.body);
      return response(put ? "null" : revision);
    }
    if (!put) {
      full++;
      return response(data, 200, { etag: String(etag) });
    }
    if ((init.headers as Record<string, string>)["if-match"] !== String(etag))
      return response(data, 412);
    writes++;
    etag++;
    data = String(init.body);
    return response(data);
  });
});
afterEach(() => vi.unstubAllGlobals());

it("cem consultas sem mudança baixam o registro uma vez só", async () => {
  const one = cache();
  for (let i = 0; i < 100; i++) expect((await one.read()).value.accounts).toEqual({ a: 1 });
  expect(full).toBe(1);
});
it("gravação de outra instância aparece na consulta seguinte", async () => {
  const [one, two] = [cache(), cache()];
  await one.read();
  const snapshot = await two.read();
  snapshot.value.accounts["b"] = 2;
  expect(await two.write(snapshot.value, snapshot.version)).toBe(true);
  expect((await one.read()).value.accounts).toEqual({ a: 1, b: 2 });
  expect((await two.read()).value.accounts).toEqual({ a: 1, b: 2 });
});
it("alterar o valor lido não estraga a cópia, e gravar sem mudança não grava", async () => {
  const one = cache();
  (await one.read()).value.accounts["x"] = 9;
  const again = await one.read();
  expect(again.value.accounts).toEqual({ a: 1 });
  expect(await one.write(again.value, again.version)).toBe(true);
  expect(writes).toBe(0);
});
it("cópia velha nunca apaga a gravação de outro: recusa e a releitura vem do banco", async () => {
  const one = cache();
  const old = await one.read();
  data = JSON.stringify({ accounts: { a: 1, c: 3 } });
  etag++;
  old.value.accounts["b"] = 2;
  expect(await one.write(old.value, old.version)).toBe(false);
  expect((await one.read()).value.accounts).toEqual({ a: 1, c: 3 });
});
it("gravação que não avançou a revisão aparece em até um minuto", async () => {
  const one = cache();
  await one.read();
  data = JSON.stringify({ accounts: { a: 5 } });
  etag++;
  now = 61_000;
  expect((await one.read()).value.accounts).toEqual({ a: 5 });
});
