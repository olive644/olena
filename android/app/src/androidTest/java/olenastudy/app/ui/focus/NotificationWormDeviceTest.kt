package olenastudy.app.ui.focus

import androidx.activity.compose.setContent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.ColorDrawable
import android.os.SystemClock
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.viewinterop.AndroidView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import olenastudy.app.MainActivity
import olenastudy.app.R
import olenastudy.app.domain.focus.Pomodoro
import olenastudy.app.focus.BalloonArt
import olenastudy.app.focus.balloonRemoteViews
import olenastudy.app.focus.buildBalloonNotification
import androidx.core.content.ContextCompat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Renderiza o RemoteViews real no aparelho, sem mudar sessão, conta ou preferências. */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 28)
class NotificationWormDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun notification_uses_shared_white_olena_favicon_with_transparent_cutouts() {
        val context = compose.activity
        val notification = buildBalloonNotification(context, snapshot = null, nowMs = 0, art = null)
        assertEquals(R.drawable.ic_stat_olena, notification.smallIcon.resId)
        val icon = ContextCompat.getDrawable(context, R.drawable.ic_stat_olena)!!
        val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        icon.setBounds(0, 0, 96, 96)
        icon.draw(Canvas(bitmap))
        val pixels = IntArray(96 * 96)
        bitmap.getPixels(pixels, 0, 96, 0, 0, 96, 96)
        val visible = pixels.filter { Color.alpha(it) > 0 }
        assertTrue("Silhueta reconhecível, sem placa quadrada", visible.size in 2_000..6_500)
        assertTrue("Somente branco, a cor final pertence ao sistema", visible.all { Color.red(it) == 255 && Color.green(it) == 255 && Color.blue(it) == 255 })
        assertEquals("Canto transparente", 0, Color.alpha(bitmap.getPixel(0, 0)))
        assertEquals("Recorte do olho", 0, Color.alpha(bitmap.getPixel(22, 51)))
    }

    @Test fun native_worm_moves_and_reapply_respects_reduced_motion_without_action_backdrop() {
        val context = compose.activity
        val now = 1_000_000L
        val running = Pomodoro.initial().copy(running = true, deadlineMs = now + 60_000)
        val art = BalloonArt.bitmap(context, 0, 168)
        lateinit var content: android.view.View
        compose.activity.runOnUiThread {
        compose.activity.setContent {
            AndroidView(factory = {
                val parent = FrameLayout(it)
                content = balloonRemoteViews(it, running, now, art, toggle = null, reduceMotion = false).apply(it, parent)
                parent.addView(content)
                parent
            })
        }
        }
        compose.waitForIdle()
        fun frame(): Bitmap {
            lateinit var bitmap: Bitmap
            compose.runOnIdle {
                val image = content.findViewById<ImageView>(R.id.balloon_worm)
                assertTrue("Minhoca anexada e visível", image.isShown && image.width > 0)
                bitmap = Bitmap.createBitmap(image.width, image.height, Bitmap.Config.ARGB_8888)
                image.draw(Canvas(bitmap))
            }
            return bitmap
        }
        compose.runOnIdle {
            val drawable = content.findViewById<ImageView>(R.id.balloon_worm).drawable
            assertTrue("WebP animado decodificado pelo Android", drawable is AnimatedImageDrawable)
            assertTrue("autoStart inicia no host do RemoteViews", (drawable as AnimatedImageDrawable).isRunning)
        }
        val first = frame()
        SystemClock.sleep(350)
        val second = frame()
        assertFalse("Os pixels da minhoca precisam mudar entre quadros", first.sameAs(second))
        compose.runOnIdle {
            val button = content.findViewById<ImageButton>(R.id.balloon_toggle)
            button.isPressed = true
            assertTrue(button.background is ColorDrawable)
            assertEquals("Nenhuma placa amarela ao pressionar", Color.TRANSPARENT, (button.background as ColorDrawable).color)
            balloonRemoteViews(context, Pomodoro.initial(), now, art, toggle = null, reduceMotion = true).reapply(context, content)
            assertFalse(content.findViewById<ImageView>(R.id.balloon_worm).drawable is AnimatedImageDrawable)
            assertEquals(context.getString(R.string.focus_resume), button.contentDescription)
            button.isPressed = false
        }
        val still = frame()
        SystemClock.sleep(250)
        assertTrue("Reduzir movimento mantém os mesmos pixels", still.sameAs(frame()))
    }
}
