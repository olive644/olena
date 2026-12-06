package olenastudy.app.ui.math

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * O brilho dourado da ilha animada fica só na silhueta (como na web): longe da arte, nos cantos do quadrado,
 * a imagem tem de continuar transparente, no brilho parado e durante o reflexo de luz. Sem tela: desenha num Bitmap.
 */
@RunWith(AndroidJUnit4::class)
class PlaceGlowSilhouetteTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun render(sprites: PlaceSprites, t: Double): Bitmap {
        val side = sprites.logicalSize
        val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        PlaceRenderer.draw(Canvas(bitmap), sprites, t, 1.0, 1f)
        return bitmap
    }

    /** Maior alfa nos cantos do quadrado da arte (onde a ilha nunca chega) e na faixa de margem fora do brilho. */
    private fun cornerAlpha(sprites: PlaceSprites, image: Bitmap): Int {
        val pad = sprites.padding
        val span = sprites.size / 12
        var max = 0
        for ((x0, y0) in listOf(pad to pad, pad + sprites.size - span to pad, pad to pad + sprites.size - span, pad + sprites.size - span to pad + sprites.size - span)) {
            for (x in x0 until x0 + span) for (y in y0 until y0 + span) max = maxOf(max, image.getPixel(x, y) ushr 24)
        }
        return max
    }

    @Test
    fun carouselIslandSwaysAndMovesItsAnchor() {
        val sprites = runBlocking { PlaceSpriteCache.load(context, "carousel-mathematics") }
        assertTrue("sem camadas da ilha do carrossel", sprites != null && sprites.group)
        val a = render(sprites!!, 0.0)
        val b = render(sprites, 1.5)
        assertTrue("a ilha do carrossel ficou parada", !a.sameAs(b))
        val (dx, dy) = olenastudy.app.domain.math.PlaceMotion.groupDelta(1.5, 1.0, sprites.size.toDouble(), 0.54 * sprites.size, 0.45 * sprites.size)
        assertTrue("o avatar não acompanha o balanço", dx != 0.0 || dy != 0.0)
    }

    @Test
    fun glowAndSweepStayOnTheIslandSilhouette() {
        val out = File(context.getExternalFilesDir(null), "glow").apply { mkdirs() }
        for (course in listOf("advanced", "calculus1", "foundations", "carousel-mathematics")) {
            val sprites = runBlocking { PlaceSpriteCache.load(context, course) } ?: continue
            // 1,5 s: brilho no máximo; 3,6 s: reflexo de luz no meio do caminho.
            for (t in listOf(1.5, 3.6, 4.0)) {
                val image = render(sprites, t)
                File(out, "$course-$t.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
                val alpha = cornerAlpha(sprites, image)
                assertTrue("$course em ${t}s: brilho fora da ilha, alfa $alpha nos cantos", alpha <= 8)
            }
        }
    }
}
