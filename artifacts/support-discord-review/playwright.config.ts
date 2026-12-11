import { defineConfig } from "@playwright/test";
export default defineConfig({
  testDir: ".",
  testMatch: "support.spec.ts",
  reporter: "list",
  use: {
    baseURL: "http://127.0.0.1:8782",
    launchOptions: {
      ...(process.env["SUPPORT_REVIEW_BROWSER"]
        ? { executablePath: process.env["SUPPORT_REVIEW_BROWSER"] }
        : {}),
    },
  },
  projects: [
    { name: "desktop", use: { viewport: { width: 1100, height: 1050 } } },
    {
      name: "mobile",
      use: { viewport: { width: 360, height: 900 }, isMobile: true, hasTouch: true },
    },
  ],
  webServer: {
    command: "npx vite --host 127.0.0.1 --port 8782",
    url: "http://127.0.0.1:8782",
    reuseExistingServer: !process.env["CI"],
    timeout: 120000,
  },
});
