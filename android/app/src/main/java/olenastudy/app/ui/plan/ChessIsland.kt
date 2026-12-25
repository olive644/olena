package olenastudy.app.ui.plan

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import olenastudy.app.R
import olenastudy.app.domain.chess.ChessDrill
import olenastudy.app.domain.chess.ChessDrills
import olenastudy.app.domain.chess.ChessElo
import olenastudy.app.domain.chess.ChessRanks
import olenastudy.app.domain.chess.ChessWinTiers
import olenastudy.app.domain.chess.Move
import olenastudy.app.domain.chess.Piece
import olenastudy.app.domain.chess.PolianaLevel
import olenastudy.app.domain.chess.Position
import olenastudy.app.domain.chess.Sq
import olenastudy.app.domain.chess.san
import olenastudy.app.sound.CuePlayer
import olenastudy.app.sound.rememberCuePlayer
import olenastudy.app.ui.LocalReduceMotion
import olenastudy.app.ui.ManropeFamily
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.components.PaperButton
import olenastudy.app.ui.components.PaperButtonStyle
import olenastudy.app.data.practice.practiceStorage
import olenastudy.app.domain.chess.ChessAchievements
import olenastudy.app.domain.chess.ChessGameFacts
import olenastudy.app.domain.chess.GameFacts
import olenastudy.app.domain.chess.ChessMistake
import olenastudy.app.domain.chess.ChessMistakes
import olenastudy.app.domain.chess.ChessRecord
import olenastudy.app.domain.chess.ChessStats
import olenastudy.app.domain.chess.DailyPuzzle
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.isActive
import olenastudy.app.domain.chess.ChessTally
import olenastudy.app.domain.practice.PracticeActivities
import olenastudy.app.ui.screens.profileAction

/** Uma partida guardada: o resultado (1 vitória, 0 empate, -1 derrota), a força da Olena (Elo), os lances, o Elo depois e o XP. */
internal class ChessGameRecord(val result: Int, val rating: Int, val moves: String, val date: Long, val eloAfter: Int, val eloDelta: Int, val xp: Int)

/** O que a pessoa já fez na ilha de xadrez (Elo, XP, vitórias, mates aprendidos e partidas), guardado neste aparelho e enviado para a conta ([export], [adopt]). */
internal class ChessIslandStore(context: Context) : olenastudy.app.data.account.ChessSyncLocal {
    private val appContext = context.applicationContext
    private val prefs = context.getSharedPreferences(ChessAccount.file(context), Context.MODE_PRIVATE)
    val elo: Int get() = prefs.getInt("elo", ChessElo.START)
    val xp: Int get() = prefs.getInt("xp", 0)

    /** Vitórias de sempre. O histórico guarda só as últimas 20 partidas, então o total vive em contadores próprios (e parte do histórico em quem já jogava). */
    val wins: Int get() = maxOf(prefs.getInt("wins_total", 0), history().count { it.result > 0 })

    /** Partidas terminadas contra a Olena, de sempre. */
    val games: Int get() = maxOf(prefs.getInt("games_total", 0), history().size)

    /** O maior Elo já alcançado: descer depois não desfaz a conquista. */
    val peakElo: Int get() = maxOf(prefs.getInt("peak_elo", 0), elo)

    /** Mates aprendidos nos treinos que contam para o Livro de mates. */
    val matesLearned: Int get() = learned().let { set -> mateDrills().count { key(it) in set } }

    private val factKeys = listOf("f_checkmate", "f_castle", "f_promotion", "f_fork", "f_pin", "f_defense", "f_opening", "f_endgame")

    private fun factList(f: GameFacts) = listOf(f.mate, f.castled, f.promoted, f.forked, f.pinned, f.comeback, f.cleanOpening, f.endgameWin)

    /** Quem já jogava: conta uma vez, a partir das últimas 20 partidas guardadas, os fatos que as conquistas de tática pedem. */
    @Synchronized
    private fun ensureFacts() {
        if (prefs.getBoolean("facts_v1", false)) return
        val totals = IntArray(factKeys.size)
        for (game in history()) factList(ChessGameFacts.of(parseMoves(game.moves), game.result)).forEachIndexed { i, happened -> if (happened) totals[i]++ }
        val edit = prefs.edit()
        factKeys.forEachIndexed { i, key -> edit.putInt(key, maxOf(prefs.getInt(key, 0), totals[i])) }
        edit.putBoolean("facts_v1", true)
        edit.apply()
    }

    fun stats(): ChessStats {
        ensureFacts()
        fun count(i: Int) = prefs.getInt(factKeys[i], 0)
        return ChessStats(
            wins = wins, games = games, peakElo = peakElo, mates = matesLearned,
            checkmates = count(0), castles = count(1), promotions = count(2), forks = count(3),
            pins = count(4), defenses = count(5), openings = count(6), endgames = count(7),
        )
    }
    fun addXp(amount: Int) = synchronized(LOCK) { prefs.edit().putInt("xp", xp + amount).apply() }.also { changed() }

