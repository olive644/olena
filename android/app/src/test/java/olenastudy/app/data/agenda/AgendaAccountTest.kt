package olenastudy.app.data.agenda

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import olenastudy.app.data.account.MathRewardsRemote
import olenastudy.app.data.account.RemoteRewards
import olenastudy.app.data.account.RemoteWrite
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountState
import olenastudy.app.data.practice.PracticeStorage
import olenastudy.app.domain.agenda.AgendaSnapshot
import olenastudy.app.domain.agenda.StudyEvent
import olenastudy.app.domain.agenda.StudyTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgendaAccountTest {
    private class Memory : PracticeStorage {
        val items = HashMap<String, String>()
        override fun raw(key: String) = items[key]
        override fun update(key: String, change: (String?) -> String?): Boolean {
            val next = change(items[key])
            if (next == null) items.remove(key) else items[key] = next
            return true
        }
        override fun owner(): String? = null
    }

    private class Cache(var value: AgendaSnapshot = AgendaSnapshot()) : AgendaCache {
        override suspend fun read() = value
        override suspend fun write(snapshot: AgendaSnapshot) { value = snapshot }
    }

    private class Remote(var text: String?) : MathRewardsRemote {
        var writes = 0
        var interference: String? = null
        var offline = false
        override suspend fun read(uid: String, localKey: String): AccountResult<RemoteRewards> =
            if (offline) AccountResult.Err(olenastudy.app.data.auth.AccountFailure.Offline) else AccountResult.Ok(RemoteRewards(text, "etag"))
        override suspend fun write(uid: String, localKey: String, text: String, etag: String): AccountResult<RemoteWrite> {
            interference?.let {
                interference = null
                this.text = it
                return AccountResult.Ok(RemoteWrite.Changed)
            }
            writes++
            this.text = text
            return AccountResult.Ok(RemoteWrite.Sent)
        }
    }

    private companion object {
        fun task(id: String, title: String = id, extra: String = "") =
            """{"id":"$id","title":"$title","subjectId":"s","dueDate":"2026-12-10","completed":false$extra}"""

        fun workspace(tasks: String = "", events: String = "") =
            """{"version":7,"subjects":[{"id":"s","name":"Inglês","color":"#7c3aed"}],"tasks":[$tasks],"events":[$events],"notes":[{"id":"n","size":1.50}]}"""
    }

    private val account = MutableStateFlow<AccountState>(AccountState.SignedIn("me", "a@b.c"))
    private val storage = Memory()
    private val cache = Cache()

    private fun agenda(remote: Remote) = AgendaAccount(cache, storage, remote, account)

    private fun titles(remote: Remote) =
        Json.parseToJsonElement(remote.text!!).jsonObject.getValue("tasks").jsonArray.map { it.jsonObject.getValue("title").jsonPrimitive.content }

    @Test fun downloads_what_the_account_has_without_writing() = runBlocking {
        val remote = Remote(workspace(task("site")))
        assertTrue(agenda(remote).sync())
        assertEquals(listOf("site"), cache.value.tasks.map { it.id })
        assertEquals(0, remote.writes)
    }

    @Test fun sends_only_the_change_and_keeps_unknown_fields() = runBlocking {
        val remote = Remote(workspace(task("site", extra = ""","materialIds":["m1"]""")))
        val agenda = agenda(remote)
        agenda.sync()
        agenda.change { it.copy(tasks = it.tasks.map { task -> task.copy(completed = true) } + StudyTask("app", "Do app", "2026-12-11")) }
        assertTrue(agenda.sync())
        val saved = Json.parseToJsonElement(remote.text!!).jsonObject
        val first = saved.getValue("tasks").jsonArray[0].jsonObject
        assertEquals("true", first.getValue("completed").jsonPrimitive.content)
        assertEquals("""["m1"]""", first.getValue("materialIds").toString())
        assertEquals(listOf("site", "Do app"), titles(remote))
        assertEquals(Json.parseToJsonElement(workspace()).jsonObject.getValue("notes"), saved.getValue("notes"))
    }

    @Test fun a_late_device_does_not_undo_what_another_one_did() = runBlocking {
        val remote = Remote(workspace(task("a")))
        val agenda = agenda(remote)
        agenda.sync()
        agenda.change { it.copy(tasks = it.tasks + StudyTask("app", "app", "2026-12-11")) }
        remote.interference = workspace("${task("a", "renomeada no site")},${task("b")}")
        assertTrue(agenda.sync())
        assertEquals(listOf("renomeada no site", "b", "app"), titles(remote))
    }

    @Test fun offline_changes_wait_in_the_queue() = runBlocking {
        val remote = Remote(workspace())
        val agenda = agenda(remote)
        agenda.sync()
        remote.offline = true
        agenda.change { it.copy(tasks = listOf(StudyTask("app", "app", "2026-12-11"))) }
        assertFalse(agenda.sync())
        assertEquals(AgendaSyncStatus.Pending, agenda.status.value)
        remote.offline = false
        assertTrue(agenda.sync())
        assertEquals(listOf("app"), titles(remote))
    }

    @Test fun an_empty_device_never_empties_the_account() = runBlocking {
        val remote = Remote(workspace(task("a"), """{"id":"e","title":"Aula","subjectId":"s","date":"2026-12-10","time":"09:00"}"""))
        val agenda = agenda(remote)
        agenda.sync()
        assertEquals(0, remote.writes)
        assertEquals(listOf("e"), cache.value.events.map { it.id })
    }

    @Test fun what_was_created_before_syncing_existed_is_sent_once() = runBlocking {
        cache.value = AgendaSnapshot(events = listOf(StudyEvent("velho", "Antigo", date = "2026-12-10")), tasks = listOf(StudyTask("a", "cópia velha", "2026-12-10")))
        val remote = Remote(workspace(task("a", "da conta")))
        assertTrue(agenda(remote).sync())
        assertEquals(listOf("da conta"), titles(remote))
        assertEquals(listOf("velho"), cache.value.events.map { it.id })
    }

    @Test fun one_account_never_receives_the_other_ones_agenda() = runBlocking {
        val first = Remote(workspace(task("minha")))
        val agenda = agenda(first)
        agenda.sync()
        first.offline = true
        agenda.change { it.copy(tasks = it.tasks + StudyTask("pendente", "pendente", "2026-12-11")) }

        account.value = AccountState.SignedOut
        agenda.sync()
        assertTrue(cache.value.tasks.isEmpty())

        account.value = AccountState.SignedIn("outra", "c@d.e")
        val second = Remote(workspace(task("dela")))
        assertTrue(agenda(second).sync())
        assertEquals(listOf("dela"), titles(second))
        assertEquals(listOf("dela"), cache.value.tasks.map { it.id })

        account.value = AccountState.SignedIn("me", "a@b.c")
        first.offline = false
        assertTrue(agenda(first).sync())
        assertEquals(listOf("minha", "pendente"), titles(first))
    }

    @Test fun an_account_without_a_workspace_keeps_the_queue() = runBlocking {
        val remote = Remote(null)
        val agenda = agenda(remote)
        agenda.change { it.copy(tasks = listOf(StudyTask("app", "app", "2026-12-11"))) }
        assertFalse(agenda.sync())
        assertEquals(0, remote.writes)
        remote.text = workspace()
        assertTrue(agenda.sync())
        assertEquals(listOf("app"), titles(remote))
    }
}
