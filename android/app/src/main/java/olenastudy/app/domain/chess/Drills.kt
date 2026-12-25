package olenastudy.app.domain.chess

/** Um passo da demonstração: o lance que a Olena joga sozinha no tabuleiro e o que ela diz enquanto isso. */
class DrillStep(val move: String, val say: String)

/**
 * Uma demonstração e um exercício no tabuleiro ligados a um assunto do xadrez. A Olena mostra um exemplo ([demoFen] e [demo]) e
 * depois a pessoa joga, numa posição parecida ([fen]), um dos lances de [solutions] (escritos de-para, como "e2e4"). Sempre jogam as
 * peças amarelas (brancas) e promoção vira dama. [mate] diz que o lance certo termina em xeque-mate.
 */
class ChessDrill(
    val topic: String,
    val title: String,
    val prompt: String,
    val fen: String,
    val solutions: List<String>,
    why: String,
    val mate: Boolean = false,
    val demoFen: String? = null,
    val demo: List<DrillStep> = emptyList(),
    /** O porquê calculado do tabuleiro, só quando for preciso mostrar. */
    whyOf: (() -> String)? = null,
    /** Nos mates de dois lances: a resposta das pretas e o exercício que termina, contados só na hora de jogar. */
    follow: (() -> Pair<String, ChessDrill>)? = null,
) {
    val why: String by lazy { whyOf?.invoke() ?: why }
    val twoMoves: Boolean = follow != null
    private val after: Pair<String, ChessDrill>? by lazy { follow?.invoke() }
    val reply: String? get() = after?.first
    val next: ChessDrill? get() = after?.second
}