    /**
     * Os troféus novos desde a última vez (rank, etapa de vitórias e Olena pelo XP), um por tipo, só o mais alto. Na primeira vez só anota
     * onde a pessoa está, sem avisar do que já tinha. [olenaTier] é nulo sem XP de conta.
     */
    @Synchronized
    fun claimTrophies(rankId: Int, winsTier: Int, olenaTier: Int?): List<EarnedTrophy> {
        val fresh = ArrayList<EarnedTrophy>()
        fun check(key: String, now: Int, make: (Int) -> EarnedTrophy) {
            val seen = prefs.getInt(key, -1)
            if (seen == -1 || now > seen) { val edit = prefs.edit(); edit.putInt(key, maxOf(now, seen)); edit.apply() }
            if (seen != -1 && now > seen) fresh += make(now)
        }
        check("seen_rank_trophy", rankId) { EarnedTrophy.Rank(olenastudy.app.domain.chess.ChessRanks.all[it.coerceIn(0, olenastudy.app.domain.chess.ChessRanks.all.lastIndex)]) }
        check("seen_wins_trophy", winsTier) { EarnedTrophy.Wins(it) }
        if (olenaTier != null) check("seen_olena_trophy", olenaTier) { EarnedTrophy.Olena(it) }
        return fresh
    }

    /** Datas em que cada conquista foi obtida (ms). Só cresce: obtida uma vez, a data nunca muda. */
    private fun earnedAt(): Map<String, Long> = prefs.getString("ach_at", "").orEmpty().split(",").mapNotNull { part ->
        val id = part.substringBefore('=')
        part.substringAfter('=', "").toLongOrNull()?.takeIf { id in ChessAchievements.ids }?.let { id to it }
    }.toMap()

    /** Registra com a data de agora as conquistas que o progresso atual já merece e devolve todas com as datas. */
    @Synchronized
    fun achievements(now: Long = System.currentTimeMillis()): Map<String, Long> {
        val known = earnedAt()
        val fresh = ChessAchievements.earned(stats()).filter { it !in known }
        if (fresh.isEmpty()) return known
        val next = known + fresh.associateWith { now }
        prefs.edit().putString("ach_at", next.entries.sortedBy { it.key }.joinToString(",") { "${it.key}=${it.value}" }).apply()
        return next
    }

    /** Quem é a dona dos contadores: a primeira conta que entrou. Conquistas daqui nunca vão para outra conta. */
    @Synchronized
    override fun ownsFor(uid: String): Boolean {
        val owner = prefs.getString("owner", null)
        if (owner == null) { prefs.edit().putString("owner", uid).apply(); return true }
        return owner == uid
    }

    /**
     * Cada partida e cada mate acertado entram na prática da conta (o fogo, o "Praticando" do perfil e o XP por
     * matéria saem daí), com o mesmo id no registro de prática e no recibo de XP.
     */
    private fun toAccount(prefix: String, xp: Int, correct: Boolean, at: Long) {
        runCatching {
            val local = olenastudy.app.data.math.MathLocalStore(appContext)
            val id = prefix + java.util.UUID.randomUUID()
            olenastudy.app.data.practice.PracticeQueue(local.practiceStorage()).add(PracticeActivities.chess(id, correct, at))
            local.recordXp(id, xp, at)
        }
    }

    /** Um mate acertado no treino: guarda a prática e o XP. */
    fun logDrill(xp: Int) = toAccount("chess-mate-", xp, true, System.currentTimeMillis())
    /** O que a pessoa já viu na tela da ilha, para as animações de mudança (taça de outra etapa, XP maior) só rodarem uma vez. */
    var seenWinsTier: Int
        get() = prefs.getInt("seen_wins_tier", 0)
        set(value) { val e = prefs.edit(); e.putInt("seen_wins_tier", value); e.apply() }
    var seenXp: Int
        get() = prefs.getInt("seen_xp", xp)
        set(value) { val e = prefs.edit(); e.putInt("seen_xp", value); e.apply() }
    fun learned(): Set<String> = prefs.getStringSet("learned", emptySet()).orEmpty()
    fun learn(drill: ChessDrill) = prefs.edit().putStringSet("learned", learned() + key(drill)).apply().also { changed() }
    fun isLearned(drill: ChessDrill) = key(drill) in learned()
    private fun key(drill: ChessDrill) = drill.topic + "|" + drill.title

    /** As últimas partidas contra a Olena, da mais nova para a mais velha. */
    fun history(): List<ChessGameRecord> = prefs.getString("history", "").orEmpty().lineSequence().mapNotNull { line ->
        val f = line.split(";")
        if (f.size < 7) null else runCatching { ChessGameRecord(f[0].toInt(), f[1].toInt(), f[6], f[2].toLong(), f[3].toInt(), f[4].toInt(), f[5].toInt()) }.getOrNull()
    }.toList()

    /** Guarda a partida, atualiza o Elo e o XP e devolve o registro. */
    fun record(result: Int, opponent: Int, moves: List<Move>): ChessGameRecord = synchronized(LOCK) { save(result, opponent, moves) }.also { changed() }

    private fun save(result: Int, opponent: Int, moves: List<Move>): ChessGameRecord {
        ensureFacts()
        val before = elo
        val after = ChessElo.after(before, opponent, when { result > 0 -> 1.0; result == 0 -> .5; else -> 0.0 })
        val earned = ChessElo.xp(result)
        val made = ChessGameRecord(result, opponent, moves.joinToString(" ") { it.toString() }, System.currentTimeMillis(), after, after - before, earned)
        val lines = (listOf(made) + history()).take(ChessRecord.HISTORY).joinToString("\n", transform = ::lineOf)
        prefs.edit().putInt("elo", after).putInt("xp", xp + earned).putString("history", lines)
            .putInt("wins_total", wins + if (result > 0) 1 else 0).putInt("games_total", games + 1).putInt("peak_elo", maxOf(peakElo, after)).apply()
        // Os fatos desta partida (roque, garfo, cravada...) entram nos contadores de sempre.
        val facts = factList(ChessGameFacts.of(moves, result))
        val edit = prefs.edit()
        factKeys.forEachIndexed { i, key -> if (facts[i]) edit.putInt(key, prefs.getInt(key, 0) + 1) }
        edit.apply()
        achievements(made.date)
        toAccount("chess-game-", earned, result > 0, made.date)
        return made
    }

