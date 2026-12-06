package olenastudy.app.domain.english

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** O registro de Inglês do app que vai à conta: soma entre aparelhos, mescla que só cresce e histórico do último a jogar. */
class EnglishDeviceRecordTest {
    private fun stats(correct: Int, rounds: Int = 0, day: String = "2026-12-01", earned: Map<String, Long> = emptyMap()) =
        EnglishStats(roundsClosed = rounds, correct = correct, days = setOf(day), partCorrect = List(8) { if (it == 0) correct else 0 }, earnedAt = earned)

    private fun play(attempts: Int) = JsonObject(mapOf("attempts" to JsonPrimitive(attempts), "review" to JsonArray(List(8) { JsonPrimitive(0) })))

    @Test fun total_adds_devices_without_double_counting_days() {
        val record = EnglishDeviceRecord(mapOf("aaaaaaaa" to stats(10, 2), "bbbbbbbb" to stats(7, 1, "2026-12-01")))
        val total = record.total()
        assertEquals(17, total.correct)
        assertEquals(3, total.rounds)
        assertEquals(setOf("2026-12-01"), total.days)
        assertEquals(17, total.partCorrect[0])
    }

    @Test fun merge_keeps_each_devices_largest_counters_and_both_devices() {
        val local = EnglishDeviceRecord(mapOf("aaaaaaaa" to stats(10, 2), "cccccccc" to stats(3)))
        val remote = EnglishDeviceRecord(mapOf("aaaaaaaa" to stats(8, 3, "2026-12-02"), "bbbbbbbb" to stats(7)))
        val merged = EnglishDeviceRecord.merge(local, remote)
        assertEquals(setOf("aaaaaaaa", "bbbbbbbb", "cccccccc"), merged.devices.keys)
        val a = merged.devices.getValue("aaaaaaaa")
        assertEquals(10, a.correct)
        assertEquals(3, a.rounds)
        assertEquals(setOf("2026-12-01", "2026-12-02"), a.days)
        assertEquals(20, merged.total().correct)
        // Mesclar de novo não muda nada.
        assertEquals(merged, EnglishDeviceRecord.merge(merged, local))
    }

    @Test fun earliest_goal_date_wins() {
        val merged = EnglishDeviceRecord.merge(
            EnglishDeviceRecord(mapOf("aaaaaaaa" to stats(1, earned = mapOf("english-correct-1" to 900L)))),
            EnglishDeviceRecord(mapOf("aaaaaaaa" to stats(1, earned = mapOf("english-correct-1" to 500L, "english-rounds-1" to 700L)))),
        )
        assertEquals(500L, merged.total().earnedAt["english-correct-1"])
        assertEquals(700L, merged.total().earnedAt["english-rounds-1"])
    }

    @Test fun history_belongs_to_whoever_played_last() {
        val old = EnglishDeviceRecord(play = play(5), playAt = 100)
        val recent = EnglishDeviceRecord(play = play(9), playAt = 200)
        assertEquals(recent.play, EnglishDeviceRecord.merge(old, recent).play)
        assertEquals(recent.play, EnglishDeviceRecord.merge(recent, old).play)
        assertEquals(200L, EnglishDeviceRecord.merge(old, recent).playAt)
    }

    @Test fun codec_round_trips_and_ignores_garbage() {
        val record = EnglishDeviceRecord(mapOf("aaaaaaaa" to stats(4, 1, earned = mapOf("english-correct-1" to 5L))), play(3), 42)
        assertEquals(record, EnglishDeviceRecord.parse(EnglishDeviceRecord.serialize(record)))
        assertNull(EnglishDeviceRecord.parse(null))
        assertNull(EnglishDeviceRecord.parse("não é json"))
        assertNotNull(EnglishDeviceRecord.parse("{}"))
        // Identificador de aparelho fora do formato é descartado.
        assertTrue(EnglishDeviceRecord.parse("""{"devices":{"x/../y":{"correct":9}}}""")!!.devices.isEmpty())
    }
}
