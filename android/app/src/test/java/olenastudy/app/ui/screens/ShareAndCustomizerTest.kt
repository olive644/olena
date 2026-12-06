package olenastudy.app.ui.screens

import olenastudy.app.domain.profile.AvatarCatalog
import olenastudy.app.domain.profile.AvatarComposition
import olenastudy.app.sound.Cue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShareAndCustomizerTest {
    @Test fun share_targets_keep_duolingo_order_and_skip_missing_apps() {
        val installed = listOf("com.whatsapp", "com.example.other", "com.instagram.android", "com.facebook.katana")
        assertEquals(listOf("com.instagram.android", "com.whatsapp", "com.facebook.katana"), ShareTargets.order(installed))
        assertEquals(emptyList<String>(), ShareTargets.order(listOf("com.example.other")))
    }

    @Test fun picking_the_same_part_plays_nothing() {
        assertNull(customizerChange(AvatarComposition.Default, AvatarComposition.Default))
    }

    @Test fun each_kind_of_change_has_its_own_sound() {
        val base = AvatarComposition.Default
        assertEquals(Cue.AvatarPick, customizerChange(base, base.copy(skin = (base.skin + 1) % AvatarCatalog.skins.size))?.cue)
        assertEquals(Cue.AvatarSparkle, customizerChange(base, base.copy(accessory = if (base.accessory == 0) 1 else 0))?.cue)
        val other = AvatarCatalog.expressions.first { it.applyTo(base) != base }.applyTo(base)
        assertEquals(Cue.AvatarExpression, customizerChange(base, other)?.cue)
    }
}
