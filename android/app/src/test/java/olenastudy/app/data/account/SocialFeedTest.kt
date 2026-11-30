package olenastudy.app.data.account

import olenastudy.app.data.auth.AccountFailure
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.domain.profile.ConnectionsState
import olenastudy.app.domain.profile.ConnectionsView
import olenastudy.app.domain.profile.view
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SocialFeedTest {
    private fun person(
        username: String = "ana.lima",
        name: String = "Ana Lima",
        photo: String = "/profile-avatars/alice.svg",
        extra: String = "",
    ) = """{"username":"$username","name":"$name","photoUrl":"$photo","followers":3,"following":2,"followsYou":true,"followed":false,"shared":true$extra}"""

    private fun feed(self: String = person("eu", "Eu"), more: String = "") = """{"self":$self,"notifications":[]$more}"""

    @Test fun `perfil valido vira dados com avatar do app`() {
        val data = SocialFeedParser.parseFeed(feed())!!
        assertEquals("eu", data.self.username)
        assertEquals("helena", SocialFeedParser.parseFeed(feed(person("a", "A", "/profile-avatars/helena.webp")))!!.self.avatarId)
        val ana = SocialFeedParser.profile(kotlinx.serialization.json.Json.parseToJsonElement(person()))!!
        assertEquals("alice", ana.avatarId)
        assertEquals(3, ana.followers)
        assertTrue(ana.followsYou)
        assertEquals(ana.toPerson().username, "ana.lima")
    }

    @Test fun `todos os 16 avatares da web tem id no app`() {
        val files = listOf(
            "poliana.webp", "oliver.webp", "andreyna.webp", "jairo.webp", "helena.webp", "alice.svg", "soso-estrelinha.svg", "nicolas.svg",
            "guilherme.svg", "erick.svg", "miau.svg", "luizao.svg", "anonha-panda.svg", "moguel-porquinho.svg", "leo.svg", "teco.webp",
        )
        files.forEach { assertNotNull(it, SocialFeedParser.parseFeed(feed(person("a", "A", "/profile-avatars/$it")))) }
    }

    @Test fun `regras de isProfile da web invalidam a resposta inteira`() {
        assertNull("@ com maiuscula", SocialFeedParser.parseFeed(feed(person("Ana"))))
        assertNull("@ de 31 caracteres", SocialFeedParser.parseFeed(feed(person("a".repeat(31)))))
        assertNull("nome de 81 caracteres", SocialFeedParser.parseFeed(feed(person(name = "n".repeat(81)))))
        assertNull("avatar desconhecido", SocialFeedParser.parseFeed(feed(person(photo = "/profile-avatars/outro.png"))))
        assertNull("sem o self", SocialFeedParser.parseFeed("""{"notifications":[]}"""))
        assertNull("não é JSON", SocialFeedParser.parseFeed("<html>"))
        assertNull("contagem negativa", SocialFeedParser.parseFeed(feed(person().replace("\"followers\":3", "\"followers\":-1"))))
        assertNull("um perfil ruim na lista derruba a lista", SocialFeedParser.parseFeed(feed(more = ""","results":[${person()},${person("Ruim")}]""")))
    }

    @Test fun `conquistas e datas seguem o contrato`() {
        val self = person("eu", "Eu", extra = ""","achievements":["a","b"],"achievementDates":{"a":"2026-10-01T12:00:00.000Z"},"achievementFavorites":["a"],"details":{"level":7,"streaks":{"pomodoro":0,"timer":0,"islands":0},"socialLinks":[]}""")
        val data = SocialFeedParser.parseFeed(feed(self))!!.self
        assertEquals(listOf("a", "b"), data.achievements)
        assertEquals(mapOf("a" to 1_790_856_000_000L), data.achievementDates)
        assertEquals(listOf("a"), data.achievementFavorites)
        assertEquals(7, data.level)
        assertNull("nunca publicou", SocialFeedParser.parseFeed(feed())!!.self.achievements)
    }

    @Test fun `data fora do formato ISO ou conquistas repetidas invalidam`() {
        val badDate = person("eu", "Eu", extra = ""","achievementDates":{"a":"01/10/2026"}""")
        assertNull(SocialFeedParser.parseFeed(feed(badDate)))
        val repeated = person("eu", "Eu", extra = ""","achievements":["a","a"]""")
        assertNull(SocialFeedParser.parseFeed(feed(repeated)))
        val tooManyFavorites = person("eu", "Eu", extra = ""","cardFavorites":["major-00","major-01","major-02","major-03"]""")
        assertNull(SocialFeedParser.parseFeed(feed(tooManyFavorites)))
    }

    @Test fun `nivel fora de 1 a 1 milhao invalida`() {
        assertNull(SocialFeedParser.parseFeed(feed(person("eu", "Eu", extra = ""","details":{"level":0}"""))))
    }

    @Test fun `pagina de conexoes vira estado com mais paginas`() {
        val body = feed(more = ""","connections":{"kind":"followers","owner":"eu","people":[${person()}],"next":50}""")
        val page = SocialFeedParser.parseFeed(body)!!.connections!!
        val state = page.toState()
        assertEquals(1, state.people.size)
        assertTrue(state.hasMore)
        assertEquals(ConnectionsView.People, state.view())
        val last = SocialFeedParser.parseFeed(feed(more = ""","connections":{"kind":"following","owner":"eu","people":[]}"""))!!.connections!!
        assertEquals(ConnectionsState.Loaded(emptyList(), hasMore = false), last.toState())
        assertEquals("lista vazia de verdade", ConnectionsView.Empty, last.toState().view())
    }

    @Test fun `conexoes com tipo desconhecido ou pagina grande demais sao recusadas`() {
        assertNull(SocialFeedParser.parseFeed(feed(more = ""","connections":{"kind":"amigos","owner":"eu","people":[]}""")))
        val many = (1..101).joinToString(",") { person("u$it", "U$it") }
        assertNull(SocialFeedParser.parseFeed(feed(more = ""","connections":{"kind":"followers","owner":"eu","people":[$many]}""")))
        assertNull(SocialFeedParser.parseFeed(feed(more = ""","connections":{"kind":"followers","owner":"eu","people":[],"next":-1}""")))
    }

    @Test fun `falhas de rede nunca viram lista vazia`() {
        fun state(failure: AccountFailure) = AccountResult.Err(failure).let { it as AccountResult<SocialConnectionsPage> }.toConnectionsState()
        assertEquals(ConnectionsState.SignedOut, state(AccountFailure.NotSignedIn))
        assertEquals(ConnectionsState.Unavailable, state(AccountFailure.NotConfigured))
        assertEquals(ConnectionsState.NeedsHandle, state(AccountFailure.NeedsHandle))
        assertEquals(ConnectionsState.SignedOut, state(AccountFailure.SessionExpired))
        for (failure in listOf(AccountFailure.Offline, AccountFailure.Timeout, AccountFailure.Server, AccountFailure.InvalidResponse, AccountFailure.RateLimited, AccountFailure.AccountChanged)) {
            assertEquals(failure.name, ConnectionsState.Failed, state(failure))
        }
    }
}
