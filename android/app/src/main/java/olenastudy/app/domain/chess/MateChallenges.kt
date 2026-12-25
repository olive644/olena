package olenastudy.app.domain.chess

import kotlin.math.abs

/**
 * Desafios de mate tirados de partidas jogadas por computador para este app: 180 de um lance e 100 de dois. Em cada linha: a posição, o
 * lance e, nos de dois, a resposta das pretas e os lances que terminam. Todo lance pedido é o único que dá o mate naquela quantidade de
 * jogadas (os testes conferem com o motor). Eles vêm do mais simples para o mais cheio. Não troque a ordem: o número é o que a conta guarda.
 */
object MateChallenges {
    private const val TOPIC = "Xeque e xeque-mate"
    private val names = mapOf(Piece.PAWN to "o peão", Piece.KNIGHT to "o cavalo", Piece.BISHOP to "o bispo", Piece.ROOK to "a torre", Piece.QUEEN to "a dama", Piece.KING to "o rei")

    val all: List<ChessDrill> by lazy { LINES.trim().lines().mapIndexed { i, line -> read(line, i + 1) } }

    private fun move(position: Position, text: String): Move =
        position.legalMoves().filter { Sq.name(it.from) + Sq.name(it.to) == text.take(4) && (text.length < 5 || "nbrq".indexOf(text[4]) + 2 == abs(it.promotion)) }.maxBy { it.promotion }

    private fun mover(position: Position, text: String) = names.getValue(abs(position.pieceAt(Sq.parse(text.take(2)))))

    private fun read(line: String, number: Int): ChessDrill {
        val parts = line.split(";")
        val fen = parts[0] + " 0 1"
        val start = Position.fromFen(fen)
        if (parts.size == 2) return ChessDrill(TOPIC, "Desafio $number", "Há um xeque-mate em um lance. Quem dá o mate é ${mover(start, parts[1])}.", fen, listOf(parts[1]), "", true, whyOf = { why(start, parts[1]) })
        return ChessDrill(TOPIC, "Desafio $number", "Mate em dois lances. Comece com um xeque que deixa o rei sem saída.", fen, listOf(parts[1]),
            "Esse xeque obriga a resposta das pretas, e qualquer que seja ela o mate vem no lance seguinte.", follow = {
                val checked = start.make(move(start, parts[1]))
                val reply = move(checked, parts[2])
                val next = checked.make(reply)
                val ends = parts[3].split(",")
                (Sq.name(reply.from) + Sq.name(reply.to)) to ChessDrill(TOPIC, "Desafio $number, o final", "As pretas responderam. Agora termine: dê o xeque-mate.", next.fen(), ends, "", true, whyOf = { why(next, ends.first()) })
            })
    }

    /** O porquê, contado do tabuleiro: quem dá o xeque, quem protege e o que fecha a fuga do rei. */
    private fun why(position: Position, text: String): String {
        val end = position.make(move(position, text))
        val to = Sq.parse(text.substring(2, 4))
        val king = end.kingSquare(false)
        val touching = abs(Sq.file(to) - Sq.file(king)) <= 1 && abs(Sq.rank(to) - Sq.rank(king)) <= 1
        val walls = (0..63).count { it != king && abs(Sq.file(it) - Sq.file(king)) <= 1 && abs(Sq.rank(it) - Sq.rank(king)) <= 1 && end.pieceAt(it) < 0 }
        val first = mover(position, text).replaceFirstChar { it.uppercase() } + " vai para " + Sq.name(to) + " e o rei em " + Sq.name(king) + " não tem casa livre."
        return listOfNotNull(
            first,
            "A peça encostada no rei está protegida, então ele não pode capturar.".takeIf { touching },
            when (walls) { 0 -> null; 1 -> "Uma peça do próprio time fecha uma das fugas."; else -> "$walls peças do próprio time fecham fugas do rei." },
        ).joinToString(" ")
    }

