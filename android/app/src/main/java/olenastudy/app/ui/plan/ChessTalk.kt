package olenastudy.app.ui.plan

import olenastudy.app.domain.chess.OlenaStyle
import olenastudy.app.domain.chess.Piece
import olenastudy.app.domain.chess.PolianaLevel

/**
 * O que a Olena precisa saber da partida para comentar: o último lance, o saldo, os relógios e o clima da jogada. [playerLoss] é
 * quanto o último lance da pessoa custou, em centésimos de peão, e [recapture] diz que a captura foi na casa da captura anterior.
 */
internal class TalkInput(
    val moves: Int,
    val lastSan: String?,
    val lastByPlayer: Boolean,
    val captured: Int,
    val castled: Boolean,
    val promoted: Boolean,
    val inCheck: Boolean,
    val whiteToMove: Boolean,
    val lead: Int,
    val level: PolianaLevel,
    val lastGood: Boolean?,
    val thinking: Boolean,
    val sleepy: Boolean,
    val whiteMs: Long,
    val blackMs: Long,
    val pieces: Int,
    val playerLoss: Int? = null,
    val recapture: Boolean = false,
)

/** Um lance que joga fora quase uma peça inteira. */
private const val BLUNDER = 250

/** Cada momento volta de dois em dois lances: andar de um em um na lista garante que a mesma fala não se repita em seguida. */
private fun say(seed: Int, vararg lines: String): String = lines[Math.floorMod(Math.floorDiv(seed, 2), lines.size)]

/** Verdadeiro em um de cada [n] lances, sempre o mesmo resultado para o mesmo lance. */
private fun sometimes(seed: Int, n: Int): Boolean = Math.floorMod((seed * -1640531527) ushr 13, n) == 0

private fun pieceWord(type: Int) = when (type) {
    Piece.PAWN -> "o peão"
    Piece.KNIGHT -> "o cavalo"
    Piece.BISHOP -> "o bispo"
    Piece.ROOK -> "a torre"
    Piece.QUEEN -> "a dama"
    else -> "a peça"
}

private fun myPiece(type: Int) = when (type) {
    Piece.ROOK, Piece.QUEEN -> "minha " + pieceWord(type).drop(2)
    else -> "meu " + pieceWord(type).drop(2)
}

/**
 * A fala da Olena para o momento da partida. Ela é brincalhona quando ganha, brava quando perde e irônica o tempo todo, mas sempre
 * fala do que acabou de acontecer no tabuleiro. A escolha é fixa por [seed] (o número do lance), então a frase não muda sozinha.
 */
internal fun chessLine(t: TalkInput, seed: Int): String = when {
    t.moves == 0 -> startLine(t.level, seed)
    t.sleepy -> say(
        seed, "Zzz... hã? Ainda é a sua vez?", "Pode pensar. Eu só criei raízes aqui.", "Se demorar mais, eu cobro aluguel dessa cadeira.",
        "Oi? Tem alguém aí? O relógio está correndo, viu?", "Já li um livro inteiro esperando você.",
    )
    t.lastByPlayer -> playerMoveLine(t, seed)
    else -> olenaMoveLine(t, seed)
}

private fun startLine(level: PolianaLevel, seed: Int) = when (level) {
    PolianaLevel.Easy -> say(
        seed, "Você é o amarelo e começa. Prometo não rir. Muito.", "Pode abrir o jogo. Eu só mordo peças.",
        "Vamos lá! Toque numa peça e depois na casa. O resto é sofrimento.", "Seu lance! Dica grátis: o centro. A próxima eu cobro.",
    )
    PolianaLevel.Normal -> say(
        seed, "Olha quem voltou. Trouxe um plano desta vez?", "Seu lance. Eu já escolhi onde pôr o troféu.",
        "Você melhorou. Que chato, agora vou ter que me esforçar.", "Boa sorte! Você vai precisar. Falo com carinho.",
    )
    PolianaLevel.Hard -> say(
        seed, "Hoje eu não vim brincar. Mentira, vim. Com o seu rei.", "Você chegou longe. Pena que eu moro aqui.",
        "Pode começar. Eu espero você se arrepender.", "Sem piedade hoje. Avisei, hein?",
    )
}

