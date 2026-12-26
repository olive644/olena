package olenastudy.app.data.account

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import olenastudy.app.data.achievements.AchievementTotals
import olenastudy.app.data.auth.*
import olenastudy.app.data.network.*

enum class FavoriteField(val wire: String) {
    Cards("cardFavorites"), Achievements("achievementFavorites"),
}

enum class FavoriteEditIssue { Conflict, UnknownProfile, InvalidIds, MissingEtag, Storage, InvalidResponse, InvalidFields, LockedCosmetic }

/** Pending is durable on this device, not confirmation of a cloud write. Rejected keeps the intent for review. */
sealed interface FavoriteEditStatus {
    data object Sent : FavoriteEditStatus
    data class Pending(val failure: AccountFailure) : FavoriteEditStatus
    data class Rejected(val issue: FavoriteEditIssue) : FavoriteEditStatus
}

/** No tokens, profile copies or XP in the queue. Null baseline means an absent field, unlike an explicit []. */
data class PendingFavoriteEdit(val ids: List<String>, val baseline: List<String>?)

interface FavoriteEditQueue {
    fun read(uid: String, field: FavoriteField): PendingFavoriteEdit?
    fun write(uid: String, field: FavoriteField, edit: PendingFavoriteEdit)
    fun remove(uid: String, field: FavoriteField)
}

/** One repository instance owns this directory. Atomic replacement refuses unsupported filesystems. */
class FileFavoriteEditQueue(private val directory: File) : FavoriteEditQueue {
    private fun file(uid: String, field: FavoriteField): File {
        require(Regex("^[A-Za-z0-9]{1,128}$").matches(uid))
        return File(directory, "$uid-${field.wire}.json")
    }

    override fun read(uid: String, field: FavoriteField): PendingFavoriteEdit? {
        val file = file(uid, field)
        if (!file.exists()) return null
        require(file.length() <= 8192)
        val obj = Json.parseToJsonElement(file.readText()) as? JsonObject ?: error("Invalid queue")
        require(obj["uid"] == JsonPrimitive(uid) && obj["field"] == JsonPrimitive(field.wire))
        val ids = favoriteList(obj["ids"]) ?: error("Invalid queue ids")
        val baseline = if (obj["baseline"] == JsonNull) null else favoriteList(obj["baseline"]) ?: error("Invalid baseline")
        return PendingFavoriteEdit(ids, baseline)
    }

    override fun write(uid: String, field: FavoriteField, edit: PendingFavoriteEdit) {
        val destination = file(uid, field)
        require(validFavoriteList(edit.ids) && (edit.baseline == null || validFavoriteList(edit.baseline)))
        check(directory.isDirectory || directory.mkdirs())
        val text = buildJsonObject {
            put("uid", uid)
            put("field", field.wire)
            put("ids", jsonIds(edit.ids))
            put("baseline", edit.baseline?.let(::jsonIds) ?: JsonNull)
        }.toString()
        writeProfileIntent(destination, text)
    }

    override fun remove(uid: String, field: FavoriteField) {
        Files.deleteIfExists(file(uid, field).toPath())
    }
}

/**
 * Edits only one field of the existing profile STRING. Root CAS also covers metadata and all sibling items.
 * Firebase does not support If-Match on PATCH. A 412 never falls back to an unconditional write.
 * https://firebase.google.com/docs/reference/rest/database/#conditional-requests
 *
 * Pass the uid and baseline captured with the displayed collection, not the uid at callback execution.
 * Reuse one instance per process. Call flush for each field after restore/reconnect; no background job is created here.
 * The eligibility reader must use real account data, return only catalog ids, and never infer grants from UI favorites.
 */
