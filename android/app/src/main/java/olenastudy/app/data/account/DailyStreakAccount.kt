package olenastudy.app.data.account

import java.time.LocalDate
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import olenastudy.app.data.auth.AccountResult

import olenastudy.app.domain.profile.DailyStreak

/** `dailyStreak` dentro do registro do perfil (`helena.profile.v1`), como o XP. */
object DailyStreakJson {
    fun parse(element: JsonElement?): DailyStreak {
        val row = element as? JsonObject ?: return DailyStreak()
        fun days(key: String) = (row[key] as? JsonArray).orEmpty().mapNotNull { value ->
            val text = (value as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return@mapNotNull null
            runCatching { LocalDate.parse(text) }.getOrNull()?.takeIf { it.toString() == text }
        }.toSet()
        return DailyStreak() + DailyStreak(days("days"), days("frozen"))
    }

    fun profile(text: String?): DailyStreak =
        parse(text?.let { runCatching { Json.parseToJsonElement(it) as? JsonObject }.getOrNull() }?.get("dailyStreak"))

    fun encode(record: DailyStreak): JsonObject {
        fun list(days: Set<LocalDate>) = JsonArray(days.sorted().takeLast(3650).map { JsonPrimitive(it.toString()) })
        return JsonObject(mapOf("days" to list(record.days), "frozen" to list(record.frozen)))
    }
}

/**
 * Grava a sequência no perfil da conta sem tocar no resto dele. Sem perfil na conta não cria um, e sem conexão a
 * próxima leitura recalcula pelo histórico e tenta de novo.
 */
class DailyStreakAccount(private val remote: MathRewardsRemote) {
    /** Verdadeiro quando a conta já tem [record]. */
    suspend fun save(uid: String, record: DailyStreak): Boolean {
        repeat(2) {
            val read = (remote.read(uid, AccountStateKeys.PROFILE) as? AccountResult.Ok)?.value ?: return false
            val text = read.text ?: return false
            val profile = try {
                Json.parseToJsonElement(text) as? JsonObject ?: return false
            } catch (_: SerializationException) {
                return false
            }
            val stored = DailyStreakJson.parse(profile["dailyStreak"])
            val merged = stored + record
            if (merged == stored) return true
            val next = JsonObject(profile + ("dailyStreak" to DailyStreakJson.encode(merged))).toString()
            val written = remote.write(uid, AccountStateKeys.PROFILE, next, read.etag)
            if (written !is AccountResult.Ok) return false
            if (written.value != RemoteWrite.Changed) return true
        }
        return false
    }
}
