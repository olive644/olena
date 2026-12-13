import { afterEach, expect, it, vi } from "vitest";
import { cleanup, fireEvent, render, screen } from "@testing-library/react";
import { ProfileOverview, ProfileShowcase } from "./profile-showcase";
import { createInitialWorkspace } from "../domain/workspace";
import { profileCompletion, type ProfileCompletion } from "../domain/profile-completion";
const recommendation = vi.hoisted(() => ({
  completion: undefined as ProfileCompletion | undefined,
}));
vi.mock("../hooks/use-profile-completion", () => ({
  useProfileCompletion: () => ({
    status: recommendation.completion ? "confirmed" : "pending",
    completion: recommendation.completion,
  }),
}));
const serverHandle = vi.hoisted(() => ({ username: "oli", creks: false }));
const feed = vi.hoisted(() => ({
  value: { self: { followers: 0, following: 0 } } as
    { self: { followers: number; following: number } } | undefined,
}));
vi.mock("../hooks/use-social-feed", () => ({
  useSocialFeed: () => feed.value,
}));
vi.mock("../hooks/use-profile-handle", () => ({
  useProfileHandle: (guest: boolean) => ({
    handle: guest ? { username: "", creks: false } : serverHandle,
    refresh: vi.fn(),
  }),
}));

// O diretório social é carregado sob demanda e fala com a API: aqui só interessa como é aberto.
vi.mock("./profile-social", () => ({
  SocialDirectory: (props: { initialSharing?: boolean; initialList?: string; onClose(): void }) => (
    <div
      data-testid="directory"
      data-sharing={String(!!props.initialSharing)}
      data-list={props.initialList ?? ""}
    >
      <button onClick={props.onClose}>Fechar diretório</button>
    </div>
  ),
}));

afterEach(() => {
  feed.value = { self: { followers: 0, following: 0 } };
  serverHandle.username = "oli";
  serverHandle.creks = false;
  recommendation.completion = undefined;
  cleanup();
  localStorage.clear();
  vi.restoreAllMocks();
});
it.each([390, 1440])("monta somente uma jornada na largura %i", (width) => {
  recommendation.completion = profileCompletion({}, "oli");
  vi.stubGlobal("innerWidth", width);
  const { container } = render(
    <ProfileShowcase nameFallback="Aluno" settingsOpen={false}>
      {null}
    </ProfileShowcase>,
  );
  expect(screen.getAllByRole("region", { name: "Complete seu perfil", hidden: true })).toHaveLength(
    1,
  );
  expect(container.querySelector(".profile-journey-slot--below") !== null).toBe(true);
  // O computador usa a mesma coluna do celular, sem a jornada ao lado.
  expect(container.querySelector(".profile-journey-slot--side")).toBeNull();
});
it("não reserva espaço para jornada carregando, completa ou sem recomendação", () => {
  const { rerender, container } = render(
    <ProfileShowcase nameFallback="Aluno" settingsOpen={false}>
      {null}
    </ProfileShowcase>,
  );
  expect(screen.queryByRole("region", { name: "Complete seu perfil" })).toBeNull();
  recommendation.completion = profileCompletion(
    { name: "Oli", photoUrl: "/profile-avatars/helena.webp", cover: "ocean" },
    "oli",
  );
  rerender(
    <ProfileShowcase nameFallback="Aluno" settingsOpen={false}>
      {null}
    </ProfileShowcase>,
  );
  expect(container.querySelector('[class^="profile-journey-slot"]')).toBeNull();
  expect(screen.queryByText("Revisar meu perfil")).toBeNull();
});
it("usa as pendências da API, permite dispensar e não mantém espaço vazio", () => {
  recommendation.completion = profileCompletion({ name: "Oli", cover: "ocean" }, "oli");
  const { container } = render(
    <ProfileShowcase nameFallback="Aluno" settingsOpen={false}>
      {null}
    </ProfileShowcase>,
  );
  expect(screen.getByRole("button", { name: "Escolher personagem" })).toBeTruthy();
  expect(screen.queryByRole("button", { name: "Escolher meu nome" })).toBeNull();
  fireEvent.click(screen.getByRole("button", { name: "Dispensar recomendação de perfil" }));
  expect(container.querySelector('[class^="profile-journey-slot"]')).toBeNull();
});
it("mostra CREKS apenas da identidade do servidor, não de campos locais", () => {
  localStorage.setItem(
    "helena.profile.v1",
    JSON.stringify({ name: "Oli", username: "forjado", creks: true }),
  );
  serverHandle.username = "oliver644";
  serverHandle.creks = true;
  const { rerender } = render(
    <ProfileShowcase nameFallback="Aluno" settingsOpen={false}>
      {null}
    </ProfileShowcase>,
  );
  expect(screen.getAllByText("@oliver644")).toHaveLength(2);
  expect(screen.queryByText("@forjado")).toBeNull();
  expect(screen.getAllByLabelText("Selo CREKS")[0]?.className).toContain("profile-creks");
  serverHandle.creks = false;
  rerender(
    <ProfileShowcase nameFallback="Aluno" settingsOpen={false}>
      {null}
    </ProfileShowcase>,
  );
  expect(screen.queryByLabelText("Selo CREKS")).toBeNull();
});