    private const val LINES = """
8/8/8/P6p/7P/k1K5/8/3R1R2 w - -;d1a1
7k/5K2/8/3r2P1/2p4B/2p5/8/3r3R w - -;h4e1
4r3/R7/7p/8/1R6/3K2n1/8/2k5 w - -;a7a1
7r/8/8/RP4b1/1PPK1k2/6pP/8/7R w - -;h1f1
7b/8/p7/7p/P6k/1P2R3/3B2K1/8 w - -;e3e4
2R5/7k/8/2P2P1K/3pB3/P7/1p6/8 w - -;f5f6
1R6/8/p7/P4Pp1/3R2P1/5k2/8/5K2 w - -;b8b3
7r/pp5p/4R3/6Pk/P4P2/3p1K2/1P6/8 w - -;e6h6
8/2K5/7k/1P6/4BPPP/B7/8/1R6 w - -;a3f8
5knr/8/3P4/2N3bB/8/6P1/P7/5K1R w - -;c5e6
6k1/8/6K1/8/4Q2b/4P2p/P7/RN6 w - -;e4e8
rn6/p7/1p6/8/1R6/k1PK4/6PP/7R w - -;h1a1
8/8/1P5P/2p5/2P1K3/3P2k1/R7/1N3B1R w - -;a2g2
6R1/8/8/3p2p1/3B4/8/k1B4P/3K2NR w - -;g8a8
4N3/8/7R/2bk3P/1p1p1B2/3K2P1/8/1N6 w - -;e8c7
7k/4B3/3P2K1/p2B1P2/2P5/8/P7/RN1n2N1 w - -;e7f6
8/8/6R1/8/2B2P2/P3K2k/1P6/R7 w - -;a1h1
2r5/8/k5p1/5n1p/4N2P/1R4P1/1K6/7R w - -;h1a1
2k5/8/2PQ4/3B4/6P1/5P2/4K3/5B2 w - -;d5e6
8/R7/1P4k1/1B4B1/2p1P1K1/8/1P6/R7 w - -;b5e8
8/8/8/2P5/5P1k/5Q1P/P7/RN2K1NR w KQ -;f3g4
8/8/5k1P/8/2B2P2/6Q1/P4K2/RN6 w - -;g3g5
7r/8/5b2/6p1/8/2PBNK1k/P1P2B2/R7 w - -;a1h1
8/3Q4/8/5P1k/P4K1P/6P1/8/R6R w - -;d7h7
1n5r/1R5p/8/k2B1b2/6p1/8/5K1P/7R w - -;h1a1
rn6/p7/k1p5/b7/RQ6/8/8/1N1K4 w - -;a4a5
5K2/4B3/6k1/pB3p2/P3r3/8/1P6/RN5R w - -;b5e8
8/1k6/1P1Q4/2P5/1K6/8/1P6/RN6 w - -;d6c7
6nr/7k/4R3/5R2/5p2/1PN2P2/P5K1/8 w - -;f5f7
8/8/8/3Q4/2P4k/7P/P4K2/RN4NR w - -;g1f3
r5nr/pp5p/5p2/8/P4PR1/R3K3/1PP5/1N2k3 w - -;g4g1
1B1k4/8/1p6/3r4/BK4P1/N7/PP5P/R3R3 w - -;e1e8
rn4k1/4R3/3P2K1/p2P1P2/4P3/2P5/P2B4/RN6 w - -;e7e8
r1b5/pp6/8/2R5/P2k4/1B1P4/8/1NB1K3 w - -;c5d5
1Q6/p7/8/7B/P7/2k1K1P1/8/7R w - -;h1c1
8/7Q/5k2/4r3/5K2/8/P7/R5NR w - -;h1h6
r5nr/p5pp/1p6/k7/1R6/K7/6PP/R1B5 w - -;a3b3
rn6/p3n3/1p2b1P1/kP2B2R/P4P2/2q2P2/3KP3/R4BN1 w - -;e5c3
7r/3b4/1P2p3/7P/1PknB3/8/K2B4/1N5R w - -;b1a3
8/Q7/1p5k/b7/3P2K1/P7/1PP5/R4R2 w - -;f1f6
8/8/3B3k/5Q2/2P2Pp1/2K1P1P1/7q/8 w - -;d6f8
8/8/7k/4B1pp/1R2B2P/6K1/1P2b3/R7 w - -;b4b6
r1bR1b1r/p6p/1p6/2p2p2/P4P2/4p3/7R/1k3K2 w - -;d8d1
N7/2K5/7p/1R5P/3B2P1/k7/6P1/7R w - -;h1a1
3rk3/8/4PQ2/8/p5P1/P3K3/7P/5B1R w - -;f6f7
r7/2R5/p7/P4b2/1k1K1B1p/8/6PP/RN6 w - -;c7b7
1n4r1/8/5Q2/p4P2/Pb6/7k/1P3B2/RN3K2 w - -;f6h4
7B/8/4N1p1/b2B1k2/2P4p/1P5P/P7/R2K3R w - -;h1f1
5k2/2Q5/8/6PR/8/8/P4K2/R7 w - -;h5h8
2Q5/5k2/6p1/R5P1/2P1K3/8/P7/5r2 w - -;a5a7
rn6/pp6/2k5/8/4NQ2/1P6/P2KB3/2B5 w - -;f4d6
8/8/8/2Q5/4k3/2K3P1/P7/R4B2 w - -;f1g2
N4k2/3Q4/8/3K4/P7/5P2/2R5/R7 w - -;c2c8
B3Q3/2k4p/1p2K3/1P4pn/8/p7/P7/R7 w - -;a1c1
8/3qb3/2k5/2PN1p2/5P2/1QK1BN2/8/8 w - -;f3e5
8/8/8/1B4P1/7P/1k6/3K1b2/Q6R w - -;h1b1
rn5Q/p7/1p4p1/8/6k1/3B4/6K1/7R w - -;h8h4
5b1r/pp5p/8/1B3p2/P3k3/3R2P1/1P3K1P/R7 w - f6;a1e1
5k2/8/4Q3/8/6R1/6K1/1P5P/6NR w - -;g4g8
6k1/8/5Q2/5K2/8/8/PPP5/RN5R w - -;h1h8
B3Q3/8/4N2k/p7/6K1/1P1P3P/P4P2/R6R w - -;e8h5
1n5r/p7/8/2K1k1Bp/8/7P/PPb5/R6Q w - -;h1d5
8/8/8/8/N3QB2/1k2P1K1/1P4PP/5B1R w - -;e4c4
rn3k2/1p5p/4QPp1/p1p5/8/5P2/2K5/2B5 w - -;c1h6
4r3/5Q2/7k/4N3/1PR5/1P6/6K1/1N6 w - -;f7g6
8/8/R7/8/4Q3/7k/PP3K1P/RN6 w - -;a6h6
8/8/8/5Q2/8/2k5/P3K1PP/R1B3NR w - -;f5c5
rn3b1r/p5pp/1pp5/5p2/1P1k1N1P/P2P1K2/8/R1B2n2 w - -;c1b2
rn4Q1/pp5p/5k2/4N3/2P2K2/7q/4BP2/8 w - -;g8f7
1n5Q/8/6k1/1B6/1P4K1/P6N/7P/R6R w - -;b5e8
rnbq4/p2p2p1/8/1p3B2/2r1P3/3p2K1/7R/RN4k1 w - -;b1c3
rnb4r/pp3pp1/7k/7p/6PP/3B4/P7/qN1Q1K1R w - -;g4g5
8/8/3P4/4K2k/1PP1Q3/8/P6P/R1B2BNR w - -;f1e2
rn4Q1/8/5B2/pB5p/8/1P2bp1k/P7/R6K w - -;b5f1
8/8/3Q4/6k1/1P4P1/5B2/P4P1P/R3K2R w KQ -;h2h4
1n3k1r/8/4K3/8/P2QP3/6Pp/7P/RN3B1R w - -;d4h8
8/8/8/7p/3Q3P/2K2k2/PP5P/RN3B2 w - -;b1d2
8/p1Q5/6p1/8/4kP2/3b3P/PP2B1P1/R1B1K2R w KQ -;c7e5
r1bk3r/pppp1B2/8/8/3nP3/7p/PP3PPP/RNB2R1K w - -;c1g5
8/8/3Q4/2P5/1PB3k1/4P1P1/P6P/RN1K2NR w - -;d6g6
r1b2Nn1/p7/8/1pp2p2/2k2P2/2P3P1/PP1KP2P/RN3B1R w - -;e2e4
3k4/8/4Q3/4B3/4K3/8/PPP2P1P/R7 w - -;a1d1
7r/7p/3b1n1N/Q5K1/3kp1P1/8/8/1N3B1R w - -;h6f5
7k/2B1Q3/8/8/4P2P/5P2/RP4P1/4KBNR w K -;a2a8
5k2/8/4Q3/1P5P/2P4P/5K2/P2BB3/6NR w - -;d2h6
8/Q7/4k3/6P1/P1p2B2/2N2P2/1P2K2P/R4BNR w - -;f1h3
6nr/8/3k1p2/1B4Pp/3PQ3/5K2/P6P/2B4R w - h6;c1f4
6nr/p5bk/4q3/4pP2/1P1pP3/5BKN/P7/R1BQ3R w - -;h3g5
r2q1k2/2p2p2/p5p1/3Q3p/8/1B2rPPb/PP3K1P/RN6 w - -;d5f7
r5BR/p7/8/5pb1/5kP1/2N5/PPP1QP2/R3K3 w Q -;c3d5
4r1nr/pB4p1/8/Pk2p2p/2p5/2P3P1/4K2P/RNBR4 w - -;d1d5
3k3r/7p/2BB1n2/8/1Q6/3b4/PP3PPP/R3K1NR w KQ -;b4b8
7r/6bp/4Q3/2p3Pk/1p2KB2/1P4PP/P7/RN4NR w - -;e6f7
r1b2rk1/p2n3R/1p4P1/2pN4/5P2/6P1/PP1PB3/R1B1K3 w Q -;d5e7
8/3b4/7Q/p4kp1/2B2p1P/8/PP1N2P1/R3K2R w - -;h6g5
8/3B3p/8/4Q3/PP5P/3k4/8/R2K2NR w - -;d7b5
6Qb/p3p3/5k2/6pp/3P2PP/1PP2K2/P7/RN4NR w - -;h4g5
rnb4r/p4p2/1p2pPpp/1P1kB2P/3P4/5P2/P5P1/RN2KB1R w KQ -;b1c3
Rn2kb2/4p3/2P3p1/3QP2r/8/2P4p/2P3PP/2B1KB1R w K -;a8b8
4k3/p4p2/3Q3p/5Pp1/3P4/P4P2/1P6/RNB1KB2 w Q -;f1b5
8/2Q5/5k2/R5b1/1P4P1/P3p3/2P5/RNB1K3 w Q -;a5a6
r2q3r/p2n4/5p2/2p4p/3k4/2N5/PPb2P1P/R1B1KBNR w - -;g1f3
rn3k2/pR6/8/b1pQ1p2/8/P1P2P2/1PP1BK2/q7 w - -;d5f7
3Q4/p7/4k3/2n2p2/q4P2/4p1p1/8/1N1QKBr1 w - -;d1d5
rn1q1k2/pp4pp/4Bp2/2pQ4/5P2/P1b3P1/2P2K1P/2B4R w - -;d5d8
rn6/p1pb1N1p/1p6/2bP1k2/8/1P3K2/P1P2P1P/Q4B1R w - -;f1d3
r4bnr/p1p5/2npb3/kp1N4/P1P2P1p/1P5P/3PB3/R1B1K2R w - b6;a4b5
r1b5/p7/8/1Q6/3k1p2/1P3P1P/P2P1P2/RNB1K2R w - -;c1b2
1nk4r/7p/3Q4/5p2/P1P2Bp1/8/1P5P/R4KNR w - -;d6c7
rn3b1B/p7/4B2p/1Q6/5k2/8/PP1K3P/R7 w - -;b5f5
r2q1b1r/p2nk2p/5N2/1B1PP1N1/8/4P3/5PPP/R1BK3R w - -;d5d6
rB6/1Q3p2/4p3/kp5p/8/2N5/PP2K1PP/R6R w - -;b7b5
r1b1B1nr/p6k/4p3/1p4Qp/1q6/2p2K2/P7/R1B3N1 w - -;g5g6
1Q6/Q7/2k1b3/2r5/K5P1/5P1P/8/5B1R w - -;a7b7
rn3q2/p4p2/8/1p2k2p/3R2p1/2PP2P1/P1P4P/R4QK1 w - -;a1e1
rn6/1p6/4Q2B/p1k2P2/P2p4/8/1P1K3P/R5N1 w - -;h6f8
Qn2k1nr/8/4Pp2/p4Np1/1b6/4K2p/PP3PPP/R4B1R w k -;a8b8
1n1q2nr/6Q1/7p/1bb1pP2/7P/2P1k3/PP1N2P1/R1BK2NR w - -;g7g3
3Q4/2p5/1p1bk3/p3p3/2P5/3P3P/PP4PK/RNB2R2 w - -;f1f6
rn5r/pp3pp1/1k5p/5b2/2QK1B2/2P5/PPP5/R7 w - -;f4c7
r1b1k2r/5p2/3Qp2p/p7/4N3/4b3/PPP3PP/R3K2R w KQkq -;e4f6
rn1q1b1r/ppp2p1p/8/4p1P1/3Nk1b1/4P1P1/PPP4P/RNB1K2R w KQ -;b1c3
r1b3B1/1k6/3Q3R/1p6/Pp4P1/2P2P2/5K2/RN6 w - -;d6b6
N7/8/4Q3/7P/5k2/2P2p2/PP1K3P/R4BNR w - -;g1h3
2R2b1B/4k2p/8/1p1QP3/2p3P1/2P2P2/7P/4KBNR w K -;h8f6
r1b2k2/1p6/6P1/4Q3/p1B2P2/7P/PPP5/R1B1K2R w KQ -;g6g7
r1bq1r2/p2n3P/5p1k/2pp1B1N/1p1P2PP/4P3/P3K3/R1B4R w - -;e3e4
r6r/pp4kp/3Q4/4NbpP/2B5/1P6/P7/R3K2R w KQ -;h5h6
r2q1k2/1p6/3bQ3/p1p1p3/P7/7P/1P3P2/RNB2KNR w - -;c1h6
r1b2b1r/ppp3pp/8/3Q1P2/1k2P3/6q1/PP1K4/R1B2B2 w - -;d5b5
r1bq1b2/pp1kp2Q/5p2/3P4/1P3B2/5P2/P1P4P/R3KB1R w KQ -;f1b5
r1br4/p6Q/8/1P2p3/1Pk1B3/2P5/2K2PPP/RNB4R w - -;b1a3
rn1q4/1p6/3p4/p1pNp1p1/2P1P1k1/P4p2/1P3K1Q/R1B5 w - -;d5e3
r2q1b1r/6p1/1p6/p4Q2/8/3nP1P1/PP1P2kP/RNBK3R w - -;f5f1
rnb3nr/ppp3pp/5pk1/4p3/2B1N1PP/5P2/P1P5/R1BK2NR w - -;h4h5
r1bk3r/5Q1p/p2bp1p1/1P6/1P1N2n1/2K5/P7/R1B5 w - -;d4c6
rn1q1kn1/1p1b4/8/p1P1N2Q/2P5/4p3/PP4P1/RN2KB1R w KQ -;h5f7
3Q2nr/6pp/2k1p3/P1p3B1/2P3p1/3P4/7P/qN2KBNR w - -;f1g2
r5nq/ppp5/4b3/2bBPk1p/1PPn1P2/P2P4/7P/RNBQK2R w KQ -;d5e4
rn4nr/pp6/2p3pp/2Q5/3PkP1P/1q6/3P1K2/2B2B1R w - -;c5e5
r6r/pp5k/8/6Qp/2B5/1P2K3/P2N1PPP/R1B4R w - -;c4d3
rnbqkb1r/p7/1p1PP2p/3K4/2B2B1p/8/PPP3P1/R2Q2NR w - -;d1h5
rn1q3r/pp4N1/3p1p2/2p1k1p1/Q1P1n2p/8/P5PP/R1B1KBNR w - -;g1f3
r1bQ4/p3b3/2p1kp2/5p2/3K1B2/5PP1/PPP4P/RN3B1R w - -;f1c4
r2qkb1r/p2bp1p1/1p3p2/2p4P/2P1BP2/3p4/PP1P3P/RNBQ1KNR w kq -;e4g6
r1bq1r2/p1pn1kpp/1p1p1p2/3P1P2/4Q2P/4P3/P5P1/R1B1KBNR w - -;e4e6
2kq3r/Q6p/1p1b1Pp1/1B6/3BP3/8/PPP3PP/R2K3R w - -;b5a6
rn1q1k2/pp4pp/8/2p1NB2/5p1P/2P1P3/P1P2KP1/R1BQ3R w - c6;d1d8
rn2R3/7q/p4k2/1p1pN3/3P2Q1/2PbP3/P2K1P2/R7 w - -;e8e6
rn1q1b1r/pp3Bp1/3p4/2kPpb1p/2P5/2K2P2/PP4PP/R1BQ2NR w - -;c1e3
rn6/pp5p/3Q2p1/5b2/2k2P2/8/PP4PP/RNBK3R w - -;b1a3
r1bQ2nr/6pp/pp2p3/k2pPp2/P2P4/1P1K1P2/6PP/RNB3NR w - -;c1d2
r1b3nr/p1pp3p/p4ppP/2b2k2/2Pn1P2/1P1P2P1/4P3/R1BQKBNR w KQ -;f1h3
rnQ5/pp2k2p/3b2p1/2n5/2B5/4B3/PP3PPP/RN2K2R w KQ -;e3g5
rn3b1R/p1p1qp2/1k1p2p1/6N1/P1Q5/8/1P2N3/R1B1KB2 w Q -;c4b5
rnbq1r2/pp2bp2/6p1/3Pk2p/3NN3/3Q2PB/PP2KP2/R6R w - -;d4f3
6Q1/3k4/1p1P4/2p1P3/p4P1p/4P3/PP4PP/RNB1KBNR w KQ -;f1b5
rnbqB1nr/p1p5/5k1p/3p1p2/Pb1P1P2/8/4Q1PP/RNB2KNR w - -;e2e5
rn1qk2r/pp2pp2/2p1b2R/3pN3/3PnB2/4P1P1/PPP2P2/RN1QKB2 w Qkq -;h6h8
rnbq2nr/pp4pp/8/2pP4/Pk2pP2/4B3/1P4PP/R2QKBNR w KQ c6;e3d2
rn1Q1b1r/pp5p/4b3/1P1pk3/8/3B4/P1P4P/RNB1K1NR w KQ -;g1f3
r1b4Q/2pkP3/p2p2p1/1p6/8/1B5p/PPP2PPP/RNB1R1K1 w - -;e7e8
3n1b1r/8/1pk1P1p1/p1p1Q2p/2B2P2/2N5/PP1B2PP/R3K1NR w KQ -;c4d5
r2qkbnr/pp1bp3/6p1/3Q3p/3P1p2/3B4/PPPK1PPP/RNB4R w kq h6;d3g6
r1bq1b1r/pp4pp/1k1p4/5p2/PnQP1P2/1P4PP/3K4/RNB3NR w - -;a4a5
rnbq3r/pp5p/8/2pp4/7k/5Q2/PPP1KPPP/RNB2B1R w - -;g2g3
r1b1kb1r/1p1np1p1/p3N3/5Q1p/5N2/8/PPP1KPPP/R1B2B1R w kq -;f5g6
rn3b1r/p3kBp1/1p1p4/5Q1p/P2p3P/5N2/1P3PP1/R1B1K2R w KQ -;c1g5
rnb1Q3/p2p4/2p2k2/1pR2N2/8/2N1B1P1/PPP5/R3K3 w - b6;c3e4
rn3bnr/1p2p1pp/4Qpk1/1B4P1/p3p3/8/PPP2P1P/R1B1K1NR w KQ -;b5e8
r1bq2nr/ppp2pQp/8/5P1k/4P3/6P1/PP3K1P/nNB2BNR w - -;f1e2
r1bQ1bnr/p5p1/2B5/4kp1p/8/2P5/PP3PPP/RNB2RK1 w - -;f1e1
r1bq1knr/pp6/6Q1/2b1N1pp/3p1p2/5P1P/PPP3PK/RNB2R2 w - -;g6f7
rnbq1b1r/pp4pp/4p3/1B1p2n1/2P1k3/4BN2/PP3K1P/RN1Q3R w - -;d1c2
r2qkbnr/pp6/2n5/3Qp1Np/8/2N1B1P1/PPb1BP1P/R4RK1 w kq h6;d5f7
rnbq3r/1p5p/3p4/p1bkNBp1/P4P2/4PKP1/1PPN3P/R1BQ3R w - -;c2c4
rnbq2nr/pp1k2pp/2p5/2bpQ3/5P2/4P3/PP1P1P1P/RNB1KB1R w KQ -;f1h3
rn1Q1bnr/ppp3pp/5p2/4kb2/8/2N5/PP2PPPP/R1B1KBNR w KQ -;d8d5
2QQ1b1r/5pp1/5n2/p1p4p/2P2k2/2N5/PP1P1PPP/R1B1KB1R w KQ -;d2d4
rnbq1bnr/1p2pp1p/6p1/pB6/3k1PP1/5Q2/PPP4P/R1B1K1NR w KQ -;c1e3
4r3/R7/7p/8/3R4/3K2n1/8/1k6 w - -;d4b4;b1c1;a7a1
8/4B2Q/8/P7/B1k1p3/8/K7/8 w - -;h7e4;c4c3;e7b4
8/8/8/2R4r/3K1k1p/8/6PP/6NR w - -;g1e2;f4g4;h2h3
8/8/8/7p/1K3P1P/2Q5/k5B1/8 w - -;c3a3;a2b1;g2e4
2R5/7k/8/2P2P2/3pB2K/Pp6/8/8 w - -;f5f6;h7h6;c8h8
8/4Q3/1P6/K1P5/3k4/8/1P6/RN6 w - -;a1a4;d4d3;e7e4
5Q2/8/2p5/p3N2k/P7/8/6K1/q7 w - -;f8f5;h5h6;f5g6
3k4/8/2B5/2Q5/2P5/5PP1/4K3/5B2 w - -;c5d6;d8c8;f1h3
8/QPk5/4b3/2r5/K5P1/5P1P/8/5B1R w - -;b7b8;c7c6;a7b7
Q7/8/8/1B4P1/3b3P/1k6/3K4/7R w - -;h1b1;d4b2;a8a4
R7/8/6p1/1B6/P1P3k1/4Q3/4K3/8 w - -;b5d7;g4h4;a8h8
Nn6/8/8/p2k4/4N3/1P3K2/P7/2Q5 w - -;a8c7;d5e5;c1c5
6nr/8/8/1KQ5/4k3/7N/7P/3R4 w - -;c5d5;e4e3;d5d3,d1e1
8/8/7k/4B2p/1R2B1bK/8/1P6/4R3 w - -;b4b6;g4e6;b6e6
r7/pk1PR3/8/1p6/1P6/P3K3/3B4/R7 w - -;d7d8;b7c6;a1c1
8/8/8/6k1/3Q1N2/8/P5PP/2R2K2 w - -;c1c5;g5h6;c5h5,d4h8
2k5/3b1P2/8/K2BB2p/4P1p1/8/7P/7R w - -;f7f8;d7e8;f8e8
4k3/8/3rPQ2/8/p3K1P1/P7/7P/5B1R w - -;f1b5;d6c6;b5c6
3Q4/p4r2/6k1/8/3nKB2/7p/PP6/R7 w - -;a1g1;g6h5;d8g5
2r5/8/r5p1/k4n1p/1N2N2P/1R4P1/1K6/7R w - -;b4c6;a6c6;h1a1
4R3/2k5/8/P1pQ4/8/6K1/1Pq5/RN6 w - -;e8e7;c7c8;d5g8,d5a8
1R6/8/8/k1B4B/8/pP2K1P1/P6P/6NR w - -;b3b4;a5a6;h5e2
3Q3r/7k/8/4N1p1/1PR2p2/1P6/6K1/1N6 w - -;c4c7;h7h6;d8h8
1n6/8/pK6/3r3p/5B2/1P1k3P/P1b5/R6Q w - -;h1f3;d3d4;f3e3
2r3k1/8/5BBP/p4PP1/P1p5/4P3/P6K/RN6 w - -;h6h7;g8f8;h7h8
1n6/3k4/2p5/7B/4QP2/2P5/7P/R3K2R w KQ -;a1a7;d7d6;e4e5
5b1r/4q3/k2n4/7p/7P/1Q2pp1K/4rP2/7R w - -;h1a1;e2a2;a1a2
r7/6k1/2p1Q3/pp4PR/3P3K/8/P2r4/R7 w - -;e6f6;g7g8;h5h8
rn2r1k1/p1p5/8/1p1P1PN1/5PQP/2P5/P5P1/R3K2R w KQ -;g5e6;g8h8;g4g7
r5nr/pp5p/5p2/8/P4Pb1/R3K1R1/1PP5/1N3k2 w - -;b1d2;f1e1;g3g1
rn1q4/3b4/6Q1/1P1pk3/8/1P6/4K1PP/5BNR w - -;g1f3;e5f4;g2g3
rnB3r1/4k2p/3N1R2/p1B5/P4p2/8/5KP1/1N6 w - -;f6f7;e7d8;c5b6
5Q2/3k4/3B4/p4ppP/2P5/2K4R/P2N4/R7 w - -;f8e7;d7c8;e7c7
5k2/3Q4/2P5/7p/p1PK4/5b2/PP3P1P/R1B4R w - -;c1h6;f8g8;d7g7
rn2k3/8/2p1PK1R/1p6/1P2P1r1/p1Nb4/P7/R5N1 w - -;h6h8;g4g8;h8g8
2b2bnr/4k1p1/1Q6/1B2P2p/P3K3/5P2/8/q1B5 w - -;b6c7;c8d7;c7d7
Qn5N/8/1k5p/6p1/B2P2PP/N3K3/P4P2/R7 w - g6;a1b1;b6c7;a8b8
8/8/4b2Q/p3k1p1/2B2p1P/8/PP1N2P1/R3K2R w - -;h6e6;e5d4;d2b3
r5B1/1k6/3Q3R/5bP1/pP6/5P2/5K2/RN6 w - -;g8d5;b7c8;h6h8
B4Q2/8/8/p1p3k1/3p4/1PpP1K1P/P4P2/RN5R w - -;h1g1;g5h5;f8h8
rn5r/p6p/1p4p1/6kP/3Q2P1/3B4/6K1/7R w - -;d4e5;g5g4;d3e2,e5g3
r1bq4/pp1n2k1/8/2p2Q2/PP4p1/6P1/8/1N4KR w - c6;h1h7;g7g8;f5f7
6k1/4Q3/8/P2N1K2/2P5/7r/P1P1B2P/2B4R w - -;d5f6;g8h8;e7f8
Nn4n1/3k4/6Q1/p2p2P1/P2P4/2R2PK1/1r6/R7 w - -;c3c7;d7d8;g6g8
rn5r/5kp1/1Q6/3P4/p1PK3p/7P/6P1/2B3NR w - -;b6e6;f7f8;c1a3
r1b3n1/7p/1p6/3pB1P1/1k6/8/pPK4P/R4BNR w - -;e5d6;b4a4;a1a2
rn6/pQ6/8/B7/2k5/5P2/RP2P1PP/4KBNR w K -;e2e3;c4c5;a5b4
R7/8/4b1p1/1Q5p/2Pk3P/3P2P1/5P2/1Nb1K2R w K -;a8d8;e6d5;d8d5,b5d5
Q7/p2n1k2/7R/b1p5/2K1Nn2/8/PP3P2/RN3B2 w - -;e4d6;f7g7;a8h8
r4k2/1p2qn2/5Q2/pB3K2/Pb6/4B1p1/1P6/R5N1 w - -;e3h6;f8g8;f6g7
7r/2p5/p7/1pbb2Bp/4k2P/PP4P1/6K1/RN1Q1R2 w - -;b1c3;e4e5;d1d5
rn6/8/2k5/2pR4/p4BQ1/2N1P1K1/1P4PP/5B1R w - -;g4c8;c6b6;c8c7
N6r/3k3p/5Qp1/8/2P2P1P/8/PPn1BK1P/2B3NR w - -;e2g4;d7e8;a8c7
B2Q1b1r/8/4k3/p6p/1p5P/6P1/PP6/RNB2RK1 w - -;f1f6;e6e5;c1f4
rn6/p4p1Q/B7/2P2p2/3P1Pkq/6p1/8/RNBK2Nb w - -;a6e2;h1f3;e2f3
r1b2b1r/ppp2Qpp/8/2k2P2/4P3/6q1/PP1K4/R1B2B2 w - -;f7d5;c5b6;d5b5
r2q3r/pp4pp/8/2b5/2B4P/2P1BNk1/PP2K3/R6n w - -;a1g1;g3h3;c4e6
8/8/3Qb1p1/pk3p2/N1pb1P2/5KP1/PP5P/R4BNR w - -;a4c3;d4c3;a2a4
3k3r/Q3b2p/6p1/4P1B1/3KN1b1/8/PPP4P/2R3Nq w - -;g5e7;d8e8;e4d6
rn5r/1p4k1/8/5QBp/pbPN3P/8/PP3K2/7R w - -;d4e6;g7g8;f5g6
rn1Q4/8/2b4k/3pP2p/1p1P3P/pP3K2/P7/RN3BNR w - -;d8f8;h6g6;f1d3
r4b1r/3Pk3/n7/2pQ1Pp1/1p5p/1P2KP2/1P6/R1B3NR w - -;d7d8;a8d8;d5e6
5b1r/8/5QPk/2Pp1n1p/4b1pP/1P2P3/4K3/RNB2BN1 w - -;g6g7;h6h7;g7h8
r1bk3r/2p2p1p/p1B5/4p3/3b4/1P3P2/P1P2P1P/RNB2RK1 w - -;c1g5;f7f6;g5f6
rnb4r/p6p/2pk4/1p3pK1/1Pp5/8/P3Q2P/R1B2BNR w - -;c1f4;d6d7;a1d1
BnbQ3r/5kpp/1p6/p7/2N4P/2p5/PP6/R1B1K2R w KQ -;a8d5;f7g6;d8g5
r1kn4/1p6/4P3/p3B1b1/P1p1B3/2P4Q/1P5P/RN3RK1 w - -;e6e7;d8e6;h3e6
r5nr/pp4p1/8/1PpkpB1p/P7/2P3P1/4K2P/RNB4R w - -;h1d1;d5c4;f5e6
r1b5/ppQ4p/8/3p4/1bBk2P1/7P/P2P1P2/RNB1K1NR w KQ -;g1e2;d4e4;c7f4
B3k1nr/7p/3B4/p5p1/1pb5/5Q2/PP3PPP/R3K1NR w KQ -;a8c6;e8d8;f3f8
rnQ3Br/1p2k1p1/p4p2/7p/1b3P2/4B3/PP3P1P/RN3K2 w - -;c8e6;e7f8;e6f7
r4bnr/pp4p1/8/2p4p/2PpQnk1/1P1P4/P6P/RN2KB1R w KQ -;h1g1;g4h4;e4f4
rn5r/1pB3p1/p7/3p3p/P1kP4/2PbK2B/1b3P1P/1N1Q3R w - -;b1d2;c4c3;c7a5,d1b3
r1bn4/2p1k3/1p6/p1bQp3/8/2PP3P/PP4PK/RNB2R2 w - -;c1g5;e7e8;d5d8
3q2nr/p1p3p1/4b3/4kp1p/1P6/1P1Q2P1/P3KP1P/RNB4R w - -;c1b2;d8d4;d3d4
r1b2b2/ppp2Q2/3q2p1/3P4/3k4/2N5/PP3PPP/R1B1KB1R w KQ -;c1e3;d4e5;f2f4,f7f4
rnbq1b2/pp6/3pk3/1B3pQ1/2P5/3K4/PP4PP/RNB4R w - -;g5g6;e6e7;c1g5
r1b1kb1r/p4p1p/1p6/2p1N1B1/3n2P1/1P6/P4P1q/RN1QKB2 w Qkq -;f1b5;c8d7;b5d7
r1bqkbQ1/pp1p4/8/2p3p1/8/8/PPP2PPP/RNB1KB1R w KQ c6;g8g6;e8e7;c1g5
rnb2b1r/pp5p/4N1p1/4Q3/2k2P2/8/PP4PP/RNB1K2R w KQ -;b2b3;c4d3;e5e2
1n1q3r/4ppbp/3n4/1p3k2/8/PP2Q1P1/2P1PP1P/RNB1KB1R w KQ -;f1h3;f5f6;e3g5
r1b4r/pp3Bpp/3q1n2/4k3/3p2P1/5P1P/1P3K2/RNBQ3R w - -;f3f4;e5e4;d1e2,d1f3,h1e1
rnbk1b1r/pp3p1p/4p1p1/1B4P1/3N1P2/4B3/PPP4q/R2QK3 w Q -;d4c6;d8e8;d1d8
rnbq1b1r/pp1p2pp/8/2pQ4/2P2k2/8/PP2K1PP/R4BNR w - -;g2g3;f4g4;f1h3
r1b2k1r/7p/3b1BP1/p3Np2/1pBp4/6P1/PPP1K2P/RN5R w - a6;g6g7;f8e8;c4f7
rn3b1r/1pk2B1p/p3Q3/6p1/4PN2/4P3/PPP3PP/R3K2R w KQ -;f4d5;c7d8;e6e8
r4bnr/p2n1k2/1p5p/q1p2Kp1/2P3P1/8/PP2QP1P/RNB2B1R w - -;e2e6;f7g7;e6g6
r1bq3r/ppp2pQp/7n/5P1k/4P3/6P1/PP3K1P/nN3BNR w - -;f1e2;h6g4;e2g4
r1bk3r/ppp2pp1/2n5/2b4p/3N4/P1P5/1P3PqP/RNBQK2R w - -;d4c6;d8e8;d1d8
rnb4r/pp3p1p/1k2pp2/1B6/5Q2/2N5/PP2K1PP/R1B4R w - -;c1e3;b6a5;b2b4,f4a4
rn1q1b1r/pp5p/4bPk1/P5N1/5Q1P/4P3/1P3PP1/R1B1KB1R w KQ -;h4h5;g6h6;g5f3,g5e4,g5e6,g5f7
r2q1b1r/p1pk1pp1/3p4/2p4p/2P1Q3/8/PP2KP1P/RNB2B1R w - -;f1h3;f7f5;h3f5
rnb3nr/p3k1pp/1P2p3/1B1p1p2/3Q4/8/P3K1PP/R1B3NR w - -;d4g7;e7d8;g7c7,g7f8
rn2kb1r/4p1p1/2P2p2/pR2N3/3Q1P1p/2P5/2P3PP/2B1KB1R w Kkq -;b5b8;a8b8;d4d7
rnbq1b1r/p2k3p/1p1P4/4P3/2B1KB1p/8/PPP3P1/R2Q2NR w - -;e5e6;d7e8;d1h5
Rnb3nr/6pp/4p3/1p2qp1Q/1k1Np3/2N1B3/1PK1B1PP/4R3 w - -;d4c6;b8c6;c3a2
r1bq2nr/pp4k1/8/2b1N1pp/3p1p2/3Q1P1P/PPP3PK/RNB2R2 w - -;d3g6;g7f8;g6f7
rnbq3r/pppk1ppp/3b4/3Q4/8/4PN2/PP2KPPP/RNB4R w - -;f3e5;d7e7;d5f7
rnQ2b1N/4k1p1/p2p4/qppPp3/4nP2/2P1P3/PP4PP/RNB1KB1R w KQ b6;h8g6;e7f7;c8e6
r2qkbnr/pp2n3/4Q1b1/4p1Np/6P1/2N1B3/PP2BP1P/R4RK1 w kq -;e2b5;d8d7;e6d7
"""
}
