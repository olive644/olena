import { expect, test } from "@playwright/test";

for (const theme of ["light", "dark"]) {
  test(`header de Inglês com requisito de progresso: ${theme}`, async ({ page }, info) => {
    if (info.project.name === "mobile") await page.setViewportSize({ width: 320, height: 568 });
    await page.addInitScript((theme) => {
      localStorage.setItem("helena.onboarding.v1", '{"completed":true}');
      localStorage.setItem("helena.guest.v1", "1");
      localStorage.setItem("helenastudy.theme", theme);
      localStorage.setItem("olena:accessibility:v1", '{"reduceMotion":true}');
      if (sessionStorage.getItem("english-cosmetics-seeded")) return;
      sessionStorage.setItem("english-cosmetics-seeded", "1");
      localStorage.removeItem("helena.englishProgress.v1");
      localStorage.setItem("helena.profile.v1", '{"name":"Perfil de teste"}');
    }, theme);
    await page.goto("/perfil");
    const avatar = page.getByRole("button", { name: "Abrir foto do perfil", exact: true });
    await avatar.click();
    const dialog = page.getByRole("dialog", { name: "Personalize seu perfil", exact: true });
    // Sem progresso em Inglês, o header de Inglês continua travado.
    await dialog.getByRole("button", { name: "Headers", exact: true }).click();
    await expect(dialog.getByRole("button", { name: /^Horizonte das palavras/ })).toBeDisabled();
    await dialog.getByRole("button", { name: "Cancelar", exact: true }).click();
    await page.evaluate(() => {
      const solved = Array.from({ length: 100 }, (_, index) => index);
      localStorage.setItem(
        "helena.englishProgress.v1",
        JSON.stringify({
          english: Array.from({ length: 8 }, () => ({ solved, confirmed: true })),
        }),
      );
    });
    await page.reload();
    await avatar.click();
    await dialog.getByRole("button", { name: "Headers", exact: true }).click();
    const option = dialog.getByRole("button", { name: /^Horizonte das palavras/ });
    await expect(option).toBeEnabled();
    await option.click();
    await dialog.getByRole("button", { name: "Usar personagem", exact: true }).click();
    const cover = page.locator(".profile-cover");
    await expect(cover.locator(".profile-cover__art img")).toHaveAttribute(
      "src",
      "/profile-covers/english.svg",
    );
    await page.screenshot({
      path: info.outputPath(`english-cosmetics-${theme}.png`),
      fullPage: true,
    });
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth)).toBe(
      true,
    );
    await page.reload();
    await expect(cover.locator(".profile-cover__art img")).toHaveAttribute(
      "src",
      "/profile-covers/english.svg",
    );
  });
}
