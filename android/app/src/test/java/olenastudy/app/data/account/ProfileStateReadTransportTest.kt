package olenastudy.app.data.account

import java.io.File
import java.io.InputStream
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import olenastudy.app.data.auth.*
import olenastudy.app.data.network.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Synthetic account only. The same byte reader as HTTPS reproduces the 1 MB failure. */
class ProfileStateReadTransportTest {
    @get:Rule val temporary = TemporaryFolder()
    private val rootUrl = "${testConfig.databaseUrl}/users/A/stateV2.json?auth=example"
    private val rootGet = HttpRequest("GET", rootUrl, mapOf("X-Firebase-ETag" to "true"))
    private val profileKey = AccountStateKeys.wire(AccountStateKeys.PROFILE)
    private val workspaceKey = AccountStateKeys.wire(AccountProfileStreaks.WORKSPACE_KEY)

    private fun fixture(): JsonObject = buildJsonObject {
        put("version", 2); put("updatedAt", 100); put("futureMetadata", "keep")
        put("items", buildJsonObject {
            put(profileKey, """{"name":"Example","cardFavorites":[],"unknown":{"xp":123}}""")
            put(workspaceKey, buildJsonObject { put("notes", "é".repeat(550_000)); put("focusSessions", JsonArray(emptyList())) }.toString())
            put("k_future", "keep exactly")
        })
    }

    private class Reader(val limit: Int, var body: String = "{}", var status: Int = 200) : HttpTransport {
        val calls = mutableListOf<HttpRequest>()
        override suspend fun execute(request: HttpRequest): HttpResponse {
            calls += request
            if (request.method == "PUT") return HttpResponse(204, "")
            val budget = if (status in 200..299) limit else UrlConnectionTransport.MAX_RESPONSE_BYTES
            val text = UrlConnectionTransport.readLimited(body.byteInputStream(), budget)
            return HttpResponse(status, text, mapOf("ETag" to "\"one\""))
        }
    }

    private suspend fun session(): AccountSessionManager {
        val auth = FakeTransport { ok(refreshBody("A")) }
        return AccountSessionManager(testConfig, FirebaseAuthApi(testConfig, auth), MemoryVault(StoredSession("A", null, "refresh"))).also { it.restore() }
    }

    @Test fun `full state above 1 MB is read only by scoped reader without changing request or ETag`() = runBlocking {
        val wire = fixture().toString()
        assertTrue(wire.toByteArray().size > UrlConnectionTransport.MAX_RESPONSE_BYTES)
        val ordinary = Reader(UrlConnectionTransport.MAX_RESPONSE_BYTES, wire)
        val large = Reader(ProfileStateReadTransport.MAX_STATE_RESPONSE_BYTES, wire)
        try { ordinary.execute(rootGet); fail("old transport must reject fixture") }
        catch (failure: NetworkException) { assertEquals(NetworkFailure.TooLarge, failure.failure) }
        val result = ProfileStateReadTransport(testConfig, ordinary, large).execute(rootGet)
        assertEquals(wire, result.body)
        assertEquals("\"one\"", result.headers["ETag"])
        assertEquals(listOf(rootGet), large.calls)
        assertEquals(1, ordinary.calls.size)
    }

    @Test fun `larger budget excludes other endpoints origins paths methods queries and missing ETag request`() = runBlocking {
        val ordinary = Reader(UrlConnectionTransport.MAX_RESPONSE_BYTES)
        val large = Reader(ProfileStateReadTransport.MAX_STATE_RESPONSE_BYTES)
        val transport = ProfileStateReadTransport(testConfig, ordinary, large)
        val requests = listOf(
            rootGet.copy(method = "PUT", body = "{}"), rootGet.copy(method = "POST"), rootGet.copy(body = "{}"),
            rootGet.copy(headers = emptyMap()), rootGet.copy(headers = mapOf("X-Firebase-ETag" to "false")),
            rootGet.copy(url = rootUrl.replace("https://", "http://")),
            rootGet.copy(url = rootUrl.replace("demo-default-rtdb", "other-default-rtdb")),
            rootGet.copy(url = rootUrl.replace("/A/", "/../")), rootGet.copy(url = rootUrl.replace("/A/", "/A%2FB/")),
            rootGet.copy(url = rootUrl.replace("stateV2.json", "stateV2/items/key.json")),
            rootGet.copy(url = "$rootUrl&shallow=true"), rootGet.copy(url = "$rootUrl#fragment"),
            rootGet.copy(url = "${testConfig.apiBase}/api/profile-social?auth=example"),
        )
        requests.forEach { transport.execute(it) }
        assertEquals(requests, ordinary.calls)
        assertTrue(large.calls.isEmpty())
    }

