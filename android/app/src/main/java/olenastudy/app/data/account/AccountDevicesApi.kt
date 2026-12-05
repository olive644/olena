package olenastudy.app.data.account

import android.content.Context
import java.util.UUID
import kotlinx.serialization.json.*
import olenastudy.app.data.auth.*
import olenastudy.app.data.network.*

/** Um aparelho que acessou a conta (`AccountDevice` do site): navegador, sistema e último acesso em milissegundos. */
data class AccountDevice(val id: String, val browser: String, val system: String, val lastSeen: Long)

data class AccountDevicesReply(val devices: List<AccountDevice>, val currentId: String)

/**
 * Dispositivos conectados, como `requestAccountDevices` de src/data/account-devices.ts: POST em /api/account-devices com o
 * id deste aparelho (um UUID guardado por conta), que registra o acesso e devolve até 30 aparelhos dos últimos 90 dias.
 */
class AccountDevicesApi(
    private val context: Context,
    private val config: AccountConfig,
    private val transport: HttpTransport,
    private val session: AccountSessionManager,
) {
    suspend fun list(): AccountResult<AccountDevicesReply> = session.withToken { token ->
        if (!config.isComplete) return@withToken AccountResult.Err(AccountFailure.NotConfigured)
        val id = deviceId(token.uid)
        val response = try {
            transport.execute(HttpRequest(
                "POST", "${config.apiBase.trimEnd('/')}/api/account-devices",
                mapOf("Authorization" to "Bearer ${token.idToken}", "Origin" to config.origin, "Content-Type" to "application/json", "Accept" to "application/json"),
                buildJsonObject { put("id", id) }.toString(),
            ))
        } catch (failure: NetworkException) { return@withToken AccountResult.Err(failure.toAccountFailure()) }
        when (response.status) {
            in 200..299 -> parse(response.body)?.let { AccountResult.Ok(AccountDevicesReply(it, id)) } ?: AccountResult.Err(AccountFailure.InvalidResponse)
            401 -> AccountResult.Err(AccountFailure.SessionExpired)
            403 -> AccountResult.Err(AccountFailure.Forbidden)
            429 -> AccountResult.Err(AccountFailure.RateLimited)
            in 500..599 -> AccountResult.Err(AccountFailure.Server)
            else -> AccountResult.Err(AccountFailure.InvalidResponse)
        }
    }

    /** UUID estável por conta neste aparelho (a web guarda o mesmo em `helena.security-device.v1`). */
    private fun deviceId(uid: String): String {
        val prefs = context.getSharedPreferences("account_device", Context.MODE_PRIVATE)
        val stored = prefs.getString("id:$uid", null)
        if (stored != null && UUID_FORMAT.matches(stored)) return stored
        val id = UUID.randomUUID().toString()
        prefs.edit().putString("id:$uid", id).apply()
        return id
    }

    private fun parse(body: String): List<AccountDevice>? = try {
        val list = ((Json.parseToJsonElement(body) as? JsonObject)?.get("devices") as? JsonArray) ?: return null
        if (list.size > 30) return null
        list.map { item ->
            val o = item as? JsonObject ?: return null
            val id = (o["id"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
            val browser = (o["browser"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
            val system = (o["system"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
            val seen = (o["lastSeen"] as? JsonPrimitive)?.longOrNull ?: return null
            if (seen <= 0 || seen > System.currentTimeMillis() + 60_000) return null
            AccountDevice(id, browser, system, seen)
        }
    } catch (_: IllegalArgumentException) { null }

    private companion object { val UUID_FORMAT = Regex("^[a-f0-9-]{36}$") }
}
