package olenastudy.app.data.account

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.longOrNull
import olenastudy.app.data.network.HttpRequest
import olenastudy.app.data.network.HttpTransport

/**
 * Cópia no aparelho dos registros da conta já baixados. Antes de usar, o app lê só `stateV2/updatedAt`, um número: igual ao da cópia,
 * nada é baixado. É a mesma economia do site, porque o plano gratuito do banco cobra o que se baixa.
 *
 * Só guarda uma conta por vez. Uma cópia velha nunca vale por cima da conta: a gravação continua condicional pela ETag, e uma recusa
 * descarta a cópia. O número é sempre lido ANTES do registro, então uma gravação no meio aparece na leitura seguinte.
 */
class AccountStateCache(private val dir: File, private val clock: () -> Long = System::currentTimeMillis) {
    /** [etag] nula: o texto foi gravado por este aparelho e o banco não devolveu a etiqueta nova. */
    data class Entry(val text: String?, val etag: String?)
    private data class Meta(val stamp: Long, val etag: String?, val at: Long, val file: String?)

    private var owner: String? = null
    private var index: MutableMap<String, Meta>? = null
    private val locks = mutableMapOf<String, Mutex>()

    private val stampLock = Mutex()
    private val counter = java.util.concurrent.atomic.AtomicLong()
    private var stampFrom = -1L
    private var stampUid: String? = null
    private var stampValue: Long? = null

    /** Leituras pedidas juntas dividem a mesma conferência; nenhuma recebe um número lido antes do próprio pedido. */
    suspend fun stamp(uid: String, fetch: suspend () -> Long?): Long? {
        val asked = counter.incrementAndGet()
        return stampLock.withLock {
            if (stampFrom < asked || stampUid != uid) {
                val from = counter.get()
                val value = fetch()
                stampFrom = from
                stampUid = uid
                stampValue = value
            }
            stampValue
        }
    }

    /** Duas telas que pedem o mesmo registro ao mesmo tempo fazem um download só. */
    suspend fun <T> single(key: String, block: suspend () -> T): T =
        synchronized(locks) { locks.getOrPut(key) { Mutex() } }.withLock { block() }

    @Synchronized
    fun get(uid: String, key: String, stamp: Long): Entry? {
        val meta = entries(uid)[key]?.takeIf { it.stamp == stamp && clock() - it.at in 0 until MAX_AGE_MS } ?: return null
        if (meta.file == null) return Entry(null, meta.etag)
        return runCatching { Entry(File(dir, meta.file).readText(), meta.etag) }.getOrNull()
    }

    @Synchronized
    fun put(uid: String, key: String, stamp: Long, text: String?, etag: String?) {
        runCatching {
            val all = entries(uid)
            val old = all[key]
            // O arquivo novo tem outro nome: se o app morrer no meio, o índice ainda aponta para o par antigo, inteiro.
            val name = text?.let { hash(key) + "-" + java.lang.Long.toHexString(System.nanoTime()) }
            if (name != null) replace(File(dir, name), text)
            all[key] = Meta(stamp, etag, clock(), name)
            save()
            old?.file?.let { File(dir, it).delete() }
        }.onFailure { clear() }
    }

    /** Gravação deste aparelho confirmada: os outros registros continuam iguais e acompanham o número novo. */
    @Synchronized
    fun wrote(uid: String, key: String, text: String, before: Long, after: Long) {
        val all = entries(uid)
        for ((other, meta) in all.toMap()) if (meta.stamp == before) all[other] = meta.copy(stamp = after)
        put(uid, key, after, text, null)
    }

    @Synchronized
    fun forget(uid: String, key: String) {
        val old = entries(uid).remove(key) ?: return
        runCatching { save() }.onFailure { clear() }
        old.file?.let { File(dir, it).delete() }
    }

    /** Ao sair da conta, nada dela fica guardado aqui. */
    @Synchronized
    fun clear() {
        dir.listFiles()?.forEach { it.delete() }
        owner = null
        index = mutableMapOf()
    }

    private fun entries(uid: String): MutableMap<String, Meta> {
        if (index == null) runCatching { load() }.onFailure { clear() }
        if (owner != uid) {
            clear()
            owner = uid
        }
        return index!!
    }

    private fun load() {
        val file = File(dir, INDEX)
        if (!file.exists()) { clear(); return }
        val root = Json.parseToJsonElement(file.readText()).jsonObject
        owner = root.getValue("owner").jsonPrimitive.content
        index = root.getValue("items").jsonObject.mapValues { (_, value) ->
            val row = value.jsonObject
            Meta(row.getValue("stamp").jsonPrimitive.long, row["etag"]?.jsonPrimitive?.contentOrNull, row.getValue("at").jsonPrimitive.long, row["file"]?.jsonPrimitive?.contentOrNull)
        }.toMutableMap()
    }

    private fun save() {
        val items = index.orEmpty().mapValues { (_, meta) ->
            JsonObject(mapOf("stamp" to JsonPrimitive(meta.stamp), "etag" to JsonPrimitive(meta.etag), "at" to JsonPrimitive(meta.at), "file" to JsonPrimitive(meta.file)))
        }
        replace(File(dir, INDEX), JsonObject(mapOf("owner" to JsonPrimitive(owner), "items" to JsonObject(items))).toString())
    }

    private fun replace(target: File, text: String) {
        dir.mkdirs()
        val temporary = File(dir, target.name + ".tmp")
        temporary.writeText(text)
        Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    private fun hash(key: String) = MessageDigest.getInstance("SHA-256").digest(key.toByteArray()).take(8).joinToString("") { "%02x".format(it) }

    companion object {
        private const val INDEX = "index.json"

        /** Conferência completa uma vez por dia, mesmo sem mudança. */
        private const val MAX_AGE_MS = 24 * 60 * 60 * 1000L

        /** No lugar da ETag quando a cópia não tem uma. Gravar com ela devolve "mudou", e quem grava lê de novo. */
        const val NO_ETAG = "cached"

        /** O `updatedAt` da conta, ou nulo quando não dá para saber (aí a leitura é completa e nada é guardado). */
        internal suspend fun fetchStamp(transport: HttpTransport, stateBase: String, auth: String): Long? {
            val response = transport.execute(HttpRequest("GET", "$stateBase/updatedAt.json?$auth", mapOf("Accept" to "application/json")))
            if (response.status != 200) return null
            return runCatching { (Json.parseToJsonElement(response.body) as? JsonPrimitive)?.takeIf { !it.isString }?.longOrNull }.getOrNull()
        }
    }
}
