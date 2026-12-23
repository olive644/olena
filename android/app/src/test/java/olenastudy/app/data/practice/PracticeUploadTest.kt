package olenastudy.app.data.practice

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import olenastudy.app.data.account.MathRewardsRemote
import olenastudy.app.data.account.RemoteRewards
import olenastudy.app.data.account.RemoteWrite
import olenastudy.app.data.auth.AccountResult
import olenastudy.app.data.auth.AccountState
import olenastudy.app.domain.practice.PracticeActivities
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PracticeUploadTest {
    private class Memory(var current: String? = "me") : PracticeStorage {
        val items = HashMap<String, String>()
        override fun raw(key: String) = items[key]
        override fun update(key: String, change: (String?) -> String?): Boolean {
            val next = change(items[key])
            if (next == null) items.remove(key) else items[key] = next
            return true
        }
        override fun owner() = current
    }

    private class Remote(var text: String?) : MathRewardsRemote {
        var writes = 0
        var changedOnce = false
        override suspend fun read(uid: String, localKey: String) = AccountResult.Ok(RemoteRewards(text, "etag"))
        override suspend fun write(uid: String, localKey: String, text: String, etag: String): AccountResult<RemoteWrite> {
            if (changedOnce) {
                changedOnce = false
                this.text = workspace("outro-aparelho")
                return AccountResult.Ok(RemoteWrite.Changed)
            }
            writes++
            this.text = text
            return AccountResult.Ok(RemoteWrite.Sent)
        }
    }

    private companion object {
        fun workspace(vararg ids: String) =
            """{"version":7,"notes":[{"id":"n","title":"Meu caderno","size":1.50}],"practiceActivities":[${ids.joinToString(",") { """{"id":"$it","islandId":"english"}""" }}],"extra":{"a":1}}"""
    }

    private fun ids(text: String?) = Json.parseToJsonElement(text!!).jsonObject.getValue("practiceActivities").jsonArray.map { it.jsonObject.getValue("id").jsonPrimitive.content }

    private fun math(id: String) = PracticeActivities.math(id, "c", "Aritmética", true, null, 0)

    private fun uploader(storage: Memory, remote: Remote, uid: String = "me") =
        PracticeUploader(PracticeQueue(storage), storage, remote, MutableStateFlow(AccountState.SignedIn(uid, "a@b.c")))

    @Test fun adds_to_the_account_without_touching_the_rest() = runBlocking {
        val storage = Memory()
        val remote = Remote(workspace("site"))
        PracticeQueue(storage).add(math("app"))
        assertTrue(uploader(storage, remote).syncNow())
        assertEquals(listOf("site", "app"), ids(remote.text))
        val before = Json.parseToJsonElement(workspace("site")).jsonObject - "practiceActivities"
        assertEquals(before, Json.parseToJsonElement(remote.text!!).jsonObject - "practiceActivities")
        assertTrue(PracticeQueue(storage).pending("me").isEmpty())
    }

    @Test fun a_long_session_sends_together_and_the_queue_still_counts() = runBlocking {
        val storage = Memory()
        val remote = Remote(workspace("antiga"))
        var now = 0L
        var waiting = 0
        val uploader = PracticeUploader(PracticeQueue(storage), storage, remote, MutableStateFlow(AccountState.SignedIn("me", "a@b.c")), onWaiting = { waiting++ }, clock = { now })
        PracticeQueue(storage).add(math("m0"))
        uploader.settled()
        assertEquals(1, remote.writes)
        for (i in 1..4) { now += 60_000; PracticeQueue(storage).add(math("m$i")); uploader.settled() }
        assertEquals(1, remote.writes)
        assertEquals(4, waiting)
        assertEquals(4, PracticeQueue(storage).pending("me").size)
        now += 60_000
        uploader.settled()
        assertEquals(2, remote.writes)
        assertEquals(listOf("antiga", "m0", "m1", "m2", "m3", "m4"), ids(remote.text))
    }

    @Test fun another_device_writing_in_the_middle_is_kept() = runBlocking {
        val storage = Memory()
        val remote = Remote(workspace("site")).apply { changedOnce = true }
        PracticeQueue(storage).add(math("app"))
        assertTrue(uploader(storage, remote).syncNow())
        assertEquals(listOf("outro-aparelho", "app"), ids(remote.text))
    }

    @Test fun a_missing_or_unreadable_workspace_is_never_written() = runBlocking {
        for (text in listOf(null, "lixo", "{}", """{"version":7,"notes":[],"practiceActivities":{}}""")) {
            val storage = Memory()
            val remote = Remote(text)
            PracticeQueue(storage).add(math("app"))
            assertEquals(false, uploader(storage, remote).syncNow())
            assertEquals(0, remote.writes)
            assertEquals(1, PracticeQueue(storage).pending("me").size)
        }
    }

    @Test fun one_account_never_receives_the_practice_of_another() = runBlocking {
        val storage = Memory()
        PracticeQueue(storage).add(math("meu"))
        val remote = Remote(workspace())
        assertTrue(uploader(storage, remote, "outra").syncNow())
        assertEquals(0, remote.writes)
        assertEquals(1, PracticeQueue(storage).pending("me").size)
    }

    @Test fun the_same_answer_is_not_counted_twice() {
        val appended = PracticeActivities.append(workspace("r:0:completed", "x"), listOf(math("r:0"), math("x"), math("novo")))!!
        assertEquals(1, appended.added)
    }

    @Test fun english_played_before_is_recovered_from_the_device_history() {
        fun row(round: String, question: Int, correct: Boolean) = JsonArray(listOf(JsonPrimitive(round), JsonPrimitive(question), JsonPrimitive(correct)))
        val history = JsonObject(mapOf(
            "1" to JsonArray(listOf(row("p", 3, true), row("p", 4, false))),
            "0" to JsonArray((0..4).map { row("f", it, true) }),
        ))
        val recovered = PracticeActivities.recoverEnglish(history, setOf("p:0", "f"), 0)
        assertEquals(listOf("p:0", "p:1", "f"), recovered.map { PracticeActivities.idOf(it) })
        assertEquals("0", recovered.last().getValue("moduleLevel").jsonPrimitive.content)
    }

    @Test fun a_final_that_cannot_be_described_is_skipped() {
        assertNull(PracticeActivities.englishFinal("f", 1, listOf(1, 2), listOf(1), 0))
    }

    /** O arquivo gerado é conferido contra o validador do site (ver docs/ANDROID_ENGLISH_PARITY.md). */
    @Test fun writes_samples_for_the_web_validator() {
        val samples = listOf(
            PracticeActivities.math("m:1:1", "arithmetic", "Aritmética", true, 0, 0),
            PracticeActivities.englishPractice("e:0", 0, 2, true, 0),
            PracticeActivities.englishPractice("e:1:completed", 3, 2, false, 0),
            PracticeActivities.englishFinal("f", 3, listOf(0, 1, 2, 3, 4), listOf(0, 1, 2, 3), 0)!!,
            PracticeActivities.englishFinal("g", 3, listOf(0, 1, 2), emptyList(), 0)!!,
            PracticeActivities.englishFinal("h", 0, listOf(0, 1, 2, 3), listOf(0), 0)!!,
        )
        java.io.File("build/practice-samples.json").writeText(JsonArray(samples).toString())
    }
}
