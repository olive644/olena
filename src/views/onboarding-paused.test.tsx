import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import OnboardingView from "./onboarding-view";

vi.mock("../domain/web-access", () => ({ webPaused: () => true }));

describe("web pausada", () => {
  it("começar leva ao botão do Android, sem abrir o login, e o botão explica o teste beta", async () => {
    render(
      <OnboardingView
        showCover
        authenticated
        accountLoading={false}
        loginOnly={false}
        onFinish={() => {}}
      />,
    );
    fireEvent.click(screen.getByRole("button", { name: /Começar agora/ }));
    const android = screen.getByRole("button", { name: "Android em breve na Play Store" });
    expect(android.classList.contains("is-called")).toBe(true);
    expect(screen.queryByRole("button", { name: "Entrar com Discord" })).toBeNull();
    fireEvent.click(android);
    const link = screen.getByRole("link", { name: "Pedir acesso no Discord", hidden: true });
    expect(link.getAttribute("href")).toBe("https://discord.gg/9W7UdYY9Bv");
  });
});
