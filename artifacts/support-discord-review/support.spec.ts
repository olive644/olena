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
    await expect(page.getByRole("checkbox")).toHaveCount(0);
    await expect(send).toBeEnabled();
    await send.click();
    await expect(page.getByText("ENEM 2022, segundo dia.", { exact: true })).toHaveCount(1);
    await expect(page.getByLabel("Sua mensagem", { exact: true })).toHaveValue("");
    await page.getByRole("button", { name: "Fechar atendimento" }).click();
    await expect(page.getByRole("button", { name: "Reabrir atendimento" })).toBeVisible();
    await expect(page.getByLabel("Sua mensagem", { exact: true })).toHaveCount(0);
    await page.getByRole("button", { name: "Reabrir atendimento" }).click();
    await expect(page.getByLabel("Sua mensagem", { exact: true })).toBeVisible();
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth)).toBe(
      true,
    );
  });
