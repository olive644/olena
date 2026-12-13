import {
  ACCESSORY_NAMES,
  ACCESSORY_ORDER,
  CLOTHES_NAMES,
  CLOTHES_ORDER,
  EXPRESSIONS,
  expressionIndex,
  HAIR_NAMES,
  HAIR_ORDER,
  NO_HAIR,
  SKINS,
  SKIN_ORDER,
  withExpression,
  type Avatar,
} from "../domain/avatar";
import { uiText, useLanguage } from "../i18n/runtime";
import { AvatarArt } from "./avatar-art";
import "./avatar-editor.css";

export const AVATAR_CATEGORIES = [
  ["skin", "Tom de pele"],
  ["hair", "Cabelo"],
  ["expression", "Expressões"],
  ["clothes", "Roupas"],
  ["accessory", "Acessórios"],
] as const;
export type AvatarCategory = (typeof AVATAR_CATEGORIES)[number][0];
export type CustomizerCategory = AvatarCategory | "cover";

/** Abas só com ícone, como num editor de personagem de jogo. O nome vai no texto acessível. */
export function CategoryTabs({
  categories,
  selected,
  onSelect,
}: {
  categories: readonly (readonly [CustomizerCategory, string])[];
  selected: CustomizerCategory;
  onSelect(category: CustomizerCategory): void;
}) {
  useLanguage();
  return (
    <div className="avatar-tabs" role="group" aria-label={uiText("Categorias de personalização")}>
      {categories.map(([id, name]) => (
        <button
          key={id}
          type="button"
          aria-label={uiText(name)}
          title={uiText(name)}
          aria-pressed={selected === id}
          onClick={() => onSelect(id)}
        >
          <img src={`/avatar/category-${id}.svg`} alt="" width="32" height="32" />
        </button>
      ))}
    </div>
  );
}

export function AvatarOptions({
  avatar,
  category,
  onChange,
}: {
  avatar: Avatar;
  category: AvatarCategory;
  onChange(next: Avatar): void;
}) {
  useLanguage();
  const face = (value: Avatar) => <AvatarArt avatar={value} />;
  const image = (src: string) => <img src={src} alt="" width="64" height="64" loading="lazy" />;
  const options =
    category === "skin"
      ? SKIN_ORDER.map((skin) => ({
          name: SKINS[skin]![0],
          selected: avatar.skin === skin,
          next: { ...avatar, skin },
          art: <span className="avatar-swatch" style={{ background: SKINS[skin]![1] }} />,
        }))
      : category === "hair"
        ? HAIR_ORDER.map((hair) => ({
            name: HAIR_NAMES[hair]!,
            selected: avatar.hair === hair,
            next: { ...avatar, hair },
            art:
              hair === NO_HAIR ? (
                <span className="avatar-none">×</span>
              ) : (
                image(`/avatar/cabelo-completo-${hair}.webp`)
              ),
          }))
        : category === "clothes"
          ? CLOTHES_ORDER.map((clothes) => ({
              name: CLOTHES_NAMES[clothes]!,
              selected: avatar.clothes === clothes,
              next: { ...avatar, clothes },
              art: image(`/avatar/roupa-opcao-${clothes}.webp`),
            }))
          : category === "expression"
            ? EXPRESSIONS.map((expression, index) => ({
                name: expression.name,
                selected: expressionIndex(avatar) === index,
                next: withExpression(avatar, index),
                art: face({ ...withExpression(avatar, index), accessory: 0 }),
              }))
            : ACCESSORY_ORDER.map((accessory) => ({
                name: ACCESSORY_NAMES[accessory]!,
                selected: avatar.accessory === accessory,
                next: { ...avatar, accessory },
                art:
                  accessory === 0 ? (
                    <span className="avatar-none">×</span>
                  ) : accessory === 1 ? (
                    <img src="/avatar/accessory-star.svg" alt="" width="48" height="48" />
                  ) : (
                    face({ ...avatar, accessory })
                  ),
              }));
  return (
    <div className="avatar-options" role="group" aria-label={uiText("Opções do personagem")}>
      {options.map((option) => (
        <button
          key={option.name}
          type="button"
          aria-pressed={option.selected}
          onClick={() => onChange(option.next)}
        >
          <span className="avatar-options__art" aria-hidden="true">
            {option.art}
          </span>
          <span>{uiText(option.name)}</span>
        </button>
      ))}
    </div>
  );
}
