package olenastudy.app.ui.collections

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import olenastudy.app.domain.profile.ProfileLook
import olenastudy.app.domain.profile.ProfileShare
import olenastudy.app.ui.screens.ProfileShareDetails
import olenastudy.app.ui.screens.ProfileShareLabel
import olenastudy.app.ui.screens.ShareCardPng
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** PNGs with explicit in-memory fixtures. No real account, network, file save or sharing action. */
@RunWith(AndroidJUnit4::class)
class ProfileShareHighlightsDeviceTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private fun render(details: ProfileShareDetails = ProfileShareDetails.Empty) = ShareCardPng.render(context, "Example fixture", "example.fixture", ProfileLook(), ProfileShare.APP_URL, details = details)
    private fun differences(a: Bitmap, b: Bitmap, x: Int, y: Int, width: Int, height: Int): Int {
        var count = 0
        for (row in y until y + height) for (column in x until x + width) if (a.getPixel(column, row) != b.getPixel(column, row)) count++
        return count
    }

    @Test fun labels_are_present_in_export_without_touching_the_QR() {
        val empty = render(); val featured = render(ProfileShareDetails(listOf(ProfileShareLabel.Creks, ProfileShareLabel.Dev)))
        try {
            assertEquals(720, featured.width); assertEquals(960, featured.height)
            assertTrue(differences(empty, featured, 40, ShareCardPng.LABELS_TOP.toInt(), 360, 34) > 40)
            assertEquals(0, differences(empty, featured, ShareCardPng.QR_X.toInt(), ShareCardPng.QR_Y.toInt(), ShareCardPng.QR_SIZE.toInt(), ShareCardPng.QR_SIZE.toInt()))
        } finally { empty.recycle(); featured.recycle() }
    }

    @Test fun avatar_drawn_in_the_header_panel_is_the_one_passed() {
        val other = ShareCardPng.render(context, "Example fixture", "example.fixture", ProfileLook(), ProfileShare.APP_URL,
            avatar = olenastudy.app.domain.profile.AvatarComposition(skin = 5, hair = 9, clothes = 3, brows = 3))
        val built = ShareCardPng.render(context, "Example fixture", "example.fixture", ProfileLook(), ProfileShare.APP_URL,
            avatar = olenastudy.app.domain.profile.AvatarComposition.Default)
        try {
            val panel = ShareCardPng.Panel
            assertTrue(differences(other, built, panel.left.toInt(), panel.top.toInt(), panel.width().toInt(), panel.height().toInt()) > 2000)
            assertEquals(0, differences(other, built, ShareCardPng.QR_X.toInt(), ShareCardPng.QR_Y.toInt(), ShareCardPng.QR_SIZE.toInt(), ShareCardPng.QR_SIZE.toInt()))
        } finally { other.recycle(); built.recycle() }
    }
}
