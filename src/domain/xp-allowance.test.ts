import { expect, it } from "vitest";
import {
  FIRST_XP_LIMIT,
  XP_CREDIT_MAX,
  XP_CREDIT_PER_HOUR,
  allowXp,
  firstXpLimit,
} from "./xp-allowance";

const T = 1_800_000_000_000;
const HOUR = 3_600_000;
const DAY = 24 * HOUR;
const FAKE = { practice: 9_000_000, chess: 9_000_000 };

it("conta criada agora não entra com XP inventado, nem repetindo o envio", () => {
  let xp = allowXp(undefined, FAKE, T, T);
  expect(xp).toMatchObject({ practice: XP_CREDIT_MAX, chess: XP_CREDIT_MAX, credit: 0 });
  for (let i = 1; i <= 30; i++) xp = allowXp(xp, FAKE, T + i * 2_000, T);
  expect(xp.practice).toBeLessThanOrEqual(XP_CREDIT_MAX + XP_CREDIT_PER_HOUR);
});
it("começar baixo e depois inflar dá no mesmo limite", () => {
  const xp = allowXp(allowXp(undefined, { practice: 30, chess: 0 }, T, T), FAKE, T + 1_000, T);
  expect(xp.practice).toBe(XP_CREDIT_MAX);
});
it("a primeira publicação acompanha a idade da conta, com teto, e sem data vale como nova", () => {
  expect(firstXpLimit(T - DAY, T)).toBe(XP_CREDIT_MAX + 24 * XP_CREDIT_PER_HOUR);
  expect(firstXpLimit(T - 900 * DAY, T)).toBe(FIRST_XP_LIMIT);
  for (const unknown of [undefined, Number.NaN, 0, T + DAY])
    expect(firstXpLimit(unknown, T)).toBe(XP_CREDIT_MAX);
  expect(allowXp(undefined, { practice: 40_000, chess: 900 }, T, T - 30 * DAY)).toMatchObject({
    practice: 40_000,
    chess: 900,
  });
});
it("o crédito enche com o tempo e tem teto", () => {
  let xp = allowXp(undefined, FAKE, T, T);
  xp = allowXp(xp, FAKE, T + HOUR);
  expect(xp.practice).toBe(XP_CREDIT_MAX + XP_CREDIT_PER_HOUR);
  xp = allowXp(xp, FAKE, T + 900 * HOUR);
  expect(xp.practice).toBe(2 * XP_CREDIT_MAX + XP_CREDIT_PER_HOUR);
});
it("estudo pesado passa inteiro, e o relógio para trás não dá crédito", () => {
  let xp = allowXp(undefined, { practice: 4_000, chess: 300 }, T, T - 20 * DAY);
  for (let day = 1; day <= 20; day++)
    xp = allowXp(xp, { practice: 4_000 + day * 5_000, chess: 300 + day * 200 }, T + day * DAY);
  expect(xp).toMatchObject({ practice: 104_000, chess: 4_300 });
  const used = allowXp({ practice: 0, chess: 0, at: T, credit: 0 }, FAKE, T - HOUR);
  expect(used.practice).toBe(0);
});
it("celular novo com menos XP não derruba nem gasta o crédito", () => {
  const before = { practice: 50_000, chess: 2_000, at: T, credit: 100 };
  const lower = allowXp(before, { practice: 40, chess: 0 }, T);
  expect(lower).toEqual(before);
  expect(allowXp(lower, { practice: 50_050, chess: 2_000 }, T).practice).toBe(50_050);
});
it("conta de antes da regra começa com o crédito cheio", () => {
  expect(allowXp({ practice: 10, chess: 0, at: T }, FAKE, T).practice).toBe(10 + XP_CREDIT_MAX);
});
