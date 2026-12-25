package olenastudy.app.data.account

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import olenastudy.app.data.auth.AccountConfig
import olenastudy.app.data.auth.AccountFailure
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountSessionManager
import olenastudy.app.data.auth.toAccountFailure
import olenastudy.app.data.network.HttpRequest
import olenastudy.app.data.network.HttpTransport
import olenastudy.app.data.network.NetworkException

data class ChessRival(val username: String, val name: String, val avatar: olenastudy.app.domain.profile.AvatarComposition? = null)

/** Ready: convite aceito, faltando os dois estarem na tela para o relógio começar. */
enum class MatchStatus { Invited, Ready, Playing, Done }

/**
 * Os dois relógios em milissegundos, como o servidor disse. [hold] é o instante de folga do lance que ainda não desconta de ninguém.
 * Daqui em diante o app conta sozinho a partir de [since], no relógio do aparelho que não muda com o fuso nem com ajuste de hora.
 */
data class MatchClock(val mine: Long, val rival: Long, val hold: Long = 0, val since: Long = monotonicMs()) {
    fun left(ofMine: Boolean, running: Boolean, now: Long = monotonicMs()): Long {
        val saved = if (ofMine) mine else rival
        return if (running) (saved - (now - since - hold).coerceAtLeast(0)).coerceAtLeast(0) else saved
    }

    companion object {
        const val FULL = 600_000L
        fun monotonicMs() = System.nanoTime() / 1_000_000
    }
}

/** Uma partida com amigo, do ponto de vista desta conta. [white] diz se ela joga com as amarelas; [moves] é "e2e4 e7e5 ...". */
data class OnlineMatch(
    val id: String, val white: Boolean, val rival: ChessRival, val status: MatchStatus, val invitedByMe: Boolean,
    val moves: String, val result: Int?, val reason: String?, val at: Long, val clock: MatchClock,
) {
    val plies: Int get() = if (moves.isEmpty()) 0 else moves.count { it == ' ' } + 1
    val myTurn: Boolean get() = status == MatchStatus.Playing && (plies % 2 == 0) == white
}

data class MatchList(val matches: List<OnlineMatch>, val friends: List<ChessRival>)

enum class WaitingKind { Invite, Ready, Turn }

/** Algo esperando por esta conta: um convite, um amigo na sala ou a vez dela. */
data class WaitingMatch(val id: String, val kind: WaitingKind, val name: String, val at: Long)

/** A consulta durante a partida: [match] só vem quando algo mudou; senão, só os relógios. */
class MatchPoll(val match: OnlineMatch?, val clock: MatchClock)

/** A resposta do servidor, ou a frase que explica na tela por que não deu. */
class MatchReply<T>(val value: T?, val message: String? = null, /** A partida não existe mais: recusada ou cancelada. */ val gone: Boolean = false)

/** As partidas de xadrez entre amigos (/api/profile-social?chess=...). O servidor confere cada lance; o app só pede e mostra. */
class ChessMatchApi(private val config: AccountConfig, private val transport: HttpTransport, private val session: AccountSessionManager) {
    suspend fun list(): MatchReply<MatchList> = call("chess=list", null, ::parseList)
    suspend fun waiting(): MatchReply<List<WaitingMatch>> = call("chess=waiting", null, ::parseWaiting)
    suspend fun match(id: String): MatchReply<OnlineMatch> = call("chess=match&id=$id", null, ::parseMatch)
    suspend fun poll(id: String, plies: Int): MatchReply<MatchPoll> = call("chess=match&id=$id&ply=$plies", null, ::parsePoll)

    /** Diz ao servidor que esta conta está na sala. Repetido enquanto espera: quando os dois estão, a partida começa. */
    suspend fun join(id: String): MatchReply<OnlineMatch> = call("chess=1", body("join") { put("id", id) }, ::parseMatch)
    suspend fun invite(username: String): MatchReply<OnlineMatch> = call("chess=1", body("invite") { put("username", username) }, ::parseMatch)
    suspend fun accept(id: String): MatchReply<OnlineMatch> = call("chess=1", body("accept") { put("id", id) }, ::parseMatch)
    suspend fun decline(id: String): MatchReply<Unit> = call("chess=1", body("decline") { put("id", id) }) { }
    suspend fun resign(id: String): MatchReply<OnlineMatch> = call("chess=1", body("resign") { put("id", id) }, ::parseMatch)

    /** Repetir o mesmo lance é seguro: o servidor reconhece pelo número dele. */
    suspend fun move(id: String, ply: Int, move: String): MatchReply<OnlineMatch> =
        call("chess=1", body("move") { put("id", id); put("ply", ply); put("move", move) }, ::parseMatch)

    private fun body(action: String, more: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit) = buildJsonObject { put("action", action); more() }.toString()