it("mostra identidade real com capa compartilhada e uma só foto", () => {
  localStorage.setItem(
    "helena.profile.v1",
    JSON.stringify({ name: "Andreyna", photoUrl: "/profile-avatars/andreyna.webp" }),
  );
  const { container } = render(
    <ProfileShowcase nameFallback="Aluno" settingsOpen={false}>
      <button>Configurações</button>
    </ProfileShowcase>,
  );
  expect(screen.getByRole("heading", { name: "Andreyna" })).toBeTruthy();
  expect(screen.getByRole("img", { name: "Sua foto de perfil" }).getAttribute("data-framing")).toBe(
    "bust",
  );
  expect(container.querySelectorAll(".profile-cover__avatar")).toHaveLength(1);
  expect(container.querySelector(".profile-cover__art img")?.getAttribute("data-cover")).toBe(
    "helena",
  );
});

it("mantém dados opcionais, redes e os contadores sociais solicitados", () => {
  localStorage.setItem(
    "helena.profile.v1",
    JSON.stringify({
      name: "Oli",
      username: "oli",
      pronouns: "Ele/dele",
      bio: "Uma descoberta",
      socialLinks: ["https://github.com/oli", "javascript:alert(1)"],
    }),
  );
  const { container } = render(
    <ProfileShowcase nameFallback="Aluno" settingsOpen={false}>
      <button>Configurações</button>
    </ProfileShowcase>,
  );
  expect(container.querySelector(".profile-cover__user")?.textContent).toBe("@oli");
  expect(container.querySelector(".profile-cover__tags")?.textContent).toBe("Ele/dele");
  expect(container.querySelector(".profile-cover__bio")).toBeNull();
  const link = screen.getByRole("link", { name: "GitHub" });
  expect(link.textContent).toBe("");
  expect(link.getAttribute("rel")).toBe("noopener noreferrer");
  expect(screen.getAllByRole("link")).toHaveLength(1);
  expect(screen.getByLabelText("Conexões do perfil").textContent).toContain(
    "Praticando0 Seguidores0 Seguindo",
  );
  expect(container.querySelector(".profile-about")).toBeNull();
});

it("conserva nome Guest e mantém ações quando configurações abrem", () => {
  localStorage.setItem("helena.profile.v1", JSON.stringify({ name: "Nome anterior" }));
  const { rerender } = render(
    <ProfileShowcase nameFallback="Guest" guest settingsOpen={false}>
      <button>Configurações</button>
    </ProfileShowcase>,
  );
  expect(screen.getByRole("heading", { name: "Guest" })).toBeTruthy();
  expect(screen.queryByText("Nome anterior")).toBeNull();
  rerender(
    <ProfileShowcase nameFallback="Guest" guest settingsOpen>
      <button>Fechar configurações</button>
    </ProfileShowcase>,
  );
  expect(screen.queryByRole("region", { name: "Seu perfil" })).toBeNull();
  expect(screen.getByRole("button", { name: "Fechar configurações" })).toBeTruthy();
});

it("substitui progresso por conquistas sem alterar as sessões reais do workspace", async () => {
  const workspace = createInitialWorkspace();
  workspace.focusSessions = Array.from({ length: 7 }, (_, index) => ({
    id: String(index),
    subjectId: workspace.subjects[0]!.id,
    durationMinutes: index + 20,
    completedAt: `2026-10-${10 + index}T12:00:00Z`,
  }));
  const before = JSON.stringify(workspace);
  const { container } = render(<ProfileOverview workspace={workspace} />);
  const items = container.querySelectorAll(".profile-activity li");
  expect(items).toHaveLength(0);
  expect(screen.queryByText("Sua trajetória")).toBeNull();
  expect(await screen.findByRole("region", { name: "Conquistas" })).toBeTruthy();
  expect(screen.queryByRole("heading", { name: "Meu progresso" })).toBeNull();
  expect(JSON.stringify(workspace)).toBe(before);
});

it("não inventa atividade quando não há sessões", () => {
  const workspace = createInitialWorkspace();
  workspace.focusSessions = [];
  render(<ProfileOverview workspace={workspace} />);
  expect(screen.queryByText(/questionários concluídos vão aparecer aqui/)).toBeNull();
  expect(screen.queryByRole("list")).toBeNull();
  expect(screen.queryByRole("link", { name: "Ir para o foco" })).toBeNull();
});