    // --- os erros para treinar e o desafio do dia

    private fun extras(): ChessRecord = ChessRecord.parse(prefs.getString("extras", null)) ?: ChessRecord()
    private fun keep(change: (ChessRecord) -> ChessRecord) {
        synchronized(LOCK) { prefs.edit().putString("extras", change(extras()).let { ChessRecord(mistakes = it.mistakes, daily = it.daily) }.serialize()).apply() }
        changed()
    }

    /** Os erros ainda não corrigidos, do mais novo para o mais velho. */
    fun mistakes(): List<ChessMistake> = extras().mistakes.filter { !it.done }
    fun solveMistake(id: String) = keep { r -> r.copy(mistakes = r.mistakes.map { if (it.id == id) it.copy(done = true) else it }) }

    /** Procura erros nas partidas ainda não olhadas (no máximo cinco por vez, porque a conta é pesada). Rodar fora da tela principal. */
    fun mineMistakes(stop: () -> Boolean) {
        val seen = prefs.getLong("mined_at", 0)
        val games = history().filter { it.date > seen }.take(5).sortedBy { it.date }
        for (game in games) {
            val found = ChessMistakes.of(parseMoves(game.moves), game.date, stop)
            if (stop()) return
            if (found.isNotEmpty()) keep { ChessRecord.merge(it, ChessRecord(mistakes = found)) }
            prefs.edit().putLong("mined_at", game.date).apply()
        }
    }

    fun dailyDone(day: java.time.LocalDate): Boolean = day.toString() in extras().daily
    fun solveDaily(day: java.time.LocalDate) = keep { it.copy(daily = it.daily + day.toString()) }

    /** Uma partida com amigo terminada dá XP uma vez só, e só se foi jogada de verdade. O Elo é só das partidas contra a Olena. */
    fun finishOnline(id: String, result: Int, plies: Int): Int {
        synchronized(LOCK) {
            val done = prefs.getStringSet("online_done", emptySet()).orEmpty()
            if (id in done) return 0
            prefs.edit().putStringSet("online_done", (done + id).toList().takeLast(200).toSet()).apply()
        }
        if (plies < MIN_ONLINE_PLIES) return 0
        val earned = ChessElo.xp(result)
        addXp(earned)
        toAccount("chess-online-", earned, result > 0, System.currentTimeMillis())
        return earned
    }

    // --- a conta

    private fun device(): String = prefs.getString("device", null) ?: java.util.UUID.randomUUID().toString().also { prefs.edit().putString("device", it).apply() }
    private fun others(): Map<String, ChessTally> = ChessRecord.parse(prefs.getString("others", null))?.devices.orEmpty()
    private fun shown() = ChessTally(elo - ChessElo.START, xp, wins, games, factKeys.map { prefs.getInt(it, 0) })
    private fun mine() = shown() - others().values.fold(ChessTally(), ChessTally::plus)

    /** O que este aparelho sabe: a parcela dele, a dos outros e o que se junta por união. */
    override fun export(): ChessRecord = synchronized(LOCK) {
        ensureFacts()
        val extra = extras()
        ChessRecord(others() + (device() to mine()), peakElo, learned(), achievements(), history().map(::lineOf), extra.mistakes, extra.daily)
    }

    /** Recebe o registro já juntado com o da conta: o que aparece na tela passa a ser a soma de todos os aparelhos. */
    override fun adopt(record: ChessRecord) = synchronized(LOCK) {
        val own = mine()
        val rest = record.devices - device()
        val total = rest.values.fold(own, ChessTally::plus)
        val news = rest != others() || record.history != history().map(::lineOf)
        val restored = own.games == 0 && rest != others()
        val edit = prefs.edit()
            .putString("others", ChessRecord(devices = rest).serialize())
            .putInt("elo", maxOf(ChessElo.FLOOR, ChessElo.START + total.elo)).putInt("xp", total.xp)
            .putInt("wins_total", total.wins).putInt("games_total", total.games).putInt("peak_elo", record.peak)
            .putString("history", record.history.joinToString("\n")).putStringSet("learned", record.learned)
            .putString("ach_at", record.earned.entries.sortedBy { it.key }.joinToString(",") { "${it.key}=${it.value}" })
            .putString("extras", ChessRecord(mistakes = record.mistakes, daily = record.daily).serialize())
        factKeys.forEachIndexed { i, key -> edit.putInt(key, total.facts[i]) }
        // Aparelho novo recebendo a conta: os troféus antigos aparecem na estante, sem festa de novidade.
        if (restored) listOf("seen_rank_trophy", "seen_wins_trophy").forEach { edit.remove(it) }
        edit.apply()
        if (news) arrived.value += 1
    }

    private fun changed() { revision.value += 1 }

