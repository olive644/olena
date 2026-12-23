package olenastudy.app.data.account

import java.io.File
import java.net.URLDecoder
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountSessionManager
import olenastudy.app.data.auth.FakeTransport
import olenastudy.app.data.auth.FirebaseAuthApi
import olenastudy.app.data.auth.MemoryVault
import olenastudy.app.data.auth.StoredSession
import olenastudy.app.data.auth.ok
import olenastudy.app.data.auth.refreshBody
import olenastudy.app.data.auth.testConfig
import olenastudy.app.data.network.HttpRequest
import olenastudy.app.data.network.HttpResponse
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** O que o app baixa do banco, medido num banco falso que segue as regras do Firebase (ETag, If-Match e updatedAt). */
class AccountStateCacheTest {
    private val dirs = mutableListOf<File>()
    private fun dir() = File.createTempFile("conta", "").apply { delete(); mkdirs(); dirs += this }

    @After fun clean() = dirs.forEach { it.deleteRecursively() }

    private class Database {
        val items = HashMap<String, String>()
        var updatedAt = 1L
        var downloaded = 0L
        var itemReads = 0
        private fun etag(text: String?) = if (text == null) "null_etag" else "\"${text.hashCode()}-${text.length}\""

        /** Outro aparelho grava. */
        fun other(key: String, text: String) { items[AccountStateKeys.wire(key)] = text; updatedAt += 1 }

        fun answer(request: HttpRequest): HttpResponse {
            val path = URLDecoder.decode(request.url.substringBefore('?'), "UTF-8")
            val response = when {
                path.endsWith("/updatedAt.json") -> ok("$updatedAt")
                request.method == "PATCH" -> {
                    updatedAt = Json.parseToJsonElement(request.body!!).jsonObject.getValue("updatedAt").jsonPrimitive.long
                    ok("")
                }
                else -> {
                    val key = path.substringAfterLast('/').removeSuffix(".json")
                    val now = items[key]
                    if (request.method == "PUT") {
                        if (request.headers["If-Match"] != etag(now)) HttpResponse(412, "{}")
                        else { items[key] = Json.parseToJsonElement(request.body!!).jsonPrimitive.content; ok("") }
                    } else {
                        itemReads++
                        HttpResponse(200, now?.let { JsonPrimitive(it).toString() } ?: "null", mapOf("ETag" to etag(now)))
                    }
                }
            }
            downloaded += response.body.length
            return response
        }
    }

    private class App(val database: Database, val cache: AccountStateCache?) {
        private val transport = FakeTransport { if ("securetoken" in it.url) ok(refreshBody("uid1")) else database.answer(it) }
        val session = AccountSessionManager(testConfig, FirebaseAuthApi(testConfig, transport) { 1_000_000L }, MemoryVault(StoredSession("uid1", "ana@example.com", "refresh-1"))) { 1_000_000L }
        val state = AccountStateApi(testConfig, transport, session, cache)
        val remote = FirebaseMathRewardsRemote(testConfig, transport, session, { 5_000L }, setOf(WORKSPACE, PROFILE), 20_000_000, cache)
        init { runBlocking { session.restore() } }

        suspend fun text(key: String) = (remote.read("uid1", key) as AccountResult.Ok).value.text

        /** Grava como os sincronizadores do app: recusado, lê de novo. */
        suspend fun append(key: String, more: String) {
            repeat(3) {
                val read = (remote.read("uid1", key) as AccountResult.Ok).value
                if ((remote.write("uid1", key, read.text + more, read.etag) as AccountResult.Ok).value == RemoteWrite.Sent) return
            }
            error("não gravou")
        }
    }

    private companion object {
        const val WORKSPACE = AccountProfileStreaks.WORKSPACE_KEY
        const val PROFILE = AccountStateKeys.PROFILE
    }

    private fun database() = Database().apply { other(WORKSPACE, "w".repeat(300_000)); other(PROFILE, "p".repeat(20_000)) }