/** O que ela diz do lance da pessoa, enquanto pensa na resposta. */
private fun playerMoveLine(t: TalkInput, seed: Int): String {
    val san = t.lastSan.orEmpty()
    val took = myPiece(t.captured)
    val moved = pieceOfNotation(san)
    val bad = t.lastGood == false
    return when {
        t.inCheck -> say(
            seed, "Xeque em MIM? Que audácia.", "Ei! O rei não! Tira a mão dele!", "Xeque? Ah, que fofo. Já resolvo.",
            "Grrr. Anotei o seu nome no meu caderno.", "Calma aí, meu rei estava descansando!",
        )
        t.promoted -> say(seed, "Outra dama?! Uma só já me irritava!", "Eu devia ter parado esse peão. Eu DEVIA.", "Parabéns pela dama nova. Estou ótima. ÓTIMA.")
        t.captured != 0 && bad && (t.playerLoss ?: 0) >= BLUNDER -> say(
            seed, "Pegou $took... e nem viu a armadilha. Hehe.", "Pode ficar com isso. O troco vem já.", "Gulodice tem preço, sabia?",
        )
        t.captured == Piece.QUEEN -> say(seed, "A MINHA DAMA! Agora é pessoal.", "Não. Não, não, não. Minha dama NÃO!", "Você tirou a minha dama. Durma de olho aberto.")
        t.captured != 0 && t.recapture -> say(seed, "Pegou de volta. Justo. Irritante, mas justo.", "Olho por olho, né? Tudo bem, eu gosto de drama.", "Ok, estamos quites. Por enquanto.")
        t.captured != 0 -> say(
            seed, "Ei! ${took.replaceFirstChar { it.uppercase() }} tinha família!", "Devolve $took! Eu estava usando!", "Levou $took. Vou lembrar disso, viu?",
            "Tá. TÁ. Eu nem queria $took mesmo.", "Você se acha, né? Espera a minha vez.",
        )
        t.castled -> say(seed, "Escondeu o rei? Eu sei onde ele mora.", "Roque! Trancou a porta e jogou a chave fora.", "Rei no cofre. Esperto. Odeio quando você faz isso.")
        bad && (t.playerLoss ?: 0) >= BLUNDER -> say(
            seed, "$san? Sério? Vou fingir surpresa.", "Hmm, $san. É presente? Não é meu aniversário.", "Tem certeza? Tarde demais. Já vi tudo.",
            "Obrigada por $san. De coração.",
        )
        bad -> say(seed, "$san... interessante. Interessante PARA MIM.", "Corajoso. Não é o elogio que parece.", "Eu teria jogado outra coisa. Mas eu sou eu.")
        // A nota do lance ainda está sendo feita: ela só murmura, para não dizer uma coisa e trocar logo depois.
        t.lastGood == null -> say(seed, "Hmm...", "Deixa eu ver isso...", "Hum, sei...")
        t.lastGood == true && moved == Piece.QUEEN && t.moves <= 8 -> say(seed, "A dama já saiu? Que pressa é essa?", "Dama passeando tão cedo? Vou pôr meus cavalos para correr.")
        t.lastGood == true && sometimes(seed, 2) -> say(
            seed, "$san é bom. Quem te contou?", "Hum. Não gostei. Quer dizer que foi bom.", "Pare de jogar bem. Está me atrapalhando.",
            "Boa... Digo, que lance horrível. Pode continuar assim.",
        )
        t.blackMs in 1..45_000 -> say(seed, "Meu relógio está acabando e você joga ISSO?", "Sem tempo, sem tempo! A culpa é sua!")
        else -> say(
            seed, "Hmm... estou escolhendo qual maldade fazer.", "Shhh. Gênia trabalhando.", "Pensando... e julgando um pouquinho.",
            "Deixa eu ver onde dói mais.", "Um instante. Estou decidindo se tenho pena.", "$san, é? Já respondo à altura.",
        )
    }
}

