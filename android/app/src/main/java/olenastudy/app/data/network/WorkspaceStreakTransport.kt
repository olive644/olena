package olenastudy.app.data.network

import java.io.IOException
import java.io.FilterInputStream
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.MalformedURLException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.nio.charset.CharacterCodingException
import javax.net.ssl.SSLException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import olenastudy.app.data.account.WorkspaceProjectionFormatException
import olenastudy.app.data.account.WorkspaceProjectionLimits
import olenastudy.app.data.account.WorkspaceStreakProjection

/** GET exclusivo do item workspace. A resposta continua sendo string JSON REST ou null. */
class WorkspaceStreakTransport internal constructor(
    private val open: (URL) -> HttpURLConnection,
    private val nanoTime: () -> Long,
) : HttpTransport {
    constructor() : this({ it.openConnection() as HttpURLConnection }, System::nanoTime)

    override suspend fun execute(request: HttpRequest): HttpResponse = withContext(Dispatchers.IO) {
        val url = try { URL(request.url) } catch (failure: MalformedURLException) { throw NetworkException(NetworkFailure.Insecure, failure) }
        if (url.protocol != "https" || url.userInfo != null || url.ref != null) throw NetworkException(NetworkFailure.Insecure)
        if (request.method != "GET" || request.body != null || !PATH.matches(url.path)) throw NetworkException(NetworkFailure.Insecure)
        val started = nanoTime()
        val context = currentCoroutineContext()
        fun checkRead() {
            context.ensureActive()
            if (nanoTime() - started >= 30_000_000_000L) throw NetworkException(NetworkFailure.Timeout)
        }
        var connection: HttpURLConnection? = null
        try {
            connection = open(url).apply {
                requestMethod = "GET"
                connectTimeout = request.timeoutMs.coerceIn(1, 15_000)
                readTimeout = request.timeoutMs.coerceIn(1, 15_000)
                instanceFollowRedirects = false
                useCaches = false
                request.headers.forEach { (name, value) -> setRequestProperty(name, value) }
                setRequestProperty("Accept-Encoding", "identity")
            }
            val status = connection.responseCode
            checkRead()
            val limit = if (status in 200..299) WorkspaceStreakProjection.MAX_WIRE_BYTES else UrlConnectionTransport.MAX_RESPONSE_BYTES.toLong()
            if (connection.getHeaderFieldLong("Content-Length", -1L) > limit) throw NetworkException(NetworkFailure.TooLarge)
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.use {
                if (status !in 200..299) {
                    val error = object : FilterInputStream(it) {
                        override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
                            checkRead()
                            val size = `in`.read(bytes, offset, length)
                            checkRead()
                            return size
                        }
                    }
                    UrlConnectionTransport.readLimited(error, UrlConnectionTransport.MAX_RESPONSE_BYTES)
                }
                else {
                    try {
                        val projected = WorkspaceStreakProjection.readRest(it, WorkspaceProjectionLimits(), ::checkRead)
                        projected?.let { text -> JsonPrimitive(text).toString() } ?: "null"
                    } catch (_: WorkspaceProjectionFormatException) { "" }
                    catch (_: CharacterCodingException) { "" }
                }
            } ?: ""
            checkRead()
            HttpResponse(status, body)
        } catch (failure: NetworkException) { throw failure }
        catch (failure: SocketTimeoutException) { throw NetworkException(NetworkFailure.Timeout, failure) }
        catch (failure: UnknownHostException) { throw NetworkException(NetworkFailure.Offline, failure) }
        catch (failure: ConnectException) { throw NetworkException(NetworkFailure.Offline, failure) }
        catch (failure: SSLException) { throw NetworkException(NetworkFailure.Insecure, failure) }
        catch (failure: IOException) { throw NetworkException(NetworkFailure.Other, failure) }
        finally { connection?.disconnect() }
    }

    private companion object {
        // k_ + base64url(helenastudy.workspace.v1), sem autorizar outro item ou operação.
        val PATH = Regex("^/users/[A-Za-z0-9]{1,128}/stateV2/items/k_aGVsZW5hc3R1ZHkud29ya3NwYWNlLnYx\\.json$")
    }
}