    companion object {
        private val LOCK = Any()
        const val MIN_ONLINE_PLIES = 20

        /** Avança quando algo que vai para a conta muda. */
        val revision = kotlinx.coroutines.flow.MutableStateFlow(0L)

        /** Avança quando a conta trouxe algo que este aparelho não tinha. */
        val arrived = kotlinx.coroutines.flow.MutableStateFlow(0L)
        private fun lineOf(it: ChessGameRecord) = "${it.result};${it.rating};${it.date};${it.eloAfter};${it.eloDelta};${it.xp};${it.moves}"
        private val MateTopics = setOf("Xeque e xeque-mate", "Mates básicos")
        /** Os mates que a Olena ensina com a seta: os dois assuntos de mate e qualquer outro exercício que termine em xeque-mate. */
        fun taughtMates(): List<ChessDrill> = ChessDrills.allDrills.filter { it.mate || it.topic in MateTopics }

        /** Todos os mates da fila: primeiro os ensinados, depois os desafios de partidas, sem seta. */
        fun mateDrills(): List<ChessDrill> = taughtMates() + olenastudy.app.domain.chess.MateChallenges.all
    }
}

/** O lado do aparelho das conquistas de xadrez: o que a conta ativa mereceu e a posse dos contadores. */
internal class ChessAchievementDevice(context: Context) : olenastudy.app.data.english.EnglishAchievementLocal {
    private val appContext = context.applicationContext

    @Volatile private var store: ChessIslandStore? = null

    override fun earned(): Map<String, Long> = store?.achievements().orEmpty()

    override fun bindOwner(uid: String) {
        ChessAccount.activate(appContext, uid)
        store = ChessIslandStore(appContext).takeIf { it.ownsFor(uid) }
    }
}

private val IslandGold = Color(0xFFFFC928)

private enum class IslandMode { Home, Olena, Mates, Friend, Replay, Ranks, Daily, Mistakes, Online }
private enum class Opponent { Olena, Friends, Mates }

/** Os lances guardados ("e2e4 e7e5 ...") de volta a lances do motor, jogando a partida desde o começo. */
internal fun parseMoves(text: String): List<Move> {
    var position = Position.start()
    val out = ArrayList<Move>()
    for (token in text.split(" ").filter { it.length >= 4 }) {
        val from = Sq.parse(token.substring(0, 2))
        val to = Sq.parse(token.substring(2, 4))
        val promotion = when (token.getOrNull(4)) { 'q' -> Piece.QUEEN; 'r' -> Piece.ROOK; 'b' -> Piece.BISHOP; 'n' -> Piece.KNIGHT; else -> 0 }
        val move = position.legalMoves().firstOrNull { it.from == from && it.to == to && it.promotion == promotion } ?: break
        out += move
        position = position.make(move)
    }
    return out
}

/** A ilha de xadrez em tela cheia: partidas com a Olena (e o Elo), amigos, mates guiados e a revisão das partidas anteriores. */
@Composable
internal fun ChessIslandDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val player = rememberCuePlayer()
    val store = remember { ChessIslandStore(context) }
    var mode by remember { mutableStateOf(IslandMode.Home) }
    var game by remember { mutableIntStateOf(0) }
    var reviewing by remember { mutableStateOf<ChessGameRecord?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var ranksTab by remember { mutableIntStateOf(0) }
    // O que chegou de outro aparelho aparece sem precisar sair da ilha.
    androidx.compose.runtime.LaunchedEffect(Unit) { ChessIslandStore.arrived.drop(1).collect { refresh++ } }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(OlenaTheme.colors.page)) {
            when (mode) {
                IslandMode.Home -> key(refresh) {
                    ChessIslandHome(
                        onOlena = { game++; mode = IslandMode.Olena }, onMates = { mode = IslandMode.Mates },
                        onFriend = { game++; mode = IslandMode.Friend }, onReview = { reviewing = it; mode = IslandMode.Replay }, onRanks = { ranksTab = it; mode = IslandMode.Ranks }, onClose = onClose, player = player,
                        onDaily = { mode = IslandMode.Daily }, onMistakes = { mode = IslandMode.Mistakes }, onOnline = { mode = IslandMode.Online },
                    )
                }
                IslandMode.Olena -> key(game) {
                    ChessScreen(
                        "Xadrez", player, onClose = { refresh++; mode = IslandMode.Home }, onFinished = { refresh++; mode = IslandMode.Home },
                        onRetry = { game++; mode = IslandMode.Olena }, forcedElo = store.elo,
                        onRecord = { result, moves, _ -> store.record(result, ChessElo.olenaRating(store.elo), moves) },
                    )
                }
                IslandMode.Friend -> key(game) {
                    ChessScreen("Xadrez entre amigos", player, onClose = { mode = IslandMode.Home }, onFinished = { mode = IslandMode.Home }, onRetry = { game++ }, friend = true)
                }
                IslandMode.Daily -> DailyTrainer(player, store, onClose = { refresh++; mode = IslandMode.Home })
                IslandMode.Mistakes -> MistakeTrainer(player, store, onClose = { refresh++; mode = IslandMode.Home })
                IslandMode.Online -> OnlineMatches(player, store, onClose = { refresh++; mode = IslandMode.Home })
                IslandMode.Mates -> MateTrainer(player, store, onClose = { refresh++; mode = IslandMode.Home })
                IslandMode.Ranks -> ChessRanksScreen(store.elo, onClose = { mode = IslandMode.Home }, initialTab = ranksTab, player = player)
                IslandMode.Replay -> reviewing?.let { GameReplay(it, player, onClose = { mode = IslandMode.Home }) }
            }
        }
    }
}

