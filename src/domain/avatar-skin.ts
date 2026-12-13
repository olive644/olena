import { SKINS } from "./avatar";

type Matrix = number[];

/** Matriz 3 por 3 de uma função de filtro CSS, com as fórmulas da especificação Filter Effects. */
function operation(name: string, amount: number): Matrix {
  if (name === "sepia") {
    const k = 1 - amount;
    return [
      0.393 + 0.607 * k,
      0.769 - 0.769 * k,
      0.189 - 0.189 * k,
      0.349 - 0.349 * k,
      0.686 + 0.314 * k,
      0.168 - 0.168 * k,
      0.272 - 0.272 * k,
      0.534 - 0.534 * k,
      0.131 + 0.869 * k,
    ];
  }
  if (name === "saturate") {
    const s = amount;
    return [
      0.213 + 0.787 * s,
      0.715 - 0.715 * s,
      0.072 - 0.072 * s,
      0.213 - 0.213 * s,
      0.715 + 0.285 * s,
      0.072 - 0.072 * s,
      0.213 - 0.213 * s,
      0.715 - 0.715 * s,
      0.072 + 0.928 * s,
    ];
  }
  if (name === "brightness") return [amount, 0, 0, 0, amount, 0, 0, 0, amount];
  if (name === "grayscale") {
    const k = 1 - amount;
    return [
      0.2126 + 0.7874 * k,
      0.7152 - 0.7152 * k,
      0.0722 - 0.0722 * k,
      0.2126 - 0.2126 * k,
      0.7152 + 0.2848 * k,
      0.0722 - 0.0722 * k,
      0.2126 - 0.2126 * k,
      0.7152 - 0.7152 * k,
      0.0722 + 0.9278 * k,
    ];
  }
  const radians = (amount * Math.PI) / 180;
  const c = Math.cos(radians);
  const s = Math.sin(radians);
  return [
    0.213 + c * 0.787 - s * 0.213,
    0.715 - c * 0.715 - s * 0.715,
    0.072 - c * 0.072 + s * 0.928,
    0.213 - c * 0.213 + s * 0.143,
    0.715 + c * 0.285 + s * 0.14,
    0.072 - c * 0.072 - s * 0.283,
    0.213 - c * 0.213 - s * 0.787,
    0.715 - c * 0.715 + s * 0.715,
    0.072 + c * 0.928 + s * 0.072,
  ];
}

/** Matriz 3 por 3 da cadeia inteira de um tom de pele; a primeira função é aplicada primeiro. */
export function skinMatrix(skin: number): Matrix {
  let result: Matrix = [1, 0, 0, 0, 1, 0, 0, 0, 1];
  for (const [, name, amount] of SKINS[skin]![2].matchAll(/([a-z-]+)\(([\d.]+)/g)) {
    const next = operation(name!, Number(amount));
    const current = result;
    result = current.map((_, index) => {
      const row = Math.floor(index / 3);
      const column = index % 3;
      return [0, 1, 2].reduce((sum, k) => sum + next[row * 3 + k]! * current[k * 3 + column]!, 0);
    });
  }
  return result;
}

/** Os vinte valores de um feColorMatrix. */
export function skinMatrixValues(skin: number): string {
  const m = skinMatrix(skin);
  return [0, 1, 2]
    .map(
      (row) =>
        `${m
          .slice(row * 3, row * 3 + 3)
          .map((v) => +v.toFixed(5))
          .join(" ")} 0 0`,
    )
    .concat("0 0 0 1 0")
    .join(" ");
}
