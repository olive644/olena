/**
 * As regras do xadrez no servidor, só o necessário para as partidas entre amigos: quais lances são legais e como a partida acaba.
 * O app tem as mesmas regras (domain/chess/Chess.kt); aqui elas existem para ninguém mandar um lance impossível.
 * Casas de 0 (a1) a 63 (h8). Peças: 1 peão, 2 cavalo, 3 bispo, 4 torre, 5 dama, 6 rei; negativas são as pretas.
 */
export type ChessPosition = {
  board: number[];
  white: boolean;
  /** Roques que restam: 1 e 2 das brancas (curto, longo), 4 e 8 das pretas. */
  castling: number;
  enPassant: number;
  halfmoves: number;
};
export type ChessEnd =
  "checkmate" | "stalemate" | "insufficient" | "fifty" | "repetition" | "length";

const KNIGHT = [
  [1, 2],
  [2, 1],
  [2, -1],
  [1, -2],
  [-1, -2],
  [-2, -1],
  [-2, 1],
  [-1, 2],
] as const;
const STRAIGHT = [
  [1, 0],
  [-1, 0],
  [0, 1],
  [0, -1],
] as const;
const DIAGONAL = [
  [1, 1],
  [1, -1],
  [-1, 1],
  [-1, -1],
] as const;
const ALL = [...STRAIGHT, ...DIAGONAL] as const;
const PROMOTION = ["", "", "n", "b", "r", "q"];
/** Uma partida mais longa que isto termina empatada: o registro não cresce sem fim. */
export const MAX_PLIES = 600;

const at = (file: number, rank: number) =>
  file >= 0 && file < 8 && rank >= 0 && rank < 8 ? rank * 8 + file : -1;
const name = (square: number) => "abcdefgh"[square % 8]! + String((square >> 3) + 1);

export function startPosition(): ChessPosition {
  const back = [4, 2, 3, 5, 6, 3, 2, 4];
  return {
    board: [
      ...back,
      ...Array<number>(8).fill(1),
      ...Array<number>(32).fill(0),
      ...Array<number>(8).fill(-1),
      ...back.map((piece) => -piece),
    ],
    white: true,
    castling: 15,
    enPassant: -1,
    halfmoves: 0,
  };
}

function attacked(board: number[], square: number, byWhite: boolean): boolean {
  const file = square % 8;
  const rank = square >> 3;
  const sign = byWhite ? 1 : -1;
  const has = (target: number, piece: number) => target >= 0 && board[target] === sign * piece;
  if ([-1, 1].some((step) => has(at(file + step, rank - sign), 1))) return true;
  if (KNIGHT.some(([df, dr]) => has(at(file + df, rank + dr), 2))) return true;
  if (ALL.some(([df, dr]) => has(at(file + df, rank + dr), 6))) return true;
  const ray = (steps: readonly (readonly [number, number])[], piece: number) =>
    steps.some(([df, dr]) => {
      for (let distance = 1; distance < 8; distance++) {
        const target = at(file + df * distance, rank + dr * distance);
        if (target < 0) return false;
        const found = board[target]!;
        if (found !== 0) return found === sign * piece || found === sign * 5;
      }
      return false;
    });
  return ray(STRAIGHT, 4) || ray(DIAGONAL, 3);
}

const inCheck = (position: ChessPosition, white: boolean) =>
  attacked(position.board, position.board.indexOf(white ? 6 : -6), !white);

type Step = { from: number; to: number; promotion: number };

function make(position: ChessPosition, { from, to, promotion }: Step): ChessPosition {
  const board = [...position.board];
  const piece = board[from]!;
  const type = Math.abs(piece);
  const capture = board[to] !== 0;
  let castling = position.castling;
  let enPassant = -1;
  board[to] = promotion ? Math.sign(piece) * promotion : piece;
  board[from] = 0;
  if (type === 1) {
    if (to === position.enPassant && !capture && from % 8 !== to % 8)
      board[(from >> 3) * 8 + (to % 8)] = 0;
    if (Math.abs(to - from) === 16) enPassant = (from + to) / 2;
  }
  if (type === 6) {
    castling &= piece > 0 ? ~3 : ~12;
    if (to - from === 2) {
      board[to - 1] = board[to + 1]!;
      board[to + 1] = 0;
    } else if (from - to === 2) {
      board[to + 1] = board[to - 2]!;
      board[to - 2] = 0;
    }
  }
  for (const [corner, flag] of [
    [7, 1],
    [0, 2],
    [63, 4],
    [56, 8],
  ] as const)
    if (from === corner || to === corner) castling &= ~flag;
  return {
    board,
    white: !position.white,
    castling,
    enPassant,
    halfmoves: type === 1 || capture ? 0 : position.halfmoves + 1,
  };
}

