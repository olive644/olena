package olenastudy.app.data.account

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import olenastudy.app.data.auth.AccountFailure
import olenastudy.app.data.auth.AccountResult

/** O que aconteceu na virada da semana. */
enum class LeagueMove { Up, Down, Stay }

/** O resultado da última semana: em que Olena ([tier]) e em que lugar ela terminou. */
data class LeagueResult(val week: Int, val tier: Int, val rank: Int, val move: LeagueMove)

data class LeagueEntry(val rank: Int, val username: String, val name: String, val xp: Long, val avatar: olenastudy.app.domain.profile.AvatarComposition? = null)

/**
 * A liga semanal de uma Olena (as regras ficam no servidor, em src/domain/olena-league.ts). [promoteTo] é o último lugar que sobe e
 * [demoteFrom] o primeiro que desce; zero quando não há para onde ir. Com [mineRank] nulo a conta ainda não entrou na sala desta semana.
 */
data class OlenaLeague(
    val tier: Int, val endsAt: Long, val promoteTo: Int, val demoteFrom: Int,
    val entries: List<LeagueEntry>, val mineRank: Int?, val mineXp: Long, val last: LeagueResult?,
)

/** A semana do ranking, que vira segunda-feira à meia-noite de Brasília (a mesma conta do servidor). */
internal fun leagueWeek(now: Long): Long = Math.floorDiv(now - (4L * 24 + 3) * 3_600_000L, 7L * 24 * 3_600_000L)

/** Lê a resposta da liga. Um servidor que ainda não conhece as ligas responde outra coisa, e isso vira erro, não uma liga vazia. */
internal fun parseLeague(text: String): AccountResult<OlenaLeague?> {
    val bad = AccountResult.Err(AccountFailure.InvalidResponse)
    return try {
        val root = Json.parseToJsonElement(text) as? JsonObject ?: return bad
        val league = when (val value = root["league"]) { null -> return bad; JsonNull -> return AccountResult.Ok(null); else -> value as? JsonObject ?: return bad }
        fun JsonObject.number(key: String) = (this[key] as? JsonPrimitive)?.takeIf { !it.isString }?.content?.toLongOrNull()
        fun JsonObject.string(key: String) = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
        val entries = (league["entries"] as? JsonArray ?: return bad).map { row ->
            val o = row as? JsonObject ?: return bad
            LeagueEntry((o.number("rank") ?: return bad).toInt(), o.string("username") ?: return bad, o.string("name") ?: return bad, o.number("xp") ?: return bad,
                olenastudy.app.domain.profile.AvatarComposition.decode(o.string("avatar")))
        }
        val mine = league["mine"] as? JsonObject
        val last = (league["last"] as? JsonObject)?.let { o ->
            val move = when (o.string("move")) { "up" -> LeagueMove.Up; "down" -> LeagueMove.Down; "stay" -> LeagueMove.Stay; else -> return bad }
            LeagueResult((o.number("week") ?: return bad).toInt(), (o.number("tier") ?: return bad).toInt(), (o.number("rank") ?: return bad).toInt(), move)
        }
        val tier = (league.number("tier") ?: return bad).toInt()
        if (tier !in 1..28) return bad
        AccountResult.Ok(OlenaLeague(
            tier, league.number("endsAt") ?: return bad, (league.number("promoteTo") ?: return bad).toInt(), (league.number("demoteFrom") ?: return bad).toInt(),
            entries, mine?.number("rank")?.toInt(), mine?.number("xp") ?: 0L, last,
        ))
    } catch (_: Exception) { bad }
}