/** O que ela diz depois do próprio lance: do que fez, do que a pessoa tinha feito ou de como a partida está. */
private fun olenaMoveLine(t: TalkInput, seed: Int): String {
    val san = t.lastSan.orEmpty()
    val took = pieceWord(t.captured)
    return when {
        t.inCheck && t.captured != 0 -> say(seed, "Comi $took E dei xeque. Dia lindo.", "Xeque, e ainda levei $took de lembrança.")
        t.inCheck -> say(
            seed, "Xeque! Corre, reizinho, corre!", "Xeque. Fuja, bloqueie ou capture. Ou chore.", "Toc, toc. É o xeque.",
            "Xeque! Pode sair do xeque, eu espero. Sorrindo.",
        )
        t.whiteMs in 1..45_000 -> say(seed, "Seu tempo está acabando. Que peninha. Tic, tac.", "Rápido! Eu adoro quando você joga no susto.")
        t.promoted -> say(seed, "Meu peão virou dama. Cresce tão rápido!", "$san. Conheça a minha dama nova. Ela é brava.")
        t.castled -> say(seed, "Roque. Meu rei foi tomar chá. Não perturbe.", "Rei guardado. Agora sobra tempo para incomodar o seu.")
        t.captured == Piece.QUEEN -> say(seed, "Sua dama? Que dama? Não vi dama nenhuma.", "Levei a sua dama. Vou cuidar bem dela. Não vou.", "Nham! Dama é o meu sabor favorito.")
        t.captured != 0 && t.recapture -> say(seed, "Achou que eu ia deixar barato?", "Pegou, levou. $san, com juros.", "Minha vez de pegar $took. Estamos conversados.")
        t.captured != 0 && (t.playerLoss ?: 0) >= BLUNDER -> say(
            seed, "Você deixou $took sozinho no mundo. Eu adotei.".takeIf { t.captured !in listOf(Piece.ROOK, Piece.QUEEN) } ?: "Você deixou $took sozinha no mundo. Eu adotei.",
            "Estava de graça? Porque eu levei $took.", "Peguei $took. Nem precisei me esforçar.",
        )
        t.captured != 0 -> say(
            seed, "Peguei $took. Era importante? Ops.", "$san. Diga adeus, sem drama.", "Hehe. Agora mora comigo.",
            "Levei $took. Nada pessoal. Mentira, é sim.", "Nham. Direto para a coleção.",
        )
        t.lastGood == false -> say(seed, "$san. Foi de propósito. Não me olhe assim.", "Não gostei desse meu lance. Você não viu nada.", "Ok, $san foi feio. Se contar para alguém, eu nego.")
        (t.playerLoss ?: 0) >= BLUNDER -> say(seed, "Você viu o que deixou aí, né? Diz que viu.", "$san. Seu último lance me deixou de bom humor.", "Depois a gente conversa sobre aquele seu lance.")
        t.lead >= 5 && sometimes(seed, 2) -> say(seed, "Você está ganhando. Estou calma. MUITO calma.", "Aproveita a vantagem. Eu adoro uma virada.", "Não comemora ainda. Eu sou teimosa.")
        t.lead <= -5 && sometimes(seed, 2) -> say(seed, "Quer que eu jogue de olhos fechados?", "Tenho mais peças. Quer uma emprestada? Não dou.", "Ainda dá para virar. Eu acho. Não, não acho.")
        t.pieces <= 6 && sometimes(seed, 2) -> say(seed, "Sobrou quase ninguém. Culpa sua. E minha.", "Final! Tire o rei do sofá e ponha para trabalhar.", "Cada lance vale ouro agora. Não gaste à toa.")
        t.moves <= 6 -> say(seed, "$san. Lance de livro. Do meu livro.", "$san. Viu? Centro. Copie, eu deixo.", "Joguei $san. Já está com medo ou espero mais?")
        else -> quietLine(san, seed)
    }
}

/** Um lance tranquilo dela: o comentário combina com a peça que andou. */
private fun quietLine(san: String, seed: Int) = when (pieceOfNotation(san)) {
    Piece.KNIGHT -> say(seed, "$san. Meu cavalo sabe um atalho.", "Pocotó, pocotó. $san.", "$san. Ele anda torto, mas pensa reto.", "Cuidado com o coice: $san.")
    Piece.BISHOP -> say(seed, "$san. De ladinho, sem ninguém notar.", "Meu bispo está de olho em você. $san.", "$san. Na diagonal é mais elegante.")
    Piece.ROOK -> say(seed, "$san. A torre acordou de mau humor.", "Abram caminho: $san.", "$san. Pesada, reta e sem paciência. Como eu.")
    Piece.QUEEN -> say(seed, "$san. A dama veio ver de perto.", "$san. Ela só quer conversar. Só que não.", "Minha dama saiu. Eu me preocuparia.")
    Piece.KING -> say(seed, "$san. Até rei precisa esticar as pernas.", "Meu rei mudou de casa. A vizinhança estava ruim.", "$san. Sem piadas sobre o meu rei.")
    else -> say(seed, "$san. Pequeno, mas metido.", "Meu peão pediu para ir. $san.", "$san. Um passinho para ele, um problema para você.", "$san. Não subestime os baixinhos.")
}

