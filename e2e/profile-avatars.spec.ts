import { expect, test } from "@playwright/test";
import { setTestTheme } from "./theme-setup";

test("peças do avatar preservam transparência e a escolha nos dois temas", async ({
  page,
}, testInfo) => {
  await page.addInitScript(() => {
    localStorage.setItem("helena.onboarding.v1", JSON.stringify({ completed: true }));
  });
  await page.goto("/perfil");
  const avatar = page.getByRole("button", { name: "Abrir foto do perfil" });
  const portrait = avatar.locator(".avatar-art");
  const dialog = page.getByRole("dialog", { name: "Personalize seu perfil" });
  // Um cabelo diferente por tema, para a segunda rodada também mudar o avatar.
  const hairByTheme = { light: "Rabo alto", dark: "Dreads" } as const;
  for (const theme of ["light", "dark"] as const) {
    await setTestTheme(page, theme);
    await avatar.click();
    await expect(dialog).toBeVisible();
    await dialog.getByRole("button", { name: "Cabelo", exact: true }).click();
    const options = dialog.getByRole("group", { name: "Opções do personagem" }).getByRole("button");
    expect(await options.count()).toBeGreaterThanOrEqual(26);
    const hair = dialog.getByRole("button", { name: hairByTheme[theme], exact: true });
    await hair.scrollIntoViewIfNeeded();
    await hair.click();
    await expect(hair).toHaveAttribute("aria-pressed", "true");
    // Cada camada do avatar em montagem preserva a transparência dos cantos, no tamanho real da peça:
    // 296 por 296 para a cabeça e 296 por 382 para pescoço e roupa (nesta o rodapé pode ser opaco).
    const layers = await dialog
      .getByRole("img", { name: "Seu avatar" })
      .locator("image")
      .evaluateAll((nodes) =>
        Promise.all(
          nodes.map(async (node) => {
            const href = node.getAttribute("href")!;
            const image = new Image();
            image.src = href;
            await image.decode();
            const w = image.naturalWidth;
            const h = image.naturalHeight;
            const canvas = document.createElement("canvas");
            canvas.width = w;
            canvas.height = h;
            const context = canvas.getContext("2d")!;
            context.drawImage(image, 0, 0);
            const alpha = (x: number, y: number) => context.getImageData(x, y, 1, 1).data[3]!;
            return {
              href,
              width: w,
              height: h,
              top: [alpha(0, 0), alpha(w - 1, 0)],
              bottom: [alpha(0, h - 1), alpha(w - 1, h - 1)],
            };
          }),
        ),
      );
    expect(layers.length).toBeGreaterThan(3);
    for (const layer of layers) {
      expect(layer.href).toMatch(/^\/avatar\/.+\.webp$/);
      expect(layer.width).toBe(296);
      expect([296, 382]).toContain(layer.height);
      expect(layer.top).toEqual([0, 0]);
      if (layer.height === 296) expect(layer.bottom).toEqual([0, 0]);
    }
    await page.screenshot({ path: testInfo.outputPath(`avatares-${theme}.png`) });
    await dialog.getByRole("button", { name: "Usar personagem" }).click();
    await expect(dialog).toHaveCount(0);
    const chosen = await portrait.getAttribute("data-avatar");
    expect(chosen).toMatch(/^av1\./);
    await page.reload();
    await expect(portrait).toHaveAttribute("data-avatar", chosen!);
  }
});
