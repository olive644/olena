import { fireEvent, render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it } from "vitest";
import { createInitialWorkspace } from "../domain/workspace";
import { dayFormatter } from "../domain/daily-streak";
import { shiftDate } from "../domain/agenda";
import { agendaTimeZone } from "../data/agenda-time-zone";
import { DailyStreakThaw, ProfileStreakValues, ProfileStreaks } from "./profile-streaks";

const today = () => dayFormatter(agendaTimeZone())(Date.now());
const seed = (days: string[]) =>
  localStorage.setItem("helena.daily-streak.v1", JSON.stringify({ days, frozen: [] }));

describe("sequência única no perfil", () => {
  beforeEach(() => localStorage.clear());

  it("mostra um só selo e abre a semana com o saldo de gelo", () => {
    seed([today()]);
    render(<ProfileStreaks workspace={createInitialWorkspace()} />);
    fireEvent.click(screen.getByRole("button", { name: /Sequência de dias: 1/ }));
    expect(screen.getByText("2 congelamentos guardados")).toBeTruthy();
    expect(screen.getAllByRole("listitem", { hidden: true })).toHaveLength(7);
  });

  it("descongela ao toque depois de um dia perdido e não repete o aviso", () => {
    seed([shiftDate(today(), -2)]);
    const workspace = createInitialWorkspace();
    const first = render(<DailyStreakThaw workspace={workspace} />);
    fireEvent.click(screen.getByText("Toque para descongelar"));
    fireEvent.click(screen.getByText("Vamos lá"));
    first.unmount();
    render(<DailyStreakThaw workspace={workspace} />);
    expect(screen.queryByText("Toque para descongelar")).toBeNull();
  });

  it("mostra a sequência publicada de outra pessoa e nada quando é zero", () => {
    const view = render(<ProfileStreakValues streaks={{ daily: 4 }} />);
    expect(screen.getByRole("button", { name: /4/ })).toBeTruthy();
    view.rerender(<ProfileStreakValues streaks={{ daily: 0 }} />);
    expect(screen.queryByRole("button")).toBeNull();
  });
});