    @Test fun `scoped failure is propagated without falling back and error responses retain 1 MB budget`() = runBlocking {
        val ordinary = Reader(UrlConnectionTransport.MAX_RESPONSE_BYTES)
        val large = Reader(ProfileStateReadTransport.MAX_STATE_RESPONSE_BYTES, "x".repeat(1_000_001), 500)
        try { ProfileStateReadTransport(testConfig, ordinary, large).execute(rootGet); fail("error too large") }
        catch (failure: NetworkException) { assertEquals(NetworkFailure.TooLarge, failure.failure) }
        assertTrue(ordinary.calls.isEmpty())
    }

    @Test fun `read budget accepts exact 8 MB boundary and refuses next byte`() {
        fun repeated(size: Int) = object : InputStream() {
            var remaining = size
            override fun read(): Int = if (remaining-- > 0) 'a'.code else -1
            override fun read(buffer: ByteArray, off: Int, len: Int): Int {
                if (remaining <= 0) return -1
                val count = minOf(len, remaining)
                buffer.fill('a'.code.toByte(), off, off + count); remaining -= count
                return count
            }
        }
        val cap = ProfileStateReadTransport.MAX_STATE_RESPONSE_BYTES
        assertEquals(8_000_000, cap)
        assertEquals(cap, UrlConnectionTransport.readLimited(repeated(cap), cap).length)
        try { UrlConnectionTransport.readLimited(repeated(cap + 1), cap); fail("cap exceeded") }
        catch (failure: NetworkException) { assertEquals(NetworkFailure.TooLarge, failure.failure) }
        assertEquals(1_000_000, UrlConnectionTransport.MAX_RESPONSE_BYTES)
    }

    @Test fun `favorite edit preserves entire large workspace unknown fields and root CAS`() = runBlocking {
        val before = fixture()
        val ordinary = Reader(UrlConnectionTransport.MAX_RESPONSE_BYTES, before.toString())
        val large = Reader(ProfileStateReadTransport.MAX_STATE_RESPONSE_BYTES, before.toString())
        val transport = ProfileStateReadTransport(testConfig, ordinary, large)
        val queue = FileFavoriteEditQueue(File(temporary.root, "intents"))
        val editor = AccountProfileEdits(testConfig, transport, session(), queue, { _, _, _ -> AccountResult.Ok(setOf("major-01")) }, { 101L })
        val result = editor.save("A", FavoriteField.Cards, listOf("major-01"), emptyList())
        assertEquals("ordinary=${ordinary.calls.map { it.method }}, scoped=${large.calls.map { it.method }}", AccountResult.Ok(FavoriteEditStatus.Sent), result)
        val write = ordinary.calls.single()
        assertEquals("PUT", write.method)
        assertEquals("\"one\"", write.headers["If-Match"])
        val after = Json.parseToJsonElement(write.body!!).jsonObject
        assertEquals(before["items"]!!.jsonObject.filterKeys { it != profileKey }, after["items"]!!.jsonObject.filterKeys { it != profileKey })
        assertEquals(before["futureMetadata"], after["futureMetadata"])
        assertEquals(JsonPrimitive(101), after["updatedAt"])
        val profile = Json.parseToJsonElement(after["items"]!!.jsonObject[profileKey]!!.jsonPrimitive.content).jsonObject
        assertEquals(JsonArray(listOf(JsonPrimitive("major-01"))), profile["cardFavorites"])
        assertEquals(Json.parseToJsonElement("""{"xp":123}"""), profile["unknown"])
        assertNull(queue.read("A", FavoriteField.Cards))
    }

    @Test fun `above scoped budget or changed account never writes or clears the intent`() = runBlocking {
        val ordinary = Reader(UrlConnectionTransport.MAX_RESPONSE_BYTES)
        val tooLarge = FakeTransport { NetworkFailure.TooLarge }
        val queue = FileFavoriteEditQueue(File(temporary.root, "intents"))
        val editor = AccountProfileEdits(testConfig, ProfileStateReadTransport(testConfig, ordinary, tooLarge), session(), queue, { _, _, _ -> AccountResult.Ok(setOf("major-01")) })
        val result = editor.save("A", FavoriteField.Cards, listOf("major-01"), emptyList())
        assertEquals(AccountResult.Err(AccountFailure.InvalidResponse), result)
        assertNotNull(queue.read("A", FavoriteField.Cards))
        assertTrue(ordinary.calls.isEmpty())
        assertEquals(AccountResult.Err(AccountFailure.AccountChanged), editor.flush("B", FavoriteField.Cards))
        assertEquals(1, tooLarge.requests.size)
    }
}
