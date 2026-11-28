package olenastudy.app.data.account

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import olenastudy.app.data.auth.*
import olenastudy.app.data.network.HttpResponse
import org.junit.Assert.*
import org.junit.Test

/** Synthetic response, no account data. Matches requestSocial's per-person filtering. */
class SocialConnectionsReadTest {
    private val body = checkNotNull(javaClass.getResource("/account/social-connections-mixed.json")).readText()
    private val root = Json.parseToJsonElement(body).jsonObject

    private fun page(change: (MutableMap<String, JsonElement>) -> Unit): String {
        val value = root.getValue("connections").jsonObject.toMutableMap()
        change(value)
        return JsonObject(root + ("connections" to JsonObject(value))).toString()
    }

    @Test fun `one invalid public profile does not discard valid people or pagination`() {
        val data = assertNotNullFeed(body)
        assertEquals(8, data.self.followers)
        assertEquals(listOf("first", "last"), data.connections!!.people.map { it.username })
        assertEquals(50, data.connections.next)
    }

    @Test fun `invalid people are filtered but invalid self still fails`() {
        assertEquals(emptyList<SocialProfileData>(), assertNotNullFeed(page {
            it["people"] = JsonArray(listOf(JsonNull, JsonPrimitive(false), buildJsonObject { put("username", "bad") }))
        }).connections!!.people)
        assertNull(SocialFeedParser.parseFeed(JsonObject(root + ("self" to JsonNull)).toString()))
    }

    @Test fun `invalid envelope never becomes an empty successful page`() {
        for (invalid in listOf(JsonNull, JsonPrimitive(false), JsonPrimitive("people"), JsonObject(emptyMap()))) {
            assertNull(SocialFeedParser.parseFeed(page { it["people"] = invalid }))
        }
        for (invalid in listOf(JsonNull, JsonPrimitive(3), JsonPrimitive("INVALID"), JsonPrimitive("a".repeat(31)))) {
            assertNull(SocialFeedParser.parseFeed(page { it["owner"] = invalid }))
        }
        for (invalid in listOf(JsonNull, JsonPrimitive(-1), JsonPrimitive(1001), JsonPrimitive(1.5), JsonPrimitive("50"))) {
            assertNull(SocialFeedParser.parseFeed(page { it["next"] = invalid }))
        }
        val person = root.getValue("self")
        assertNull(SocialFeedParser.parseFeed(page { it["people"] = JsonArray(List(51) { person }) }))
        assertEquals(50, assertNotNullFeed(page { it["people"] = JsonArray(List(50) { person }) }).connections!!.people.size)
    }

    @Test fun `API reads mixed page with same owner kind offset and auth protection`() = runBlocking {
        val transport = FakeTransport { request ->
            if (request.url.contains("securetoken")) ok(refreshBody("uid1")) else HttpResponse(200, body)
        }
        val session = AccountSessionManager(testConfig, FirebaseAuthApi(testConfig, transport), MemoryVault(StoredSession("uid1", null, "refresh")))
        session.restore()
        val api = ProfileSocialApi(testConfig, transport, session)
        val result = api.connections("followers", "owner")
        assertTrue(result.toString(), result is AccountResult.Ok)
        assertEquals(listOf("first", "last"), (result as AccountResult.Ok).value.people.map { it.username })
        assertEquals("Bearer ${fakeIdToken("uid1")}", transport.requests.last().headers["Authorization"])
        assertEquals(AccountResult.Err(AccountFailure.InvalidResponse), api.connections("following", "owner"))
        assertEquals(AccountResult.Err(AccountFailure.InvalidResponse), api.connections("followers", "another"))
    }

    @Test fun `account change during a valid response still discards the page`() = runBlocking {
        lateinit var session: AccountSessionManager
        val transport = FakeTransport { request ->
            if (request.url.contains("securetoken")) ok(refreshBody("uid1")) else {
                runBlocking { session.signOut() }
                HttpResponse(200, body)
            }
        }
        session = AccountSessionManager(testConfig, FirebaseAuthApi(testConfig, transport), MemoryVault(StoredSession("uid1", null, "refresh")))
        session.restore()
        assertEquals(AccountResult.Err(AccountFailure.AccountChanged), ProfileSocialApi(testConfig, transport, session).connections("followers", "owner"))
    }

    @Test fun `oversized transport failure is never turned into an empty page`() = runBlocking {
        val transport = FakeTransport { request ->
            if (request.url.contains("securetoken")) ok(refreshBody("uid1")) else olenastudy.app.data.network.NetworkFailure.TooLarge
        }
        val session = AccountSessionManager(testConfig, FirebaseAuthApi(testConfig, transport), MemoryVault(StoredSession("uid1", null, "refresh")))
        session.restore()
        assertEquals(AccountResult.Err(AccountFailure.InvalidResponse), ProfileSocialApi(testConfig, transport, session).connections("followers", "owner"))
        assertEquals(1_000_000, olenastudy.app.data.network.UrlConnectionTransport.MAX_RESPONSE_BYTES)
    }

    private fun assertNotNullFeed(text: String): SocialFeedData = checkNotNull(SocialFeedParser.parseFeed(text))
}
