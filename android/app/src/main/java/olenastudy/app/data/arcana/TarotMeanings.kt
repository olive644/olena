package olenastudy.app.data.arcana

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/** Texto de uma carta (A. E. Waite, 1910, em português do Brasil), o mesmo `tarot-ptbr.json` do site. */
data class TarotMeaning(val name: String, val upright: String, val reversed: String, val description: String)

object TarotMeanings {
    private const val MAX_TEXT = 30_000

    /** Mesmo padrão de códigos que o site aceita (`apiIdPattern` em use-tarot-meaning.ts). */
    private val apiId = Regex("^(ar(?:0\\d|1\\d|2[01])|(?:wa|cu|sw|pe)(?:ac|0[2-9]|10|pa|kn|qu|ki))$")

    /** Ignora entradas com código fora do padrão ou campos que faltam ou são longos demais; texto quebrado vira vazio. */
    fun parse(text: String): Map<String, TarotMeaning> =
        try {
            val root = Json.parseToJsonElement(text).jsonObject
            buildMap {
                for ((key, element) in root) {
                    if (!apiId.matches(key)) continue
                    val item = element as? JsonObject ?: continue
                    val name = item.string("name") ?: continue
                    val upright = item.string("upright") ?: continue
                    val reversed = item.string("reversed") ?: continue
                    val description = item.string("description") ?: continue
                    put(key, TarotMeaning(name, upright, reversed, description))
                }
            }
        } catch (_: Exception) {
            emptyMap()
        }

    fun load(context: Context): Map<String, TarotMeaning> =
        try {
            parse(context.assets.open("tarot-ptbr.json").bufferedReader().use { it.readText() })
        } catch (_: Exception) {
            emptyMap()
        }

    /** Parágrafos do simbolismo tradicional (o site quebra a descrição em linhas). */
    fun paragraphs(description: String): List<String> = description.split("\n").map { it.trim() }.filter { it.isNotEmpty() }

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.takeIf { it.length < MAX_TEXT }
}
