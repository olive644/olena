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

class AccountIdentityEditsTest {
    @get:Rule val temporary = TemporaryFolder()
    private val key = AccountStateKeys.wire(AccountStateKeys.PROFILE)
    private fun obj(vararg values: Pair<String, JsonElement>) = JsonObject(mapOf(*values))
    private fun text(key: String, value: String) = obj(key to JsonPrimitive(value))
    private fun profile() = obj(
        "name" to JsonPrimitive("Example"), "bio" to JsonPrimitive("old"),
        "xpLedger" to obj("total" to JsonPrimitive(9999)),
        "achievementHistory" to obj("retained" to JsonPrimitive("2026-01-01T00:00:00Z")),
        "cardFavorites" to JsonArray(listOf(JsonPrimitive("major-01"))),
        "future" to obj("nested" to JsonPrimitive(true)),
        "cover" to JsonPrimitive("unknown-legacy-cover"),
    )
    private fun root(profile: JsonElement = JsonPrimitive(profile().toString())) = buildJsonObject {
        put("version", 2); put("updatedAt", 200); put("futureMetadata", "keep")
        put("items", obj(key to profile, "k_other" to JsonPrimitive("{\"history\":[1,2,3]}")))
    }
    private fun stored(root: JsonElement) = Json.parseToJsonElement(root.jsonObject["items"]!!.jsonObject[key]!!.jsonPrimitive.content).jsonObject
    private fun status(result: AccountResult<FavoriteEditStatus>) = (result as AccountResult.Ok).value

    private inner class Server {
        var state: JsonElement = root()
        var offline = false
        var putStatus = 204
        var etag: String? = "\"revision\""
        var onGet: (suspend () -> Unit)? = null
        var onPut: (() -> Unit)? = null
        var timeoutAfterPut = false
        val calls = mutableListOf<HttpRequest>()
        val transport = object : HttpTransport {
            override suspend fun execute(request: HttpRequest): HttpResponse {
                if (request.url.contains("securetoken")) return ok(refreshBody("A"))
                if (request.url.contains("identitytoolkit")) return ok(signInBody("B"))
                calls += request
                if (offline) throw NetworkException(NetworkFailure.Offline)
                if (request.method == "GET") {
                    onGet?.invoke()
                    return HttpResponse(200, state.toString(), etag?.let { mapOf("ETag" to it) }.orEmpty())
                }
                check(request.method == "PUT")
                onPut?.invoke()
                if (putStatus in 200..299) state = Json.parseToJsonElement(request.body!!)
                if (timeoutAfterPut) throw NetworkException(NetworkFailure.Timeout)
                return HttpResponse(putStatus, "")
            }
        }
        suspend fun session() = AccountSessionManager(testConfig, FirebaseAuthApi(testConfig, transport), MemoryVault(StoredSession("A", null, "refresh"))).also { it.restore() }
        fun queue() = FileIdentityEditQueue(File(temporary.root, "identity"))
        fun edits(session: AccountSessionManager, earned: Set<String> = emptySet()) = AccountIdentityEdits(testConfig, transport, session, queue(), { AccountResult.Ok(earned) }, { 100L })
        fun writes() = calls.filter { it.method == "PUT" }
    }

    @Test fun `one text field preserves inherited cosmetics XP history favorites unknowns and sibling items`() = runBlocking {
        val server = Server()
        val before = server.state.jsonObject
        assertEquals(FavoriteEditStatus.Sent, status(server.edits(server.session()).save("A", text("bio", "old"), text("bio", "new"))))
        assertEquals(stored(before).filterKeys { it != "bio" }, stored(server.state).filterKeys { it != "bio" })
        assertEquals(before["items"]!!.jsonObject.filterKeys { it != key }, server.state.jsonObject["items"]!!.jsonObject.filterKeys { it != key })
        assertEquals(JsonPrimitive(201), server.state.jsonObject["updatedAt"])
        assertEquals(before["futureMetadata"], server.state.jsonObject["futureMetadata"])
        assertEquals("\"revision\"", server.writes().single().headers["If-Match"])
        assertNull(server.queue().read("A"))
    }

    @Test fun `unknown patch or baseline fields reject whole intent before network`() = runBlocking {
        val server = Server()
        val edits = server.edits(server.session())
        for (edit in listOf(
            PendingIdentityEdit(JsonObject(emptyMap()), text("xpLedger", "overwrite")),
            PendingIdentityEdit(text("unknown", "value"), text("bio", "new")),
            PendingIdentityEdit(text("name", "Example"), text("bio", "new")),
            PendingIdentityEdit(JsonObject(emptyMap()), JsonObject(emptyMap())),
        )) assertEquals(FavoriteEditStatus.Rejected(FavoriteEditIssue.InvalidFields), status(edits.save("A", edit.baseline, edit.patch)))
        assertTrue(server.calls.isEmpty())
        assertNull(server.queue().read("A"))
    }

