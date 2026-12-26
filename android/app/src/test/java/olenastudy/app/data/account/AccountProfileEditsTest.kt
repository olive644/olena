package olenastudy.app.data.account

import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import olenastudy.app.data.auth.*
import olenastudy.app.data.network.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Entirely scripted HTTP, no sockets, emulator or real account. */
class AccountProfileEditsTest {
    @get:Rule val temporary = TemporaryFolder()
    private val field = FavoriteField.Cards
    private val key = AccountStateKeys.wire(AccountStateKeys.PROFILE)
    private val card = "major-01"

    private fun profile() = buildJsonObject {
        put("name", "Example")
        put("cardFavorites", JsonArray(emptyList()))
        put("achievementFavorites", JsonArray(listOf(JsonPrimitive("earned-achievement"))))
        put("xpLedger", buildJsonObject { put("total", 12345); put("receipts", JsonArray(listOf(JsonPrimitive("receipt-a")))) })
        put("achievementHistory", buildJsonObject { put("earned-achievement", "2026-01-01T00:00:00Z") })
        put("unknown", buildJsonObject { put("nested", "preserve") })
    }

    private fun root(profile: JsonObject = profile()) = buildJsonObject {
        put("version", 2)
        put("updatedAt", 100)
        put("futureMetadata", "preserve")
        put("items", buildJsonObject {
            put(key, profile.toString())
            put("k_other", "{\"history\":[1,2,3]}")
        })
    }

    private inner class Server {
        var state: JsonElement = root()
        var offline = false
        var etag: String? = "\"one\""
        var putStatus = 204
        var timeoutAfterPut = false
        var onGet: (suspend () -> Unit)? = null
        var onPut: (() -> Unit)? = null
        val calls = mutableListOf<HttpRequest>()
        val transport = object : HttpTransport {
            override suspend fun execute(request: HttpRequest): HttpResponse {
                if (request.url.contains("securetoken")) return ok(refreshBody("A"))
                if (request.url.contains("identitytoolkit")) return ok(signInBody("B"))
                calls += request
                if (offline) throw NetworkException(NetworkFailure.Offline)
                if (request.method == "GET") {
                    onGet?.invoke()
                    return HttpResponse(200, state.toString(), etag?.let { mapOf("etag" to it) } ?: emptyMap())
                }
                check(request.method == "PUT")
                // Firebase's real HTTP 400: conditional writes cannot combine If-Match with print=silent.
                if (request.url.contains("print=silent") && request.headers.containsKey("If-Match"))
                    return HttpResponse(400, """{"error":"Mixing 'print=silent' and if-match requests is not supported"}""")
                onPut?.invoke()
                if (putStatus in 200..299) state = Json.parseToJsonElement(request.body!!)
                if (timeoutAfterPut) throw NetworkException(NetworkFailure.Timeout)
                return HttpResponse(putStatus, "")
            }
        }
        suspend fun session(): AccountSessionManager = AccountSessionManager(testConfig, FirebaseAuthApi(testConfig, transport), MemoryVault(StoredSession("A", null, "refresh"))).also { it.restore() }
        fun queue() = FileFavoriteEditQueue(File(temporary.root, "queue"))
        fun edits(session: AccountSessionManager, owned: Set<String> = setOf(card, "earned-achievement")) = AccountProfileEdits(
            testConfig, transport, session, queue(), { _, _, _ -> AccountResult.Ok(owned) }, { 50L },
        )
        fun writes() = calls.filter { it.method == "PUT" }
    }

    private fun status(result: AccountResult<FavoriteEditStatus>) = (result as AccountResult.Ok).value
    private fun stored(root: JsonElement) = Json.parseToJsonElement(root.jsonObject["items"]!!.jsonObject[key]!!.jsonPrimitive.content).jsonObject

