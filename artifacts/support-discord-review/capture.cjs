const { chromium } = require("playwright");
const path = require("path"),
  fs = require("fs");
(async () => {
  const browser = await chromium.launch({
    headless: true,
    executablePath: "C:/Program Files/BraveSoftware/Brave-Browser/Application/brave.exe",
  });
  fs.mkdirSync(path.join(__dirname, "screenshots"), { recursive: true });
  const page = await browser.newPage();
  const errors = [];
  page.on("pageerror", (e) => errors.push(e.message));
  for (const width of [360, 1100])
    for (const dark of [false, true]) {
      await page.setViewportSize({ width, height: 1050 });
      await page.goto(
        "http://127.0.0.1:8782/artifacts/support-discord-review/" + (dark ? "?dark" : ""),
      );
      await page.getByText("Não estou conseguindo abrir minha prova.").waitFor();
      await page.evaluate(() => document.fonts.ready);
      await page.screenshot({
        path: path.join(__dirname, "screenshots", `web-${width}-${dark ? "escuro" : "claro"}.png`),
        fullPage: true,
      });
      await page.getByRole("button", { name: "Fechar atendimento" }).click();
      await page.getByRole("button", { name: "Reabrir atendimento" }).waitFor();
      await page.screenshot({
        path: path.join(
          __dirname,
          "screenshots",
          `web-${width}-${dark ? "escuro" : "claro"}-fechado.png`,
        ),
        fullPage: true,
      });
      await page.getByRole("button", { name: "Reabrir atendimento" }).click();
      await page.getByLabel("Sua mensagem", { exact: true }).waitFor();
      if (await page.evaluate(() => document.documentElement.scrollWidth > innerWidth))
        throw Error("Rolagem horizontal");
    }
  await page.getByLabel("Sua mensagem", { exact: true }).fill("ENEM 2022, segundo dia.");
  await page.getByRole("button", { name: "Enviar mensagem" }).click();
  await page.getByText("ENEM 2022, segundo dia.", { exact: true }).waitFor();
  if (errors.length) throw Error(errors.join("\n"));
  await browser.close();
  console.log("PASS: 8 capturas, fechar/reabrir e envio direto sem rolagem horizontal.");
})().catch((e) => {
  console.error(e);
  process.exit(1);
});