it("preserva foco, Ilhas e questionários sem exibir a trajetória", () => {
  const workspace = createInitialWorkspace();
  const subjectId = workspace.subjects[0]!.id;
  workspace.focusSessions = Array.from({ length: 5 }, (_, index) => ({
    id: String(index),
    subjectId,
    durationMinutes: 25,
    completedAt: `2026-10-${10 + index}T12:00:00Z`,
  }));
  workspace.practiceActivities = [
    {
      id: "0",
      islandId: "math",
      islandName: "Matemática",
      completedAt: "2026-10-16T12:00:00Z",
      answers: 10,
      correct: 8,
    },
  ];
  workspace.quizAttempts = [
    {
      id: "0",
      subjectId: "removed",
      completedAt: "2026-10-16T14:00:00+03:00",
      correct: 0,
      total: 4,
    },
  ];
  const before = JSON.stringify(workspace);
  const { container } = render(<ProfileOverview workspace={workspace} />);
  const items = container.querySelectorAll(".profile-activity li");
  expect(items).toHaveLength(0);
  expect(JSON.stringify(workspace)).toBe(before);
});

it("mostra questionário sem foco e aceita workspace antigo sem práticas", () => {
  const workspace = createInitialWorkspace();
  workspace.focusSessions = [];
  delete workspace.practiceActivities;
  workspace.quizAttempts = [
    {
      id: "valid",
      subjectId: "removed",
      completedAt: "2026-10-16T12:00:00Z",
      correct: 2,
      total: 3,
    },
  ];
  const { container } = render(<ProfileOverview workspace={workspace} />);
  expect(container.querySelectorAll(".profile-activity li")).toHaveLength(0);
  expect(screen.queryByText("Questionário: 2 de 3 respostas certas")).toBeNull();
});

it("preenche o editor com o mesmo nome da conta exibido na capa", () => {
  render(
    <ProfileShowcase nameFallback="Nome da conta" settingsOpen={false}>
      {null}
    </ProfileShowcase>,
  );
  fireEvent.click(screen.getByRole("button", { name: "Editar perfil" }));
  expect(screen.getByLabelText("Nome")).toHaveProperty("value", "Nome da conta");
});

it("barra compacta contém só identidade, com tag no nome e pronomes junto ao @", () => {
  localStorage.setItem(
    "helena.profile.v1",
    JSON.stringify({ name: "Oli", pronouns: "Ele/dele", bio: "Bio fora da barra" }),
  );
  serverHandle.creks = true;
  const { container } = render(
    <ProfileShowcase nameFallback="Conta" settingsOpen={false}>
      {null}
    </ProfileShowcase>,
  );
  const compact = container.querySelector(".profile-compact-identity")!;
  expect(compact.children[0]?.textContent).toBe("Oli");
  expect(compact.querySelector(".profile-labels")?.textContent).toBe("CREKS");
  expect(compact.children[1]?.textContent).toBe("@oliEle/dele");
  expect(compact.querySelector("button, nav")).toBeNull();
  expect(compact.querySelector(".avatar-art")?.getAttribute("data-framing")).toBe("head");
  expect(compact.textContent).not.toContain("Bio fora da barra");
});

it("concede os rótulos extras só à identidade oliver644 confirmada pelo servidor", () => {
  localStorage.setItem("helena.profile.v1", JSON.stringify({ username: "oliver644", creks: true }));
  const { rerender } = render(
    <ProfileShowcase nameFallback="Conta" settingsOpen={false}>
      {null}
    </ProfileShowcase>,
  );
  expect(screen.queryByLabelText("Selo DEV")).toBeNull();
  serverHandle.username = "oliver644";
  serverHandle.creks = true;
  rerender(
    <ProfileShowcase nameFallback="Conta" settingsOpen={false}>
      {null}
    </ProfileShowcase>,
  );
  for (const label of ["CREKS", "DEV", "BETA TESTER", "GALAXIA"])
    expect(screen.getAllByLabelText(`Selo ${label}`)).toHaveLength(2);
});

it("concede GALAXIA e BETA TESTER somente ao @dreyxnn confirmado", () => {
  localStorage.setItem("helena.profile.v1", JSON.stringify({ username: "dreyxnn" }));
  const profile = (
    <ProfileShowcase nameFallback="Conta" settingsOpen={false}>
      {null}
    </ProfileShowcase>
  );
  const { rerender } = render(profile);
  expect(screen.queryByLabelText("Selo GALAXIA")).toBeNull();
  expect(screen.queryByLabelText("Selo BETA TESTER")).toBeNull();
  serverHandle.username = "dreyxn";
  rerender(<div>{profile}</div>);
  expect(screen.queryByLabelText("Selo GALAXIA")).toBeNull();
  serverHandle.username = "dreyxnn";
  rerender(profile);
  expect(screen.getAllByLabelText("Selo GALAXIA")).toHaveLength(2);
  expect(screen.getAllByLabelText("Selo BETA TESTER")).toHaveLength(2);
  expect(screen.queryByLabelText("Selo CREKS")).toBeNull();
  expect(screen.queryByLabelText("Selo DEV")).toBeNull();
});