    @Test fun `Firebase bare hash ETag is echoed exactly in conditional PUT`() = runBlocking {
        val hash = "ViJFJowpbyRvgGNPzPJdGeN+mCY="
        val server = Server().apply { etag = hash }
        assertEquals(FavoriteEditStatus.Sent, status(server.edits(server.session()).save("A", field, listOf(card), emptyList())))
        assertEquals(hash, server.writes().single().headers["If-Match"])
        assertFalse(server.writes().single().url.contains("print="))
        assertTrue(server.writes().single().discardSuccessfulBody)
    }

    @Test fun `unsafe or wildcard ETags cannot authorize PUT or remove queue`() = runBlocking {
        for (tag in listOf("", "*", "null_etag", "W/\"one\"", "one,two", "one\r\nInjected: yes", "\"one\",\"two\"", "\"\"")) {
            val server = Server().apply { etag = tag }
            assertEquals(FavoriteEditStatus.Rejected(FavoriteEditIssue.MissingEtag),
                status(server.edits(server.session()).save("A", field, listOf(card), emptyList())))
            assertTrue(server.writes().isEmpty())
            assertNotNull(server.queue().read("A", field))
        }
    }

    @Test fun `conditional edit preserves XP history unknown profile fields and sibling items`() = runBlocking {
        val server = Server()
        val before = server.state.jsonObject
        assertEquals(FavoriteEditStatus.Sent, status(server.edits(server.session()).save("A", field, listOf(card), emptyList())))
        val after = server.state.jsonObject
        assertEquals(stored(before).filterKeys { it != field.wire }, stored(after).filterKeys { it != field.wire })
        assertEquals(before["items"]!!.jsonObject.filterKeys { it != key }, after["items"]!!.jsonObject.filterKeys { it != key })
        assertEquals(before["futureMetadata"], after["futureMetadata"])
        assertEquals(JsonPrimitive(101), after["updatedAt"])
        assertEquals(JsonPrimitive(2), after["version"])
        assertTrue(after["items"]!!.jsonObject[key]!!.jsonPrimitive.isString)
        assertEquals("true", server.calls.first().headers["X-Firebase-ETag"])
        assertEquals("\"one\"", server.writes().single().headers["If-Match"])
        assertNull(server.queue().read("A", field))
    }

    @Test fun `412 preserves concurrent XP and keeps intent without fallback`() = runBlocking {
        val server = Server().apply { etag = "ViJFJowpbyRvgGNPzPJdGeN+mCY=" }
        val concurrent = root(JsonObject(profile() + ("xpLedger" to buildJsonObject { put("total", 99999); put("newReceipt", true) })))
        server.onPut = { server.state = concurrent }
        server.putStatus = 412
        assertEquals(FavoriteEditStatus.Rejected(FavoriteEditIssue.Conflict), status(server.edits(server.session()).save("A", field, listOf(card), emptyList())))
        assertEquals(concurrent, server.state)
        assertEquals(1, server.writes().size)
        assertEquals(server.etag, server.writes().single().headers["If-Match"])
        assertEquals(listOf(card), server.queue().read("A", field)!!.ids)
    }

    @Test fun `missing ETag never falls back to blind PUT`() = runBlocking {
        val server = Server().apply { etag = null }
        assertEquals(FavoriteEditStatus.Rejected(FavoriteEditIssue.MissingEtag), status(server.edits(server.session()).save("A", field, listOf(card), emptyList())))
        assertTrue(server.writes().isEmpty())
    }

    @Test fun `null empty malformed or object profile are errors never empty replacement`() = runBlocking {
        val server = Server()
        val edits = server.edits(server.session())
        val badProfiles = listOf(JsonNull, JsonObject(emptyMap()), JsonPrimitive("{}"), JsonPrimitive("broken"), JsonPrimitive("[]"))
        for (bad in badProfiles) {
            server.state = buildJsonObject { put("version", 2); put("updatedAt", 100); put("items", buildJsonObject { put(key, bad) }) }
            assertEquals(FavoriteEditStatus.Rejected(FavoriteEditIssue.UnknownProfile), status(edits.save("A", field, listOf(card), emptyList())))
        }
        server.state = JsonNull
        assertEquals(FavoriteEditStatus.Rejected(FavoriteEditIssue.UnknownProfile), status(edits.flush("A", field)))
        assertTrue(server.writes().isEmpty())
    }

