package olenastudy.app.data.network

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Uma requisição HTTPS já montada. O corpo, quando existe, é texto (JSON ou formulário). */
data class HttpRequest(
    val method: String,
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val body: String? = null,
    val timeoutMs: Int = 15_000,
    // A conditional write needs its status, not Firebase's echoed full state. Errors remain bounded/readable.
    val discardSuccessfulBody: Boolean = false,
)

data class HttpResponse(val status: Int, val body: String, val headers: Map<String, String> = emptyMap())

/** Por que a requisição nem chegou a uma resposta HTTP. */
enum class NetworkFailure { Offline, Timeout, Insecure, TooLarge, Other }

class NetworkException(val failure: NetworkFailure, cause: Throwable? = null) : IOException(failure.name, cause)

/**
 * Porta única de rede da camada de conta. Existe como interface para os testes trocarem a rede por um
 * roteiro, sem abrir socket. Qualquer falha de transporte vira [NetworkException], nunca outro tipo.
 */
interface HttpTransport {
    @Throws(NetworkException::class)
    suspend fun execute(request: HttpRequest): HttpResponse
}

/**
 * Implementação com HttpURLConnection: nenhuma dependência nova. Só HTTPS (texto puro é recusado antes de
 * abrir a conexão), sem seguir redirecionamentos (um redirecionamento levaria o token para outro endereço),
 * com limite de tamanho da resposta e sem escrever URL, cabeçalho ou corpo em log.
 */
class UrlConnectionTransport(
    private val maxResponseBytes: Int = MAX_RESPONSE_BYTES,
    private val maxErrorResponseBytes: Int = maxResponseBytes,
) : HttpTransport {
    override suspend fun execute(request: HttpRequest): HttpResponse =
        withContext(Dispatchers.IO) {
            if (!request.url.startsWith("https://")) throw NetworkException(NetworkFailure.Insecure)
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(request.url).openConnection() as HttpURLConnection).apply {
                    requestMethod = request.method
                    connectTimeout = request.timeoutMs
                    readTimeout = request.timeoutMs
                    instanceFollowRedirects = false
                    useCaches = false
                    request.headers.forEach { (name, value) -> setRequestProperty(name, value) }
                    if (request.body != null) {
                        doOutput = true
                        outputStream.use { it.write(request.body.toByteArray(Charsets.UTF_8)) }
                    }
                }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                // Only the concurrency token is exposed, never cookies or authenticated URLs.
                val headers = connection.getHeaderField("ETag")?.let { mapOf("ETag" to it) } ?: emptyMap()
                val limit = if (status in 200..299) maxResponseBytes else maxErrorResponseBytes
                HttpResponse(status, stream?.let { readResponseBody(it, status, limit, request.discardSuccessfulBody) } ?: "", headers)
            } catch (failure: NetworkException) {
                throw failure
            } catch (failure: SocketTimeoutException) {
                throw NetworkException(NetworkFailure.Timeout, failure)
            } catch (failure: UnknownHostException) {
                throw NetworkException(NetworkFailure.Offline, failure)
            } catch (failure: ConnectException) {
                throw NetworkException(NetworkFailure.Offline, failure)
            } catch (failure: SSLException) {
                // Certificado inválido ou conexão interceptada: não se tenta contornar.
                throw NetworkException(NetworkFailure.Insecure, failure)
            } catch (failure: IOException) {
                throw NetworkException(NetworkFailure.Other, failure)
            } finally {
                connection?.disconnect()
            }
        }

    companion object {
        const val MAX_RESPONSE_BYTES = 1_000_000

        internal fun readResponseBody(input: java.io.InputStream, status: Int, limit: Int, discardSuccessfulBody: Boolean): String =
            input.use { if (discardSuccessfulBody && status in 200..299) "" else readLimited(it, limit) }

        internal fun readLimited(input: java.io.InputStream, limit: Int): String {
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                if (out.size() + read > limit) throw NetworkException(NetworkFailure.TooLarge)
                out.write(buffer, 0, read)
            }
            return out.toString(Charsets.UTF_8.name())
        }
    }
}