object ChessDrills {
    private val all = listOf(
        // O tabuleiro e as peças
        ChessDrill("O tabuleiro e as peças", "O cavalo anda em L", "Mova o cavalo da casa g1 para f3.", Position.START_FEN, listOf("g1f3"),
            "O cavalo anda em L: duas casas numa direção e uma para o lado. Ele é a única peça que pula sobre as outras.",
            demoFen = Position.START_FEN, demo = listOf(DrillStep("b1c3", "Olha o cavalo: duas casas para frente e uma para o lado."), DrillStep("b8c6", "As pretas fazem o mesmo do outro lado."))),
        ChessDrill("O tabuleiro e as peças", "O primeiro lance", "O peão pode andar duas casas no primeiro lance. Avance o peão do rei, da casa e2.", Position.START_FEN, listOf("e2e4"),
            "No primeiro lance, cada peão pode andar uma ou duas casas. O peão do rei no centro abre caminho para as outras peças.",
            demoFen = Position.START_FEN, demo = listOf(DrillStep("d2d4", "O peão da dama anda duas casas e toma conta do centro."))),
        // Movimento das peças
        ChessDrill("Movimento das peças", "A torre em linha reta", "A torre anda em linha reta. Capture o peão preto com ela.", "4k3/p7/8/8/8/8/8/R3K3 w - - 0 1", listOf("a1a7"),
            "A torre anda em linha reta, na fileira ou na coluna, e captura a peça que encontra no fim do caminho.",
            demoFen = "4k3/8/8/8/8/8/8/R3K3 w - - 0 1", demo = listOf(DrillStep("a1a6", "A torre sobe a coluna inteira, sem pular nada."))),
        ChessDrill("Movimento das peças", "O bispo na diagonal", "O bispo anda na diagonal. Capture o peão preto com ele.", "4k3/8/8/4p3/8/8/8/B3K3 w - - 0 1", listOf("a1e5"),
            "O bispo anda nas diagonais e fica sempre na mesma cor de casa. Aqui ele captura o peão no fim da diagonal.",
            demoFen = "4k3/8/8/8/8/8/8/B3K3 w - - 0 1", demo = listOf(DrillStep("a1d4", "O bispo corre pela diagonal, quantas casas quiser."))),
        // Xeque e xeque-mate
        ChessDrill("Xeque e xeque-mate", "O mate do corredor", "As pretas estão presas atrás dos próprios peões. Dê xeque-mate com a torre.", "6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1", listOf("a1a8"),
            "Os peões do próprio rei fecham as casas de fuga. A torre dá xeque na última fileira e ninguém consegue bloquear: é xeque-mate.", true,
            demoFen = "7k/5ppp/8/8/8/8/8/3R2K1 w - - 0 1", demo = listOf(DrillStep("d1d8", "A torre vai à última fileira. O rei tem os próprios peões na frente e não tem para onde fugir: xeque-mate!"))),
        ChessDrill("Xeque e xeque-mate", "O mate do pastor", "A dama e o bispo miram o mesmo ponto fraco. Dê xeque-mate na casa f7.", "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4", listOf("h5f7"),
            "A casa f7 só é guardada pelo rei. A dama captura ali protegida pelo bispo, o rei não pode capturar e não tem casa livre: xeque-mate.", true),
        // Regras especiais
        ChessDrill("Regras especiais", "O roque", "O rei e a torre podem se mexer juntos uma vez na partida. Faça o roque.", "r3k2r/pppqbppp/2np1n2/4p3/4P3/2NP1N2/PPPQBPPP/R3K2R w KQkq - 0 1", listOf("e1g1", "e1c1"),
            "No roque, o rei anda duas casas para o lado e a torre pula para o outro lado dele. Só vale se as casas entre eles estiverem vazias e o rei não passar por xeque."),
        ChessDrill("Regras especiais", "O en passant", "O peão preto acabou de andar duas casas ao lado do seu. Capture ele en passant.", "4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1", listOf("e5d6"),
            "Quando um peão anda duas casas e para ao lado de um peão adversário, este pode capturá-lo como se tivesse andado só uma. Só vale no lance seguinte."),
        ChessDrill("Regras especiais", "A promoção", "O peão chegou perto da última fileira. Leve ele até lá e vire dama.", "8/P6k/8/8/8/8/8/K7 w - - 0 1", listOf("a7a8"),
            "Um peão que chega à última fileira se transforma em outra peça, quase sempre uma dama, a mais forte."),
        // Valor das peças
        ChessDrill("Valor das peças", "Peça grátis", "Há uma dama preta sem proteção. Capture ela com o cavalo.", "4k3/8/8/3q4/8/2N5/8/4K3 w - - 0 1", listOf("c3d5"),
            "A dama vale 9 pontos e o cavalo 3. Capturar uma peça sem proteção é ganhar material de graça."),
        ChessDrill("Valor das peças", "Peão por torre", "Um peão seu ataca uma torre. Capture ela: uma troca ótima.", "4k3/8/8/2r5/3P4/8/8/4K3 w - - 0 1", listOf("d4c5"),
            "O peão vale 1 e a torre 5. Trocar um peão por uma torre rende 4 pontos de vantagem."),
        // Notação algébrica
        ChessDrill("Notação algébrica", "Jogue e4", "Em notação, \"e4\" quer dizer: o peão vai para a casa e4. Jogue e4.", Position.START_FEN, listOf("e2e4"),
            "A letra é a coluna e o número é a fileira. Sem letra de peça na frente, quem anda é o peão."),
        ChessDrill("Notação algébrica", "Jogue Cf3", "Em notação, \"Cf3\" quer dizer: o cavalo vai para a casa f3. Jogue Cf3.", "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq e6 0 2", listOf("g1f3"),
            "A letra C é o cavalo. Em português: R rei, D dama, T torre, B bispo e C cavalo."),
        // Princípios da abertura
        ChessDrill("Princípios da abertura", "Desenvolva uma peça", "Na abertura, tire as peças de casa. Desenvolva um cavalo ou um bispo.", "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq e6 0 2", listOf("g1f3", "b1c3", "f1c4"),
            "Cavalos e bispos devem sair cedo para o centro. Peças paradas em casa não ajudam no jogo."),
        ChessDrill("Princípios da abertura", "Domine o centro", "Brigue pelo centro: avance o peão da dama duas casas.", "r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 2 3", listOf("d2d4"),
            "Os peões e as peças no centro controlam mais casas. Quem manda no centro joga com mais espaço."),
        // Mates básicos
        ChessDrill("Mates básicos", "O mate da escada", "Duas torres dão mate em escadinha. Dê xeque-mate com a torre da primeira fileira.", "7k/R7/8/8/8/8/8/1R4K1 w - - 0 1", listOf("b1b8"),
            "Uma torre fecha a sétima fileira e a outra dá xeque na oitava. O rei não escapa: é o mate da escada.", true,
            demoFen = "6k1/1R6/8/8/8/8/R7/6K1 w - - 0 1", demo = listOf(DrillStep("a2a8", "A torre da fileira de baixo dá xeque na última. A outra já fechava a sétima: xeque-mate!"))),
        ChessDrill("Mates básicos", "Dama com rei", "A dama dá mate quando o rei ajuda. Dê xeque-mate na casa g7.", "7k/5K2/6Q1/8/8/8/8/8 w - - 0 1", listOf("g6g7"),
            "A dama protegida pelo rei dá xeque encostada no rei adversário, que não pode capturá-la e não tem casa livre.", true),
        // Garfo e cravada
        ChessDrill("Garfo e cravada", "O garfo do cavalo", "Um cavalo pode atacar duas peças ao mesmo tempo. Dê um garfo no rei e na torre.", "r3k3/8/8/3N4/8/8/8/4K3 w - - 0 1", listOf("d5c7"),
            "No garfo, uma peça ataca duas ao mesmo tempo. O rei precisa sair do xeque e você captura a torre no lance seguinte.",
            demoFen = "4k2r/8/8/5N2/8/8/8/4K3 w - - 0 1", demo = listOf(DrillStep("f5g7", "O cavalo vai à casa g7: ataca o rei e a torre juntos. O rei foge e a torre cai."))),
        ChessDrill("Garfo e cravada", "A cravada", "O cavalo preto está na frente do rei. Crave ele com o bispo.", "4k3/3n4/8/8/8/8/8/4KB2 w - - 0 1", listOf("f1b5"),
            "Cravar é prender uma peça na frente de outra mais valiosa. O cavalo não pode sair, senão o rei fica em xeque."),
        // Empates
        ChessDrill("Empates", "Afogamento: cuidado", "O rei preto não tem lance. Se você errar, é empate. Dê xeque-mate.", "k7/8/1K6/8/8/8/8/7Q w - - 0 1", listOf("h1h8"),
            "Sem xeque e sem lance legal, o jogo empata por afogamento. Antes de jogar, confira se o rei adversário fica em xeque.", true),
        ChessDrill("Empates", "Mate com dama", "O rei preto está no canto. Dê xeque-mate sem afogar ele.", "7k/8/5K2/8/8/8/8/6Q1 w - - 0 1", listOf("g1g7"),
            "A dama protegida pelo rei dá mate no canto. Se ela ficasse longe, o rei sem lances empataria a partida.", true),
        // Finais básicos
        ChessDrill("Finais básicos", "Vire dama", "O rei preto está longe. Leve o peão à última fileira.", "8/4P1k1/8/8/8/8/8/4K3 w - - 0 1", listOf("e7e8"),
            "Nos finais, um peão que chega à última fileira vira dama e quase sempre decide a partida."),
        ChessDrill("Finais básicos", "O peão decisivo", "Um peão na sétima fileira vale quase uma dama. Promova ele.", "6k1/3P4/8/8/8/8/8/6K1 w - - 0 1", listOf("d7d8"),
            "Quando o rei adversário está longe do peão, a promoção é inevitável."),
        // Estrutura de peões
        ChessDrill("Estrutura de peões", "Peão passado", "Seu peão não tem peão adversário na frente. Avance ele com segurança.", "8/8/5k2/3P4/8/8/8/4K3 w - - 0 1", listOf("d5d6"),
            "Um peão passado, sem peões adversários no caminho, é uma força. O rei dele está longe e não alcança o peão."),
        ChessDrill("Estrutura de peões", "Ganhe um peão", "Um peão seu ataca dois peões pretos. Capture um deles.", "4k3/8/8/8/2p1p3/3P4/8/4K3 w - - 0 1", listOf("d3c4", "d3e4"),
            "Peões capturam na diagonal. Cuidar dos peões, os seus e os do adversário, ganha jogos."),
        // Estratégia e plano
        ChessDrill("Estratégia e plano", "Coluna aberta", "Uma coluna sem peões é uma estrada para a torre. Coloque a torre numa coluna aberta.", "4k3/pp3ppp/8/8/8/8/PP3PPP/R3K3 w - - 0 1", listOf("a1c1", "a1d1"),
            "As torres trabalham melhor em colunas abertas, de onde pressionam o campo do adversário."),
        ChessDrill("Estratégia e plano", "Cavalo no centro", "Um cavalo no centro ataca mais casas. Leve o cavalo ao centro.", "4k3/8/8/8/8/5N2/8/4K3 w - - 0 1", listOf("f3e5", "f3d4"),
            "No centro, o cavalo controla até oito casas. Na borda, só duas ou três."),
        // Ataque duplo e descoberto
        ChessDrill("Ataque duplo e descoberto", "Xeque descoberto", "O bispo está na frente da torre. Capture a dama preta e descubra um xeque.", "4k3/7q/8/8/4B3/8/8/4R1K1 w - - 0 1", listOf("e4h7"),
            "Ao mover o bispo, a torre passa a dar xeque ao rei. O adversário precisa se defender e você leva a dama.", false,
            demoFen = "4k3/8/8/8/4B3/8/8/4R1K1 w - - 0 1", demo = listOf(DrillStep("e4a8", "O bispo sai da frente e a torre descobre um xeque. Dois ataques de uma vez."))),
        ChessDrill("Ataque duplo e descoberto", "Descoberto na torre", "O bispo ataca uma torre e, ao sair, descobre o xeque. Capture a torre.", "r3k3/8/8/8/4B3/8/8/4R1K1 w - - 0 1", listOf("e4a8"),
            "A peça que se move ataca uma coisa e libera o ataque da outra. É o ataque descoberto."),
        // Mais exercícios: cada assunto fecha com quatro.
        ChessDrill("O tabuleiro e as peças", "A torre anda reto", "Mova a torre pela coluna a, quantas casas quiser.", "4k3/8/8/8/8/8/8/R3K3 w - - 0 1", listOf("a1a2", "a1a3", "a1a4", "a1a5", "a1a6", "a1a7", "a1a8"),
            "A torre anda em linha reta, na coluna ou na fileira, e pode ir quantas casas quiser enquanto o caminho estiver livre."),
        ChessDrill("O tabuleiro e as peças", "O bispo das casas claras", "O bispo de f1 anda em casas claras. Leve ele até c4.", "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq e6 0 2", listOf("f1c4"),
            "Cada bispo fica sempre na mesma cor de casa. O de f1 anda só pelas casas claras, e na diagonal."),
        ChessDrill("Movimento das peças", "O cavalo captura", "O cavalo pula em L. Capture o peão preto com ele.", "4k3/8/5p2/8/4N3/8/8/4K3 w - - 0 1", listOf("e4f6"),
            "O cavalo captura a peça que está na casa onde ele pousa, sem importar o que há no caminho."),
        ChessDrill("Movimento das peças", "A dama em coluna", "A dama anda como a torre e o bispo. Capture o peão preto na coluna d.", "4k3/8/8/8/3p4/8/8/3QK3 w - - 0 1", listOf("d1d4"),
            "A dama junta os movimentos da torre e do bispo. Aqui ela usa o de torre, em linha reta."),
        ChessDrill("Xeque e xeque-mate", "Dê um xeque", "Dê um xeque no rei preto com o bispo.", "4k3/8/8/8/8/8/8/4KB2 w - - 0 1", listOf("f1b5"),
            "Xeque é um ataque ao rei. O bispo na diagonal b5 a e8 ataca o rei, e o adversário tem de responder."),
        ChessDrill("Xeque e xeque-mate", "Mate com a dama", "A dama também dá o mate do corredor. Dê xeque-mate.", "6k1/5ppp/8/8/8/8/Q7/4K3 w - - 0 1", listOf("a2a8"),
            "A dama chega à última fileira e o rei, cercado pelos próprios peões, não tem para onde ir.", true),
        ChessDrill("Regras especiais", "O roque grande", "Faça o roque do lado da dama: o rei anda duas casas para a esquerda.", "r3kb1r/pppq1ppp/2n2n2/3pp3/3P1B2/2N2N2/PPPQPPPP/R3KB1R w KQkq - 0 1", listOf("e1c1"),
            "No roque grande, o rei vai para c1 e a torre da dama vai para d1. As casas entre eles precisam estar vazias."),
        ChessDrill("Regras especiais", "En passant do outro lado", "O peão preto andou duas casas ao lado do seu. Capture en passant.", "4k3/8/8/2Pp4/8/8/8/4K3 w - d6 0 1", listOf("c5d6"),
            "O en passant vale para os dois lados, e só no lance logo depois de o peão adversário andar duas casas."),
        ChessDrill("Valor das peças", "Cavalo por torre", "Há uma torre preta ao alcance do cavalo. Capture ela.", "4k3/8/8/3r4/8/2N5/8/4K3 w - - 0 1", listOf("c3d5"),
            "A torre vale 5 e o cavalo 3. Ganhar uma torre por um cavalo é vantagem de dois pontos."),
        ChessDrill("Valor das peças", "Bispo pega a dama", "O bispo ataca a dama preta. Capture ela!", "4k3/8/8/2q5/8/8/5B2/4K3 w - - 0 1", listOf("f2c5"),
            "A dama vale 9 pontos. Capturá-la com uma peça de 3 é uma das melhores trocas do jogo."),
        ChessDrill("Notação algébrica", "Jogue Bc4", "\"Bc4\" quer dizer: o bispo vai para a casa c4. Jogue Bc4.", "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq e6 0 2", listOf("f1c4"),
            "A letra B é o bispo, a letra c é a coluna e o número 4 é a fileira."),
        ChessDrill("Notação algébrica", "Jogue O-O", "\"O-O\" é o roque pequeno, do lado do rei. Faça o roque.", "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 6 5", listOf("e1g1"),
            "O-O é o roque do lado do rei, e O-O-O é o do lado da dama."),
        ChessDrill("Princípios da abertura", "Rei seguro", "Seu rei ainda está no centro. Coloque ele em segurança com o roque.", "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/3P1N2/PPP2PPP/RNBQK2R w KQkq - 0 5", listOf("e1g1"),
            "Fazer o roque cedo tira o rei do centro e coloca a torre em jogo."),
        ChessDrill("Princípios da abertura", "Mais um bispo", "Desenvolva o bispo do rei: tire ele de casa.", "rnbqkbnr/ppp2ppp/3p4/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 0 3", listOf("f1c4", "f1e2", "f1b5"),
            "Os bispos devem sair cedo, apontando para o centro e para o lado do rei adversário."),
        ChessDrill("Mates básicos", "Escada com duas torres", "Uma torre fecha a sétima fileira. Dê o mate com a outra.", "6k1/R7/8/8/8/8/8/1R4K1 w - - 0 1", listOf("b1b8"),
            "A torre da sétima fileira cobre as casas de fuga e a outra dá xeque na oitava: o mate da escada.", true),
        ChessDrill("Mates básicos", "Dama e rei no canto", "A dama protegida pelo rei dá mate no canto. Encontre o lance.", "k7/2K5/1Q6/8/8/8/8/8 w - - 0 1", listOf("b6b7"),
            "A dama encostada no rei, protegida pelo rei, não pode ser capturada e cobre todas as casas de fuga.", true),
        ChessDrill("Garfo e cravada", "O garfo na dama e na torre", "Um cavalo pode atacar a dama e a torre juntas. Encontre a casa.", "k2q3r/8/8/4N3/8/8/8/4K3 w - - 0 1", listOf("e5f7"),
            "O cavalo em f7 ataca d8 e h8 ao mesmo tempo. O adversário só salva uma das duas peças."),
        ChessDrill("Garfo e cravada", "Cravar a dama", "A dama preta está na frente do rei. Crave ela com o bispo.", "4k3/3q4/8/8/P7/8/8/4KB2 w - - 0 1", listOf("f1b5"),
            "O bispo em b5 crava a dama: se ela sair da diagonal, o rei fica exposto. O peão em a4 protege o bispo."),
        ChessDrill("Empates", "Mate, não afogamento", "O rei preto está no canto. Dê xeque-mate e não afogue ele.", "k7/2Q5/1K6/8/8/8/8/8 w - - 0 1", listOf("c7a7", "c7b7"),
            "Os dois lances dão mate porque o rei branco protege a dama. Um lance sem xeque deixaria o rei sem casas e empataria.", true),
        ChessDrill("Empates", "Dama longe do rei", "A dama precisa chegar de longe. Dê o mate na casa f8.", "7k/8/6K1/8/8/8/8/5Q2 w - - 0 1", listOf("f1f8"),
            "A dama dá xeque na última fileira e o rei branco cobre g7 e h7: xeque-mate.", true),
        ChessDrill("Finais básicos", "O rei captura", "No final, o rei também ataca. Capture o peão preto com o rei.", "8/8/8/8/3p4/4K3/8/6k1 w - - 0 1", listOf("e3d4"),
            "Sem muitas peças, o rei vira uma peça forte. Ele captura o peão que não está protegido."),
        ChessDrill("Finais básicos", "Rei e torre", "Rei e torre também dão mate. Dê o xeque-mate na última fileira.", "7k/8/6K1/8/8/8/8/R7 w - - 0 1", listOf("a1a8"),
            "O rei branco cobre g7 e h7 e a torre dá xeque na fileira 8: o rei preto não escapa.", true),
        ChessDrill("Estrutura de peões", "Capture no centro", "Seu peão pode capturar no centro. Faça isso.", "4k3/8/8/3p4/4P3/3P4/8/4K3 w - - 0 1", listOf("e4d5"),
            "Peões capturam na diagonal. Trocar peões abre linhas para as peças."),
        ChessDrill("Estrutura de peões", "O peão isolado", "O peão preto em c4 está isolado, sem peões amigos por perto. Capture ele com a torre.", "4k3/8/8/8/2p5/8/8/2R1K3 w - - 0 1", listOf("c1c4"),
            "Um peão isolado é difícil de defender e vira alvo para as peças."),
        ChessDrill("Estratégia e plano", "Torre na sétima", "Leve a torre à sétima fileira, onde ela ataca os peões do adversário.", "4k3/pp3ppp/8/8/8/8/8/R3K3 w - - 0 1", listOf("a1a7"),
            "Uma torre na sétima fileira ataca os peões pelo lado e prende o rei na última."),
        ChessDrill("Estratégia e plano", "Ganhe espaço", "Avance o peão para ganhar espaço no centro.", "4k3/8/8/8/3P4/8/8/4K3 w - - 0 1", listOf("d4d5"),
            "Mais espaço dá mais lances às suas peças e menos ao adversário."),
        ChessDrill("Ataque duplo e descoberto", "Xeque duplo", "O bispo sai da frente e dá xeque ao mesmo tempo que a torre. Faça o xeque duplo.", "4k3/8/8/8/4B3/8/8/4R1K1 w - - 0 1", listOf("e4g6"),
            "No xeque duplo, duas peças atacam o rei de uma vez. Só o rei pode se mover."),
        ChessDrill("Ataque duplo e descoberto", "O garfo do peão", "O peão pode atacar duas peças de uma vez. Avance ele.", "1k6/8/8/3r1n2/8/4P3/8/4K3 w - - 0 1", listOf("e3e4"),
            "Em e4 o peão ataca d5 e f5. O adversário não consegue salvar as duas peças."),
    )