    @Test fun `new account without profile item creates it and keeps the other items`() = runBlocking {
        val server = Server()
        server.state = buildJsonObject { put("version", 2); put("updatedAt", 100); put("items", buildJsonObject { put("k_other", "keep") }) }
        assertEquals(FavoriteEditStatus.Sent, status(server.edits(server.session()).save("A", field, listOf(card), null)))
        assertEquals(JsonArray(listOf(JsonPrimitive(card))), stored(server.state)[field.wire])
        assertEquals("keep", server.state.jsonObject["items"]!!.jsonObject["k_other"]!!.jsonPrimitive.content)
    }

    @Test fun `account that never saved anything is created only while still empty`() = runBlocking {
        val server = Server().apply { state = JsonNull; etag = "null_etag" }
        assertEquals(FavoriteEditStatus.Sent, status(server.edits(server.session()).save("A", field, listOf(card), null)))
        assertEquals("null_etag", server.writes().single().headers["If-Match"])
        assertEquals(JsonPrimitive(2), server.state.jsonObject["version"])
        assertEquals(JsonArray(listOf(JsonPrimitive(card))), stored(server.state)[field.wire])
    }

    @Test fun `explicit empty removes favorites without falling back to suggestions`() = runBlocking {
        val server = Server().apply { state = root(JsonObject(profile() + (field.wire to JsonArray(listOf(JsonPrimitive(card)))))) }
        assertEquals(FavoriteEditStatus.Sent, status(server.edits(server.session(), emptySet()).save("A", field, emptyList(), listOf(card))))
        assertEquals(JsonArray(emptyList()), stored(server.state)[field.wire])
    }

    @Test fun `only earned ids can be sent and duplicates or too many are rejected`() = runBlocking {
        val server = Server()
        val edits = server.edits(server.session(), emptySet())
        for (ids in listOf(listOf(card), listOf(card, card), listOf("a", "b", "c", "d"), listOf("../B"))) {
            assertEquals(FavoriteEditStatus.Rejected(FavoriteEditIssue.InvalidIds), status(edits.save("A", field, ids, emptyList())))
        }
        assertTrue(server.writes().isEmpty())
    }

    @Test fun `offline intent survives repository recreation and merges fresh XP on retry`() = runBlocking {
        val server = Server()
        val session = server.session()
        server.offline = true
        assertEquals(FavoriteEditStatus.Pending(AccountFailure.Offline), status(server.edits(session).save("A", field, listOf(card), emptyList())))
        server.offline = false
        val profile = JsonObject(profile() + ("xpLedger" to buildJsonObject { put("total", 50000); put("newReceipt", true) }))
        server.state = root(profile)
        assertEquals(FavoriteEditStatus.Sent, status(server.edits(session).flush("A", field)))
        assertEquals(profile["xpLedger"], stored(server.state)["xpLedger"])
        assertNull(server.queue().read("A", field))
    }

    @Test fun `offline favorite change by other device conflicts instead of overwriting`() = runBlocking {
        val server = Server()
        val session = server.session()
        server.offline = true
        server.edits(session).save("A", field, listOf(card), emptyList())
        server.offline = false
        server.state = root(JsonObject(profile() + (field.wire to JsonArray(listOf(JsonPrimitive("major-17"))))))
        assertEquals(FavoriteEditStatus.Rejected(FavoriteEditIssue.Conflict), status(server.edits(session).flush("A", field)))
        assertTrue(server.writes().isEmpty())
    }

