import { expect, it } from "vitest";
import { legalMoves, playMove, replay, startPosition, type ChessPosition } from "./chess-rules";

const perft = (position: ChessPosition, depth: number): number =>
  depth === 0
    ? 1
    : legalMoves(position).reduce(
        (total, move) => total + perft(playMove(position, move)!, depth - 1),
        0,
      );
function fromFen(fen: string): ChessPosition {
  const [rows, turn, rights, passing] = fen.split(" ");
  const board = Array<number>(64).fill(0);
  rows!.split("/").forEach((row, index) => {
    let file = 0;
    for (const letter of row) {
      const type = "pnbrqk".indexOf(letter.toLowerCase()) + 1;
      if (type === 0) file += Number(letter);
      else board[(7 - index) * 8 + file++] = letter === letter.toLowerCase() ? -type : type;
    }
  });
  return {
    board,
    white: turn === "w",
    castling: ["K", "Q", "k", "q"].reduce(
      (sum, letter, bit) => sum + (rights!.includes(letter) ? 1 << bit : 0),
      0,
    ),
    enPassant:
      passing === "-" ? -1 : "abcdefgh".indexOf(passing![0]!) + (Number(passing![1]) - 1) * 8,
    halfmoves: 0,
  };
}

// Contagens clássicas de posições: conferem roque, en passant, promoção e cravadas de uma vez.
it.each([
  ["rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq -", 3, 8902],
  ["r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq -", 2, 2039],
  ["8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - -", 3, 2812],
  ["r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq -", 2, 264],
  ["rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ -", 2, 1486],
])("gera exatamente os lances legais de %s", (fen, depth, nodes) => {
  expect(perft(fromFen(fen), depth)).toBe(nodes);
});
it("reconhece o mate do louco e recusa lance depois dele", () => {
  const moves = ["f2f3", "e7e5", "g2g4", "d8h4"];
  expect(replay(moves)?.end).toBe("checkmate");
  expect(replay([...moves, "a2a3"])).toBeUndefined();
  expect(replay(["e2e5"])).toBeUndefined();
  expect(replay([])?.position).toEqual(startPosition());
});
it("a mesma posição três vezes empata", () => {
  const dance = ["g1f3", "g8f6", "f3g1", "f6g8"];
  expect(replay([...dance, ...dance])?.end).toBe("repetition");
  expect(replay(dance)?.end).toBeUndefined();
});
