import { expect, test } from "@playwright/test";
import { createInitialWorkspace } from "../src/domain/workspace";
for (const theme of ["light", "dark"]) {
  test(`personagens exclusivos, capa fixa e streaks reais: ${theme}`, async ({ page }, info) => {
    const workspace = createInitialWorkspace();
    workspace.focusSessions = ["timer", "pomodoro"].map((mode, index) => ({
      id: String(index),
      subjectId: workspace.subjects[0]!.id,
      durationMinutes: 25,
      mode: mode as "timer" | "pomodoro",
      completedAt: new Date().toISOString(),
    }));
    workspace.practiceActivities = [
      {
        id: "math",
        islandId: "mathematics:fundamental",
        islandName: "Matemática",
        completedAt: new Date().toISOString(),
        answers: 4,
        correct: 2,
      },
    ];
    await page.addInitScript(
      ({ theme, workspace }) => {
        localStorage.setItem("helena.onboarding.v1", JSON.stringify({ completed: true }));
        localStorage.setItem("helena.guest.v1", "1");
        localStorage.setItem("helenastudy.theme", theme);
        localStorage.setItem("helenastudy.workspace.v1", JSON.stringify(workspace));
        if (!localStorage.getItem("helena.profile.v1"))
          localStorage.setItem(
            "helena.profile.v1",
            JSON.stringify({
              name: "Guest",
              username: "oli",
              bio: "Uma descoberta de cada vez.",
              photoUrl: "/profile-avatars/oliver.webp",
            }),
          );
      },
      { theme, workspace },
    );
    await page.goto("/perfil");
    await expect(page.locator("main")).toHaveCSS("opacity", "1");
    await expect(page.locator('input[type="file"]')).toHaveCount(0);
    await expect(page.getByRole("button", { name: "Editar capa" })).toBeVisible();
    const connections = page.getByLabel("Sequências de estudo");
    const streakGroup = connections.locator(".profile-streak-group");
    await expect(streakGroup).not.toHaveAttribute("open", "");
    await streakGroup.locator("summary").click();
    for (const name of ["Pomodoro", "Cronômetro", "Ilhas"])
      await expect(
        streakGroup.locator(".profile-streak-group-row").filter({ hasText: name }),
      ).toContainText("1 dia seguido");
    await expect(
      streakGroup.locator(".profile-streak-group-list .agenda-week-flower.is-active"),
    ).toBeVisible();
    await expect(
      streakGroup.locator('.profile-streak-group-list img[src="/math-islands/flame.svg"]'),
    ).toBeVisible();
    await streakGroup.locator("summary").click();
    const name = await page.locator(".profile-cover__lettering").boundingBox();
    const edit = await page
      .getByRole("button", { name: "Editar perfil", exact: true })
      .boundingBox();
    expect(name).not.toBeNull();
    expect(edit).not.toBeNull();
    // No cabeçalho novo o botão de editar fica nos detalhes, não acima do nome em letras de papel.
    expect(edit!.y).toBeGreaterThanOrEqual(name!.y);
    const avatar = page.getByRole("button", { name: "Abrir foto do perfil" });
    const portrait = avatar.locator(".avatar-art");
    const before = await portrait.getAttribute("data-avatar");
    expect(before).toMatch(/^av1\./);
    await avatar.click();
    const dialog = page.getByRole("dialog", { name: "Personalize seu perfil", exact: true });
    await expect(dialog.locator('input[type="file"]')).toHaveCount(0);
    await expect(dialog.getByRole("img", { name: "Seu avatar" })).toBeVisible();
    const hair = dialog.getByRole("button", { name: "Rabo alto", exact: true });
    await dialog.getByRole("button", { name: "Cabelo", exact: true }).click();
    await hair.click();
    await expect(hair).toHaveAttribute("aria-pressed", "true");
    await dialog.screenshot({
      path: info.outputPath(`avatares-${theme}.png`),
      animations: "disabled",
    });
    // Cancelar descarta a escolha e devolve o foco à foto.
    await dialog.getByRole("button", { name: "Cancelar", exact: true }).click();
    await expect(avatar).toBeFocused();
    await expect(portrait).toHaveAttribute("data-avatar", before!);
    // Usar personagem grava e a escolha sobrevive ao recarregar.
    await avatar.click();
    await dialog.getByRole("button", { name: "Cabelo", exact: true }).click();
    await hair.click();
    await dialog.getByRole("button", { name: "Usar personagem", exact: true }).click();
    const chosen = await portrait.getAttribute("data-avatar");
    expect(chosen).toMatch(/^av1\./);
    expect(chosen).not.toBe(before);
    await page.reload();
    await expect(page.locator("main")).toHaveCSS("opacity", "1");
    await expect(portrait).toHaveAttribute("data-avatar", chosen!);
    await page.screenshot({ path: info.outputPath(`perfil-${theme}.png`), animations: "disabled" });
    await page.evaluate(() => window.scrollTo(0, document.documentElement.scrollHeight));
    await expect(page.locator(".profile-chrome")).toHaveAttribute("data-compact", "true");
    const mobile = (page.viewportSize()?.width ?? 1280) <= 600;
    if (mobile) await expect(page.locator(".profile-toolbar")).toHaveCSS("position", "sticky");
    await page.screenshot({ path: info.outputPath(`barra-${theme}.png`), animations: "disabled" });
    await avatar.click();
    await page.keyboard.press("Escape");
    await expect(dialog).toHaveCount(0);
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth)).toBe(
      true,
    );
  });
}