/** O fim da partida: uma fala por resultado, também escolhida entre variações. */
internal fun chessEndLine(kind: String, seed: Int): String = when (kind) {
    "win" -> say(seed, "Você ganhou. O tabuleiro estava torto. Revanche!", "Mate?! Tá. Parabéns. Doeu dizer isso.", "Perdi. Não conte para ninguém. Foi bonito, vai.")
    "loss" -> say(seed, "Xeque-mate! Vou emoldurar essa.", "Mate! Quer ver onde tudo desandou? Eu quero.", "Ganhei! Ai, que surpresa. Nem um pouco.")
    "resign" -> say(seed, "Já vai? Eu estava só aquecendo.", "Desistiu? Aceito. Com um sorriso enorme.", "Fugiu! Volta aqui, eu pego leve. Talvez.")
    "stalemate" -> say(seed, "Afogado! O rei não tem lance: empate. Que raiva.", "Empate por afogamento. Ninguém ri, ninguém chora.")
    "repetition" -> say(seed, "Três vezes a mesma posição? Empate. Que tédio.", "Repetimos tanto que virou empate. Culpa sua.")
    "insufficient" -> say(seed, "Não sobrou peça para dar mate. Comemos tudo. Empate!", "Empate: só os reis e um silêncio estranho.")
    "fifty" -> say(seed, "Cinquenta lances sem nada acontecer. Empate. Que emoção.", "Empate pelos cinquenta lances. Eu envelheci aqui.")
    "timeWin" -> say(seed, "Perdi para o RELÓGIO. Isso nem conta. Tá, conta.", "Meu tempo acabou! Você ganhou. Que raiva desse relógio.")
    "timeLoss" -> say(seed, "Seu tempo acabou. Eu avisei. Tic, tac.", "O relógio ganhou de você. Eu só assisti, sorrindo.")
    else -> ""
}

/** O nome da abertura, dito quando a partida entra nela. */
internal fun openingLine(name: String, seed: Int): String = say(
    seed, "$name! Andou estudando, é?", "Olha só, $name. Que chique.", "$name. Conheço de cor, viu?",
)

/** Quando a pessoa toca numa peça que não tem para onde ir. */
internal fun stuckLine(seed: Int): String = say(seed, "Essa aí não tem para onde ir. Tente outra.", "Pode insistir. Ela não vai sair daí.", "Essa peça está presa. Eu acho graça.")

/** As falas próprias de cada estilo: na abertura e, de vez em quando, depois de um lance tranquilo dela. Nulo quando não há o que dizer. */
internal fun styleLine(style: OlenaStyle, t: TalkInput, seed: Int): String? {
    if (t.thinking || t.sleepy || t.inCheck) return null
    val start = t.moves == 0
    if (start && !sometimes(seed, 2)) return null
    if (!start && (t.lastByPlayer || t.captured != 0 || t.castled || t.promoted || t.lastGood == false || (t.playerLoss ?: 0) >= BLUNDER || !sometimes(seed, 4))) return null
    val san = t.lastSan.orEmpty()
    return when (style) {
        OlenaStyle.Balanced -> null
        OlenaStyle.Attack ->
            if (start) say(seed, "Hoje eu acordei com vontade de caçar reis.", "Tranque bem o seu castelo. Eu trouxe um martelo.")
            else say(seed, "$san. Seu rei está suando ou é impressão?", "$san. Vim fazer uma visita. Sem avisar.", "Mais uma peça na festa: $san. Você é o bolo.")
        OlenaStyle.Defense ->
            if (start) say(seed, "Hoje eu só defendo. Boa sorte com a muralha.", "Pode atacar. Vou assistir daqui do meu castelo.")
            else say(seed, "$san. Bata na porta. Ninguém vai abrir.", "Sem pressa: $san. Você cansa primeiro.", "$san. Minha muralha manda lembranças.")
        OlenaStyle.Trades ->
            if (start) say(seed, "Hoje eu quero trocar figurinhas. Digo, peças.", "Peça demais nesse tabuleiro. Vamos faxinar?")
            else say(seed, "$san. Topa uma troca? Não olhe o preço.", "$san. Quanto menos peças, menos bagunça.")
    }
}
