package olenastudy.app.data.account

import android.content.Context
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import olenastudy.app.data.auth.*
import olenastudy.app.data.network.HttpTransport
import olenastudy.app.domain.profile.ProfileCosmetics
import olenastudy.app.domain.profile.ProfileInfo
import olenastudy.app.domain.profile.ProfileRules

/** Only changed keys belong here. Missing baseline key means absent remotely, not a UI default. */
data class PendingIdentityEdit(val baseline: JsonObject, val patch: JsonObject)

interface IdentityEditQueue {
    fun read(uid: String): PendingIdentityEdit?
    fun write(uid: String, edit: PendingIdentityEdit)
    fun remove(uid: String)
}

class FileIdentityEditQueue(private val directory: File) : IdentityEditQueue {
    private fun file(uid: String): File {
        require(Regex("^[A-Za-z0-9]{1,128}$").matches(uid))
        return File(directory, "$uid-identity.json")
    }

    override fun read(uid: String): PendingIdentityEdit? {
        val file = file(uid)
        if (!file.exists()) return null
        require(file.length() <= 32_768)
        val obj = Json.parseToJsonElement(file.readText()).jsonObject
        require(obj["uid"] == JsonPrimitive(uid))
        val edit = PendingIdentityEdit(obj["baseline"]!!.jsonObject, obj["patch"]!!.jsonObject)
        require(IdentityPatchRules.valid(edit))
        return edit
    }

    override fun write(uid: String, edit: PendingIdentityEdit) {
        require(IdentityPatchRules.valid(edit))
        writeProfileIntent(file(uid), buildJsonObject {
            put("uid", uid)
            put("baseline", edit.baseline)
            put("patch", edit.patch)
        }.toString())
    }

    override fun remove(uid: String) { Files.deleteIfExists(file(uid).toPath()) }
}

/**
 * A small identity adapter over the SAME root CAS used by favorites, not another sync system.
 * Status and errors deliberately reuse FavoriteEditStatus, including Rejected(Conflict).
 * Reserve username with ProfileHandleApi BEFORE save and retry only while that reservation remains valid.
 * This class neither reserves handles nor publishes the social projection.
 *
 * Construct baseline/patch from actual changed fields only. Never submit a UI draft filled with defaults.
 * Null is allowed in baseline to match legacy data, but patch values are strings or the socialLinks array.
 * Use explicit empty strings/[] to clear optional text or links. Name cannot be empty.
 * Reuse one instance per process, existing config/transport/session, and flush after restore/reconnect.
 */