class AccountProfileEdits(
    private val config: AccountConfig,
    private val transport: HttpTransport,
    private val session: AccountSessionManager,
    private val queue: FavoriteEditQueue,
    private val earned: suspend (uid: String, field: FavoriteField, items: JsonObject) -> AccountResult<Set<String>>,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val lock = Mutex()

    suspend fun pending(uid: String, field: FavoriteField): AccountResult<PendingFavoriteEdit?> = withContext(Dispatchers.IO) {
        lock.withLock {
            if (!isOwner(uid)) return@withLock AccountResult.Err(AccountFailure.AccountChanged)
            try { AccountResult.Ok(queue.read(uid, field)) } catch (_: Exception) { AccountResult.Err(AccountFailure.InvalidResponse) }
        }
    }

    /** rebasePending is only for an explicit choice made against a freshly loaded remote baseline after conflict. */
    suspend fun save(uid: String, field: FavoriteField, ids: List<String>, baseline: List<String>?, rebasePending: Boolean = false): AccountResult<FavoriteEditStatus> =
        withContext(Dispatchers.IO) {
            lock.withLock {
                if (!isOwner(uid)) return@withLock AccountResult.Err(AccountFailure.AccountChanged)
                if (!config.isComplete) return@withLock AccountResult.Err(AccountFailure.NotConfigured)
                if (!validFavoriteList(ids) || (baseline != null && !validFavoriteList(baseline)))
                    return@withLock rejected(FavoriteEditIssue.InvalidIds)
                try {
                    val previous = queue.read(uid, field)
                    // Repeated offline edits keep their original remote baseline, rather than the optimistic UI list.
                    val expected = if (!rebasePending && previous != null && (baseline == previous.ids || baseline == previous.baseline)) previous.baseline else baseline
                    queue.write(uid, field, PendingFavoriteEdit(ids.toList(), expected?.toList()))
                } catch (_: Exception) {
                    return@withLock rejected(FavoriteEditIssue.Storage)
                }
                flushLocked(uid, field)
            }
        }

    suspend fun flush(uid: String, field: FavoriteField): AccountResult<FavoriteEditStatus> = withContext(Dispatchers.IO) {
        lock.withLock { flushLocked(uid, field) }
    }

    private fun isOwner(uid: String): Boolean = Regex("^[A-Za-z0-9]{1,128}$").matches(uid) &&
        (session.state.value as? AccountState.SignedIn)?.uid == uid

    private suspend fun flushLocked(uid: String, field: FavoriteField): AccountResult<FavoriteEditStatus> {
        if (!isOwner(uid)) return AccountResult.Err(AccountFailure.AccountChanged)
        if (!config.isComplete) return AccountResult.Err(AccountFailure.NotConfigured)
        val edit = try { queue.read(uid, field) } catch (_: Exception) { return rejected(FavoriteEditIssue.Storage) }
            ?: return rejected(FavoriteEditIssue.InvalidResponse)
        val result = ProfileEditCas(config, transport, session, clock).update(uid) { profile, items, etag ->
            val current = profile[field.wire]
            val desired = jsonIds(edit.ids)
            if (current == desired) return@update ProfilePatchDecision.Apply(profile)
            if (current != edit.baseline?.let(::jsonIds)) return@update ProfilePatchDecision.Reject(FavoriteEditIssue.Conflict)
            if (etag == null) return@update ProfilePatchDecision.Reject(FavoriteEditIssue.MissingEtag)
            if (edit.ids.isNotEmpty()) {
                when (val owned = earned(uid, field, items)) {
                    is AccountResult.Err -> return@update ProfilePatchDecision.Failure(owned.failure)
                    is AccountResult.Ok -> if (!owned.value.containsAll(edit.ids)) return@update ProfilePatchDecision.Reject(FavoriteEditIssue.InvalidIds)
                }
            }
            ProfilePatchDecision.Apply(JsonObject(profile + (field.wire to desired)))
        }
        if (result is AccountResult.Ok && result.value == FavoriteEditStatus.Sent) {
            // Only this uid's intention is removed; a switched account never receives an optimistic success.
            if (!isOwner(uid)) return AccountResult.Err(AccountFailure.AccountChanged)
            try { queue.remove(uid, field) } catch (_: Exception) { return rejected(FavoriteEditIssue.Storage) }
        }
        return if (result is AccountResult.Err && result.failure in RETRYABLE)
            AccountResult.Ok(FavoriteEditStatus.Pending(result.failure)) else result
    }

    companion object {
        private val RETRYABLE = setOf(AccountFailure.Offline, AccountFailure.Timeout, AccountFailure.Server, AccountFailure.RateLimited)

        /** Uses the EXISTING session and transport, never a second session manager. Storage is excluded from backup. */
        fun create(context: Context, config: AccountConfig, transport: HttpTransport, session: AccountSessionManager): AccountProfileEdits {
            val app = context.applicationContext
            val social = ProfileSocialApi(config, transport, session)
            val validAchievements = AchievementTotals.load(app)?.achievements?.map { it.id }?.toSet().orEmpty()
            return AccountProfileEdits(config, ProfileStateReadTransport(config, transport), session, FileFavoriteEditQueue(File(app.noBackupFilesDir, "account-favorite-edits")),
                earned = { uid, field, items ->
                    if ((session.state.value as? AccountState.SignedIn)?.uid != uid) AccountResult.Err(AccountFailure.AccountChanged)
                    else when (field) {
                        FavoriteField.Cards -> {
                            fun text(key: String) = (items[AccountStateKeys.wire(key)] as? JsonPrimitive)?.takeIf { it.isString }?.content
                            AccountResult.Ok(AccountCards.earned(text(AccountStateKeys.MATH_REWARDS), text(AccountStateKeys.ENGLISH_REWARDS)).keys)
                        }
                        FavoriteField.Achievements -> when (val feed = social.feed()) {
                            is AccountResult.Err -> feed
                            is AccountResult.Ok -> feed.value.self.achievements?.let { AccountResult.Ok(it.filter { id -> id in validAchievements }.toSet()) }
                                ?: AccountResult.Err(AccountFailure.InvalidResponse)
                        }
                    }
                })
        }
    }
}

