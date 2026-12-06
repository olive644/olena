package olenastudy.app.domain.english

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Texto nos dois idiomas do conteúdo (`EnglishText` da web). */
data class EnglishText(val pt: String, val en: String) {
    fun get(locale: String) = if (locale == "en-US") en else pt
}

class EnglishGuide(val title: EnglishText, val text: EnglishText, val example: String, val meaning: EnglishText)
class EnglishTeaching(val level: Int, val focus: String, val explanation: EnglishText)

/** Uma parte do curso: cenas `[fala, tradução, resposta, palavra da lacuna, tradução da resposta]`. */
class EnglishPart(
    val title: EnglishText,
    val objective: EnglishText,
    val lesson: EnglishText,
    val proficiency: String,
    val scenes: List<List<String>>,
    val interpretations: List<EnglishText>?,
    val teaching: List<EnglishTeaching>,
    val guide: List<EnglishGuide>,
)

class A1Task(
    val id: Int,
    val unit: Int,
    val level: Int,
    val kind: String,
    val phrase: String,
    val meaning: EnglishText,
    val answer: EnglishText,
    val options: List<EnglishText>,
    val intent: EnglishText,
    val focus: String,
    val explanation: EnglishText,
)

class A1Unit(val title: EnglishText, val objective: EnglishText, val guide: List<EnglishGuide>)
class A1Content(val units: List<A1Unit>, val tasks: List<A1Task>)

/**
 * O curso de Inglês (`english-v4.json` e `english-a1-v1.json`), com a leitura e as checagens de forma de
 * `validEnglishCourse` e `validA1Content` da web. Conteúdo inválido devolve nulo, nunca um curso pela metade.
 */
class EnglishCourse(val title: EnglishText, val parts: List<EnglishPart>, val a1: A1Content?) {
    companion object {
        private fun text(e: JsonElement?): EnglishText? {
            val o = e as? JsonObject ?: return null
            val pt = (o["pt-BR"] as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotEmpty() && it.length <= 1600 }
            val en = (o["en-US"] as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotEmpty() && it.length <= 1600 }
            return if (pt != null && en != null) EnglishText(pt, en) else null
        }

        private fun str(e: JsonElement?, max: Int = 1600) =
            (e as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotEmpty() && it.length <= max }

        private fun guide(e: JsonElement): EnglishGuide? {
            val o = e as? JsonObject ?: return null
            val example = str(o["example"], 499) ?: return null
            return EnglishGuide(text(o["title"]) ?: return null, text(o["text"]) ?: return null, example, text(o["meaning"]) ?: return null)
        }

        fun parse(courseJson: String, a1Json: String?, rules: EnglishRules): EnglishCourse? = try {
            val root = Json.parseToJsonElement(courseJson).jsonObject
            if (root["version"]?.jsonPrimitive?.int != 4) return null
            val partsJson = root["parts"] as? JsonArray ?: return null
            if (partsJson.size != rules.partCount) return null
            val parts = partsJson.mapIndexed { index, p ->
                val o = p.jsonObject
                val scenesCount = rules.bankSize(index) / 4
                val scenes = (o["scenes"] as? JsonArray ?: return null).map { scene ->
                    val fields = (scene as? JsonArray ?: return null).map { str(it, 499) ?: return null }
                    if (fields.size != 5 || fields[0].split(fields[3]).size != 2) return null
                    fields
                }
                val interpretations = (o["interpretations"] as? JsonArray)?.map { text(it) ?: return null }
                val teaching = (o["teaching"] as? JsonArray ?: return null).map {
                    val t = it as? JsonObject ?: return null
                    val level = t["level"]?.jsonPrimitive?.int ?: return null
                    if (level !in 0..5) return null
                    EnglishTeaching(level, str(t["focus"]) ?: return null, text(t["explanation"]) ?: return null)
                }
                val guide = (o["guide"] as? JsonArray ?: return null).map { guide(it) ?: return null }
                val proficiency = str(o["proficiency"]) ?: return null
                if (scenes.size != scenesCount || teaching.size != scenesCount || guide.size != 4 || (interpretations != null && interpretations.size != scenesCount) ||
                    !Regex("^(A1|A2|B1|B2|C1|C2)$").matches(proficiency)
                ) return null
                EnglishPart(text(o["title"]) ?: return null, text(o["objective"]) ?: return null, text(o["lesson"]) ?: return null, proficiency, scenes, interpretations, teaching, guide)
            }
            val a1 = a1Json?.let { parseA1(it) ?: return null }
            EnglishCourse(text(root["title"]) ?: return null, parts, a1)
        } catch (_: Exception) {
            null
        }

        private fun parseA1(json: String): A1Content? {
            val root = Json.parseToJsonElement(json).jsonObject
            if (root["version"]?.jsonPrimitive?.int != 1) return null
            val units = (root["units"] as? JsonArray ?: return null).map {
                val o = it.jsonObject
                A1Unit(text(o["title"]) ?: return null, text(o["objective"]) ?: return null, (o["guide"] as? JsonArray ?: return null).map { g -> guide(g) ?: return null })
            }
            val tasks = (root["tasks"] as? JsonArray ?: return null).mapIndexed { i, e ->
                val o = e.jsonObject
                val kind = str(o["kind"]) ?: return null
                val task = A1Task(
                    id = o["id"]?.jsonPrimitive?.int ?: return null,
                    unit = o["unit"]?.jsonPrimitive?.int ?: return null,
                    level = o["level"]?.jsonPrimitive?.int ?: return null,
                    kind = kind,
                    phrase = str(o["phrase"]) ?: return null,
                    meaning = text(o["meaning"]) ?: return null,
                    answer = text(o["answer"]) ?: return null,
                    options = (o["options"] as? JsonArray ?: return null).map { text(it) ?: return null },
                    intent = text(o["intent"]) ?: return null,
                    focus = str(o["focus"]) ?: return null,
                    explanation = text(o["explanation"]) ?: return null,
                )
                if (task.id != 120 + i || task.unit != i / 20 || task.level !in 0..3 || kind !in setOf("meaning", "gap", "reply", "order")) return null
                if (kind == "order") { if (task.options.isNotEmpty() || task.answer.pt != task.phrase) return null }
                else if (task.options.size != 3) return null
                task
            }
            return if (units.size == 6 && tasks.size == 120) A1Content(units, tasks) else null
        }
    }
}
