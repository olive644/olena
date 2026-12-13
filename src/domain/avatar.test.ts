import { existsSync } from "node:fs";
import { expect, it } from "vitest";
import {
  ACCESSORY_ORDER,
  avatarForPerson,
  bustLayers,
  CLOTHES_ORDER,
  decodeAvatar,
  DEFAULT_AVATAR,
  encodeAvatar,
  EXPRESSIONS,
  HAIR_ORDER,
  headLayers,
  withExpression,
} from "./avatar";

it("sorteia pelo @ o mesmo personagem que o app Android", () => {
  // Valores gerados por AvatarCatalog.forPerson no projeto Android.
  const android = {
    oliver644: "av1.r5.p8.c9.o0.s4.n0.b3.a1",
    helena: "av1.r4.p5.c12.o0.s5.n3.b6.a0",
    a: "av1.r4.p5.c17.o0.s3.n1.b8.a1",
    leo: "av1.r1.p6.c16.o0.s3.n1.b1.a1",
    poliana_1: "av1.r4.p1.c9.o0.s3.n1.b10.a0",
    "jose.silva": "av1.r3.p2.c3.o0.s5.n1.b11.a0",
    "zz_top.9": "av1.r1.p5.c15.o0.s0.n3.b9.a0",
    andreyna: "av1.r2.p3.c0.o0.s4.n1.b4.a0",
  };
  for (const [username, expected] of Object.entries(android))
    expect(encodeAvatar(avatarForPerson(username)), username).toBe(expected);
});

it("lê o texto guardado e recusa o que não vale", () => {
  expect(decodeAvatar(encodeAvatar(DEFAULT_AVATAR))).toEqual(DEFAULT_AVATAR);
  expect(decodeAvatar("av1.r99.p0.c0.o0.s0.n0.b0.a1")).toBeUndefined();
  expect(decodeAvatar("outro")).toBeUndefined();
});

it("toda peça oferecida tem imagem", () => {
  const avatars = [
    ...CLOTHES_ORDER.map((clothes) => ({ ...DEFAULT_AVATAR, clothes })),
    ...HAIR_ORDER.map((hair) => ({ ...DEFAULT_AVATAR, hair })),
    ...ACCESSORY_ORDER.map((accessory) => ({ ...DEFAULT_AVATAR, accessory })),
    ...EXPRESSIONS.map((_, index) => withExpression(DEFAULT_AVATAR, index)),
  ];
  for (const avatar of avatars)
    for (const { src } of [...bustLayers(avatar), ...headLayers(avatar)])
      expect(existsSync(`public${src}`), src).toBe(true);
});