class AccountIdentityEdits(
    private val config: AccountConfig,
    transport: HttpTransport,
    private val session: AccountSessionManager,
    private val queue: IdentityEditQueue,
    private val earnedCosmetics: suspend (uid: String) -> AccountResult<Set<String>>,
    clock: () -> Long = System::currentTimeMillis,
    private val verifyReservedUsername: suspend (uid: String, username: String) -> AccountResult<Unit> = { _, _ -> AccountResult.Err(AccountFailure.NeedsHandle) },
) {
    private val lock = Mutex()
    private val cas = ProfileEditCas(config, transport, session, clock)
    private fun isOwner(uid: String) = Regex("^[A-Za-z0-9]{1,128}$").matches(uid) &&
        (session.state.value as? AccountState.SignedIn)?.uid == uid

    suspend fun pending(uid: String): AccountResult<PendingIdentityEdit?> = withContext(Dispatchers.IO) {
        lock.withLock {
            if (!isOwner(uid)) return@withLock AccountResult.Err(AccountFailure.AccountChanged)
            try { AccountResult.Ok(queue.read(uid)) } catch (_: Exception) { AccountResult.Err(AccountFailure.InvalidResponse) }
        }
    }

    /** rebasePending only confirms a NEW explicit choice after loading the latest remote fields. */
    suspend fun save(uid: String, baseline: JsonObject, patch: JsonObject, rebasePending: Boolean = false): AccountResult<FavoriteEditStatus> =
        withContext(Dispatchers.IO) {
            lock.withLock {
                if (!isOwner(uid)) return@withLock AccountResult.Err(AccountFailure.AccountChanged)
                if (!config.isComplete) return@withLock AccountResult.Err(AccountFailure.NotConfigured)
                val next = PendingIdentityEdit(baseline, patch)
                if (!IdentityPatchRules.valid(next)) return@withLock rejectedIdentity(FavoriteEditIssue.InvalidFields)
                try {
                    val old = queue.read(uid)
                    val bases = old?.baseline?.toMutableMap() ?: mutableMapOf()
                    for (key in patch.keys) {
                        // Preserve original baseline for repeated optimistic edits. Disjoint pending fields survive.
                        val keep = !rebasePending && old != null && key in old.patch &&
                            (baseline[key] == old.patch[key] || baseline[key] == old.baseline[key])
                        if (!keep) {
                            if (key in baseline) bases[key] = baseline.getValue(key) else bases.remove(key)
                        }
                    }
                    val merged = PendingIdentityEdit(JsonObject(bases), JsonObject(old?.patch.orEmpty() + patch))
                    if (!IdentityPatchRules.valid(merged)) return@withLock rejectedIdentity(FavoriteEditIssue.InvalidFields)
                    queue.write(uid, merged)
                } catch (_: Exception) { return@withLock rejectedIdentity(FavoriteEditIssue.Storage) }
                flushLocked(uid)
            }
        }

    suspend fun flush(uid: String): AccountResult<FavoriteEditStatus> = withContext(Dispatchers.IO) {
        lock.withLock { flushLocked(uid) }
    }

    private suspend fun flushLocked(uid: String): AccountResult<FavoriteEditStatus> {
        if (!isOwner(uid)) return AccountResult.Err(AccountFailure.AccountChanged)
        if (!config.isComplete) return AccountResult.Err(AccountFailure.NotConfigured)
        val edit = try { queue.read(uid) } catch (_: Exception) { return rejectedIdentity(FavoriteEditIssue.Storage) }
            ?: return rejectedIdentity(FavoriteEditIssue.InvalidResponse)
        if (!IdentityPatchRules.valid(edit)) return rejectedIdentity(FavoriteEditIssue.Storage)
        val result = cas.update(uid) { profile, _, etag ->
            for ((key, desired) in edit.patch) {
                if (profile[key] != desired && profile[key] != edit.baseline[key])
                    return@update ProfilePatchDecision.Reject(FavoriteEditIssue.Conflict)
            }
            val changed = edit.patch.filter { (key, desired) -> profile[key] != desired }
            if (changed.isEmpty()) return@update ProfilePatchDecision.Apply(profile)
            if (etag == null) return@update ProfilePatchDecision.Reject(FavoriteEditIssue.MissingEtag)
            changed["username"]?.let { desired ->
                when (val reservation = verifyReservedUsername(uid, desired.jsonPrimitive.content)) {
                    is AccountResult.Err -> return@update ProfilePatchDecision.Failure(reservation.failure)
                    is AccountResult.Ok -> Unit
                }
            }
            val gated = changed.mapNotNull { (key, value) ->
                val kind = IdentityPatchRules.cosmeticKind(key) ?: return@mapNotNull null
                val id = value.jsonPrimitive.content
                if (id == "mathematics" || id == "english") kind to id else null
            }
            if (gated.isNotEmpty()) {
                when (val earned = earnedCosmetics(uid)) {
                    is AccountResult.Err -> return@update ProfilePatchDecision.Failure(earned.failure)
                    is AccountResult.Ok -> if (gated.any { (kind, id) -> !ProfileCosmetics.unlocked(kind, id, earned.value) })
                        return@update ProfilePatchDecision.Reject(FavoriteEditIssue.LockedCosmetic)
                }
            }
            ProfilePatchDecision.Apply(JsonObject(profile + edit.patch))
        }
        if (result is AccountResult.Ok && result.value == FavoriteEditStatus.Sent) {
            if (!isOwner(uid)) return AccountResult.Err(AccountFailure.AccountChanged)
            try { queue.remove(uid) } catch (_: Exception) { return rejectedIdentity(FavoriteEditIssue.Storage) }
        }
        return if (result is AccountResult.Err && result.failure in RETRYABLE)
            AccountResult.Ok(FavoriteEditStatus.Pending(result.failure)) else result
    }

    companion object {
        private val RETRYABLE = setOf(AccountFailure.Offline, AccountFailure.Timeout, AccountFailure.Server, AccountFailure.RateLimited)

        fun create(context: Context, config: AccountConfig, transport: HttpTransport, session: AccountSessionManager,
            verifyReservedUsername: suspend (uid: String, username: String) -> AccountResult<Unit> = { _, _ -> AccountResult.Err(AccountFailure.NeedsHandle) },
        ): AccountIdentityEdits {
            val social = ProfileSocialApi(config, transport, session)
            return AccountIdentityEdits(config, ProfileStateReadTransport(config, transport), session,
                FileIdentityEditQueue(File(context.applicationContext.noBackupFilesDir, "account-identity-edits")),
                earnedCosmetics = { uid ->
                    if ((session.state.value as? AccountState.SignedIn)?.uid != uid) AccountResult.Err(AccountFailure.AccountChanged)
                    else when (val feed = social.feed()) {
                        is AccountResult.Err -> feed
                        is AccountResult.Ok -> feed.value.self.achievements?.let { AccountResult.Ok(it.toSet()) }
                            ?: AccountResult.Err(AccountFailure.InvalidResponse)
                    }
                }, verifyReservedUsername = verifyReservedUsername)
        }
    }
}