    @Test fun `offline edits coalesce but preserve original baseline`() = runBlocking {
        val server = Server()
        val edits = server.edits(server.session())
        server.offline = true
        edits.save("A", field, listOf(card), emptyList())
        edits.save("A", field, emptyList(), listOf(card))
        assertEquals(PendingFavoriteEdit(emptyList(), emptyList()), server.queue().read("A", field))
        server.offline = false
        assertEquals(FavoriteEditStatus.Sent, status(edits.flush("A", field)))
        assertTrue(server.writes().isEmpty())
    }

    @Test fun `explicit choice after conflict can adopt freshly loaded baseline`() = runBlocking {
        val server = Server()
        val session = server.session()
        val edits = server.edits(session)
        server.offline = true
        edits.save("A", field, listOf(card), emptyList())
        server.offline = false
        // Another device adopted the same initial intent, then this user chooses to clear it after reloading.
        server.state = root(JsonObject(profile() + (field.wire to JsonArray(listOf(JsonPrimitive(card))))))
        assertEquals(FavoriteEditStatus.Rejected(FavoriteEditIssue.Conflict), status(edits.save("A", field, emptyList(), listOf(card))))
        assertEquals(FavoriteEditStatus.Sent, status(edits.save("A", field, emptyList(), listOf(card), rebasePending = true)))
        assertEquals(JsonArray(emptyList()), stored(server.state)[field.wire])
        assertEquals(1, server.writes().size)
    }

    @Test fun `account B never sends or consumes pending edit owned by A`() = runBlocking {
        val server = Server()
        val session = server.session()
        server.offline = true
        val edits = server.edits(session)
        edits.save("A", field, listOf(card), emptyList())
        session.signOut()
        session.signIn("example@example.com", "example-password")
        server.offline = false
        val count = server.calls.size
        assertEquals(AccountResult.Err(AccountFailure.AccountChanged), edits.flush("A", field))
        assertEquals(count, server.calls.size)
        assertNotNull(server.queue().read("A", field))
        assertNull(server.queue().read("B", field))
    }

    @Test fun `switch after GET prevents PUT and leaves A intent intact`() = runBlocking {
        val server = Server()
        val session = server.session()
        server.onGet = { session.signOut(); session.signIn("example@example.com", "example-password") }
        assertEquals(AccountResult.Err(AccountFailure.AccountChanged), server.edits(session).save("A", field, listOf(card), emptyList()))
        assertTrue(server.writes().isEmpty())
        assertNotNull(server.queue().read("A", field))
    }

    @Test fun `timeout after accepted PUT is pending then acknowledged without duplicate write`() = runBlocking {
        val server = Server().apply { timeoutAfterPut = true }
        val edits = server.edits(server.session())
        assertEquals(FavoriteEditStatus.Pending(AccountFailure.Timeout), status(edits.save("A", field, listOf(card), emptyList())))
        server.timeoutAfterPut = false
        assertEquals(FavoriteEditStatus.Sent, status(edits.flush("A", field)))
        assertEquals(1, server.writes().size)
    }

    @Test fun `achievement edit preserves card favorites and every other field`() = runBlocking {
        val server = Server()
        val before = stored(server.state)
        val achievements = FavoriteField.Achievements
        assertEquals(FavoriteEditStatus.Sent, status(server.edits(server.session()).save("A", achievements, emptyList(), listOf("earned-achievement"))))
        assertEquals(before.filterKeys { it != achievements.wire }, stored(server.state).filterKeys { it != achievements.wire })
        assertEquals(JsonArray(emptyList()), stored(server.state)[achievements.wire])
    }

    @Test fun `corrupt queue is explicit error not an empty queue`() = runBlocking {
        val server = Server()
        val directory = File(temporary.root, "queue").apply { mkdirs() }
        File(directory, "A-cardFavorites.json").writeText("broken")
        val edits = server.edits(server.session())
        assertEquals(FavoriteEditStatus.Rejected(FavoriteEditIssue.Storage), status(edits.flush("A", field)))
        assertTrue(edits.pending("A", field) is AccountResult.Err)
        assertTrue(server.calls.isEmpty())
    }
}
