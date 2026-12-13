import { expect, it, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import { ProfileAvatarDialog } from "./profile-avatar-dialog";
import { readStoredProfile } from "../hooks/use-stored-profile";
import { ENGLISH_PROGRESS_KEY } from "../domain/english-progress-ledger";

const save = () => fireEvent.click(screen.getByRole("button", { name: "Usar personagem" }));

it("oferece headers de Natal livres e mantém bloqueado o de Matemática sem progresso", () => {
  localStorage.setItem("helena.profile.v1", JSON.stringify({ name: "Oli" }));
  render(<ProfileAvatarDialog onClose={vi.fn()} initialCategory="cover" />);
  for (const name of ["Noite de Natal", "Presentes de Natal", "Luzes de Natal"])
    expect(screen.getByRole("button", { name }).getAttribute("aria-disabled")).toBe("false");
  const locked = screen.getByRole("button", { name: /Acerte 100 contas/ });
  expect(locked.getAttribute("aria-disabled")).toBe("true");
  fireEvent.click(locked);
  expect(screen.queryByRole("button", { name: "Molduras" })).toBeNull();
  fireEvent.click(screen.getByRole("button", { name: "Noite de Natal" }));
  save();
  expect(readStoredProfile().cover).toBe("natal_noite");
});

it("salva só o que mudou, preservando edições concorrentes", () => {
  localStorage.setItem("helena.profile.v1", JSON.stringify({ name: "Oli" }));
  render(<ProfileAvatarDialog onClose={vi.fn()} initialCategory="cover" />);
  fireEvent.click(screen.getByRole("button", { name: "Trans" }));
  localStorage.setItem(
    "helena.profile.v1",
    JSON.stringify({ name: "Nome atualizado", bio: "Nova bio" }),
  );
  save();
  expect(readStoredProfile()).toMatchObject({
    name: "Nome atualizado",
    bio: "Nova bio",
    cover: "trans",
  });
  expect(readStoredProfile().avatar).toBeUndefined();
});

it("confere de novo o progresso de Inglês na hora de salvar", () => {
  const solved = Array.from({ length: 100 }, (_, index) => index);
  localStorage.setItem(
    ENGLISH_PROGRESS_KEY,
    JSON.stringify({ english: Array.from({ length: 8 }, () => ({ solved, confirmed: true })) }),
  );
  localStorage.setItem("helena.profile.v1", JSON.stringify({ name: "Oli" }));
  render(<ProfileAvatarDialog onClose={vi.fn()} initialCategory="cover" />);
  const cover = screen.getByRole("button", { name: /^Horizonte das palavras$/ });
  expect(cover.getAttribute("aria-disabled")).toBe("false");
  fireEvent.click(cover);
  localStorage.removeItem(ENGLISH_PROGRESS_KEY);
  save();
  expect(readStoredProfile().cover).toBe("helena");
});
