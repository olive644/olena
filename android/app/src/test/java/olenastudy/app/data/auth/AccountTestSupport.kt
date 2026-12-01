package olenastudy.app.data.auth

import java.util.Base64
import olenastudy.app.data.network.HttpRequest
import olenastudy.app.data.network.HttpResponse
import olenastudy.app.data.network.HttpTransport
import olenastudy.app.data.network.NetworkException
import olenastudy.app.data.network.NetworkFailure

/** Rede de mentira: cada resposta é escolhida pela requisição. Guarda tudo o que foi pedido. */
class FakeTransport(private val handler: (HttpRequest) -> Any) : HttpTransport {
    val requests = mutableListOf<HttpRequest>()

    override suspend fun execute(request: HttpRequest): HttpResponse {
        requests += request
        return when (val answer = handler(request)) {
            is HttpResponse -> answer
            is NetworkFailure -> throw NetworkException(answer)
            else -> error("resposta de teste inválida")
        }
    }
}

class MemoryVault(var saved: StoredSession? = null) : SessionVault {
    var clears = 0

    override suspend fun load(): StoredSession? = saved

    override suspend fun save(session: StoredSession) {
        saved = session
    }

    override suspend fun clear() {
        saved = null
        clears++
    }
}

/** ID token de teste com o formato de um JWT do Firebase. A assinatura não existe: o app não a verifica. */
fun fakeIdToken(uid: String, provider: String = "password"): String {
    fun part(text: String) = Base64.getUrlEncoder().withoutPadding().encodeToString(text.toByteArray())
    return part("""{"alg":"RS256"}""") + "." + part("""{"user_id":"$uid","sub":"$uid","exp":4102444800,"firebase":{"sign_in_provider":"$provider"}}""") + "." + part("sig")
}

val testConfig = AccountConfig(apiKey = "test-key", projectId = "demo", databaseUrl = "https://demo-default-rtdb.firebaseio.com")

fun ok(body: String) = HttpResponse(200, body)

fun signInBody(uid: String, email: String? = "ana@example.com", refresh: String = "refresh-1", provider: String = "password", seconds: Long = 3600) =
    "{" + listOfNotNull(
        "\"idToken\":\"${fakeIdToken(uid, provider)}\"",
        "\"refreshToken\":\"$refresh\"",
        "\"localId\":\"$uid\"",
        "\"expiresIn\":\"$seconds\"",
        email?.let { "\"email\":\"$it\"" },
    ).joinToString(",") + "}"

fun refreshBody(uid: String, refresh: String = "refresh-1", seconds: Long = 3600) =
    """{"id_token":"${fakeIdToken(uid)}","refresh_token":"$refresh","user_id":"$uid","expires_in":"$seconds"}"""

fun firebaseError(code: String, status: Int = 400) = HttpResponse(status, """{"error":{"code":$status,"message":"$code"}}""")