    private suspend fun <T> call(query: String, body: String?, parse: (JsonObject) -> T?): MatchReply<T> {
        if (!config.isComplete) return MatchReply(null, OFFLINE)
        var said: String? = null
        var gone = false
        val result: AccountResult<T> = session.withToken { token ->
            val request = HttpRequest(
                if (body == null) "GET" else "POST", "${config.apiBase.trimEnd('/')}/api/profile-social?$query",
                headers = buildMap {
                    put("Authorization", "Bearer ${token.idToken}")
                    put("Origin", config.origin)
                    put("Accept", "application/json")
                    if (body != null) put("Content-Type", "application/json")
                },
                body = body,
            )
            try {
                val reply = transport.execute(request)
                val json = runCatching { Json.parseToJsonElement(reply.body) as? JsonObject }.getOrNull()
                if (reply.status in 200..299) json?.let(parse)?.let { AccountResult.Ok(it) } ?: AccountResult.Err(AccountFailure.InvalidResponse)
                else {
                    gone = reply.status == 404
                    json?.text("error")?.take(160)?.let { said = it }
                    AccountResult.Err(when (reply.status) {
                        401 -> AccountFailure.SessionExpired
                        403 -> AccountFailure.Forbidden
                        409 -> AccountFailure.NeedsHandle
                        429 -> AccountFailure.RateLimited
                        in 500..599 -> AccountFailure.Server
                        else -> AccountFailure.InvalidResponse
                    })
                }
            } catch (failure: NetworkException) { AccountResult.Err(failure.toAccountFailure()) }
        }
        return when (result) {
            is AccountResult.Ok -> MatchReply(result.value)
            is AccountResult.Err -> MatchReply(null, said ?: OFFLINE, gone)
        }
    }

    internal companion object {
        private const val OFFLINE = "Não deu para falar com o servidor. Confira a conexão e tente de novo."
        private val ID = Regex("^[0-9a-f-]{36}$")
        private val MOVES = Regex("^([a-h][1-8][a-h][1-8][qrbn]?( [a-h][1-8][a-h][1-8][qrbn]?)*)?$")
        private fun JsonObject.text(key: String) = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
        private fun JsonObject.num(key: String) = (this[key] as? JsonPrimitive)?.longOrNull

        private fun rival(o: JsonObject?): ChessRival? = o?.let { ChessRival(it.text("username") ?: return null, it.text("name")?.take(80) ?: return null, olenastudy.app.domain.profile.AvatarComposition.decode(it.text("avatar"))) }

        private fun clock(o: JsonObject?): MatchClock? {
            fun part(key: String, max: Long) = o?.num(key)?.takeIf { it in 0..max }
            return MatchClock(part("mine", MatchClock.FULL) ?: return null, part("rival", MatchClock.FULL) ?: return null, part("hold", 10_000) ?: 0)
        }

        fun parsePoll(o: JsonObject): MatchPoll? {
            if ((o["same"] as? JsonPrimitive)?.booleanOrNull == true) return clock(o["clock"] as? JsonObject)?.let { MatchPoll(null, it) }
            return parseMatch(o)?.let { MatchPoll(it, it.clock) }
        }

        fun match(o: JsonObject?): OnlineMatch? {
            if (o == null) return null
            val moves = o.text("moves")?.takeIf { MOVES.matches(it) } ?: return null
            return OnlineMatch(
                id = o.text("id")?.takeIf { ID.matches(it) } ?: return null,
                white = when (o.text("mine")) { "white" -> true; "black" -> false; else -> return null },
                rival = rival(o["opponent"] as? JsonObject) ?: return null,
                status = when (o.text("status")) { "invited" -> MatchStatus.Invited; "ready" -> MatchStatus.Ready; "playing" -> MatchStatus.Playing; "done" -> MatchStatus.Done; else -> return null },
                invitedByMe = (o["invitedByMe"] as? JsonPrimitive)?.booleanOrNull ?: return null,
                moves = moves,
                result = (o["result"] as? JsonPrimitive)?.intOrNull?.takeIf { it in -1..1 },
                reason = (o["reason"] as? JsonPrimitive)?.contentOrNull,
                at = o.num("at") ?: return null,
                clock = clock(o["clock"] as? JsonObject) ?: return null,
            )
        }

        fun parseMatch(o: JsonObject): OnlineMatch? = match(o["match"] as? JsonObject)
        fun parseList(o: JsonObject): MatchList? = MatchList(
            (o["matches"] as? JsonArray ?: return null).mapNotNull { match(it as? JsonObject) },
            (o["friends"] as? JsonArray ?: return null).mapNotNull { rival(it as? JsonObject) },
        )
        fun parseWaiting(o: JsonObject): List<WaitingMatch>? = (o["waiting"] as? JsonArray)?.mapNotNull { row ->
            val w = row as? JsonObject ?: return@mapNotNull null
            WaitingMatch(w.text("id") ?: return@mapNotNull null, when (w.text("kind")) { "invite" -> WaitingKind.Invite; "ready" -> WaitingKind.Ready; "turn" -> WaitingKind.Turn; else -> return@mapNotNull null }, w.text("name")?.take(80) ?: return@mapNotNull null, w.num("at") ?: 0)
        }
    }
}