function steps(position: ChessPosition): Step[] {
  const { board, white } = position;
  const found: Step[] = [];
  const sign = white ? 1 : -1;
  const free = (target: number) => target >= 0 && board[target]! * sign <= 0;
  for (let from = 0; from < 64; from++) {
    const type = board[from]! * sign;
    if (type <= 0) continue;
    const file = from % 8;
    const rank = from >> 3;
    const add = (to: number) => found.push({ from, to, promotion: 0 });
    if (type === 1) {
      const pawn = (to: number) => {
        if (to >> 3 === (white ? 7 : 0))
          for (const promotion of [5, 4, 3, 2]) found.push({ from, to, promotion });
        else add(to);
      };
      const ahead = at(file, rank + sign);
      if (ahead >= 0 && board[ahead] === 0) {
        pawn(ahead);
        const jump = at(file, rank + 2 * sign);
        if (rank === (white ? 1 : 6) && board[jump] === 0) add(jump);
      }
      for (const side of [-1, 1]) {
        const target = at(file + side, rank + sign);
        if (target >= 0 && (board[target]! * sign < 0 || target === position.enPassant))
          pawn(target);
      }
    } else if (type === 2 || type === 6) {
      for (const [df, dr] of type === 2 ? KNIGHT : ALL) {
        const target = at(file + df, rank + dr);
        if (free(target)) add(target);
      }
      const home = white ? 4 : 60;
      if (type === 6 && from === home && !attacked(board, home, !white)) {
        const safe = (square: number) => board[square] === 0 && !attacked(board, square, !white);
        if (position.castling & (white ? 1 : 4) && safe(home + 1) && safe(home + 2)) add(home + 2);
        if (
          position.castling & (white ? 2 : 8) &&
          safe(home - 1) &&
          safe(home - 2) &&
          board[home - 3] === 0
        )
          add(home - 2);
      }
    } else {
      for (const [df, dr] of type === 3 ? DIAGONAL : type === 4 ? STRAIGHT : ALL)
        for (let distance = 1; distance < 8; distance++) {
          const target = at(file + df * distance, rank + dr * distance);
          if (!free(target)) break;
          add(target);
          if (board[target] !== 0) break;
        }
    }
  }
  return found.filter((step) => !inCheck(make(position, step), white));
}

const write = (step: Step) => name(step.from) + name(step.to) + PROMOTION[step.promotion]!;

/** Os lances legais, escritos como "e2e4" ou "a7a8q". */
export const legalMoves = (position: ChessPosition): string[] => steps(position).map(write);

export function playMove(position: ChessPosition, move: string): ChessPosition | undefined {
  const step = steps(position).find((item) => write(item) === move);
  return step && make(position, step);
}

function insufficient(board: number[]): boolean {
  const pieces = board.flatMap((piece, square) =>
    piece !== 0 && Math.abs(piece) !== 6 ? [{ type: Math.abs(piece), square }] : [],
  );
  if (pieces.length <= 1) return pieces.every(({ type }) => type === 2 || type === 3);
  const shades = new Set(pieces.map(({ square }) => ((square % 8) + (square >> 3)) % 2));
  return pieces.every(({ type }) => type === 3) && shades.size === 1;
}

/** Refaz a partida desde o começo. Nulo se algum lance não for legal ou vier depois do fim. */
export function replay(
  moves: readonly string[],
): { position: ChessPosition; end?: ChessEnd } | undefined {
  let position = startPosition();
  const seen = new Map<string, number>();
  const visit = () => {
    // O en passant só diferencia a posição quando existe um peão que pode mesmo capturar.
    const passing = legalMoves(position).some(
      (move) =>
        move.slice(2) === (position.enPassant >= 0 ? name(position.enPassant) : "") &&
        Math.abs(position.board[at("abcdefgh".indexOf(move[0]!), Number(move[1]) - 1)]!) === 1,
    );
    const key = [
      position.board.join(),
      position.white,
      position.castling,
      passing ? position.enPassant : -1,
    ].join("|");
    seen.set(key, (seen.get(key) ?? 0) + 1);
    return seen.get(key)!;
  };
  visit();
  for (const [index, move] of moves.entries()) {
    const next = playMove(position, move);
    if (!next) return undefined;
    position = next;
    const end = endOf(position, visit(), index + 1);
    if (end) return index === moves.length - 1 ? { position, end } : undefined;
  }
  return { position };
}

function endOf(position: ChessPosition, repeated: number, plies: number): ChessEnd | undefined {
  if (steps(position).length === 0)
    return inCheck(position, position.white) ? "checkmate" : "stalemate";
  if (insufficient(position.board)) return "insufficient";
  if (position.halfmoves >= 100) return "fifty";
  if (repeated >= 3) return "repetition";
  return plies >= MAX_PLIES ? "length" : undefined;
}
