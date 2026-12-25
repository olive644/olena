package olenastudy.app.sound

import kotlin.math.abs
import olenastudy.app.ui.onboarding.GoalOptions
import olenastudy.app.ui.onboarding.LevelOptions
import olenastudy.app.ui.onboarding.StepOptions
import olenastudy.app.ui.onboarding.WishOptions
import olenastudy.app.ui.components.PaperGlyphs
import olenastudy.app.ui.onboarding.bitsOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingSoundsTest {
    private val ids = (GoalOptions + LevelOptions + WishOptions + StepOptions.flatten()).map { it.id }.distinct()

    @Test fun every_answer_has_a_voice_of_its_own() {
        assertEquals(emptyList<String>(), ids.filterNot { it in OnboardingSounds.voices })
        val locks = setOf("Não é meu foco agora", "Agora não")
        val heard = ids.filterNot { it in locks }.map { OnboardingSounds.answer(it, 3).take(13_000) }
        assertEquals(heard.size, heard.distinct().size)
    }

    @Test fun nothing_clips_or_goes_silent() {
        val all = ids.associateWith { OnboardingSounds.answer(it, 14) } + (0..2).associate { "fala $it" to OnboardingSounds.line(it) } + (0..9).associate { "letra $it" to OnboardingSounds.letter(it) } +
            (0..4).associate { "avatar $it" to OnboardingSounds.avatar(it, 9) } + (0..2).associate { "toque $it" to OnboardingSounds.poke(it) } + mapOf(
                "oi" to OnboardingSounds.hello(), "prazer" to OnboardingSounds.greet(.46, 1.38, 14), "tocha" to OnboardingSounds.torch(), "aviso" to OnboardingSounds.notify(.8), "escola" to OnboardingSounds.school(),
                "achou" to OnboardingSounds.found(8), "montando" to OnboardingSounds.prepare(5.6, .82, 6, 4), "conta" to OnboardingSounds.account(), "avancar" to OnboardingSounds.button(), "voltar" to OnboardingSounds.back(),
            )
        all.forEach { (name, pcm) ->
            val peak = pcm.maxOf { abs(it.toInt()) }
            assertTrue("$name: $peak", peak in 3_000..32_000)
            assertTrue("$name termina num estalo", pcm.takeLast(20).all { abs(it.toInt()) < 400 })
        }
    }

    @Test fun the_pieces_that_jump_from_an_answer_exist_in_the_paper_alphabet() {
        assertEquals(emptyList<String>(), ids.filterNot { id -> java.text.Normalizer.normalize(bitsOf(id), java.text.Normalizer.Form.NFD).all { it in PaperGlyphs.letters || it in PaperGlyphs.digits || it in "+-=#!\u0301\u0303\u0327" } })
        assertEquals("+-=7", bitsOf("Matemática"))
    }
}
