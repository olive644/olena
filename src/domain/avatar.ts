// Personagem montado por peças. Espelha domain/profile/AvatarCatalog.kt, AvatarComposition.kt e
// AvatarRender.kt do app Android: os índices e o texto "av1" precisam ser os mesmos nos dois.

export type Avatar = {
  clothes: number;
  skin: number;
  hair: number;
  eyes: number;
  brows: number;
  nose: number;
  mouth: number;
  accessory: number;
};

export const DEFAULT_AVATAR: Avatar = {
  clothes: 0,
  skin: 0,
  hair: 0,
  eyes: 0,
  brows: 0,
  nose: 0,
  mouth: 0,
  accessory: 1,
};

/** Nome, cor da amostra e filtro CSS de cada tom de pele, na ordem do índice guardado. */
export const SKINS = [
  ["Pêssego", "#efaa89", "none"],
  ["Claro", "#f4c9ad", "sepia(.2) brightness(1.1)"],
  ["Caramelo", "#b97958", "sepia(.3) saturate(1.15) brightness(.8)"],
  ["Castanho", "#80523b", "sepia(.4) saturate(1.1) brightness(.6)"],
  ["Lilás", "#b69ac8", "hue-rotate(280deg) saturate(.55)"],
  ["Porcelana", "#f7d8c6", "sepia(.12) saturate(.7) brightness(1.2)"],
  ["Dourado", "#d9a16d", "sepia(.4) saturate(1.2) brightness(.95)"],
  ["Mel", "#c28a5b", "sepia(.45) saturate(1.2) brightness(.83)"],
  ["Canela", "#9d6244", "sepia(.45) saturate(1.15) brightness(.69)"],
  ["Cacau", "#60412f", "sepia(.48) saturate(1.05) brightness(.47)"],
  ["Ébano", "#403027", "sepia(.5) saturate(.9) brightness(.34)"],
  ["Rosado", "#eea5ae", "hue-rotate(337deg) saturate(.8) brightness(1.05)"],
  ["Rosa", "#e793ca", "hue-rotate(305deg) saturate(1.05) brightness(1.02)"],
  ["Lavanda", "#a8a0d4", "hue-rotate(250deg) saturate(.62) brightness(1.05)"],
  ["Azul", "#85b9ce", "hue-rotate(180deg) saturate(.65) brightness(1.03)"],
  ["Menta", "#9bbca1", "hue-rotate(105deg) saturate(.45)"],
  ["Oliva", "#a7ad78", "hue-rotate(65deg) saturate(.4) brightness(.85)"],
  ["Cinza", "#aaa39d", "grayscale(1) brightness(.83)"],
] as const;

export const SKIN_ORDER = [5, 1, 0, 6, 7, 2, 8, 3, 9, 10, 11, 12, 4, 13, 14, 15, 16, 17];
const HUMAN_SKINS = [0, 1, 2, 3, 5, 6, 7, 8, 9, 10];

export const CLOTHES_NAMES = [
  "Camiseta",
  "Moletom",
  "Jaqueta",
  "Polo",
  "Gola alta",
  "Camisa",
  "Rena Cósmica",
  "Neve Violeta",
  "Casaco Noel",
  "Biscoito Estelar",
  "Bosque Festivo",
  "Aurora Polar",
  "Bengala Doce",
  "Presente Estelar",
  "Noite de Natal",
  "Ceia da Olena",
  "Guardião das Renas",
  "Boneco de Neve",
  "Mestre Noel",
  "Duende do Bosque",
  "Quebra-nozes",
  "Árvore Encantada",
  "Adidas vermelha com alça",
  "Adidas vermelha",
  "Camiseta branca com alça",
  "Blusa branca com contorno",
];

export const HAIR_NAMES = [
  "Bagunçado",
  "Bob verde",
  "Dois coques",
  "Ondulado azul",
  "Curto loiro",
  "Sem cabelo",
  "Afro",
  "Crespo curto",
  "Longo ruivo",
  "Tranças",
  "Pixie",
  "Moicano",
  "Degradê cacheado",
  "Topete branco",
  "Coque alto",
  "Coque baixo",
  "Rabo alto",
  "Rabo baixo",
  "Afro arredondado",
  "Cachos longos",
  "Dreads",
  "Box braids",
  "Longo com franja",
  "Liso repartido",
  "Trança lateral",
  "Coques trançados",
  "Mullet grafite",
  "Wolf cut castanho",
  "Bob assimétrico",
  "Trança coroa",
  "Franja cortina",
  "Ondas retrô",
  "Puff cacheado",
  "Crespo assimétrico",
  "Ondulado médio repartido",
  "Liso escuro com franja",
  "Modcut",
  "Cachos vermelho-escuros com franja",
];