it("concede CREKS ao @miauyw apenas após confirmar o @, não pelo cache local", () => {
  localStorage.setItem("helena.profile.v1", JSON.stringify({ username: "miauyw" }));
  const { rerender } = render(
    <ProfileShowcase nameFallback="Conta" settingsOpen={false}>
      {null}
    </ProfileShowcase>,
  );
  expect(screen.queryByLabelText("Selo CREKS")).toBeNull();
  serverHandle.username = "miauyw";
  rerender(
    <ProfileShowcase nameFallback="Conta" settingsOpen={false}>
      {null}
    </ProfileShowcase>,
  );
  expect(screen.getAllByLabelText("Selo CREKS")).toHaveLength(2);
  expect(screen.queryByLabelText("Selo BETA TESTER")).toBeNull();
});

it.each(["eito", "pranksterbrain"])(
  "concede CREKS e BETA TESTER ao @%s confirmado, sem herdar DEV ou GALAXIA",
  (username) => {
    localStorage.setItem("helena.profile.v1", JSON.stringify({ username }));
    const { rerender } = render(
      <ProfileShowcase nameFallback="Conta" settingsOpen={false}>
        {null}
      </ProfileShowcase>,
    );
    expect(screen.queryByLabelText("Selo CREKS")).toBeNull();
    serverHandle.username = username;
    rerender(
      <ProfileShowcase nameFallback="Conta" settingsOpen={false}>
        {null}
      </ProfileShowcase>,
    );
    expect(screen.getAllByLabelText("Selo CREKS")).toHaveLength(2);
    expect(screen.getAllByLabelText("Selo BETA TESTER")).toHaveLength(2);
    expect(screen.queryByLabelText("Selo DEV")).toBeNull();
    expect(screen.queryByLabelText("Selo GALAXIA")).toBeNull();
  },
);
it("seguidores e seguindo abrem a lista, não o card, depois de abrir e fechar o QR", async () => {
  render(
    <ProfileShowcase nameFallback="Aluno" settingsOpen={false}>
      {null}
    </ProfileShowcase>,
  );
  fireEvent.click(screen.getByRole("button", { name: "Compartilhar perfil por QR code" }));
  const card = await screen.findByTestId("directory");
  expect(card.getAttribute("data-sharing")).toBe("true");
  fireEvent.click(screen.getByRole("button", { name: "Fechar diretório" }));
  fireEvent.click(screen.getByRole("button", { name: /Seguidores/ }));
  const followers = await screen.findByTestId("directory");
  expect(followers.getAttribute("data-list")).toBe("followers");
  expect(followers.getAttribute("data-sharing")).toBe("false");
  fireEvent.click(screen.getByRole("button", { name: "Fechar diretório" }));
  fireEvent.click(screen.getByRole("button", { name: /Seguindo/ }));
  const following = await screen.findByTestId("directory");
  expect(following.getAttribute("data-list")).toBe("following");
  expect(following.getAttribute("data-sharing")).toBe("false");
});

it("abre com os contadores da última visita enquanto o servidor não responde", () => {
  localStorage.setItem("helena.account.v1", "dona");
  localStorage.setItem(
    "helena.profileSnapshot.v1",
    JSON.stringify({ uid: "dona", followers: 12, following: 7 }),
  );
  feed.value = undefined;
  render(
    <ProfileShowcase nameFallback="Aluno" settingsOpen={false}>
      {null}
    </ProfileShowcase>,
  );
  expect(screen.getByRole("button", { name: /12\s*Seguidores/ })).toBeTruthy();
  expect(screen.getByRole("button", { name: /7\s*Seguindo/ })).toBeTruthy();
});
it("não usa contadores guardados de outra conta nem inventa números sem foto", () => {
  localStorage.setItem("helena.account.v1", "outra");
  localStorage.setItem(
    "helena.profileSnapshot.v1",
    JSON.stringify({ uid: "dona", followers: 12, following: 7 }),
  );
  feed.value = undefined;
  render(
    <ProfileShowcase nameFallback="Aluno" settingsOpen={false}>
      {null}
    </ProfileShowcase>,
  );
  expect(screen.queryByRole("button", { name: /12\s*Seguidores/ })).toBeNull();
  expect(screen.queryByRole("button", { name: /7\s*Seguindo/ })).toBeNull();
});
