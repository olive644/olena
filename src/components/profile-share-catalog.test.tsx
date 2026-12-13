import { render, screen, fireEvent } from "@testing-library/react";
import { it, expect, vi } from "vitest";
import { ProfileShareCard } from "./profile-share-card";
import { renderProfileCard } from "../data/profile-card-png";
import type { SocialProfile } from "../domain/profile-social";

vi.mock("../data/profile-card-png", () => ({
  renderProfileCard: vi.fn(async () => new Blob(["png"], { type: "image/png" })),
}));
const mocks = vi.hoisted(() => ({ ready: false, retry: vi.fn() }));
vi.mock("../data/arcana-catalog", async () => {
  const original =
    await vi.importActual<typeof import("../data/arcana-catalog")>("../data/arcana-catalog");
  const cards = await import("../../public/arcana/catalog.json");
  return {
    ...original,
    useArcanaCatalog: () => ({
      cards: mocks.ready ? cards.default : [],
      error: !mocks.ready,
      retry: mocks.retry,
    }),
  };
});

const person: SocialProfile = {
  username: "teste",
  name: "Perfil de teste",
  photoUrl: "/profile-avatars/helena.webp",
  followers: 0,
  following: 0,
  followsYou: false,
  followed: false,
  shared: true,
  cover: "mathematics",
  cards: ["major-17"],
  cardFavorites: ["major-17"],
};

it("bloqueia o PNG até o catálogo disponibilizar frentes e oferece recuperação do erro", async () => {
  const { rerender } = render(<ProfileShareCard person={person} />);
  const save = () => screen.getByRole("button", { name: "Salvar cartão" });
  expect(save().hasAttribute("disabled")).toBe(true);
  expect(renderProfileCard).not.toHaveBeenCalled();
  fireEvent.click(screen.getByRole("button", { name: "Tentar novamente" }));
  expect(mocks.retry).toHaveBeenCalled();
  mocks.ready = true;
  rerender(<ProfileShareCard person={person} />);
  await screen.findByRole("img", { name: "Cartão de Perfil de teste" });
  expect(save().hasAttribute("disabled")).toBe(false);
  expect(renderProfileCard).toHaveBeenCalledWith(
    expect.objectContaining({ cover: "mathematics", name: "Perfil de teste" }),
  );
});
