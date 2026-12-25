package olenastudy.app.data.account

import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import olenastudy.app.data.auth.*
import olenastudy.app.data.network.*
import olenastudy.app.domain.profile.*
import org.junit.Assert.*
import org.junit.Test

class HandleDeskTest {
    private val list = listOf("caio", "caio.estuda", "caio47", "caio.123", "caio12345")

    /** [taken] já tem dono; [knows]: o servidor sabe responder quais estão livres. */
    private suspend fun desk(taken: Set<String>, knows: Boolean = true, own: String = "", fail: Any? = null): Pair<HandleDesk, FakeTransport> {
        val transport = FakeTransport { request ->
            val asked = request.url.substringAfter("?check=", "")
            when {
                request.url.contains("securetoken") -> ok(refreshBody("owner"))
                fail != null -> fail
                request.method == "POST" -> Regex(":\"(.*)\"").find(request.body!!)!!.groupValues[1].let { if (it in taken) HttpResponse(409, "{}") else ok("""{"username":"$it","creks":false}""") }
                asked.isNotEmpty() && knows -> ok("""{"username":"","creks":false,"free":[${asked.split(",").filter { it !in taken }.joinToString(",") { "\"$it\"" }}]}""")
                else -> ok("""{"username":"$own","creks":false}""")
            }
        }
        val session = AccountSessionManager(testConfig, FirebaseAuthApi(testConfig, transport), MemoryVault(StoredSession("owner", null, "example-refresh")))
        session.restore()
        transport.requests.clear()
        return HandleDesk(ProfileHandleApi(testConfig, transport, session)) { list } to transport
    }

    @Test fun `sugere o primeiro livre e ja deixa reservado`() = runBlocking {
        val (desk, transport) = desk(setOf("caio"))
        assertEquals("caio.estuda", (desk.suggest("Caio") as AccountResult.Ok).value)
        assertEquals(listOf("""{"username":"caio.estuda"}"""), transport.requests.filter { it.method == "POST" }.map { it.body })
    }

    @Test fun `com o servidor antigo tenta reservar poucas vezes`() = runBlocking {
        val (desk, transport) = desk(setOf("caio", "caio.estuda"), knows = false)
        assertEquals("caio12345", (desk.suggest("Caio") as AccountResult.Ok).value)
        assertEquals(3, transport.requests.count { it.method == "POST" })
        assertNull(desk.isFree("caio"))
    }

    @Test fun `quem ja tem reserva recebe a mesma e nada muda`() = runBlocking {
        val (desk, transport) = desk(emptySet(), own = "caio.antigo")
        assertEquals("caio.antigo", (desk.suggest("Caio") as AccountResult.Ok).value)
        assertTrue(transport.requests.none { it.method == "POST" })
    }

    @Test fun `diz se esta livre e nao finge sucesso`() = runBlocking {
        val (desk, _) = desk(setOf("caio"))
        assertEquals(false, desk.isFree("caio")); assertEquals(true, desk.isFree("caio47"))
        assertEquals(false, (desk.claim("caio") as AccountResult.Ok).value)
        val (offline, _) = desk(emptySet(), fail = NetworkFailure.Timeout)
        assertTrue(offline.suggest("Caio") is AccountResult.Err); assertNull(offline.isFree("caio"))
    }

    @Test fun `ideias usam so o primeiro nome e sempre cabem na regra`() {
        assertEquals(listOf("caio", "caio.estuda"), HandleIdeas.of("Caio de Souza").take(2))
        assertEquals("joao", HandleIdeas.of("João Pedro").first())
        for (name in listOf("", "  ", "李雷", "🦄", "Al", "Maximilianaaaaaaaaaaaaaaaaaaaaaaaaaaa", "D'Ávila", "123")) repeat(20) {
            val ideas = HandleIdeas.of(name, Random(it))
            assertTrue(name, ideas.size >= 4 && ideas.toSet().size == ideas.size)
            assertTrue("$name $ideas", ideas.all { idea -> ProfileRules.validate(ProfileInfo("Ana", idea)) == null })
        }
        assertEquals("ana.luiza_1", HandleIdeas.clean("@Aná Luiza_1!"))
    }

    @Test fun `o perfil sabe o que falta`() {
        assertEquals(ProfileGap.entries.toList(), ProfileInfo("Ana").gaps())
        assertEquals(listOf(ProfileGap.Bio), ProfileInfo("Ana", "ana", " ", "Ela/dela").gaps())
        assertTrue(ProfileInfo("Ana", "ana", "Oi", "Ela/dela").gaps().isEmpty())
    }
}
