import { test, expect } from "@playwright/test";
for (const dark of [false, true])
  test(`conversa e consentimento ${dark ? "escuro" : "claro"}`, async ({ page }) => {
    await page.goto(`/artifacts/support-discord-review/${dark ? "?dark" : ""}`);
    await expect(page.getByText("Não estou conseguindo abrir minha prova.")).toBeVisible();
    await expect(
      page.getByText("Olá! Pode me dizer qual prova você está tentando abrir?"),
    ).toBeVisible();
    await page.getByLabel("Sua mensagem", { exact: true }).fill("ENEM 2022, segundo dia.");
    const send = page.getByRole("button", { name: "Enviar mensagem" });
    await expect(send).toBeDisabled();
    await page.getByRole("checkbox").check();
    await expect(send).toBeEnabled();
    await send.click();
    await expect(page.getByText("ENEM 2022, segundo dia.", { exact: true })).toHaveCount(1);
    await expect(page.getByLabel("Sua mensagem", { exact: true })).toHaveValue("");
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth)).toBe(
      true,
    );
  });
