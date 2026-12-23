package olenastudy.app.data.notifications

import android.app.Notification
import android.app.NotificationManager
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import olenastudy.app.data.account.SocialProfileData
import olenastudy.app.domain.notifications.SocialActivity
import olenastudy.app.domain.notifications.SocialNotice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Exercita a entrega local com fixtures, sem curtir ou publicar na conta de ninguém. */
@RunWith(AndroidJUnit4::class)
class NoticeDeliveryDeviceTest {
    @Test fun seguidores_curtidas_e_atividades_chegam_na_barra_do_android() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val manager = context.getSystemService(NotificationManager::class.java)
        val ids = setOf(7001, 7002, 7003)
        assertTrue("As notificações do app precisam estar permitidas para este teste.", NoticeNotifier.allowed(context))
        assumeTrue("Preserva avisos reais já existentes.", manager.activeNotifications.none { it.id in ids })
        val person = SocialProfileData("pessoa_teste", "Pessoa de teste", "helena", 0, 0, false, false, true)
        val now = System.currentTimeMillis()
        val activity = SocialActivity("fixture-notification", "focus", 30, now)
        try {
            NoticeDelivery.post(context, listOf(
                SocialNotice(person, now, false),
                SocialNotice(person, now, false, "like", activity),
                SocialNotice(person, now, false, "activity", activity),
            ))
            val until = SystemClock.elapsedRealtime() + 5_000L
            while (manager.activeNotifications.count { it.id in ids } < 3 && SystemClock.elapsedRealtime() < until)
                Thread.sleep(50)
            val posted = manager.activeNotifications.filter { it.id in ids }.associateBy { it.id }
            assertEquals(ids, posted.keys)
            assertEquals("Novo seguidor", posted.getValue(7001).notification.extras.getString(Notification.EXTRA_TITLE))
            assertEquals("Nova curtida", posted.getValue(7002).notification.extras.getString(Notification.EXTRA_TITLE))
            assertEquals("Seus amigos avançaram", posted.getValue(7003).notification.extras.getString(Notification.EXTRA_TITLE))
            posted.values.forEach {
                assertNotNull(it.notification.contentIntent)
                assertEquals(Notification.VISIBILITY_PRIVATE, it.notification.visibility)
                assertEquals("olena.social", it.notification.channelId)
            }
        } finally {
            ids.forEach(manager::cancel)
        }
    }
}