    // Mais formas de mate. Cada posição base é um mate em um lance; as versões espelhadas (outro lado, de cabeça para baixo e girada)
    // são o mesmo mate visto de outro canto, o que muda o olhar sem mudar a regra. Posições com peões só espelham nas colunas.
    private class MateBase(val title: String, val prompt: String, val fen: String, val solution: String, val why: String, val pawns: Boolean)

    private val mateBases = listOf(
        MateBase("Dama e rei na sétima", "A dama protegida pelo rei dá xeque-mate no rei do canto. Encontre o lance.", "7k/Q7/6K1/8/8/8/8/8 w - - 0 1", "a7g7", "A dama encostada no rei, protegida pelo rei, cobre todas as casas de fuga.", false),
        MateBase("Dama na borda", "A dama sobe até a última fileira e o rei ajuda de perto. Dê o mate.", "3k4/8/3K4/8/8/8/8/Q7 w - - 0 1", "a1a8", "O rei branco cobre as casas da frente e a dama cobre a fileira: xeque-mate.", false),
        MateBase("Rei e torre", "Rei e torre dão mate na borda. Encontre o lance da torre.", "4k3/8/4K3/8/8/8/8/R7 w - - 0 1", "a1a8", "O rei branco, em oposição, cobre as três casas da frente e a torre dá o xeque na borda.", false),
        MateBase("Dama no centro da coluna", "A dama chega encostada no rei, protegida pelo rei. Dê xeque-mate.", "4k3/8/5K2/8/8/8/8/4Q3 w - - 0 1", "e1e7", "A dama protegida pelo rei não pode ser capturada e cobre todas as casas de fuga.", false),
        MateBase("Dama na primeira fileira", "A dama dá o xeque na fileira do rei preto, com o rei branco guardando as casas de cima.", "8/8/8/7Q/8/3K4/8/3k4 w - - 0 1", "h5h1", "O rei branco cobre as casas da frente do rei preto e a dama cobre a fileira.", false),
        MateBase("Duas torres no canto", "Uma torre fecha a sétima fileira. Dê o xeque-mate com a outra.", "k7/7R/8/8/8/8/8/6RK w - - 0 1", "g1g8", "Uma torre cobre a fileira de cima e a outra dá xeque na última: o mate da escada.", false),
        MateBase("Escada com a torre da ponta", "Duas torres em escada. Encontre o lance que termina o jogo.", "7k/1R6/8/8/8/8/8/R5K1 w - - 0 1", "a1a8", "A torre da sétima fileira cobre as fugas e a outra dá o xeque na oitava.", false),
        MateBase("Mate árabe", "A torre encosta no rei, protegida pelo cavalo. Dê o mate.", "7k/8/5N2/8/8/8/7R/6K1 w - - 0 1", "h2h7", "O cavalo protege a torre e cobre a casa de fuga; o rei não escapa. É o mate árabe.", false),
        MateBase("Mate das ombreiras", "As torres pretas atrapalham o próprio rei. A dama, protegida pelo cavalo, dá o mate.", "3rkr2/8/8/3N4/8/8/4Q3/6K1 w - - 0 1", "e2e7", "As torres são as ombreiras do rei e fecham as casas de fuga. A dama protegida pelo cavalo dá o mate.", false),
        MateBase("Corredor com torre", "A torre preta guarda a fileira, mas a sua captura dá mate. Encontre o lance.", "3r2k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1", "d1d8", "Ao capturar a torre, a sua torre dá xeque e os peões do rei fecham a fuga.", true),
        MateBase("Corredor com dama", "Os peões prendem o rei preto na última fileira. Dê o mate com a dama.", "6k1/5ppp/8/8/8/8/5PPP/1Q4K1 w - - 0 1", "b1b8", "A dama chega à última fileira e ninguém bloqueia nem captura.", true),
        MateBase("Corredor pela coluna e", "A torre vai até a última fileira pela coluna do meio. Dê o mate.", "6k1/5ppp/8/8/8/8/5PPP/4R1K1 w - - 0 1", "e1e8", "A torre chega à última fileira e o rei fica preso pelos próprios peões.", true),
        MateBase("Mate sufocado", "O rei preto está cercado pelas próprias peças. Um cavalo dá o mate.", "6rk/6pp/8/6N1/8/8/8/6K1 w - - 0 1", "g5f7", "Torre e peões fecham todas as casas do rei, e o cavalo dá o xeque que ninguém desfaz.", true),
        MateBase("Mate de Anastácia", "O cavalo prende o rei no canto e a torre dá o xeque na coluna. Encontre o lance.", "8/4N1pk/8/8/8/8/6K1/R7 w - - 0 1", "a1h1", "O cavalo cobre as duas casas de fuga e o peão fecha a terceira; a torre dá o mate na coluna.", true),
        MateBase("Promoção com mate", "O peão sobe e vira dama dando xeque-mate. Qual é o lance?", "6k1/4PPpp/8/8/8/8/8/6K1 w - - 0 1", "f7f8", "A nova dama é protegida pelo outro peão, o rei não captura e os peões pretos fecham a fuga.", true),
    )

