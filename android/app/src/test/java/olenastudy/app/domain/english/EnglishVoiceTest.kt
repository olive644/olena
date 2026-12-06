package olenastudy.app.domain.english

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EnglishVoiceTest {
    private fun voice(name: String, lang: String, local: Boolean = true, default: Boolean = false) = EnglishVoice.Candidate(name, lang, default, local)

    @Test fun never_picks_a_voice_that_needs_the_network() {
        assertNull(EnglishVoice.choose(listOf(voice("Google US English", "en-US", local = false))))
    }

    @Test fun ignores_other_languages() {
        assertNull(EnglishVoice.choose(listOf(voice("Luciana", "pt-BR"))))
    }

    @Test fun prefers_a_female_us_voice_over_a_better_scored_male_one() {
        val chosen = EnglishVoice.choose(listOf(voice("Brian", "en-GB"), voice("Samantha", "en-US")))
        assertEquals("Samantha", chosen?.name)
    }

    @Test fun falls_back_to_the_best_scored_voice() {
        val chosen = EnglishVoice.choose(listOf(voice("x-low", "en-AU"), voice("x-high", "en-US", default = true)))
        assertEquals("x-high", chosen?.name)
    }

    @Test fun scores_match_the_web_formula() {
        assertEquals(30 + 8 + 3 + (50 - 8), EnglishVoice.score(voice("Samantha voice", "en_US", default = true)))
    }
}
