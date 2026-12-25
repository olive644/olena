package olenastudy.app.data.account

import android.content.Context
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.serialization.json.*
import olenastudy.app.data.auth.*
import olenastudy.app.data.network.UrlConnectionTransport
import olenastudy.app.domain.profile.ProfileInfo
import olenastudy.app.domain.profile.ProfileLook

/** Liga intenções explícitas de edição à fila por conta e ao CAS existente. */
class AccountIdentityActions(context: Context, private val account: AccountRuntime, private val scope: CoroutineScope) {
    private val config = AccountConfigProvider.fromBuildConfig()
    private val transport = ProfileStateReadTransport(config, UrlConnectionTransport())
    private val handles = ProfileHandleApi(config, transport, account.session)
    val handleDesk = HandleDesk(handles)

    /** Dispositivos conectados (Configurações > Segurança), como `requestAccountDevices` do site. */
    /** Métodos de acesso da conta (Configurações > Conta > Segurança e acesso). */
    val providers = AccountProvidersApi(config, UrlConnectionTransport(), account.session)

    val devices = AccountDevicesApi(context.applicationContext, config, transport, account.session)
    private val edits = AccountIdentityEdits(config, transport, account.session,
        FileIdentityEditQueue(File(context.filesDir, "account-identity-edits")),
        earnedCosmetics = { uid ->
            val snapshot = (account.snapshot.value as? Loadable.Ready)?.value?.takeIf { it.uid == uid }
            when (val achievements = snapshot?.achievements) {
                is AccountResult.Ok -> AccountResult.Ok(achievements.value.collection.earnedIds + olenastudy.app.domain.english.EnglishCosmeticGoals.fromDevice(context))
                is AccountResult.Err -> achievements
                else -> AccountResult.Err(AccountFailure.InvalidResponse)
            }
        },
        verifyReservedUsername = { uid, username ->
            if (uid != owner()) AccountResult.Err(AccountFailure.AccountChanged)
            else when (val reply = handles.read()) {
                is AccountResult.Err -> reply
                is AccountResult.Ok -> if ((reply.value as? HandleReply.Claimed)?.username == username) AccountResult.Ok(Unit)
                    else AccountResult.Err(AccountFailure.NeedsHandle)
            }
        },
    )
    private val _status = MutableStateFlow<Loadable<FavoriteEditStatus>>(Loadable.Idle)
    val status = _status.asStateFlow()
    private var started = false
    private fun owner() = (account.session.state.value as? AccountState.SignedIn)?.uid

    fun start() {
        if (started) return
        started = true
        scope.launch {
            account.session.state.map { (it as? AccountState.SignedIn)?.uid }.distinctUntilChanged().collectLatest { uid ->
                _status.value = Loadable.Idle
                if (uid != null) when (val pending = edits.pending(uid)) {
                    is AccountResult.Err -> _status.value = Loadable.Failed(pending.failure)
                    is AccountResult.Ok -> if (pending.value != null) finish(uid, edits.flush(uid))
                }
            }
        }
    }

    fun saveInfo(uid: String, identity: AccountIdentity, next: ProfileInfo) {
        val fields = buildJsonObject {
            put("name", next.name); put("username", next.username); put("bio", next.bio); put("pronouns", next.pronouns)
            put("socialLinks", JsonArray(next.socialLinks.map(::JsonPrimitive)))
        }
        save(uid, identity, fields)
    }

    /** Grava só o @ já reservado. Espera a gravação do nome, que na conta nova acontece no mesmo instante. */
    fun saveUsername(uid: String, identity: AccountIdentity, username: String) {
        scope.launch {
            _status.first { it !is Loadable.Loading }
            save(uid, identity, buildJsonObject { put("username", username) })
        }
    }

    fun retry() {
        val uid = owner() ?: return
        if (_status.value is Loadable.Loading) return
        _status.value = Loadable.Loading
        scope.launch {
            when (val pending = edits.pending(uid)) {
                is AccountResult.Err -> finish(uid, pending)
                is AccountResult.Ok -> if (pending.value != null) finish(uid, edits.flush(uid))
                    else if (uid == owner()) { _status.value = Loadable.Idle; account.refresh() }
            }
        }
    }

    fun saveLook(uid: String, identity: AccountIdentity, next: ProfileLook) {
        save(uid, identity, lookFields(next))
    }

    private fun lookFields(next: ProfileLook): JsonObject {
        val files = mapOf("soso" to "soso-estrelinha", "anonha" to "anonha-panda", "moguel" to "moguel-porquinho")
        val webp = setOf("poliana", "oliver", "andreyna", "jairo", "helena", "teco")
        val file = files[next.avatarId] ?: next.avatarId
        return buildJsonObject {
            put("photoUrl", "/profile-avatars/$file.${if (next.avatarId in webp) "webp" else "svg"}")
            put("frame", next.frameId); put("cover", next.coverId); put("background", next.backgroundId)
        }
    }

    private fun save(uid: String, identity: AccountIdentity, fields: JsonObject) {
        if (uid != owner() || _status.value is Loadable.Loading) return
        val current = buildJsonObject {
            put("name", identity.info.name); put("username", identity.info.username)
            put("bio", identity.info.bio); put("pronouns", identity.info.pronouns)
            put("socialLinks", JsonArray(identity.info.socialLinks.map(::JsonPrimitive)))
            lookFields(identity.look).forEach { (k, v) -> put(k, v) }
        }
        val patch = JsonObject(fields.filter { (key, value) -> current[key] != value })
        if (patch.isEmpty()) return
        _status.value = Loadable.Loading
        scope.launch {
            if (uid != owner()) return@launch
            if ("username" in patch) {
                when (val reserved = handles.reserve(patch.getValue("username").jsonPrimitive.content)) {
                    is AccountResult.Err -> { if (uid == owner()) _status.value = Loadable.Failed(reserved.failure); return@launch }
                    is AccountResult.Ok -> if (reserved.value !is HandleReply.Claimed) {
                        if (uid == owner()) _status.value = Loadable.Failed(AccountFailure.NeedsHandle)
                        return@launch
                    }
                }
            }
            finish(uid, edits.save(uid, JsonObject(identity.baseline.filterKeys { it in patch }), patch))
        }
    }

    private fun finish(uid: String, result: AccountResult<FavoriteEditStatus>) {
        if (uid != owner()) return
        _status.value = when (result) {
            is AccountResult.Err -> Loadable.Failed(result.failure)
            is AccountResult.Ok -> Loadable.Ready(result.value)
        }
        if ((result as? AccountResult.Ok)?.value == FavoriteEditStatus.Sent) account.refresh()
    }
}