/** Strict PATCH validation, using existing domain rules without normalizing any inherited field. */
internal object IdentityPatchRules {
    val fields = setOf("name", "photoUrl", "cover", "frame", "background", "bio", "pronouns", "socialLinks", "username")
    // Exact filenames from PROFILE_AVATARS / SocialFeedParser; arbitrary remote or data URLs are not profile avatars.
    private val avatarFiles = setOf("poliana.webp", "oliver.webp", "andreyna.webp", "jairo.webp", "helena.webp", "alice.svg",
        "soso-estrelinha.svg", "nicolas.svg", "guilherme.svg", "erick.svg", "miau.svg", "luizao.svg", "anonha-panda.svg",
        "moguel-porquinho.svg", "leo.svg", "teco.webp")

    fun cosmeticKind(key: String): ProfileCosmetics.Kind? = when (key) {
        "frame" -> ProfileCosmetics.Kind.Frame
        "cover" -> ProfileCosmetics.Kind.Cover
        "background" -> ProfileCosmetics.Kind.Background
        else -> null
    }

    fun valid(edit: PendingIdentityEdit): Boolean {
        val patch = edit.patch
        if (patch.isEmpty() || patch.keys.any { it !in fields } || edit.baseline.keys.any { it !in patch }) return false
        // Bound local intention size. Never persist a root snapshot or silently truncate a field.
        if (patch.toString().toByteArray().size + edit.baseline.toString().toByteArray().size > 16_384) return false
        for ((key, value) in patch) {
            if (key == "socialLinks") {
                val array = value as? JsonArray ?: return false
                val links = array.map { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content ?: return false }
                if (links.size > ProfileRules.LINKS_MAX || links.any { ProfileRules.recognizeSocialLink(it) == null } ||
                    ProfileRules.validate(ProfileInfo(name = "Validation", socialLinks = links)) != null) return false
                continue
            }
            val text = (value as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return false
            val draft = when (key) {
                "name" -> ProfileInfo(name = text)
                "username" -> ProfileInfo(name = "Validation", username = text)
                "bio" -> ProfileInfo(name = "Validation", bio = text)
                "pronouns" -> ProfileInfo(name = "Validation", pronouns = text)
                "frame" -> { if (ProfileCosmetics.frames.none { it.id == text }) return false; null }
                "cover" -> { if (ProfileCosmetics.covers.none { it.id == text }) return false; null }
                "background" -> { if (ProfileCosmetics.backgrounds.none { it.id == text }) return false; null }
                "photoUrl" -> { if (avatarFiles.none { text == "/profile-avatars/$it" }) return false; null }
                else -> return false
            }
            if (draft != null && ProfileRules.validate(draft) != null) return false
        }
        return true
    }
}

private fun rejectedIdentity(issue: FavoriteEditIssue): AccountResult<FavoriteEditStatus> = AccountResult.Ok(FavoriteEditStatus.Rejected(issue))
