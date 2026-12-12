package olenastudy.app.data.practice

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import olenastudy.app.data.math.MathLocalStore
import olenastudy.app.domain.practice.PracticeActivities

/** O pedaço do armazenamento do aparelho que a fila usa. */
interface PracticeStorage {
    fun raw(key: String): String?
    fun update(key: String, change: (String?) -> String?): Boolean
    fun owner(): String?
}

fun MathLocalStore.practiceStorage(): PracticeStorage {
    val store = this
    return object : PracticeStorage {
        override fun raw(key: String) = store.raw(key)
        override fun update(key: String, change: (String?) -> String?) = store.updateItem(key, change)
        override fun owner() = store.syncOwner()
    }
}

/**
 * Registros de prática à espera de envio à conta. Cada um tem o dono de quando foi jogado: o de uma conta nunca vai
 * para outra; o jogado sem login vai para a primeira que entrar.
 */
class PracticeQueue(private val storage: PracticeStorage) {
    private class Entry(val owner: String?, val activity: JsonObject)

    private fun parse(text: String?): List<Entry> = try {
        (text?.let { Json.parseToJsonElement(it) } as? JsonArray)?.mapNotNull { row ->
            val item = row as? JsonObject ?: return@mapNotNull null
            val activity = item["activity"] as? JsonObject ?: return@mapNotNull null
            Entry((item["owner"] as? JsonPrimitive)?.takeIf { it.isString }?.content, activity)
        }.orEmpty()
    } catch (_: SerializationException) { emptyList() }

    private fun serialize(entries: List<Entry>): String? = if (entries.isEmpty()) null else
        JsonArray(entries.map { JsonObject(mapOf("owner" to (it.owner?.let(::JsonPrimitive) ?: JsonNull), "activity" to it.activity)) }).toString()

    fun add(activity: JsonObject) = addAll(listOf(activity), storage.owner())

    fun addAll(activities: List<JsonObject>, owner: String?): Boolean {
        if (activities.isEmpty()) return true
        return storage.update(KEY) { old ->
            val current = parse(old)
            val known = current.mapNotNull { PracticeActivities.idOf(it.activity) }.toHashSet()
            val fresh = activities.filter { activity -> PracticeActivities.idOf(activity)?.let(known::add) == true }
            serialize((current + fresh.map { Entry(owner, it) }).takeLast(LIMIT))
        }
    }

    fun pending(uid: String): List<JsonObject> = parse(storage.raw(KEY)).filter { it.owner == null || it.owner == uid }.map { it.activity }

    /** Tira da fila o que a conta [uid] já tem. */
    fun sent(uid: String, activities: List<JsonObject>) {
        val ids = activities.mapNotNull(PracticeActivities::idOf).toSet()
        storage.update(KEY) { old -> serialize(parse(old).filterNot { (it.owner == null || it.owner == uid) && PracticeActivities.idOf(it.activity) in ids }) }
    }

    companion object {
        const val KEY = "olena.practice.pending.v1"
        private const val LIMIT = 3000
    }
}