    @Test fun reler_sem_mudanca_nao_baixa_de_novo_nem_depois_de_reabrir_o_app() = runBlocking {
        val database = database()
        val folder = dir()
        val app = App(database, AccountStateCache(folder))
        List(6) { async { app.text(WORKSPACE) } }.awaitAll()
        assertEquals(1, database.itemReads)
        val reopened = App(database, AccountStateCache(folder))
        assertEquals(300_000, reopened.text(WORKSPACE)!!.length)
        assertEquals("p".repeat(20_000), (reopened.state.readItem(PROFILE) as AccountResult.Ok).value)
        reopened.state.readItem(PROFILE)
        assertEquals(2, database.itemReads)
    }

    @Test fun mudanca_de_outro_aparelho_aparece_e_a_gravacao_nao_apaga_a_dele() = runBlocking {
        val database = database()
        val app = App(database, AccountStateCache(dir()))
        app.text(PROFILE)
        database.other(PROFILE, "novo")
        assertEquals("novo", app.text(PROFILE))
        // O outro gravou o registro e ainda não avançou o updatedAt: a cópia está velha, mas o banco recusa a gravação.
        database.items[AccountStateKeys.wire(PROFILE)] = "do outro"
        app.append(PROFILE, "+meu")
        assertEquals("do outro+meu", database.items[AccountStateKeys.wire(PROFILE)])
    }

    @Test fun a_propria_gravacao_aparece_sem_baixar_e_a_seguinte_le_do_banco() = runBlocking {
        val database = database()
        val app = App(database, AccountStateCache(dir()))
        app.text(WORKSPACE)
        app.append(PROFILE, "1")
        val reads = database.itemReads
        assertEquals("p".repeat(20_000) + "1", app.text(PROFILE))
        assertEquals("a gravação do perfil não invalida o resto", 300_000, app.text(WORKSPACE)!!.length)
        assertEquals(reads, database.itemReads)
        app.append(PROFILE, "2")
        assertEquals("p".repeat(20_000) + "12", database.items[AccountStateKeys.wire(PROFILE)])
    }

    @Test fun outra_conta_e_saida_nao_veem_a_copia() {
        val folder = dir()
        val cache = AccountStateCache(folder)
        cache.put("ana", PROFILE, 1, "segredo", "e")
        assertEquals("segredo", cache.get("ana", PROFILE, 1)?.text)
        assertNull(cache.get("bia", PROFILE, 1))
        assertNull(cache.get("ana", PROFILE, 1))
        cache.put("ana", PROFILE, 1, "segredo", "e")
        cache.clear()
        assertEquals(0, folder.listFiles()!!.size)
        File(folder, "index.json").writeText("{quebrado")
        assertNull(AccountStateCache(folder).get("ana", PROFILE, 1))
    }

    @Test fun historico_da_copia_e_igual_ao_lido_direto_do_banco() = runBlocking {
        val text = """{"version":7,"notes":[{"id":"n","title":"Não entra"}],"practiceActivities":[{"id":"a","islandId":"english","completedAt":"2026-12-01T10:00:00.000Z"}]}"""
        val direct = WorkspaceStreakProjection.readRest(JsonPrimitive(text).toString().byteInputStream())
        assertEquals(direct, (projectStudyHistory(text) as AccountResult.Ok).value)
        assertTrue(projectStudyHistory("{quebrado") is AccountResult.Err)
        assertNull((projectStudyHistory(null) as AccountResult.Ok).value)
    }

    /** Uma sessão: abre o app e faz 10 atividades. Antes, cada uma enviava na hora; agora vão juntas a cada cinco minutos. */
    @Test fun sessao_de_estudo_baixa_bem_menos() = runBlocking {
        suspend fun session(cache: AccountStateCache?, sends: Int): Long {
            val database = database()
            val app = App(database, cache)
            suspend fun screens() { app.text(WORKSPACE); app.state.readItem(PROFILE); app.state.readItem(PROFILE) }
            screens(); app.text(WORKSPACE)
            repeat(10) { round ->
                app.append(PROFILE, "x")
                if (round < sends) app.append(WORKSPACE, "y")
                screens()
            }
            return database.downloaded
        }
        val before = session(null, sends = 10)
        val after = session(AccountStateCache(dir()), sends = 2)
        println("SESSAO antes=$before depois=$after")
        assertTrue("antes $before, depois $after", after * 5 < before)
    }
}
