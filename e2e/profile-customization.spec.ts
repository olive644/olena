import { test, expect } from "@playwright/test";
import { upgradeMasteryProgress, validMasteryProgress } from "../src/domain/math-mastery-progress";
for (const theme of ["light", "dark"])
  test(
    "personalização de headers, bandeiras e recompensa matemática: " + theme,
    async ({ page }, info) => {
      const progress = {
        ...upgradeMasteryProgress(),
        level: 5,
        mastery: 5,
        mastered: 63,
        solved: Array(6).fill(1048575),
        seen: Array(6).fill(1048575),
        correct: 120,
        confirmed: 63,
      };
      expect(validMasteryProgress(progress)).toBe(true);
      await page.addInitScript(
        ({ theme, progress }) => {
          localStorage.setItem("helena.onboarding.v1", JSON.stringify({ completed: true }));
          localStorage.setItem("helena.guest.v1", "1");
          if (sessionStorage.getItem("customization-seeded")) return;
          sessionStorage.setItem("customization-seeded", "1");
          localStorage.setItem("helenastudy.theme", theme);
          localStorage.setItem(
            "helena.profile.v1",
            JSON.stringify({ name: "Perfil de teste", photoUrl: "/profile-avatars/oliver.webp" }),
          );
          localStorage.setItem("helena.mathGame.v5", JSON.stringify({ foundations: progress }));
        },
        { theme, progress },
      );
      await page.emulateMedia({ reducedMotion: "reduce" });
      await page.goto("/perfil");
      await page.getByRole("button", { name: "Editar capa", exact: true }).click();
      const dialog = page.getByRole("dialog", { name: "Personalize seu perfil" });
      await expect(dialog).toBeVisible();
      await expect(dialog.getByRole("button", { name: "Headers", exact: true })).toHaveAttribute(
        "aria-pressed",
        "true",
      );
      await dialog.getByRole("button", { name: "Bissexual", exact: true }).click();
      await expect(dialog.getByRole("button", { name: "Bissexual", exact: true })).toHaveAttribute(
        "aria-pressed",
        "true",
      );
      // A recompensa de Matemática liberada pelo progresso; a de Inglês continua travada.
      await expect(dialog.getByRole("button", { name: /^Horizonte dos números/ })).toBeEnabled();
      await expect(dialog.getByRole("button", { name: /^Horizonte das palavras/ })).toBeDisabled();
      await dialog.evaluate((node) => {
        node.scrollTop = 0;
      });
      await dialog.screenshot({ path: info.outputPath("headers-" + theme + ".png") });
      for (const id of [
        "pride",
        "lesbian",
        "gay",
        "bi",
        "trans",
        "pan",
        "nonbinary",
        "ace",
        "aro",
        "agender",
        "genderfluid",
        "intersex",
        "mathematics",
      ]) {
        expect(
          await page.evaluate(async (id) => {
            const image = new Image();
            image.src = "/profile-cosmetics/background-" + id + ".svg";
            await image.decode();
            const canvas = document.createElement("canvas");
            canvas.width = 900;
            canvas.height = 180;
            const ctx = canvas.getContext("2d")!;
            ctx.drawImage(image, 0, 0, 900, 180);
            const pixels = ctx.getImageData(0, 0, 900, 180).data;
            let minimumAlpha = 255;
            for (let i = 3; i < pixels.length; i += 4)
              minimumAlpha = Math.min(minimumAlpha, pixels[i]!);
            return minimumAlpha;
          }, id),
        ).toBe(255);
      }
      await dialog.getByRole("button", { name: /^Horizonte dos números/ }).click();
      await dialog.screenshot({ path: info.outputPath("personalizar-" + theme + ".png") });
      expect(await dialog.evaluate((el) => el.scrollWidth <= el.clientWidth + 1)).toBe(true);
      await dialog.getByRole("button", { name: "Usar personagem" }).click();
      await expect(dialog).not.toBeVisible();
      await expect(page.locator(".profile-cover__art img")).toHaveAttribute(
        "src",
        "/profile-covers/mathematics.svg",
      );
      await expect(page.locator(".profile-cover__art img")).toHaveAttribute(
        "data-cover",
        "mathematics",
      );
      await page.screenshot({ path: info.outputPath("perfil-" + theme + ".png"), fullPage: true });
      await page.reload();
      await expect(page.locator(".profile-cover__art img")).toHaveAttribute(
        "data-cover",
        "mathematics",
      );
    },
  );