export const ACCESSORY_NAMES = [
  "Sem acessório",
  "Estrela",
  "Bigode e cavanhaque",
  "Óculos retangulares",
  "Bigode",
  "Óculos e bigode",
  "Argolas prateadas",
];

export type Expression = { name: string; brows: number; nose: number; mouth: number };
export const EXPRESSIONS: readonly Expression[] = (
  [
    ["Concentrada", 0, 0, 0],
    ["Sorridente", 3, 1, 1],
    ["Feliz", 3, 2, 2],
    ["Rindo", 4, 0, 3],
    ["Surpresa", 4, 1, 4],
    ["Tranquila", 2, 4, 5],
    ["Marota", 5, 3, 6],
    ["Sem graça", 1, 2, 7],
    ["Brincalhona", 3, 1, 8],
    ["Confiante", 0, 3, 9],
    ["Sorriso discreto", 3, 1, 10],
    ["Sorriso de canto", 5, 1, 11],
  ] as const
).map(([name, brows, nose, mouth]) => ({ name, brows, nose, mouth }));

const RETIRED_CLOTHES = [22, 25];
const RETIRED_HAIR = [11, 13, 14, 28, 29, 30, 31, 32, 33];
const RETIRED_ACCESSORIES = [6];
const range = (count: number) => Array.from({ length: count }, (_, index) => index);

export const CLOTHES_ORDER = [24, 25, 22, 23, 16, 17, 18, 19, 20, 21, ...range(16).slice(6)]
  .concat(range(6))
  .filter((id) => !RETIRED_CLOTHES.includes(id));
export const HAIR_ORDER = [36, 37, 34, 35, 26, 27, 28, 29, 30, 31, 32, 33, ...range(26)].filter(
  (id) => !RETIRED_HAIR.includes(id),
);
export const ACCESSORY_ORDER = range(ACCESSORY_NAMES.length).filter(
  (id) => !RETIRED_ACCESSORIES.includes(id),
);

export const NO_HAIR = 5;
const HIGH_PONYTAIL = 16;
const WIDE_HAIR_FROM = 26;

const LIMITS: Record<keyof Avatar, [count: number, retired: readonly number[]]> = {
  clothes: [CLOTHES_NAMES.length, RETIRED_CLOTHES],
  skin: [SKINS.length, []],
  hair: [HAIR_NAMES.length, RETIRED_HAIR],
  eyes: [16, []],
  brows: [6, []],
  nose: [5, []],
  mouth: [12, []],
  accessory: [ACCESSORY_NAMES.length, RETIRED_ACCESSORIES],
};
const KEYS = ["clothes", "skin", "hair", "eyes", "brows", "nose", "mouth", "accessory"] as const;

/** Índice fora do catálogo ou de peça retirada volta ao padrão do campo. */
export function normalizeAvatar(avatar: Avatar): Avatar {
  const result = { ...DEFAULT_AVATAR };
  for (const key of KEYS) {
    const [count, retired] = LIMITS[key];
    const value = avatar[key];
    if (Number.isInteger(value) && value >= 0 && value < count && !retired.includes(value))
      result[key] = value;
  }
  return result;
}

const FORMAT =
  /^av1\.r(\d{1,3})\.p(\d{1,3})\.c(\d{1,3})\.o(\d{1,3})\.s(\d{1,3})\.n(\d{1,3})\.b(\d{1,3})\.a(\d{1,3})$/;

export function encodeAvatar(avatar: Avatar): string {
  const v = normalizeAvatar(avatar);
  return `av1.r${v.clothes}.p${v.skin}.c${v.hair}.o${v.eyes}.s${v.brows}.n${v.nose}.b${v.mouth}.a${v.accessory}`;
}

/** Texto ausente, em outro formato ou com índice fora do catálogo devolve undefined. */
export function decodeAvatar(raw: unknown): Avatar | undefined {
  const match = typeof raw === "string" ? FORMAT.exec(raw) : null;
  if (!match) return undefined;
  const values = match.slice(1).map(Number);
  if (KEYS.some((key, index) => values[index]! >= LIMITS[key][0])) return undefined;
  return Object.fromEntries(KEYS.map((key, index) => [key, values[index]!])) as Avatar;
}

export function expressionIndex(avatar: Avatar): number {
  return EXPRESSIONS.findIndex(
    (e) => e.brows === avatar.brows && e.nose === avatar.nose && e.mouth === avatar.mouth,
  );
}

export function withExpression(avatar: Avatar, index: number): Avatar {
  const { brows, nose, mouth } = EXPRESSIONS[index]!;
  return { ...avatar, eyes: 0, brows, nose, mouth };
}