/**
 * A tela da ilha, no jeito da tela de partidas dos jogos de aprender: Elo, vitórias e XP no alto, três cartões coloridos (Olena,
 * Amigos e Mates), o botão grande do que está escolhido e a lista das partidas anteriores com Revisar.
 */
@Composable
internal fun ChessIslandHome(
    onOlena: () -> Unit, onMates: () -> Unit, onFriend: () -> Unit,
    onReview: (ChessGameRecord) -> Unit, onRanks: (tab: Int) -> Unit = {}, onClose: () -> Unit, player: olenastudy.app.sound.CuePlayer? = null, practiceXp: Long? = rememberPracticeXpTotal(),
    onDaily: () -> Unit = {}, onMistakes: () -> Unit = {}, onOnline: () -> Unit = {},
) {
    val colors = OlenaTheme.colors
    val context = LocalContext.current
    val store = remember { ChessIslandStore(context) }
    // A estrela estoura uma vez quando o XP cresceu desde a última visita.
    val xpBurst = remember { if (store.xp > store.seenXp) 1 else 0 }
    androidx.compose.runtime.LaunchedEffect(Unit) { store.seenXp = store.xp }
    val mates = remember { ChessIslandStore.mateDrills() }
    val learned = remember { store.learned().let { set -> mates.count { it.topic + "|" + it.title in set } } }
    val history = remember { store.history() }
    var picked by remember { mutableStateOf(Opponent.Olena) }
    val dailyDone = remember { store.dailyDone(java.time.LocalDate.now()) }
    var mistakes by remember { mutableIntStateOf(store.mistakes().size) }
    // Procura erros nas partidas novas enquanto a ilha está aberta; sair daqui interrompe a conta.
    androidx.compose.runtime.LaunchedEffect(Unit) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { store.mineMistakes { !isActive } }
        mistakes = store.mistakes().size
    }
    // A Olena daqui é a mesma dos rankings: a etapa vem do XP de todas as práticas, não das vitórias.
    val olenaTier = practiceXp?.let { olenastudy.app.domain.chess.OlenaXpTiers.tier(it) }
    TrophyEarnedHost(store, store.elo, store.wins, olenaTier, player)
    var sharingRecord by remember { mutableStateOf<ChessGameRecord?>(null) }
    val shareUsername = rememberChessUsername()
    val shareLook = olenastudy.app.ui.screens.LocalProfileLook.current
    val shareAvatar = olenastudy.app.ui.components.LocalOwnAvatar.current ?: olenastudy.app.domain.profile.AvatarComposition.Default
    BackHandler(onBack = onClose)
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        // O X à esquerda e o título à direita da mesma linha.
        Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).profileAction(onClick = onClose).semantics { contentDescription = "Fechar" }, contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.art_close), null, Modifier.size(30.dp))
            }
            Lettering("partidas", colors.text, colors.muted.copy(alpha = .35f), 38.dp, Modifier.weight(1f), Alignment.CenterEnd)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // Elo (a peça do rank) e a Olena das práticas, os dois animados e abrindo os rankings na aba deles, e o XP do xadrez.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(Modifier.profileAction(onClick = { onRanks(0) }).semantics { contentDescription = "Elo ${store.elo}, rank ${ChessRanks.of(store.elo).name}. Ver rankings" }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RankStage(ChessRanks.of(store.elo), false, 48.dp)
                    Lettering("elo ${store.elo}", Color(0xFF6D28D9), Color(0x226D28D9), 22.dp, Modifier.width((("elo ${store.elo}").length * 13 + 4).dp))
                }
                val total = practiceXp?.let(::shortXp)
                val spoken = if (olenaTier == null) "Olena das práticas, carregando" else if (olenaTier == 0) "Olena das práticas, ainda apagada" else "Olena de ${OlenaTierNames[olenaTier - 1]}, $practiceXp de XP nas práticas"
                Row(Modifier.profileAction(onClick = { onRanks(1) }).semantics { contentDescription = "$spoken. Ver rankings" }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    // Enquanto o XP não chega ela fica quase transparente, para não parecer que zerou.
                    WinsTrophy(olenaTier ?: 0, 48.dp, Modifier.alpha(if (olenaTier == null) .3f else 1f))
                    if (total != null) Lettering(total, colors.text, colors.muted.copy(alpha = .25f), 22.dp, Modifier.width((total.length * 13 + 4).dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    XpIcon(34.dp, burst = xpBurst)
                    Lettering("${store.xp}", Color(0xFF6D28D9), Color(0x226D28D9), 22.dp, Modifier.width((store.xp.toString().length * 13 + 4).dp))
                }
            }
            // Os três cartões de quem enfrentar, no creme do app: o nome em cima e a arte embaixo; o escolhido fica lavanda.
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OpponentCard("olena", picked == Opponent.Olena, Modifier.weight(1f), onClick = { picked = Opponent.Olena }) {
                    Image(painterResource(R.drawable.olena_board_peek), null, Modifier.align(Alignment.BottomCenter).requiredWidth(132.dp).offset(y = 20.dp))
                }
                OpponentCard("amigos", picked == Opponent.Friends, Modifier.weight(1f), onClick = { picked = Opponent.Friends }) {
                    // O avatar do usuário de corpo, com a roupa, saindo da borda de baixo.
                    val composition = olenastudy.app.ui.components.LocalOwnAvatar.current ?: olenastudy.app.domain.profile.AvatarComposition.Default
                    olenastudy.app.ui.components.AvatarView(composition, Modifier.align(Alignment.BottomCenter).size(width = 96.dp, height = 124.dp), olenastudy.app.domain.profile.AvatarFraming.Bust)
                }
                OpponentCard("mates", picked == Opponent.Mates, Modifier.weight(1f), onClick = { picked = Opponent.Mates }) {
                    PieceArt(Piece.KING, 110.dp, Modifier.align(Alignment.BottomCenter).offset(y = (-6).dp))
                }
            }
            when (picked) {
                Opponent.Olena -> {
                    Text("10 minutos para cada um. Vença para subir o Elo.", color = colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 20.sp)
                    PaperButton("Jogar com a Olena", onOlena, Modifier.fillMaxWidth().height(56.dp), style = PaperButtonStyle.Accent, trailing = {
                        Text("+${ChessElo.xp(1)}", color = colors.ink, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 15.sp)
                        XpIcon(24.dp)
                    })
                }
                Opponent.Friends -> {
                    Text("Convide quem você segue e que segue você. Sem pressa: cada um tem até 7 dias para fazer o lance.", color = colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 20.sp)
                    PaperButton("Jogar com um amigo", onOnline, Modifier.fillMaxWidth().height(56.dp), style = PaperButtonStyle.Accent)
                    PaperButton("Jogar no mesmo celular", onFriend, Modifier.fillMaxWidth(), style = PaperButtonStyle.Quiet)
                }
                Opponent.Mates -> {
                    Text("A Olena mostra o mate, aponta onde ir e você joga o lance. Você aprendeu $learned de ${mates.size}.", color = colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 20.sp)
                    PaperButton(if (learned == 0) "Aprender mates" else "Continuar", onMates, Modifier.fillMaxWidth().height(56.dp), style = PaperButtonStyle.Accent, trailing = {
                        Text("+10", color = colors.ink, fontFamily = ManropeFamily, fontWeight = FontWeight.Black, fontSize = 15.sp)
                        XpIcon(24.dp)
                    })
                }
            }
            TrainingCard("desafio do dia", if (dailyDone) "Feito hoje. Amanhã tem outro." else "Um problema novo por dia, valendo ${DailyPuzzle.XP} de XP.", if (dailyDone) null else "Resolver", Piece.QUEEN, onDaily)
            TrainingCard(
                "seus erros",
                when (mistakes) { 0 -> "Quando você errar numa partida, o lance vira treino aqui."; 1 -> "1 lance das suas partidas para corrigir."; else -> "$mistakes lances das suas partidas para corrigir." },
                if (mistakes == 0) null else "Treinar", -Piece.KNIGHT, onMistakes,
            )
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Lettering("partidas anteriores", colors.muted, colors.muted.copy(alpha = .25f), 20.dp, Modifier.weight(1f), Alignment.CenterStart)
                val won = if (store.wins == 1) "1 vitória" else "${store.wins} vitórias"
                Lettering(won, Color(0xFF6D28D9), Color(0x226D28D9), 16.dp, Modifier.width((won.length * 10 + 4).dp), Alignment.CenterEnd)
            }
            if (history.isEmpty()) {
                Text("As partidas contra a Olena aparecem aqui, com o Elo de cada uma e o botão de revisar.", color = colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 20.sp)
            }
            history.forEach { record -> HistoryRow(record, if (colors.isDark) colors.soft else colors.soft, onReview = { onReview(record) }, onShare = { sharingRecord = record }) }
            sharingRecord?.let { shared -> ChessCardShare(chessCardOf(shared, shareUsername, shareAvatar, shareLook), onDismiss = { sharingRecord = null }) }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** O XP em pouco espaço: inteiro até 9999, depois em milhares (k) e milhões (m), sempre arredondado para baixo. */