    @Test fun `types text limits avatars cosmetics and social networks are strict`() = runBlocking {
        val server = Server()
        val edits = server.edits(server.session())
        val bad = listOf(
            obj("bio" to JsonNull), obj("name" to JsonPrimitive(3)), text("name", " "), text("name", "x".repeat(61)),
            text("bio", "x".repeat(241)), text("pronouns", "x".repeat(41)), text("username", "INVALID!"),
            text("frame", "invented"), text("cover", "invented"), text("background", "invented"),
            text("photoUrl", "https://example.com/avatar.png"), text("photoUrl", "/profile-avatars/invented.svg"),
            text("socialLinks", "github.com/example"), obj("socialLinks" to JsonArray(listOf(JsonPrimitive("")))),
            obj("socialLinks" to JsonArray(listOf(JsonPrimitive("github.com/a"), JsonPrimitive("https://github.com/b")))),
            obj("socialLinks" to JsonArray(listOf(JsonPrimitive("https://evil.example/profile")))),
        )
        for (patch in bad) assertEquals(FavoriteEditStatus.Rejected(FavoriteEditIssue.InvalidFields), status(edits.save("A", JsonObject(emptyMap()), patch)))
        assertTrue(server.calls.isEmpty())
    }

    @Test fun `valid social links and local avatar use existing domain conventions`() = runBlocking {
        val server = Server()
        val patch = obj("socialLinks" to JsonArray(listOf(JsonPrimitive("github.com/example"), JsonPrimitive("https://linkedin.com/in/example"))), "photoUrl" to JsonPrimitive("/profile-avatars/soso-estrelinha.svg"))
        assertEquals(FavoriteEditStatus.Sent, status(server.edits(server.session()).save("A", JsonObject(emptyMap()), patch)))
        for ((key, value) in patch) assertEquals(value, stored(server.state)[key])
    }

    @Test fun `locked cosmetic requires real achievement without granting it`() = runBlocking {
        val server = Server()
        val session = server.session()
        val patch = text("frame", "english")
        assertEquals(FavoriteEditStatus.Rejected(FavoriteEditIssue.LockedCosmetic), status(server.edits(session).save("A", JsonObject(emptyMap()), patch)))
        assertTrue(server.writes().isEmpty())
        assertEquals(FavoriteEditStatus.Sent, status(server.edits(session, setOf("english-parts-8")).flush("A")))
        assertEquals(JsonPrimitive("english"), stored(server.state)["frame"])
    }

    @Test fun `412 leaves concurrent root intact and never falls back to blind write`() = runBlocking {
        val server = Server().apply { putStatus = 412 }
        val concurrent = root(JsonPrimitive(JsonObject(profile() + ("xpLedger" to obj("total" to JsonPrimitive(50000)))).toString()))
        server.onPut = { server.state = concurrent }
        assertEquals(FavoriteEditStatus.Rejected(FavoriteEditIssue.Conflict), status(server.edits(server.session()).save("A", text("bio", "old"), text("bio", "new"))))
        assertEquals(concurrent, server.state)
        assertEquals(1, server.writes().size)
        assertNotNull(server.queue().read("A"))
    }

    @Test fun `changed remote baseline conflicts and explicit reload resolves`() = runBlocking {
        val server = Server()
        val edits = server.edits(server.session())
        server.state = root(JsonPrimitive(JsonObject(profile() + ("bio" to JsonPrimitive("remote"))).toString()))
        assertEquals(FavoriteEditStatus.Rejected(FavoriteEditIssue.Conflict), status(edits.save("A", text("bio", "old"), text("bio", "new"))))
        assertTrue(server.writes().isEmpty())
        assertEquals(FavoriteEditStatus.Sent, status(edits.save("A", text("bio", "remote"), text("bio", "new"), rebasePending = true)))
    }

    @Test fun `offline persisted disjoint edits coalesce without losing original baseline`() = runBlocking {
        val server = Server()
        val session = server.session()
        val edits = server.edits(session)
        server.offline = true
        assertEquals(FavoriteEditStatus.Pending(AccountFailure.Offline), status(edits.save("A", text("bio", "old"), text("bio", "new"))))
        edits.save("A", text("bio", "new"), text("bio", "newer"))
        edits.save("A", JsonObject(emptyMap()), text("pronouns", "Elu/delu"))
        val pending = server.queue().read("A")!!
        assertEquals(text("bio", "old"), pending.baseline)
        assertEquals(JsonPrimitive("newer"), pending.patch["bio"])
        assertEquals(JsonPrimitive("Elu/delu"), pending.patch["pronouns"])
        server.offline = false
        val fresh = JsonObject(profile() + ("cardFavorites" to JsonArray(emptyList())))
        server.state = root(JsonPrimitive(fresh.toString()))
        assertEquals(FavoriteEditStatus.Sent, status(server.edits(session).flush("A")))
        assertEquals(fresh["cardFavorites"], stored(server.state)["cardFavorites"])
        assertNull(server.queue().read("A"))
    }

