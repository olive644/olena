import { expect, it } from "vitest";
import { createMemoryRateLimit } from "./memory-rate-limit";
import { handleOlena } from "./olena-handler";

it("limita por endereço, libera na janela seguinte e não cresce sem fim", () => {
  const allow = createMemoryRateLimit(2, 1000, 3);
  expect([allow("a", 0), allow("a", 1), allow("a", 2), allow("b", 3)]).toEqual([
    true,
    true,
    false,
    true,
  ]);
  expect(allow("a", 1000)).toBe(true);
  for (let i = 0; i < 100; i++) expect(allow(`x${i}`, 1001)).toBe(true);
});
it("rajada de cálculo de um endereço recebe 429 e outro endereço segue", async () => {
  const call = (address: string) =>
    handleOlena(
      new Request("https://app.example/api/olena?action=english", {
        method: "POST",
        headers: { "content-type": "application/json", "x-vercel-forwarded-for": address },
        body: "{}",
      }),
    );
  let status = 0;
  for (let i = 0; i < 121; i++) status = (await call("203.0.113.50")).status;
  expect(status).toBe(429);
  expect((await call("203.0.113.51")).status).toBe(400);
});