internal fun shortXp(xp: Long): String = when { xp < 10_000 -> "$xp"; xp < 1_000_000 -> "${xp / 1000}k"; else -> "${xp / 1_000_000}m" }

/** Um cartão do cartão de adversário, no creme do app e no corte do botão original; o escolhido fica lavanda. */
@Composable
private fun OpponentCard(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit, art: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) {
    val colors = OlenaTheme.colors
    val tone = if (selected) colors.lavender else colors.soft
    Box(
        modifier.height(160.dp).paperPlate(tone, facet = if (selected) Color.White.copy(alpha = .55f) else Color.White.copy(alpha = .7f), edge = if (selected) colors.lineStrong else colors.line)
            .profileAction(onClick = onClick).semantics { contentDescription = "$label${if (selected) ", escolhido" else ""}" }.clipToBounds(),
    ) {
        art()
        Lettering(label, Color(0xFFFACC15), Color(0xFF4B2373), 24.dp, Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(top = 12.dp), Alignment.Center)
    }
}

@Composable
private fun HistoryRow(record: ChessGameRecord, card: Color, onReview: () -> Unit, onShare: () -> Unit) {
    val colors = OlenaTheme.colors
    val word = when { record.result > 0 -> "Vitória"; record.result == 0 -> "Empate"; else -> "Derrota" }
    Row(Modifier.fillMaxWidth().faceted(card).padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(60.dp).clipToBounds(), contentAlignment = Alignment.TopCenter) {
            Image(painterResource(R.drawable.olena_board_peek), null, Modifier.requiredWidth(72.dp).offset(y = 2.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Lettering("olena", colors.text, colors.muted.copy(alpha = .3f), 24.dp, Modifier.width(110.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (record.result != 0) QualityMark(record.result > 0, 18.dp)
                Text("$word · Olena ${record.rating} · seu elo ${record.eloAfter}", color = colors.muted, fontFamily = ManropeFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            // Quando a partida aconteceu, em letras de papel, com / entre dia e mês.
            val moment = remember(record.date) { java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale("pt", "BR")).format(java.util.Date(record.date)) }
            Lettering(moment, colors.muted, colors.muted.copy(alpha = .25f), 14.dp, Modifier.width((moment.length * 9 + 4).dp).height(14.dp), Alignment.CenterEnd)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).profileAction(onClick = onShare).semantics { contentDescription = "Compartilhar a partida de $moment" }, contentAlignment = Alignment.Center) {
                    Image(painterResource(R.drawable.art_friends_share_dark), null, Modifier.size(24.dp))
                }
                Box(Modifier.profileAction(onClick = onReview).semantics { contentDescription = "Revisar a partida de $moment" }.padding(horizontal = 6.dp, vertical = 8.dp)) {
                    Lettering("revisar", Color(0xFF6D28D9), Color(0x226D28D9), 16.dp, Modifier.width(70.dp).height(16.dp), Alignment.CenterEnd)
                }
            }
        }
    }
}

