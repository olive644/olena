import { test, expect } from "@playwright/test";
import { createInitialWorkspace } from "../src/domain/workspace";

test("o Espaço não mostra Pendências nem Agenda, mesmo com dados", async ({ page }) => {
  const workspace = createInitialWorkspace();
  const date = new Intl.DateTimeFormat("en-CA", {
    timeZone: "America/Sao_Paulo",
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  }).format(new Date());
  workspace.tasks = [
    { id: "task", title: "Minha tarefa", completed: false, subjectId: "", dueDate: date },
  ];
  workspace.events = [{ id: "event", title: "Meu evento", subjectId: "", date, time: "18:00" }];
  await page.addInitScript((state) => {
    localStorage.setItem("helena.onboarding.v1", '{"completed":true}');
    localStorage.setItem("helena.guest.v1", "1");
    localStorage.setItem("helenastudy.workspace.v1", JSON.stringify(state));
  }, workspace);
  await page.goto("/");
  await expect(page.locator(".metric-row article")).toHaveCount(1);
  await expect(page.locator(".student-data-panels")).toHaveCount(0);
  await expect(page.getByRole("button", { name: "Agenda", exact: true })).toHaveCount(0);
  await expect(page.locator(".student-favorites")).toHaveCount(0);
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth)).toBe(true);
});