    private fun flipFen(fen: String, files: Boolean, ranks: Boolean): String {
        val parts = fen.split(" ")
        var rows = parts[0].split("/").map { row -> buildString { for (c in row) if (c.isDigit()) repeat(c - '0') { append('.') } else append(c) } }
        if (files) rows = rows.map { it.reversed() }
        if (ranks) rows = rows.reversed()
        val placement = rows.joinToString("/") { row ->
            buildString {
                var run = 0
                for (c in row) if (c == '.') run++ else { if (run > 0) { append(run); run = 0 }; append(c) }
                if (run > 0) append(run)
            }
        }
        return (listOf(placement) + parts.drop(1)).joinToString(" ")
    }

    private fun flipMove(move: String, files: Boolean, ranks: Boolean): String {
        fun square(s: String) = (if (files) ('a' + (7 - (s[0] - 'a'))) else s[0]).toString() + (if (ranks) ('1' + (7 - (s[1] - '1'))) else s[1]).toString()
        return square(move.substring(0, 2)) + square(move.substring(2, 4))
    }

    private val mates: List<ChessDrill> = mateBases.flatMap { base ->
        val flips = if (base.pawns) listOf(Triple(false, false, ""), Triple(true, false, " (outro lado)"))
        else listOf(Triple(false, false, ""), Triple(true, false, " (outro lado)"), Triple(false, true, " (de cabeça para baixo)"), Triple(true, true, " (girado)"))
        flips.map { (files, ranks, label) ->
            ChessDrill("Mates básicos", base.title + label, base.prompt, flipFen(base.fen, files, ranks), listOf(flipMove(base.solution, files, ranks)),
                base.why + if (label.isEmpty()) "" else " É o mesmo mate, visto do outro lado do tabuleiro.", true)
        }
    }

    val topics: Set<String> = all.map { it.topic }.toSet()

    fun of(topic: String): List<ChessDrill> = (all + mates).filter { it.topic == topic }

    /** O exercício do círculo [step] (0 a 2) de uma aula, ou nulo se o assunto não tiver. [seed] gira o primeiro entre as estradas. */
    fun pick(topic: String, step: Int, seed: Int): ChessDrill? {
        val list = of(topic)
        if (list.isEmpty()) return null
        // Um exercício por círculo, sem repetir dentro da estrada: assunto com dois exercícios usa só os dois primeiros círculos.
        if (step >= list.size) return null
        return list[(seed.coerceAtLeast(0) + step) % list.size]
    }

    val allDrills: List<ChessDrill> get() = all + mates
}
