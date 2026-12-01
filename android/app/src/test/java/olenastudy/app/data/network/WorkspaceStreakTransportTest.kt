package olenastudy.app.data.network

import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CancellationException
import javax.net.ssl.SSLException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import olenastudy.app.data.account.WorkspaceStreakProjection
import org.junit.Assert.*
import org.junit.Test

internal const val workspaceTestUrl = "https://demo-default-rtdb.firebaseio.com/users/uid1/stateV2/items/k_aGVsZW5hc3R1ZHkud29ya3NwYWNlLnYx.json?auth=synthetic"

internal class WorkspaceTestConnection(
    val bytes: ByteArray,
    private val code: Int = 200,
    private val declaredLength: Long = -1,
) : HttpURLConnection(URL(workspaceTestUrl)) {
    var disconnected = false
    var streamOpened = false
    var streamClosed = false
    override fun connect() = Unit
    override fun disconnect() { disconnected = true }
    override fun usingProxy() = false
    override fun getResponseCode() = code
    override fun getHeaderFieldLong(name: String, default: Long) = if (name == "Content-Length") declaredLength else default
    private fun stream(): InputStream {
        streamOpened = true
        return object : java.io.ByteArrayInputStream(bytes) {
            override fun close() { streamClosed = true; super.close() }
        }
    }
    override fun getInputStream() = stream()
    override fun getErrorStream() = stream()
}

class WorkspaceStreakTransportTest {
    private fun transport(connection: WorkspaceTestConnection) = WorkspaceStreakTransport({ connection }, System::nanoTime)
    private fun body(inner: String) = JsonPrimitive(inner).toString().toByteArray()
    private fun refusal(expected: NetworkFailure, block: suspend () -> Unit) = runBlocking {
        try { block(); fail("expected refusal") }
        catch (failure: NetworkException) { assertEquals(expected, failure.failure) }
    }

    @Test fun `dedicated transport rejects other endpoints operations and insecure URLs before opening`() {
        val transport = WorkspaceStreakTransport({ error("must not open") }, System::nanoTime)
        for (request in listOf(
            HttpRequest("GET", workspaceTestUrl.replace("https:", "http:")),
            HttpRequest("GET", "not-a-url"),
            HttpRequest("GET", workspaceTestUrl.replace("/users/uid1/", "/users/uid1/other/")),
            HttpRequest("GET", workspaceTestUrl.replace("k_aGVsZW5hc3R1ZHkud29ya3NwYWNlLnYx", "another-key")),
            HttpRequest("GET", workspaceTestUrl + "#fragment"),
            HttpRequest("GET", workspaceTestUrl.replace("https://", "https://someone@")),
            HttpRequest("POST", workspaceTestUrl), HttpRequest("GET", workspaceTestUrl, body = "{}"),
        )) refusal(NetworkFailure.Insecure) { transport.execute(request) }
    }

    @Test fun `preserves REST string contract and strict connection policy and closes resources`() = runBlocking {
        val connection = WorkspaceTestConnection(body("""{"notes":"discard","focusSessions":[]}"""))
        val response = transport(connection).execute(HttpRequest("GET", workspaceTestUrl, mapOf("Accept" to "application/json")))
        assertEquals(200, response.status)
        assertEquals("""{"focusSessions":[]}""", Json.parseToJsonElement(response.body).jsonPrimitive.content)
        assertFalse(connection.instanceFollowRedirects)
        assertFalse(connection.useCaches)
        assertEquals(15_000, connection.connectTimeout)
        assertEquals(15_000, connection.readTimeout)
        assertEquals("identity", connection.getRequestProperty("Accept-Encoding"))
        assertTrue(connection.disconnected && connection.streamClosed)
    }

    @Test fun `rejects declared oversize response before opening body and closes connection`() {
        val connection = WorkspaceTestConnection(ByteArray(0), declaredLength = WorkspaceStreakProjection.MAX_WIRE_BYTES + 1)
        refusal(NetworkFailure.TooLarge) { transport(connection).execute(HttpRequest("GET", workspaceTestUrl)) }
        assertFalse(connection.streamOpened)
        assertTrue(connection.disconnected)
    }

    @Test fun `keeps one MB error response limit and never follows redirects`() = runBlocking {
        val redirect = WorkspaceTestConnection("redirect".toByteArray(), 302)
        assertEquals(302, transport(redirect).execute(HttpRequest("GET", workspaceTestUrl)).status)
        assertFalse(redirect.instanceFollowRedirects)
        val error = WorkspaceTestConnection(ByteArray(UrlConnectionTransport.MAX_RESPONSE_BYTES + 1), 403)
        refusal(NetworkFailure.TooLarge) { transport(error).execute(HttpRequest("GET", workspaceTestUrl)) }
        assertTrue(error.disconnected && error.streamClosed)
    }

    @Test fun `malformed and invalid UTF8 success bodies remain errors not absent items`() = runBlocking {
        for (bytes in listOf("{}".toByteArray(), byteArrayOf(0x22, 0xc3.toByte(), 0x28, 0x22))) {
            assertEquals("", transport(WorkspaceTestConnection(bytes)).execute(HttpRequest("GET", workspaceTestUrl)).body)
        }
        assertEquals("null", transport(WorkspaceTestConnection("null".toByteArray())).execute(HttpRequest("GET", workspaceTestUrl)).body)
    }

    @Test fun `TLS failure and total budget are not bypassed`() {
        refusal(NetworkFailure.Insecure) { WorkspaceStreakTransport({ throw SSLException("synthetic") }, System::nanoTime).execute(HttpRequest("GET", workspaceTestUrl)) }
        var reads = 0
        val connection = WorkspaceTestConnection(body("""{"focusSessions":[]}"""))
        val transport = WorkspaceStreakTransport({ connection }) { if (reads++ == 0) 0L else 30_000_000_000L }
        refusal(NetworkFailure.Timeout) { transport.execute(HttpRequest("GET", workspaceTestUrl)) }
        assertTrue(connection.disconnected)
    }

    @Test fun `budget is checked during body reads and cancellation is propagated`() {
        var checks = 0
        val connection = WorkspaceTestConnection(body("""{"focusSessions":[]}"""))
        val transport = WorkspaceStreakTransport({ connection }) { if (checks++ < 2) 0L else 30_000_000_000L }
        refusal(NetworkFailure.Timeout) { transport.execute(HttpRequest("GET", workspaceTestUrl)) }
        assertTrue(connection.streamOpened && connection.streamClosed && connection.disconnected)
        try {
            runBlocking {
                WorkspaceStreakTransport({ throw CancellationException("synthetic cancellation") }, System::nanoTime)
                    .execute(HttpRequest("GET", workspaceTestUrl))
            }
            fail("cancellation must propagate")
        } catch (_: CancellationException) { }
    }

    @Test fun `error body reads obey total budget and declared error limit`() {
        var checks = 0
        val connection = WorkspaceTestConnection("Permission denied".toByteArray(), 403)
        val transport = WorkspaceStreakTransport({ connection }) { if (checks++ < 2) 0L else 30_000_000_000L }
        refusal(NetworkFailure.Timeout) { transport.execute(HttpRequest("GET", workspaceTestUrl)) }
        assertTrue(connection.streamOpened && connection.streamClosed && connection.disconnected)

        val declared = WorkspaceTestConnection(ByteArray(0), 403, UrlConnectionTransport.MAX_RESPONSE_BYTES + 1L)
        refusal(NetworkFailure.TooLarge) { transport(declared).execute(HttpRequest("GET", workspaceTestUrl)) }
        assertFalse(declared.streamOpened)
        assertTrue(declared.disconnected)
    }
}
