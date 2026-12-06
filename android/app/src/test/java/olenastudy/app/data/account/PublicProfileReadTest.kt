package olenastudy.app.data.account

import kotlinx.coroutines.runBlocking
import olenastudy.app.data.auth.*
import olenastudy.app.data.network.HttpResponse
import org.junit.Assert.*
import org.junit.Test

class PublicProfileReadTest {
    private val self = """{"username":"eu","name":"Exemplo","photoUrl":"/profile-avatars/helena.webp","followers":0,"following":0,"followsYou":false,"followed":false,"shared":true}"""
    private val details = """{"level":6,"frame":"pride","background":"paper","streaks":{"pomodoro":3,"timer":2,"islands":1,"english":4},"socialLinks":[],"updatedAt":1000}"""
    private val person = """{"username":"ana","name":"Pessoa de exemplo","photoUrl":"/profile-avatars/anonha-panda.svg","followers":1,"following":0,"followsYou":false,"followed":true,"shared":true,"cover":"pride","details":$details,"achievements":["days-7"],"achievementFavorites":["days-7"],"cardFavorites":["major-00"]}"""
    private fun body(profile: String = person) = """{"self":$self,"profile":$profile}"""
    private fun api(reply: (olenastudy.app.data.network.HttpRequest) -> Any): Pair<ProfileSocialApi, FakeTransport> {
        val transport = FakeTransport { request -> if (request.url.contains("securetoken")) ok(refreshBody("uid1")) else reply(request) }
        val session = AccountSessionManager(testConfig, FirebaseAuthApi(testConfig, transport), MemoryVault(StoredSession("uid1", null, "refresh")))
        runBlocking { session.restore() }
        return ProfileSocialApi(testConfig, transport, session) to transport
    }

    @Test fun `fundo antigo publicado nao derruba o perfil visitado`() {
        val details = kotlinx.serialization.json.Json.parseToJsonElement(
            """{"level":3,"background":"trans","streaks":{"pomodoro":1,"timer":0,"islands":2}}""")
        assertEquals(3, SocialProfileDetails.parse(details)!!.level)
    }

    @Test fun `public envelope keeps appearance streaks and highlighted items`() {
        val visited = SocialFeedParser.parseFeed(body())!!.profile!!
        assertEquals("anonha", visited.avatarId)
        assertEquals("pride", visited.coverId)
        assertEquals("pride", visited.details!!.frameId)
        assertEquals("pride", visited.details.frameId)
        assertEquals(6, visited.level)
        assertEquals(4, visited.details.streaks.english)
        assertEquals(listOf("major-00"), visited.cardFavorites)
        assertEquals("eu", SocialFeedParser.parseFeed(body())!!.self.username)
    }

    @Test fun `streaks expire after one day and missing timestamp hides them`() {
        val value = SocialFeedParser.parseFeed(body())!!.profile!!.details!!
        assertNotNull(value.freshStreaks(1001))
        assertNull(value.freshStreaks(1000 + 86_400_000))
        assertNull(value.copy(updatedAt = null).freshStreaks(1001))
        assertNull(value.freshStreaks(999))
    }

    @Test fun `suggestions preserve public person and mutual count without inventing rows`() {
        val valid = person.dropLast(1) + ",\"mutualCount\":2}"
        val parsed = SocialFeedParser.parseFeed("""{"self":$self,"suggestions":[$valid]}""")!!
        assertEquals("ana", parsed.suggestions!!.single().person.username)
        assertEquals(2, parsed.suggestions.single().mutualCount)
        assertTrue(SocialFeedParser.parseFeed("""{"self":$self,"suggestions":[$person]}""")!!.suggestions!!.isEmpty())
    }

    @Test fun `omitted empty social links keep valid public details`() {
        assertNotNull(SocialFeedParser.parseFeed(body(person.replace(",\"socialLinks\":[]", "")))!!.profile!!.details)
    }

    @Test fun `malformed public metadata is not replaced with invented appearance`() {
        for (bad in listOf(person.replace("\"level\":6", "\"level\":0"),
            person.replace("\"cover\":\"pride\"", "\"cover\":\"unknown\""),
            person.replace("\"pomodoro\":3", "\"pomodoro\":-1"))) {
            assertNull(SocialFeedParser.parseFeed(body(bad)))
        }
    }

    @Test fun `public read normalizes handle and only uses public GET`() = runBlocking {
        val (api, transport) = api { HttpResponse(200, body()) }
        assertEquals("ana", (api.profile(" @ANA ") as AccountResult.Ok).value.username)
        val request = transport.requests.last()
        assertEquals("GET", request.method)
        assertTrue(request.url.endsWith("/api/profile-social?username=ana&rewards=1"))
        assertNull(request.body)
    }

    @Test fun `another profile or missing envelope cannot impersonate requested user`() = runBlocking {
        val (api, _) = api { HttpResponse(200, body(person.replace("\"ana\"", "\"outra\""))) }
        assertEquals(AccountFailure.InvalidResponse, (api.profile("ana") as AccountResult.Err).failure)
        val (missing, _) = api { HttpResponse(200, """{"self":$self}""") }
        assertTrue(missing.profile("ana") is AccountResult.Err)
    }

    @Test fun `invalid handle or report does not submit network requests`() = runBlocking {
        val (api, transport) = api { HttpResponse(200, body()) }
        val before = transport.requests.size
        assertTrue(api.profile("a/b") is AccountResult.Err)
        assertTrue(api.report("ana", "curto", "invalid") is AccountResult.Err)
        assertEquals(before, transport.requests.size)
    }

    @Test fun `explicit report uses support route and stable request id`() = runBlocking {
        val (api, transport) = api { HttpResponse(200, """{"staff":false}""") }
        val id = "00000000-0000-4000-8000-000000000000"
        assertTrue(api.report("ana", "Motivo sintetico de teste", id) is AccountResult.Ok)
        val request = transport.requests.last()
        assertEquals("POST", request.method)
        assertTrue(request.url.endsWith("/api/olena?action=support"))
        assertTrue(request.body!!.contains(id))
    }
}