    @Test fun `B never consumes pending identity owned by A`() = runBlocking {
        val server = Server()
        val session = server.session()
        val edits = server.edits(session)
        server.offline = true
        edits.save("A", text("bio", "old"), text("bio", "new"))
        session.signOut(); session.signIn("example@example.com", "example-password")
        server.offline = false
        val count = server.calls.size
        assertEquals(AccountResult.Err(AccountFailure.AccountChanged), edits.flush("A"))
        assertEquals(count, server.calls.size)
        assertNotNull(server.queue().read("A")); assertNull(server.queue().read("B"))
    }

    @Test fun `account switch during GET prevents PUT`() = runBlocking {
        val server = Server()
        val session = server.session()
        server.onGet = { session.signOut(); session.signIn("example@example.com", "example-password") }
        assertEquals(AccountResult.Err(AccountFailure.AccountChanged), server.edits(session).save("A", text("bio", "old"), text("bio", "new")))
        assertTrue(server.writes().isEmpty())
    }

    @Test fun `unknown empty malformed profile or missing ETag never writes`() = runBlocking {
        val server = Server()
        val edits = server.edits(server.session())
        for (bad in listOf(JsonNull, JsonPrimitive("{}"), JsonPrimitive("broken"), obj("object" to JsonPrimitive(true)))) {
            server.state = root(bad)
            assertEquals(FavoriteEditStatus.Rejected(FavoriteEditIssue.UnknownProfile), status(edits.save("A", text("bio", "old"), text("bio", "new"))))
        }
        server.state = root(); server.etag = null
        assertEquals(FavoriteEditStatus.Rejected(FavoriteEditIssue.MissingEtag), status(edits.flush("A")))
        assertTrue(server.writes().isEmpty())
    }

    @Test fun `explicit empty optional text and links remain empty`() = runBlocking {
        val server = Server()
        val patch = obj("bio" to JsonPrimitive(""), "socialLinks" to JsonArray(emptyList()))
        assertEquals(FavoriteEditStatus.Sent, status(server.edits(server.session()).save("A", text("bio", "old"), patch)))
        assertEquals(JsonPrimitive(""), stored(server.state)["bio"])
        assertEquals(JsonArray(emptyList()), stored(server.state)["socialLinks"])
    }

    @Test fun `timeout after acceptance is pending then acknowledged without duplicate write`() = runBlocking {
        val server = Server().apply { timeoutAfterPut = true }
        val edits = server.edits(server.session())
        assertEquals(FavoriteEditStatus.Pending(AccountFailure.Timeout), status(edits.save("A", text("bio", "old"), text("bio", "new"))))
        server.timeoutAfterPut = false
        assertEquals(FavoriteEditStatus.Sent, status(edits.flush("A")))
        assertEquals(1, server.writes().size)
    }

    @Test fun `username needs external reservation verification including offline replay`() = runBlocking {
        val server = Server()
        val session = server.session()
        val edits = server.edits(session)
        server.offline = true
        assertEquals(FavoriteEditStatus.Pending(AccountFailure.Offline), status(edits.save("A", JsonObject(emptyMap()), text("username", "example"))))
        server.offline = false
        assertEquals(AccountResult.Err(AccountFailure.NeedsHandle), edits.flush("A"))
        assertTrue(server.writes().isEmpty())
        var verified = false
        val reserved = AccountIdentityEdits(testConfig, server.transport, session, server.queue(), { AccountResult.Ok(emptySet()) },
            verifyReservedUsername = { uid, username ->
                assertEquals("A", uid); assertEquals("example", username); verified = true; AccountResult.Ok(Unit)
            })
        assertEquals(FavoriteEditStatus.Sent, status(reserved.flush("A")))
        assertTrue(verified)
        assertEquals(JsonPrimitive("example"), stored(server.state)["username"])
    }

    @Test fun `corrupt persisted identity intent is an error never an empty queue`() = runBlocking {
        val server = Server()
        File(temporary.root, "identity").apply { mkdirs(); File(this, "A-identity.json").writeText("broken") }
        val edits = server.edits(server.session())
        assertEquals(FavoriteEditStatus.Rejected(FavoriteEditIssue.Storage), status(edits.flush("A")))
        assertTrue(edits.pending("A") is AccountResult.Err)
        assertTrue(server.calls.isEmpty())
    }
}
