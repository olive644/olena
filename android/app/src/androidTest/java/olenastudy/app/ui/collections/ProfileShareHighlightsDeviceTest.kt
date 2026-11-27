package olenastudy.app.ui.collections

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import olenastudy.app.data.achievements.AchievementCollection
import olenastudy.app.data.achievements.AchievementTotals
import olenastudy.app.data.arcana.ArcanaCatalog
import olenastudy.app.data.arcana.ArcanaCollection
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
    private fun details(includeCards: Boolean): ProfileShareDetails {
        val cards = ArcanaCatalog.load(context).also { check(it.size == 78) }
        val achievements = requireNotNull(AchievementTotals.load(context)).achievements
        return ProfileShareDetails.fromCollections(
            if (includeCards) ArcanaCollection(cards.take(3).associate { it.id to null }, cards.take(3).map { it.id }) else ArcanaCollection.Empty,
            cards, AchievementCollection(achievements.take(3).associate { it.id to null }, storedFavorites = achievements.take(3).map { it.id }),
            achievements, listOf(ProfileShareLabel.Creks, ProfileShareLabel.Dev),
        )
    }
    private fun render(details: ProfileShareDetails = ProfileShareDetails.Empty) = ShareCardPng.render(context, "Example fixture", "example.fixture", ProfileLook(), ProfileShare.link("example.fixture"), details = details)
    private fun differences(a: Bitmap, b: Bitmap, x: Int, y: Int, width: Int, height: Int): Int {
        var count = 0
        for (row in y until y + height) for (column in x until x + width) if (a.getPixel(column, row) != b.getPixel(column, row)) count++
        return count
    }

    @Test fun labels_and_achievement_plates_are_present_in_export() {
        val empty = render(); val featured = render(details(false))
        try {
            assertEquals(720, featured.width); assertEquals(960, featured.height)
            assertTrue(differences(empty, featured, 40, 598, 360, 40) > 40)
            assertTrue(differences(empty, featured, 40, 816, 284, 88) > 40)
            assertEquals(0, differences(empty, featured, 430, 660, 240, 240))
        } finally { empty.recycle(); featured.recycle() }
    }

    @Test fun real_card_highlights_extend_web_canvas_without_moving_or_distorting_QR() {
        val empty = render(); val featured = render(details(true))
        try {
            assertEquals(720, featured.width); assertEquals(1160, featured.height)
            assertEquals(0, differences(empty, featured, 430, 660, 240, 240))
            val cream = android.graphics.Color.parseColor("#FFF9EF")
            var painted = 0
            for (y in 930 until 1084) for (x in 40 until 130) if (featured.getPixel(x, y) != cream) painted++
            assertTrue(painted > 100)
        } finally { empty.recycle(); featured.recycle() }
    }

    @Test fun unowned_requested_card_never_changes_export() {
        val catalog = ArcanaCatalog.load(context)
        val rejected = ProfileShareDetails.fromCollections(ArcanaCollection(storedFavorites = listOf(catalog.first().id)), catalog)
        val empty = render(); val actual = render(rejected)
        try { assertTrue(empty.sameAs(actual)) } finally { empty.recycle(); actual.recycle() }
    }

    @Test(expected = IllegalStateException::class)
    fun owned_highlight_with_missing_catalog_blocks_export_instead_of_omitting_it() {
        val unavailable = ProfileShareDetails.fromCollections(ArcanaCollection(mapOf("major-00" to null), listOf("major-00")))
        render(unavailable)
    }
}
