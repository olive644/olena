package olenastudy.app.data.account

import kotlinx.coroutines.runBlocking
import olenastudy.app.data.auth.AccountFailure
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountSessionManager
import olenastudy.app.data.auth.FakeTransport
import olenastudy.app.data.auth.FirebaseAuthApi
import olenastudy.app.data.auth.MemoryVault
import olenastudy.app.data.auth.StoredSession
import olenastudy.app.data.auth.fakeIdToken
import olenastudy.app.data.auth.ok
import olenastudy.app.data.auth.refreshBody
import olenastudy.app.data.auth.testConfig
import olenastudy.app.data.network.HttpRequest
import olenastudy.app.data.network.HttpResponse
import olenastudy.app.data.network.NetworkFailure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountDataTest {
    // ---- XP e nível ----

    @Test fun `nivel segue a formula da web`() {
        // limiares acumulados: 0, 100, 250, 450, 700 (50 * n * (n + 3) / 2)
        assertEquals(ProfileLevel(0, 1, 0, 100), AccountXp.level(0))
        assertEquals(ProfileLevel(99, 1, 99, 100), AccountXp.level(99))
        assertEquals(ProfileLevel(100, 2, 0, 150), AccountXp.level(100))
        assertEquals(ProfileLevel(249, 2, 149, 150), AccountXp.level(249))
        assertEquals(ProfileLevel(250, 3, 0, 200), AccountXp.level(250))
        assertEquals(ProfileLevel(700, 5, 0, 300), AccountXp.level(700))
        assertEquals("negativo vira zero", 1L, AccountXp.level(-5).level)
    }

    @Test fun `livro de XP valido soma e invalido e ignorado`() {
        val room = """{"total":300,"receipts":["a","b"],"rewards":{"a":100,"b":50},"legacyReceipts":[]}"""
        assertEquals(300L, AccountXp.total(room, null))
        assertEquals(0L, AccountXp.total(null, null))
        assertEquals(0L, AccountXp.total("nao e json", "{}"))
        // recompensa maior que o total, ou sem recibo, invalida o livro inteiro
        assertEquals(0L, AccountXp.total("""{"total":10,"receipts":["a"],"rewards":{"a":100}}""", null))
        assertEquals(0L, AccountXp.total("""{"total":10,"receipts":["a"],"rewards":{"x":5}}""", null))
        assertEquals(0L, AccountXp.total("""{"total":-1,"receipts":[]}""", null))
    }

    @Test fun `XP mescla o livro da sala com o do perfil e nunca diminui`() {
        val room = """{"total":300,"receipts":["a"],"rewards":{"a":100}}"""
        val profile = """{"xpLedger":{"total":500,"receipts":["a","b"],"rewards":{"a":100,"b":200}}}"""
        assertEquals(500L, AccountXp.total(room, profile))
        assertEquals(500L, AccountXp.total("""{"total":500,"receipts":["a","b"],"rewards":{"a":100,"b":200}}""", null))
        // um livro bom basta quando o outro esta quebrado
        assertEquals(300L, AccountXp.total(room, """{"xpLedger":"quebrado"}"""))
    }

    @Test fun `chave de transporte e base64url sem preenchimento com prefixo k`() {
        assertEquals("k_YS5i", AccountStateKeys.wire("a.b"))
        assertEquals("k_" + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString("helena.room-xp.v1".toByteArray()), AccountStateKeys.wire(AccountStateKeys.XP_LEDGER))
        assertFalse(AccountStateKeys.wire("helena.profile.v1").contains("="))
    }

    // ---- Cartas ----

    private val math = """{"algebra":{"points":10,"receipts":["r"],"chests":[
        {"id":"c1","unlockAt":null,"opened":true,"cards":["major-00","wands-03"],"revealed":2,"revealedAt":[1000,2000]},
        {"id":"c2","unlockAt":null,"opened":true,"cards":["major-00"],"revealed":1,"revealedAt":[500]},
        {"id":"c3","unlockAt":5,"opened":false}]}}"""

    @Test fun `so cartas reveladas contam, com a data mais antiga`() {
        val earned = AccountCards.earned(math, null)
        assertEquals(setOf("major-00", "wands-03"), earned.keys)
        assertEquals(500L, earned["major-00"])
        assertEquals(2000L, earned["wands-03"])
    }

    @Test fun `bau com revelacao parcial entrega so as reveladas`() {
        val partial = """{"c":{"points":0,"receipts":[],"chests":[{"id":"x","unlockAt":null,"opened":true,"cards":["cups-01","cups-02"],"revealed":1}]}}"""
        val earned = AccountCards.earned(partial)
        assertEquals(setOf("cups-01"), earned.keys)
        assertNull("sem data registrada", earned["cups-01"])
    }

    @Test fun `estrela antiga vira major 17 e ids fora do catalogo nao contam`() {
        val star = """{"c":{"points":0,"receipts":[],"chests":[{"id":"x","unlockAt":null,"opened":true,"kind":"arcane","arcana":"oliver-star-tarot","revealed":1,"revealedAt":[7]},
            {"id":"y","unlockAt":null,"opened":true,"cards":["legacy-card","major-99"],"revealed":2}]}}"""
        val earned = AccountCards.earned(star)
        assertEquals(mapOf<String, Long?>("major-17" to 7L), earned)
    }

    @Test fun `curso com qualquer bau fora do formato e descartado inteiro`() {
        val bad = """{"ok":{"points":0,"receipts":[],"chests":[{"id":"a","unlockAt":null,"opened":true,"cards":["major-01"],"revealed":1}]},
            "ruim":{"points":0,"receipts":[],"chests":[{"id":"b","unlockAt":null,"opened":true,"cards":["major-02"],"revealed":1},{"id":"c","opened":"sim"}]}}"""
        assertEquals(setOf("major-01"), AccountCards.earned(bad).keys)
        assertTrue(AccountCards.earned("nao e json", null, "").isEmpty())
        assertTrue("revealed maior que cards invalida o baú", AccountCards.earned("""{"c":{"points":0,"receipts":[],"chests":[{"id":"a","unlockAt":null,"opened":true,"cards":["major-01"],"revealed":2}]}}""").isEmpty())
    }

    @Test fun `os ids ativos sao os 78 do tarot`() {
        assertEquals(22 + 4 * 14, AccountCards.arcanaIds.size)
        assertTrue("major-00" in AccountCards.arcanaIds && "pentacles-14" in AccountCards.arcanaIds)
        assertFalse("wands-00" in AccountCards.arcanaIds)
    }

    // ---- Leitura do banco e repositório ----

    private fun session(transport: FakeTransport, uid: String = "uid1"): AccountSessionManager {
        val session = AccountSessionManager(testConfig, FirebaseAuthApi(testConfig, transport), MemoryVault(StoredSession(uid, null, "r")))
        runBlocking { session.restore() }
        return session
    }

    private fun failure(result: AccountResult<*>) = (result as AccountResult.Err).failure

    @Test fun `item do banco usa o caminho da conta e o token na query, so leitura`() = runBlocking {
        val transport = FakeTransport { request -> if (request.url.contains("securetoken")) ok(refreshBody("uid1")) else HttpResponse(200, "\"{\\\"total\\\":5}\"") }
        val api = AccountStateApi(testConfig, transport, session(transport))
        val value = (api.readItem("helena.room-xp.v1") as AccountResult.Ok).value
        assertEquals("""{"total":5}""", value)
        val request = transport.requests.last()
        assertEquals("GET", request.method)
        assertEquals("https://demo-default-rtdb.firebaseio.com/users/uid1/stateV2/items/${AccountStateKeys.wire("helena.room-xp.v1")}.json?auth=${fakeIdToken("uid1")}", request.url)
    }

    @Test fun `item ausente e nulo e nao erro`() = runBlocking {
        val transport = FakeTransport { request -> if (request.url.contains("securetoken")) ok(refreshBody("uid1")) else HttpResponse(200, "null") }
        assertNull((AccountStateApi(testConfig, transport, session(transport)).readItem("x") as AccountResult.Ok).value)
    }

    @Test fun `valor que nao e texto e recusado`() = runBlocking {
        val transport = FakeTransport { request -> if (request.url.contains("securetoken")) ok(refreshBody("uid1")) else HttpResponse(200, """{"a":1}""") }
        assertEquals(AccountFailure.InvalidResponse, failure(AccountStateApi(testConfig, transport, session(transport)).readItem("x")))
    }

    @Test fun `regra do banco negando nao derruba o login`() = runBlocking {
        val transport = FakeTransport { request -> if (request.url.contains("securetoken")) ok(refreshBody("uid1")) else HttpResponse(401, """{"error":"Permission denied"}""") }
        val manager = session(transport)
        assertEquals(AccountFailure.Forbidden, failure(AccountStateApi(testConfig, transport, manager).readItem("x")))
        assertTrue("a sessão continua", manager.state.value is olenastudy.app.data.auth.AccountState.SignedIn)
    }

    @Test fun `token vencido no banco renova o login`() = runBlocking {
        var calls = 0
        val transport = FakeTransport { request ->
            if (request.url.contains("securetoken")) {
                ok(refreshBody("uid1"))
            } else if (++calls == 1) {
                HttpResponse(401, """{"error":"Auth token is expired"}""")
            } else {
                HttpResponse(200, "null")
            }
        }
        assertTrue(AccountStateApi(testConfig, transport, session(transport)).readItem("x") is AccountResult.Ok)
        assertEquals(2, calls)
    }

    private val selfJson = """{"username":"eu","name":"Eu","photoUrl":"/profile-avatars/helena.webp","followers":2,"following":1,"followsYou":false,"followed":false,"shared":true,
        "achievements":["a1","a2"],"achievementDates":{"a1":"2026-10-01T12:00:00Z"},"achievementFavorites":["a2"],"cardFavorites":["major-00"],"details":{"level":3,"streaks":{"pomodoro":0,"timer":0,"islands":0},"socialLinks":[]}}"""

    private fun repository(readWorkspace: (suspend () -> AccountResult<String?>)? = null, answer: (HttpRequest) -> HttpResponse): Pair<AccountDataRepository, FakeTransport> {
        val transport = FakeTransport { request -> if (request.url.contains("securetoken")) ok(refreshBody("uid1")) else answer(request) }
        val manager = session(transport)
        val social = ProfileSocialApi(testConfig, transport, manager)
        return AccountDataRepository(manager, social, AccountStateApi(testConfig, transport, manager), readWorkspace) to transport
    }

    @Test fun `workspace usa leitor dedicado sem repetir GET geral e preserva falha`() = runBlocking {
        var reads = 0
        val (repo, transport) = repository(readWorkspace = {
            reads++
            AccountResult.Err(AccountFailure.Timeout)
        }) { request ->
            if (request.url.contains("/api/profile-social")) HttpResponse(200, """{"self":$selfJson,"notifications":[]}""")
            else HttpResponse(200, "null")
        }
        val snapshot = (repo.load() as AccountResult.Ok).value
        assertEquals(1, reads)
        assertFalse(transport.requests.any { it.url.contains(AccountStateKeys.wire(AccountProfileStreaks.WORKSPACE_KEY)) })
        assertEquals(AccountFailure.Timeout, failure(snapshot.streaks))
        assertTrue(snapshot.profile is AccountResult.Ok)
    }

    @Test fun `perfil e XP sao publicados sem esperar o historico pesado do workspace`() = runBlocking {
        val workspaceGate = kotlinx.coroutines.CompletableDeferred<AccountResult<String?>>()
        var coreWhileWorkspaceBlocked: AccountSnapshot? = null
        var workspaceStillBlockedAtCore = false
        val (repo, _) = repository(readWorkspace = { workspaceGate.await() }) { request ->
            when {
                request.url.contains("/api/profile-social") -> HttpResponse(200, """{"self":$selfJson,"notifications":[]}""")
                request.url.contains(AccountStateKeys.wire(AccountStateKeys.XP_LEDGER)) -> HttpResponse(200, "\"{\\\"total\\\":250,\\\"receipts\\\":[]}\"")
                else -> HttpResponse(200, "null")
            }
        }
        val result = repo.load(onCore = { core ->
            workspaceStillBlockedAtCore = !workspaceGate.isCompleted
            coreWhileWorkspaceBlocked = core
            workspaceGate.complete(AccountResult.Ok(null))
        })
        val core = coreWhileWorkspaceBlocked!!
        assertTrue("o workspace ainda não tinha terminado quando o perfil foi publicado", workspaceStillBlockedAtCore)
        assertTrue(core.streaksPending)
        assertEquals("eu", (core.profile as AccountResult.Ok).value.username)
        assertEquals(250L, (core.xp as AccountResult.Ok).value.total)
        val full = (result as AccountResult.Ok).value
        assertFalse(full.streaksPending)
        assertEquals(core.uid, full.uid)
        assertTrue(full.streaks is AccountResult.Ok)
    }

    @Test fun `o perfil junta rede e banco e cada secao tem o proprio resultado`() = runBlocking {
        val (repo, _) = repository { request ->
            when {
                request.url.contains("/api/profile-social") -> HttpResponse(200, """{"self":$selfJson,"notifications":[]}""")
                request.url.contains(AccountStateKeys.wire(AccountStateKeys.XP_LEDGER)) -> HttpResponse(200, "\"{\\\"total\\\":250,\\\"receipts\\\":[]}\"")
                request.url.contains(AccountStateKeys.wire(AccountStateKeys.MATH_REWARDS)) ->
                    HttpResponse(200, "\"{\\\"c\\\":{\\\"points\\\":0,\\\"receipts\\\":[],\\\"chests\\\":[{\\\"id\\\":\\\"x\\\",\\\"unlockAt\\\":null,\\\"opened\\\":true,\\\"cards\\\":[\\\"major-00\\\"],\\\"revealed\\\":1}]}}\"")
                else -> HttpResponse(200, "null")
            }
        }
        val snapshot = (repo.load() as AccountResult.Ok).value
        assertEquals("uid1", snapshot.uid)
        assertEquals("eu", (snapshot.profile as AccountResult.Ok).value.username)
        val xp = (snapshot.xp as AccountResult.Ok).value
        assertEquals(250L, xp.total)
        assertEquals(3L, xp.level.level)
        val cards = (snapshot.cards as AccountResult.Ok).value
        assertTrue(cards.owns("major-00"))
        assertEquals(listOf("major-00"), cards.storedFavorites)
        val achievements = (snapshot.achievements as AccountResult.Ok).value
        assertTrue(achievements.published)
        assertEquals(setOf("a1", "a2"), achievements.collection.earnedIds)
        assertEquals(1_790_856_000_000L, achievements.collection.earnedAtMs("a1"))
        assertNull(achievements.collection.earnedAtMs("a2"))
        assertEquals(listOf("a2"), achievements.collection.storedFavorites)
        assertTrue(snapshot.streaks is AccountResult.Ok)
        assertTrue((snapshot.streaks as AccountResult.Ok).value.valuesFor("uid1", 0)!!.streaks.isEmpty())
        assertNull((snapshot.streaks as AccountResult.Ok).value.valuesFor("other", 0))
    }

    @Test fun `falha numa secao nao vira vazio nem esconde as outras`() = runBlocking {
        val (repo, _) = repository { request ->
            if (request.url.contains("/api/profile-social")) HttpResponse(200, """{"self":$selfJson,"notifications":[]}""") else HttpResponse(503, "{}")
        }
        val snapshot = (repo.load() as AccountResult.Ok).value
        assertTrue(snapshot.profile is AccountResult.Ok)
        assertEquals(AccountFailure.Server, failure(snapshot.xp))
        assertEquals(AccountFailure.Server, failure(snapshot.cards))
        assertEquals(AccountFailure.Server, failure(snapshot.streaks))
    }

    @Test fun `rede fora do ar derruba cada secao como Offline, nunca como zero`() = runBlocking {
        val transport = FakeTransport { request -> if (request.url.contains("securetoken")) ok(refreshBody("uid1")) else NetworkFailure.Offline }
        val manager = session(transport)
        val repo = AccountDataRepository(manager, ProfileSocialApi(testConfig, transport, manager), AccountStateApi(testConfig, transport, manager))
        val snapshot = (repo.load() as AccountResult.Ok).value
        assertEquals(AccountFailure.Offline, failure(snapshot.profile))
        assertEquals(AccountFailure.Offline, failure(snapshot.xp))
        assertEquals(AccountFailure.Offline, failure(snapshot.cards))
        assertEquals(AccountFailure.Offline, failure(snapshot.achievements))
        assertEquals(AccountFailure.Offline, failure(snapshot.streaks))
    }

    @Test fun `streaks exigem tres leituras confirmadas e JSON valido`() {
        val repo = repository { HttpResponse(200, "null") }.first
        val absent: AccountResult<String?> = AccountResult.Ok(null)
        assertEquals(AccountFailure.Timeout, failure(repo.parseStreaks("uid1", absent, AccountResult.Err(AccountFailure.Timeout), absent)))
        assertEquals(AccountFailure.InvalidResponse, failure(repo.parseStreaks("uid1", AccountResult.Ok("[]"), absent, absent)))
        assertTrue(repo.parseStreaks("uid1", absent, absent, absent) is AccountResult.Ok)
    }

    @Test fun `quem nunca publicou conquistas nao ganha uma colecao vazia afirmada`() {
        val repo = repository { HttpResponse(200, "null") }.first
        val never = SocialFeedParser.profile(kotlinx.serialization.json.Json.parseToJsonElement("""{"username":"eu","name":"Eu","photoUrl":"/profile-avatars/helena.webp","followers":0,"following":0,"followsYou":false,"followed":false,"shared":false}"""))!!
        val result = repo.publishedAchievements(never)
        assertFalse(result.published)
        assertTrue(result.collection.earnedIds.isEmpty())
    }

    @Test fun `sem conta o perfil nao consulta nada`() = runBlocking {
        val transport = FakeTransport { error("sem rede") }
        val manager = AccountSessionManager(testConfig, FirebaseAuthApi(testConfig, transport), MemoryVault())
        manager.restore()
        val repo = AccountDataRepository(manager, ProfileSocialApi(testConfig, transport, manager), AccountStateApi(testConfig, transport, manager))
        assertEquals(AccountFailure.NotSignedIn, failure(repo.load()))
        assertTrue(transport.requests.isEmpty())
    }

    private fun shareRequest(self: String, ids: Set<String>, dates: Map<String, Long>): kotlinx.serialization.json.JsonObject = runBlocking {
        val (_, transport) = repository { request ->
            if (request.url.contains("/api/profile-social")) HttpResponse(200, """{"self":$self,"notifications":[]}""") else HttpResponse(200, "null")
        }
        val manager = session(transport)
        val data = SocialFeedParser.profile(kotlinx.serialization.json.Json.parseToJsonElement(self))!!
        val api = ProfileSocialApi(testConfig, transport, manager)
        assertTrue(api.publishAchievements(data, ids, dates) is AccountResult.Ok)
        val sent = transport.requests.last { it.url.contains("/api/profile-social") }
        assertEquals("POST", sent.method)
        kotlinx.serialization.json.Json.parseToJsonElement(sent.body!!) as kotlinx.serialization.json.JsonObject
    }

    @Test fun `publicar conquistas repete o compartilhamento e so acrescenta`() {
        val body = shareRequest(selfJson, setOf("a1", "a2", "english-correct-1"), mapOf("a1" to 1_000L, "english-correct-1" to 1_785_000_000_000L))
        assertEquals("share", (body["action"] as kotlinx.serialization.json.JsonPrimitive).content)
        assertEquals("true", (body["enabled"] as kotlinx.serialization.json.JsonPrimitive).content)
        assertEquals("/profile-avatars/helena.webp", (body["photoUrl"] as kotlinx.serialization.json.JsonPrimitive).content)
        assertEquals("eu", (body["expectedUsername"] as kotlinx.serialization.json.JsonPrimitive).content)
        assertEquals(listOf("a1", "a2", "english-correct-1"), (body["achievements"] as kotlinx.serialization.json.JsonArray).map { (it as kotlinx.serialization.json.JsonPrimitive).content })
        val dates = body["achievementDates"] as kotlinx.serialization.json.JsonObject
        val stamp = (dates["english-correct-1"] as kotlinx.serialization.json.JsonPrimitive).content
        assertEquals(1_785_000_000_000L, java.time.Instant.parse(stamp).toEpochMilli())
        assertTrue(stamp.endsWith("Z"))
        // Não mexe em detalhes, cartas nem favoritas: a rota os mantém quando não vêm.
        assertTrue(listOf("details", "cards", "cardFavorites", "achievementFavorites").none { it in body })
    }

    @Test fun `publicar nunca tira uma conquista ja publicada e perfil nao compartilhado segue assim`() = runBlocking {
        val (_, transport) = repository { HttpResponse(200, "null") }
        val api = ProfileSocialApi(testConfig, transport, session(transport))
        val data = SocialFeedParser.profile(kotlinx.serialization.json.Json.parseToJsonElement(selfJson))!!
        assertEquals(AccountFailure.InvalidResponse, failure(api.publishAchievements(data, setOf("a1"), emptyMap())))
        assertTrue(transport.requests.none { it.url.contains("/api/profile-social") })
        val body = shareRequest(selfJson.replace("\"shared\":true", "\"shared\":false"), setOf("a1", "a2"), emptyMap())
        assertEquals("false", (body["enabled"] as kotlinx.serialization.json.JsonPrimitive).content)
        assertTrue("name" !in body && "photoUrl" !in body)
    }
}
