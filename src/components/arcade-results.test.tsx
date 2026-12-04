import { cleanup, render, screen } from "@testing-library/react";
import { afterEach, expect, it } from "vitest";
import { ArcadeResults } from "./arcade-results";
afterEach(cleanup);
const props = {
  topic: "Adição",
  blockedDust: false,
  onRetry() {},
  onCollectDust() {},
  onScoreComplete() {},
};
it("tells the student when a high score made the Cosmic Dust brighter", () => {
  render(<ArcadeResults {...props} points={420} dust brightDust />);
  expect(
    screen.getByText("Poeira brilhante: mais chance de cartas Épicas e Lendárias."),
  ).toBeTruthy();
});
it("keeps the result unchanged for a regular chest or no chest", () => {
  render(<ArcadeResults {...props} points={100} dust brightDust={false} />);
  expect(screen.queryByText(/Poeira brilhante/)).toBeNull();
  cleanup();
  render(<ArcadeResults {...props} points={420} dust={false} brightDust />);
  expect(screen.queryByText(/Poeira brilhante/)).toBeNull();
});