private fun rejected(issue: FavoriteEditIssue): AccountResult<FavoriteEditStatus> = AccountResult.Ok(FavoriteEditStatus.Rejected(issue))
private fun parseObject(text: String): JsonObject? = try { Json.parseToJsonElement(text) as? JsonObject } catch (_: IllegalArgumentException) { null }
private fun jsonIds(ids: List<String>) = JsonArray(ids.map(::JsonPrimitive))
private fun validFavoriteList(ids: List<String>) = ids.size <= 3 && ids.distinct().size == ids.size && ids.all { it.length in 1..128 && Regex("^[A-Za-z0-9_-]+$").matches(it) }
private fun favoriteList(element: JsonElement?): List<String>? {
    val array = element as? JsonArray ?: return null
    val ids = array.map { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content ?: return null }
    return ids.takeIf(::validFavoriteList)
}


/** Shared by favorites and identity. No scheduling, cached root or second session manager. */
internal class ProfileEditCas(
    private val config: AccountConfig,
    private val transport: HttpTransport,
    private val session: AccountSessionManager,
    private val clock: () -> Long,
) {
    private fun isOwner(uid: String) = Regex("^[A-Za-z0-9]{1,128}$").matches(uid) &&
        (session.state.value as? AccountState.SignedIn)?.uid == uid

    suspend fun update(uid: String, prepare: suspend (JsonObject, JsonObject, String?) -> ProfilePatchDecision): AccountResult<FavoriteEditStatus> {
        if (!isOwner(uid)) return AccountResult.Err(AccountFailure.AccountChanged)
        if (!config.isComplete) return AccountResult.Err(AccountFailure.NotConfigured)
        return session.withToken { token ->
            // withToken can refresh/retry after an account switch. Never substitute the new token's uid.
            if (token.uid != uid || !isOwner(uid)) return@withToken AccountResult.Err(AccountFailure.AccountChanged)
            val url = "${config.databaseUrl.trimEnd('/')}/users/$uid/stateV2.json?auth=${URLEncoder.encode(token.idToken, "UTF-8")}"
            try {
                val response = transport.execute(HttpRequest("GET", url, mapOf("X-Firebase-ETag" to "true", "Accept" to "application/json")))
                if (response.status != 200) return@withToken httpFailure(response)
                val tag = response.headers.entries.firstOrNull { it.key.equals("ETag", true) }?.value
                // Conta que nunca gravou nada: o banco devolve null com a etiqueta própria de vazio, e só nesse caso o estado é criado.
                val fresh = response.body.trim() == "null" && tag == EMPTY_ETAG
                val root = if (fresh) JsonObject(mapOf("version" to JsonPrimitive(2), "updatedAt" to JsonPrimitive(0), "items" to JsonObject(emptyMap())))
                    else parseObject(response.body) ?: return@withToken rejected(FavoriteEditIssue.UnknownProfile)
                if (root["version"] != JsonPrimitive(2)) return@withToken rejected(FavoriteEditIssue.InvalidResponse)
                val updated = (root["updatedAt"] as? JsonPrimitive)?.takeIf { !it.isString }?.longOrNull
                    ?.takeIf { it in 0 until MAX_SAFE } ?: return@withToken rejected(FavoriteEditIssue.InvalidResponse)
                val items = root["items"] as? JsonObject ?: return@withToken rejected(FavoriteEditIssue.UnknownProfile)
                val key = AccountStateKeys.wire(AccountStateKeys.PROFILE)
                // Sem o item, o perfil ainda não existe e nasce nesta gravação. Um item que existe e não dá para ler continua recusado.
                val profile = if (key !in items) JsonObject(emptyMap()) else {
                    val text = (items[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
                        ?: return@withToken rejected(FavoriteEditIssue.UnknownProfile)
                    parseObject(text)?.takeIf { it.isNotEmpty() } ?: return@withToken rejected(FavoriteEditIssue.UnknownProfile)
                }
                if (!isOwner(uid)) return@withToken AccountResult.Err(AccountFailure.AccountChanged)
                val etag = tag?.takeIf { fresh || validProfileEtag(it) }
                val nextProfile = when (val decision = prepare(profile, items, etag)) {
                    is ProfilePatchDecision.Reject -> return@withToken rejected(decision.issue)
                    is ProfilePatchDecision.Failure -> return@withToken AccountResult.Err(decision.failure)
                    is ProfilePatchDecision.Apply -> decision.profile
                }
                if (nextProfile == profile) return@withToken AccountResult.Ok(FavoriteEditStatus.Sent)
                if (etag == null) return@withToken rejected(FavoriteEditIssue.MissingEtag)
                if (!isOwner(uid)) return@withToken AccountResult.Err(AccountFailure.AccountChanged)
                val nextItems = JsonObject(items + (key to JsonPrimitive(nextProfile.toString())))
                val next = JsonObject(root + mapOf("items" to nextItems, "version" to JsonPrimitive(2), "updatedAt" to JsonPrimitive(maxOf(clock().coerceIn(0, MAX_SAFE), updated + 1))))
                // Firebase rejects print=silent together with If-Match. Acknowledge by status and
                // close the echoed state without materializing it; error bodies retain their cap.
                val write = transport.execute(HttpRequest("PUT", url, mapOf("Content-Type" to "application/json", "If-Match" to etag), next.toString(),
                    discardSuccessfulBody = true))
                when {
                    write.status in 200..299 -> AccountResult.Ok(FavoriteEditStatus.Sent)
                    write.status == 412 -> rejected(FavoriteEditIssue.Conflict)
                    else -> httpFailure(write)
                }
            } catch (failure: NetworkException) {
                AccountResult.Err(failure.toAccountFailure())
            }
        }
    }

    private fun httpFailure(response: HttpResponse): AccountResult<Nothing> = AccountResult.Err(when {
        response.status == 401 -> if (response.body.contains("Permission denied", true)) AccountFailure.Forbidden else AccountFailure.SessionExpired
        response.status == 403 -> AccountFailure.Forbidden
        response.status == 429 -> AccountFailure.RateLimited
        response.status >= 500 -> AccountFailure.Server
        else -> AccountFailure.InvalidResponse
    })

    private companion object {
        const val MAX_SAFE = 9_007_199_254_740_991L
        /** A etiqueta do Firebase para um lugar vazio: com If-Match, só grava se ele continuar vazio. */
        const val EMPTY_ETAG = "null_etag"
    }
}

internal sealed interface ProfilePatchDecision {
    data class Apply(val profile: JsonObject) : ProfilePatchDecision
    data class Reject(val issue: FavoriteEditIssue) : ProfilePatchDecision
    data class Failure(val failure: AccountFailure) : ProfilePatchDecision
}

/** Echo the server token exactly. Firebase REST also returns bare base64 SHA-1 hashes.
 * Never admit wildcard conditions, weak tags, lists, control characters or null_etag.
 */
private fun validProfileEtag(value: String): Boolean {
    if (value.length !in 3..1024) return false
    if (value.startsWith('"') && value.endsWith('"')) {
        return value.substring(1, value.lastIndex).all { it.code in 33..126 && it != '"' }
    }
    return Regex("^[A-Za-z0-9+/]{27}=$").matches(value)
}

internal fun writeProfileIntent(destination: File, text: String) {
    val directory = destination.parentFile ?: error("Missing intent directory")
    check(directory.isDirectory || directory.mkdirs())
    val temporary = File.createTempFile("profile-intent-", ".tmp", directory)
    try {
        FileOutputStream(temporary).use { it.write(text.toByteArray(Charsets.UTF_8)); it.fd.sync() }
        Files.move(temporary.toPath(), destination.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    } finally {
        temporary.delete()
    }
}