/** Mesmo gerador de kotlin.random.Random(seed), para o @ dar o mesmo avatar no app e no site. */
function kotlinRandom(seed: number) {
  let x = seed | 0;
  let y = seed >> 31;
  let z = 0;
  let w = 0;
  let v = ~seed;
  let addend = (seed << 10) ^ (y >>> 4);
  const next = () => {
    let t = x;
    t ^= t >>> 2;
    x = y;
    y = z;
    z = w;
    const last = v;
    w = last;
    t = t ^ (t << 1) ^ last ^ (last << 4);
    v = t;
    addend = (addend + 362437) | 0;
    return (t + addend) | 0;
  };
  for (let i = 0; i < 64; i += 1) next();
  return (bound: number) => {
    if ((bound & -bound) === bound) {
      const bits = 31 - Math.clz32(bound);
      return bits === 0 ? (next(), 0) : next() >>> (32 - bits);
    }
    let value: number;
    let bits: number;
    do {
      bits = next() >>> 1;
      value = bits % bound;
    } while (((bits - value + (bound - 1)) | 0) < 0);
    return value;
  };
}

function javaHash(text: string) {
  let hash = 0;
  for (let i = 0; i < text.length; i += 1) hash = (Math.imul(hash, 31) + text.charCodeAt(i)) | 0;
  return hash;
}

function draw(
  random: (bound: number) => number,
  clothes: readonly number[],
  hairs: readonly number[],
  accessories: readonly number[],
): Avatar {
  const expression = random(EXPRESSIONS.length);
  const pick = (list: readonly number[]) => list[random(list.length)]!;
  const outfit = pick(clothes);
  const skin = random(SKINS.length);
  const hair = pick(hairs);
  const accessory = pick(accessories);
  return withExpression({ ...DEFAULT_AVATAR, clothes: outfit, skin, hair, accessory }, expression);
}

export function randomAvatar(random: () => number = Math.random): Avatar {
  return draw((bound) => Math.floor(random() * bound), CLOTHES_ORDER, HAIR_ORDER, ACCESSORY_ORDER);
}

/** Avatar de outra pessoa, sorteado pelo @ (o personagem montado fica na conta dela, sem publicação). */
export function avatarForPerson(username: string): Avatar {
  const random = kotlinRandom(javaHash(username));
  const drawn = draw(random, range(6), range(26), range(2));
  return normalizeAvatar({ ...drawn, skin: HUMAN_SKINS[random(HUMAN_SKINS.length)]! });
}

/** Caixa da camada em frações do quadro de 296 por 296 da cabeça. */
export type LayerFrame = "whole" | "wide-front" | "wide-back";
export type AvatarLayer = { src: string; skin: boolean; frame: LayerFrame };

const layer = (asset: string, skin = false, frame: LayerFrame = "whole", format = "webp") => ({
  src: `/avatar/${asset}.${format}`,
  skin,
  frame,
});

export function headLayers(avatar: Avatar): AvatarLayer[] {
  const a = normalizeAvatar(avatar);
  const hasHair = a.hair !== NO_HAIR;
  const wide = hasHair && a.hair >= WIDE_HAIR_FROM;
  const front = layer(`cabelo-${a.hair}`, false, wide ? "wide-front" : "whole");
  const layers: AvatarLayer[] = [];
  if (hasHair) layers.push(layer(`cabelo-fundo-${a.hair}`, false, wide ? "wide-back" : "whole"));
  layers.push(layer("rosto-0", true), layer(`nariz-${a.nose}`, true));
  if (wide) layers.push(layer(`sobrancelhas-${a.brows}`));
  if (hasHair && (a.hair === HIGH_PONYTAIL || wide)) layers.push(front, layer("orelhas-0", true));
  layers.push(layer("olhos-0"));
  if (!wide) layers.push(layer(`sobrancelhas-${a.brows}`));
  layers.push(layer(`boca-${a.mouth}`, false, "whole", a.mouth >= 2 ? "png" : "webp"));
  if (hasHair && a.hair !== HIGH_PONYTAIL && !wide) layers.push(front);
  if (a.accessory !== 0) layers.push(layer(`acessorio-${a.accessory - 1}`));
  return layers;
}

/** Pescoço e roupa, desenhados antes da cabeça no busto. */
export function bustLayers(avatar: Avatar): AvatarLayer[] {
  const { clothes } = normalizeAvatar(avatar);
  return [layer(`pescoco-${clothes}`, true), layer(`roupa-${clothes}`)];
}

/** O texto "av1" recebido de um app, regravado na forma canônica; qualquer outra coisa vira nulo. */
export function publicAvatar(value: unknown): string | undefined {
  if (typeof value !== "string" || value.length > 64) return undefined;
  const avatar = decodeAvatar(value);
  return avatar ? encodeAvatar(avatar) : undefined;
}