/**
 * Revisar uma partida: o tabuleiro volta ao começo e anda lance a lance, para a frente e para trás, e a Olena comenta cada lance
 * seu: elogia os bons e, nos que podiam ser melhores, diz o que dava para jogar e mostra o lance com uma seta.
 */
@Composable
private fun GameReplay(record: ChessGameRecord, player: olenastudy.app.sound.CuePlayer?, onClose: () -> Unit) {
    val colors = OlenaTheme.colors
    val reduce = LocalReduceMotion.current
    val scope = rememberCoroutineScope()
    val motion = remember { BoardMotion(scope) }
    val moves = remember(record) { parseMoves(record.moves) }
    val positions = remember(record) { positionsOf(moves) }
    var step by remember { mutableIntStateOf(0) }
    var showBest by remember { mutableStateOf(false) }
    // A análise de cada lance seu roda em segundo plano, uma vez, ao abrir a revisão.
    var reviews by remember { mutableStateOf<List<olenastudy.app.domain.chess.MoveReview?>?>(null) }
    androidx.compose.runtime.LaunchedEffect(record) {
        reviews = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            moves.indices.map { i -> if (i % 2 == 0) olenastudy.app.domain.chess.reviewMove(positions[i], moves[i]) else null }
        }
    }
    BackHandler(onBack = onClose)
    var moving by remember { mutableStateOf(false) }
    fun go(to: Int) {
        val target = to.coerceIn(0, moves.size)
        if (moving || motion.busy || target == step) return
        showBest = false
        if (target == step + 1) scope.launch {
            moving = true
            playMoveSound(player, positions[step].board, moves[step], reduce = reduce)
            motion.animate(positions[step].board.copyOf(), moves[step], reduce)
            step = target
            moving = false
        } else step = target
    }
    val review = if (step > 0 && (step - 1) % 2 == 0) reviews?.getOrNull(step - 1) else null
    val bestMove = review?.takeIf { !it.good }?.best
    val said = remember(step, reviews, showBest) {
        val played = if (step > 0) san(positions[step - 1], moves[step - 1]) else ""
        val mine = step > 0 && (step - 1) % 2 == 0
        when {
            step == 0 -> "Vamos rever a partida. Eu comento os seus lances: o que foi bom e o que dava para jogar melhor."
            showBest && review != null -> "Em vez de $played, ${review.bestText} era melhor. Veja a seta: é daqui que a peça sai e para onde vai."
            mine && reviews == null -> "Já vou comentar este lance. Estou analisando a partida..."
            mine && review == null -> "Você jogou $played."
            mine && review!!.good -> listOf("Ótimo lance: $played.", "$played foi bem pensado.", "Bom! $played era o caminho.", "Gostei de $played, continue assim.")[step % 4]
            mine -> "Você jogou $played, mas dava para jogar melhor: ${review!!.bestText}. Toque em Ver o melhor para eu mostrar."
            else -> listOf("Aqui eu joguei $played.", "Minha resposta foi $played.", "$played foi o meu lance.")[step % 3]
        }
    }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).profileAction(onClick = onClose).semantics { contentDescription = "Fechar" }, contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.art_close), null, Modifier.size(30.dp))
            }
            Spacer(Modifier.size(10.dp))
            val word = when { record.result > 0 -> "vitória"; record.result == 0 -> "empate"; else -> "derrota" }
            Lettering("revisar $word", colors.text, colors.muted.copy(alpha = .35f), 26.dp, Modifier.weight(1f), Alignment.CenterEnd)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val bubble = if (colors.isDark) Color(0xFF26222F) else Color.White
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(150.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OlenaPeek(if (bestMove != null) OlenaMood.Pleading else if (review?.good == true) OlenaMood.Happy else OlenaMood.Calm, Modifier.width(160.dp).fillMaxHeight().offset(y = 12.dp))
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                    Box(Modifier.fillMaxWidth().speechBubble(bubble).padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 12.dp).semantics { contentDescription = "Olena diz: $said" }) {
                        Text(said, color = inkOn(bubble), fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, lineHeight = 19.sp)
                    }
                }
            }
            val shown = if (showBest && step > 0) positions[step - 1] else positions[step]
            Box(Modifier.fullBleed(0.dp)) {
                ChessBoard(
                    board = shown.board, motion = motion, night = colors.isDark, selected = -1, targets = emptySet(),
                    last = if (showBest) null else moves.getOrNull(step - 1),
                    checkSquare = shown.let { if (it.inCheck()) it.kingSquare(it.whiteToMove) else -1 },
                    hint = if (showBest) bestMove else null,
                    canGrab = { false }, onTap = {}, onGrab = {}, onDrop = { _, _, _ -> },
                )
            }
            Text(
                if (step == 0) "Posição inicial." else "Lance $step de ${moves.size}: ${san(positions[step - 1], moves[step - 1])}",
                Modifier.padding(horizontal = 16.dp), color = colors.text, fontFamily = ManropeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp,
            )
            if (bestMove != null) {
                PaperButton(if (showBest) "Voltar à partida" else "Ver o melhor", { showBest = !showBest }, Modifier.fillMaxWidth().padding(horizontal = 16.dp), style = PaperButtonStyle.Primary)
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PaperButton("Início", { go(0) }, Modifier.weight(1f), style = PaperButtonStyle.Quiet, enabled = step > 0)
                PaperButton("Anterior", { go(step - 1) }, Modifier.weight(1f), style = PaperButtonStyle.Quiet, enabled = step > 0)
                PaperButton("Próximo", { go(step + 1) }, Modifier.weight(1.2f), style = PaperButtonStyle.Accent, enabled = step < moves.size)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

internal fun positionsOf(moves: List<Move>): List<Position> {
    var position = Position.start()
    val out = arrayListOf(position)
    for (move in moves) { position = position.make(move); out += position }
    return out
}

/**
 * Os exercícios de mate em fila, com a Olena ensinando: ela mostra o mate, aponta com a seta onde a peça deve ir e comenta.
 * Acertar marca o mate como aprendido e dá XP (10 na primeira vez, 3 depois), que aparece subindo da tela.
 */
@Composable
private fun MateTrainer(player: CuePlayer?, store: ChessIslandStore, onClose: () -> Unit) {
    val colors = OlenaTheme.colors
    val drills = remember { ChessIslandStore.mateDrills() }
    var index by remember { mutableIntStateOf(drills.indexOfFirst { !store.isLearned(it) }.let { if (it < 0) 0 else it }) }
    val taught = remember { ChessIslandStore.taughtMates().size }
    var retry by remember { mutableIntStateOf(0) }
    // Nos mates de dois lances: já está no lance final.
    var ending by remember { mutableStateOf(false) }
    var lastRight by remember { mutableStateOf(false) }
    var xp by remember { mutableIntStateOf(store.xp) }
    BackHandler(onBack = onClose)
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).profileAction(onClick = onClose).semantics { contentDescription = "Fechar" }, contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.art_close), null, Modifier.size(30.dp))
            }
            Spacer(Modifier.size(10.dp))
            Canvas(Modifier.weight(1f).height(18.dp).semantics { contentDescription = "Mate ${(index + 1).coerceAtMost(drills.size)} de ${drills.size}" }) {
                drawRect(if (colors.isDark) Color(0xFF2E2938) else Color(0xFFEFE4CC), Offset.Zero, size)
                drawRect(Color(0xFF7C3AED), Offset.Zero, Size(size.width * index.coerceAtMost(drills.size) / drills.size, size.height))
            }
            Spacer(Modifier.size(10.dp))
            Lettering("$xp xp", Color(0xFFB45309), Color(0x33B45309), 20.dp, Modifier.width(78.dp), Alignment.CenterEnd)
        }
        if (index >= drills.size) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Lettering("você aprendeu", colors.text, colors.muted.copy(alpha = .35f), 36.dp, Modifier.fillMaxWidth(), Alignment.Center)
                Lettering("os mates", Color(0xFFFACC15), Color(0xFF4B2373), 48.dp, Modifier.fillMaxWidth(), Alignment.Center)
                Spacer(Modifier.height(20.dp))
                PieceArt(Piece.KING, 120.dp)
                Spacer(Modifier.height(20.dp))
                PaperButton("Voltar à ilha", onClose, Modifier.fillMaxWidth(), style = PaperButtonStyle.Accent)
            }
        } else {
            val drill = drills[index]
            // O XP é fixado antes de acertar, para o aviso não mudar quando o mate vira "aprendido".
            val reward = remember(index) { if (store.isLearned(drill)) 3 else if (drill.twoMoves) 20 else 10 }
            key(index, retry, ending) {
                BoardDrill(
                    PracticePage.Board(if (ending) drill.next ?: drill else drill, retry), player,
                    onAnswer = { ok -> lastRight = ok; if (ok) { store.learn(drill); store.addXp(reward); store.logDrill(reward); store.achievements(); xp = store.xp } },
                    onNext = { ending = false; if (lastRight || retry >= 2) { index++; retry = 0 } else retry++ },
                    guided = index < taught, reward = reward, onContinue = { ending = true },
                )
            }
        }
    }
}
