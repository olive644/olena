package olenastudy.app.data.account

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import olenastudy.app.data.auth.AccountConfig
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
import olenastudy.app.data.auth.signInBody
import olenastudy.app.data.auth.testConfig
import olenastudy.app.data.network.HttpRequest
import olenastudy.app.data.network.HttpResponse
import olenastudy.app.data.network.NetworkFailure
import olenastudy.app.domain.profile.ConnectionsState
import olenastudy.app.domain.profile.SocialPerson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountRuntimeTest {
    private fun self(username: String, followers: Int = 2, following: Int = 1) =
        """{"username":"$username","name":"${username.uppercase()}","photoUrl":"/profile-avatars/helena.webp","followers":$followers,"following":$following,"followsYou":false,"followed":false,"shared":true}"""

    private fun person(username: String, followed: Boolean = false) =
        """{"username":"$username","name":"$username","photoUrl":"/profile-avatars/alice.svg","followers":0,"following":0,"followsYou":true,"followed":$followed,"shared":true}"""

    private fun feed(selfJson: String, more: String = "") = HttpResponse(200, """{"self":$selfJson,"notifications":[]$more}""")

    private fun page(kind: String, owner: String, people: List<String>, next: Int? = null): String {
        val nextPart = if (next != null) ",\"next\":$next" else ""
        return ",\"connections\":{\"kind\":\"$kind\",\"owner\":\"$owner\",\"people\":[${people.joinToString(",") { person(it) }}]$nextPart}"
    }

    /** Quem é a conta da requisição: o uid está dentro do ID token do Bearer ou do `auth=` do banco. */
    private fun uidOf(request: HttpRequest): String {
        val token = request.headers["Authorization"]?.removePrefix("Bearer ") ?: request.url.substringAfter("auth=")
        return if (token == fakeIdToken("uid2")) "uid2" else "uid1"
    }

    private class Setup(val runtime: AccountRuntime, val transport: FakeTransport, val session: AccountSessionManager)

    private fun setup(vault: MemoryVault = MemoryVault(StoredSession("uid1", "ana@example.com", "refresh-1")), answer: (HttpRequest) -> Any): Setup {
        val transport = FakeTransport { request ->
            when {
                request.url.contains("securetoken") -> ok(refreshBody(if (vault.saved?.uid == "uid2") "uid2" else "uid1"))
                request.url.contains("signInWithPassword") -> ok(signInBody("uid2", email = "bia@example.com", refresh = "refresh-2"))
                else -> answer(request)
            }
        }
        val config: AccountConfig = testConfig
        val session = AccountSessionManager(config, FirebaseAuthApi(config, transport), vault)
        val social = ProfileSocialApi(config, transport, session)
        val data = AccountDataRepository(session, social, AccountStateApi(config, transport, session))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        return Setup(AccountRuntime(session, social, data, scope), transport, session)
    }

    private suspend fun until(condition: () -> Boolean) {
        repeat(200) {
            if (condition()) return
            yield()
        }
        throw AssertionError("a condição nunca ficou verdadeira")
    }

    private fun readyProfile(runtime: AccountRuntime) =
        (((runtime.snapshot.value as? Loadable.Ready)?.value?.profile) as? AccountResult.Ok)?.value

    private fun defaultAnswer(request: HttpRequest): Any {
        val uid = uidOf(request)
        return when {
            request.url.contains("/api/profile-social") && request.method == "POST" -> feed(self("eu", followers = 2, following = 2))
            request.url.contains("/api/profile-social") && request.url.contains("list=followers") -> feed(self(if (uid == "uid2") "dois" else "eu"), page("followers", if (uid == "uid2") "dois" else "eu", listOf("ana", "beto")))
            request.url.contains("/api/profile-social") && request.url.contains("list=following") -> feed(self("eu"), page("following", "eu", emptyList()))
            request.url.contains("/api/profile-social") -> feed(self(if (uid == "uid2") "dois" else "eu"))
            request.url.contains("firebaseio.com") -> HttpResponse(200, "null")
            else -> HttpResponse(404, "{}")
        }
    }

    @Test fun `ao entrar carrega o perfil real e as contagens`() = runBlocking {
        val s = setup(answer = ::defaultAnswer)
        s.runtime.start()
        until { s.runtime.snapshot.value is Loadable.Ready }
        assertEquals("eu", readyProfile(s.runtime)!!.username)
        assertEquals(2, readyProfile(s.runtime)!!.followers)
    }

    @Test fun `quem criou a conta no app publica nome e personagem mesmo sem XP`() = runBlocking {
        val look = olenastudy.app.domain.profile.AvatarComposition(clothes = 1)
        val hidden = self("eu").replace("\"shared\":true", "\"shared\":false").replace("\"name\":\"EU\"", "\"name\":\"eu\"")
        val s = setup { request ->
            when {
                request.url.contains("/api/profile-social") && request.method == "GET" -> feed(hidden)
                request.url.contains(AccountStateKeys.wire(AccountStateKeys.PROFILE)) -> ok(kotlinx.serialization.json.JsonPrimitive("""{"name":"Ana Lima"}""").toString())
                else -> defaultAnswer(request)
            }
        }
        s.runtime.publicLook = object : PublicLookSource {
            override suspend fun look(uid: String, published: olenastudy.app.domain.profile.AvatarComposition?) = PublicLook(look, 0)
            override suspend fun avatarSent(uid: String, avatar: olenastudy.app.domain.profile.AvatarComposition) = Unit
        }
        s.runtime.start()
        fun shares() = s.transport.requests.filter { it.method == "POST" && it.url.contains("/api/profile-social") }
        until { shares().isNotEmpty() }
        val body = shares().first().body!!
        assertTrue(body, body.contains("\"enabled\":true") && body.contains("Ana Lima") && body.contains(look.encode()))
    }

    @Test fun `recarregar um perfil ja na tela nao volta ao loading`() = runBlocking {
        val s = setup(answer = ::defaultAnswer)
        s.runtime.start()
        until { (s.runtime.snapshot.value as? Loadable.Ready)?.value?.streaksPending == false }
        val seen = mutableListOf<Loadable<AccountSnapshot>>()
        val collector = CoroutineScope(Dispatchers.Unconfined).launch { s.runtime.snapshot.collect { seen.add(it) } }
        s.runtime.refresh()
        until { (s.runtime.snapshot.value as? Loadable.Ready)?.value?.streaksPending == false }
        collector.cancel()
        assertTrue(seen.all { it is Loadable.Ready && !it.value.streaksPending })
    }

    @Test fun `visita publica nao substitui dono nem escreve dados da conta`() = runBlocking {
        val s = setup { request ->
            if (request.url.contains("username=ana")) feed(self("eu"), ",\"profile\":${person("ana")}")
            else defaultAnswer(request)
        }
        s.runtime.start()
        until { s.runtime.snapshot.value is Loadable.Ready }
        val before = s.runtime.snapshot.value
        val requestsBefore = s.transport.requests.size
        assertEquals("ana", (s.runtime.readPublicProfile("ana") as AccountResult.Ok).value.username)
        assertEquals(before, s.runtime.snapshot.value)
        assertEquals("eu", readyProfile(s.runtime)!!.username)
        assertTrue(s.transport.requests.drop(requestsBefore).all { it.method == "GET" && it.url.contains("/api/profile-social?") })
    }

    @Test fun `sem conta nada e pedido e nada fica carregado`() = runBlocking {
        val s = setup(vault = MemoryVault()) { error("sem rede") }
        s.runtime.start()
        until { s.session.state.value is olenastudy.app.data.auth.AccountState.SignedOut }
        s.runtime.loadConnections("followers")
        s.runtime.search("ana")
        assertEquals(Loadable.Idle, s.runtime.snapshot.value)
        assertTrue(s.runtime.lists.value.isEmpty())
        assertEquals(Loadable.Idle, s.runtime.search.value)
        assertTrue(s.transport.requests.isEmpty())
    }

    @Test fun `seguidores vem em paginas e se juntam sem repetir`() = runBlocking {
        val s = setup { request ->
            when {
                request.url.contains("offset=50") -> feed(self("eu"), page("followers", "eu", listOf("beto", "caio")))
                request.url.contains("list=followers") -> feed(self("eu"), page("followers", "eu", listOf("ana", "beto"), next = 50))
                else -> defaultAnswer(request)
            }
        }
        s.runtime.start()
        until { s.runtime.snapshot.value is Loadable.Ready }
        s.runtime.loadConnections("followers")
        until { (s.runtime.lists.value["followers"]?.state as? ConnectionsState.Loaded) != null }
        val first = s.runtime.lists.value["followers"]!!
        assertEquals(listOf("ana", "beto"), (first.state as ConnectionsState.Loaded).people.map { it.username })
        assertTrue((first.state as ConnectionsState.Loaded).hasMore)
        s.runtime.loadConnections("followers", more = true)
        until { ((s.runtime.lists.value["followers"]?.state as? ConnectionsState.Loaded)?.people?.size ?: 0) == 3 }
        val all = s.runtime.lists.value["followers"]!!
        assertEquals(listOf("ana", "beto", "caio"), (all.state as ConnectionsState.Loaded).people.map { it.username })
        assertFalse((all.state as ConnectionsState.Loaded).hasMore)
        assertNull(all.next)
    }

    @Test fun `lista realmente vazia so quando o servidor respondeu vazia`() = runBlocking {
        val s = setup(answer = ::defaultAnswer)
        s.runtime.start()
        until { s.runtime.snapshot.value is Loadable.Ready }
        s.runtime.loadConnections("following")
        until { s.runtime.lists.value["following"]?.state is ConnectionsState.Loaded }
        assertEquals(ConnectionsState.Loaded(emptyList(), false), s.runtime.lists.value["following"]!!.state)
    }

    @Test fun `sem rede a lista falha e nunca vira vazia`() = runBlocking {
        val s = setup { request -> if (request.url.contains("/api/profile-social")) NetworkFailure.Offline else defaultAnswer(request) }
        s.runtime.start()
        until { s.runtime.snapshot.value is Loadable.Ready }
        s.runtime.loadConnections("followers")
        until { s.runtime.lists.value["followers"]?.state == ConnectionsState.Failed }
        assertFalse(s.runtime.lists.value["followers"]!!.state is ConnectionsState.Loaded)
    }

    @Test fun `conta sem nome de usuario pede o arroba`() = runBlocking {
        val s = setup { request -> if (request.url.contains("/api/profile-social")) HttpResponse(409, """{"error":"Defina seu Nome de usuário"}""") else defaultAnswer(request) }
        s.runtime.start()
        until { s.runtime.snapshot.value is Loadable.Ready }
        assertEquals(AccountFailure.NeedsHandle, ((s.runtime.snapshot.value as Loadable.Ready).value.profile as AccountResult.Err).failure)
        s.runtime.loadConnections("followers")
        until { s.runtime.lists.value["followers"]?.state == ConnectionsState.NeedsHandle }
    }

    @Test fun `sair apaga perfil, listas, busca e acao`() = runBlocking {
        val s = setup(answer = ::defaultAnswer)
        s.runtime.start()
        until { s.runtime.snapshot.value is Loadable.Ready }
        s.runtime.loadConnections("followers")
        until { s.runtime.lists.value["followers"]?.state is ConnectionsState.Loaded }
        s.runtime.signOut()
        until { s.runtime.snapshot.value == Loadable.Idle }
        assertTrue(s.runtime.lists.value.isEmpty())
        assertEquals(Loadable.Idle, s.runtime.search.value)
        assertEquals(olenastudy.app.data.account.ActionState.Idle, s.runtime.action.value)
    }

    @Test fun `trocar de conta descarta tudo da anterior antes de mostrar a nova`() = runBlocking {
        val s = setup(answer = ::defaultAnswer)
        s.runtime.start()
        until { s.runtime.snapshot.value is Loadable.Ready }
        s.runtime.loadConnections("followers")
        until { s.runtime.lists.value["followers"]?.state is ConnectionsState.Loaded }
        assertEquals("eu", readyProfile(s.runtime)!!.username)
        // outra pessoa entra no mesmo aparelho sem sair antes
        assertTrue(s.runtime.signIn("bia@example.com", "segredo") is AccountResult.Ok)
        until { readyProfile(s.runtime)?.username == "dois" }
        assertTrue("a lista da conta antiga não pode sobrar", s.runtime.lists.value.isEmpty())
    }

    @Test fun `seguir so acontece quando pedido e atualiza contagem e lista`() = runBlocking {
        val s = setup(answer = ::defaultAnswer)
        s.runtime.start()
        until { s.runtime.snapshot.value is Loadable.Ready }
        s.runtime.loadConnections("followers")
        until { s.runtime.lists.value["followers"]?.state is ConnectionsState.Loaded }
        assertEquals("nenhuma ação sozinha", 0, s.transport.requests.count { it.method == "POST" && it.url.contains("profile-social") })
        s.runtime.act(ConnectionActionName.Follow, SocialPerson("ana", "ana"), "followers")
        until { readyProfile(s.runtime)?.following == 2 }
        val posts = s.transport.requests.filter { it.method == "POST" && it.url.contains("profile-social") }
        assertEquals(1, posts.size)
        assertEquals("""{"action":"follow","username":"ana"}""", posts.single().body)
        assertEquals(ActionState.Idle, s.runtime.action.value)
    }

    @Test fun `acao recusada guarda o motivo e nao muda as contagens`() = runBlocking {
        val s = setup { request ->
            if (request.method == "POST") HttpResponse(429, """{"error":"Aguarde"}""") else defaultAnswer(request)
        }
        s.runtime.start()
        until { s.runtime.snapshot.value is Loadable.Ready }
        s.runtime.act(ConnectionActionName.Unfollow, SocialPerson("ana", "ana"), null)
        until { s.runtime.action.value is ActionState.Failed }
        assertEquals(AccountFailure.RateLimited, (s.runtime.action.value as ActionState.Failed).failure)
        assertEquals(1, readyProfile(s.runtime)!!.following)
        s.runtime.dismissActionError()
        assertEquals(ActionState.Idle, s.runtime.action.value)
    }

    @Test fun `busca tira a propria conta dos resultados`() = runBlocking {
        val s = setup { request ->
            if (request.url.contains("search=")) feed(self("eu"), ""","results":[${person("eu")},${person("ana")}]""") else defaultAnswer(request)
        }
        s.runtime.start()
        until { s.runtime.snapshot.value is Loadable.Ready }
        s.runtime.search("an")
        until { s.runtime.search.value is Loadable.Ready }
        assertEquals(listOf("ana"), (s.runtime.search.value as Loadable.Ready).value.map { it.username })
    }
}
