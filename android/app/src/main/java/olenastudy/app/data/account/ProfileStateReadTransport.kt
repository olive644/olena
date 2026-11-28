package olenastudy.app.data.account

import olenastudy.app.data.auth.AccountConfig
import olenastudy.app.data.network.HttpRequest
import olenastudy.app.data.network.HttpResponse
import olenastudy.app.data.network.HttpTransport
import olenastudy.app.data.network.UrlConnectionTransport

/**
 * Full state is necessary for the existing root ETag/CAS: a streak projection must never be PUT back.
 * Opt in only for that exact GET. Other reads, auth and writes retain their original transport/budget.
 * This cap deliberately rejects larger legal workspaces; it is not the Firebase storage allowance.
 */
internal class ProfileStateReadTransport(
    config: AccountConfig,
    private val ordinary: HttpTransport,
    private val stateReader: HttpTransport = UrlConnectionTransport(
        maxResponseBytes = MAX_STATE_RESPONSE_BYTES,
        maxErrorResponseBytes = UrlConnectionTransport.MAX_RESPONSE_BYTES,
    ),
) : HttpTransport {
    private val stateUrl = Regex(
        "^${Regex.escape(config.databaseUrl.trimEnd('/'))}/users/[A-Za-z0-9]{1,128}/stateV2\\.json\\?auth=[A-Za-z0-9%._~+*=-]+$",
    )
    private val configured = config.isComplete && config.databaseUrl.startsWith("https://")

    override suspend fun execute(request: HttpRequest): HttpResponse {
        val rootRead = configured && request.method == "GET" && request.body == null &&
            stateUrl.matches(request.url) && request.headers.any { (name, value) ->
                name.equals("X-Firebase-ETag", ignoreCase = true) && value == "true"
            }
        return (if (rootRead) stateReader else ordinary).execute(request)
    }

    companion object {
        // Wire bytes, not characters. No unbounded read, fallback or retry above this budget.
        const val MAX_STATE_RESPONSE_BYTES = 8_000_000
    }
}
