package olenastudy.app.domain.math

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import olenastudy.app.ui.math.PlaceSpriteCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** As funções de movimento das ilhas animadas batem com as da web (amostras de export-place-sprites.mjs). */
class PlaceMotionParityTest {
    private val samples = Json.parseToJsonElement(javaClass.getResource("/math/place-motion.json")!!.readText()).jsonObject
    private val times = samples["times"]!!.jsonArray.map { it.jsonPrimitive.double }
    private val envelopes = samples["envelopes"]!!.jsonArray.map { it.jsonPrimitive.double }
    private fun JsonObject.d(key: String) = this[key]!!.jsonPrimitive.double
    private val eps = 1e-9

    @Test
    fun partPosesMatchTheWeb() {
        val motions = samples["motions"]!!.jsonArray.map { PlaceSpriteCache.motion(it.jsonObject) }
        val poses = samples["poses"]!!.jsonArray
        motions.forEachIndexed { m, motion ->
            var i = 0
            for (t in times) for (k in envelopes) {
                val web = poses[m].jsonArray[i++].jsonObject
                val pose = PlaceMotion.partPose(motion, t, k)
                assertEquals(web.d("dx"), pose.dx, eps)
                assertEquals(web.d("dy"), pose.dy, eps)
                assertEquals(web.d("rot"), pose.rot, eps)
                assertEquals(web.d("sx"), pose.sx, eps)
                assertEquals(web.d("sy"), pose.sy, eps)
            }
        }
        val moved = samples["moved"]!!.jsonObject
        val (x, y) = PlaceMotion.movePoint(PlaceMotion.Pose(3.0, -2.0, 0.2, 1.1, 0.9), 100.0, 200.0, 130.0, 170.0)
        assertEquals(moved.d("x"), x, eps)
        assertEquals(moved.d("y"), y, eps)
    }

    @Test
    fun layersMatchTheWeb() {
        val p = samples["piece"]!!.jsonObject
        val piece = PlaceMotion.Piece(p.d("period"), p.d("phase"), p.d("offsetX"), p.d("amplitudeX"), p.d("offsetY"), p.d("amplitudeY"), p.d("scale"))
        val s = samples["spark"]!!.jsonObject
        val spark = PlaceMotion.Spark(s.d("x"), s.d("y"), s.d("radius"), s.d("phase"), s.d("period"), s["part"]!!.jsonPrimitive.int)
        val m = samples["mote"]!!.jsonObject
        val mote = PlaceMotion.Mote(m.d("x"), m.d("y"), m.d("size"), m.d("phase"), m.d("sway"), m.d("rise"))
        times.forEachIndexed { i, t ->
            val offset = samples["pieceOffsets"]!!.jsonArray[i].jsonObject
            val (dx, dy) = PlaceMotion.pieceOffset(piece, t, 0.75)
            assertEquals(offset.d("dx"), dx, eps)
            assertEquals(offset.d("dy"), dy, eps)
            assertEquals(samples["glow"]!!.jsonArray[i].jsonPrimitive.double, PlaceMotion.glowPulse(t), eps)
            assertEquals(samples["sparks"]!!.jsonArray[i].jsonPrimitive.double, PlaceMotion.sparkIntensity(spark, t), eps)
            val state = samples["motes"]!!.jsonArray[i].jsonObject
            val mine = PlaceMotion.moteState(mote, t)
            assertEquals(state.d("x"), mine.x, eps)
            assertEquals(state.d("y"), mine.y, eps)
            assertEquals(state.d("alpha"), mine.alpha, eps)
            val group = samples["group"]!!.jsonArray[i].jsonObject
            val pose = PlaceMotion.groupPose(t, 0.8)
            assertEquals(group.d("bob"), pose.bob, eps)
            assertEquals(group.d("rotation"), pose.rotation, eps)
            assertEquals(group.d("scale"), pose.scale, eps)
        }
        val sweepTimes = times + listOf(3.3, 3.9, 4.4)
        sweepTimes.forEachIndexed { i, t ->
            val web = samples["sweep"]!!.jsonArray[i]
            val mine = PlaceMotion.sweepProgress(t)
            if (web is JsonNull) assertNull(mine) else assertEquals(web.jsonPrimitive.double, mine!!, eps)
        }
        val envelope = samples["envelope"]!!.jsonArray.map { it.jsonPrimitive.double }
        assertEquals(envelope[0], PlaceMotion.stepEnvelope(0.0, true, 0.1), eps)
        assertEquals(envelope[1], PlaceMotion.stepEnvelope(0.95, true, 0.1), eps)
        assertEquals(envelope[2], PlaceMotion.stepEnvelope(0.5, false, 0.1), eps)
        assertEquals(envelope[3], PlaceMotion.stepEnvelope(0.02, false, 0.1), eps)
    }
}
