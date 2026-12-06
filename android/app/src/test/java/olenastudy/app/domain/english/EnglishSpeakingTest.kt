package olenastudy.app.domain.english

import olenastudy.app.domain.english.EnglishSpeaking.accepted
import olenastudy.app.domain.english.EnglishSpeaking.speakingWords
import olenastudy.app.domain.english.SpokenWordState.Correct
import olenastudy.app.domain.english.SpokenWordState.Retry
import olenastudy.app.domain.english.SpokenWordState.Waiting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Porte dos testes da web (`english-speaking-words.test.ts`, antes de 05/11/2026). */
class EnglishSpeakingTest {
    private fun states(expected: String, heard: String, final: Boolean = false) = speakingWords(expected, heard, final).map { it.state }

    @Test fun only_ordering_questions_from_the_second_band_become_speaking() {
        assertTrue(EnglishSpeaking.isSpeakingQuestion("order", 1, "What is your name?"))
        assertFalse(EnglishSpeaking.isSpeakingQuestion("order", 0, "What is your name?"))
        assertFalse(EnglishSpeaking.isSpeakingQuestion("gap", 3, "What is your name?"))
    }

    @Test fun long_sentences_stay_with_words_because_local_recognition_is_weak_on_them() {
        assertTrue(EnglishSpeaking.isSpeakingQuestion("order", 2, "I like to read books"))
        assertFalse(EnglishSpeaking.isSpeakingQuestion("order", 2, "I usually read a good book before I go to sleep"))
    }

    @Test fun recognized_prefix_is_revealed_without_marking_the_rest_wrong() {
        assertEquals(listOf(Correct, Correct, Waiting, Waiting), states("What is your name?", "What is"))
    }

    @Test fun a_changed_word_and_missing_words_ask_for_another_attempt() {
        assertEquals(listOf(Correct, Correct, Retry, Correct), states("What is your name?", "What is my name", true))
        assertEquals(listOf(Correct, Correct, Retry, Retry), states("What is your name?", "What is", true))
    }

    @Test fun contractions_punctuation_and_numbers_follow_the_grading_rule() {
        assertTrue(states("I'm twenty years old.", "I am 20 years old", true).all { it == Correct })
        assertEquals("21", EnglishSpeaking.spokenEnglish("twenty one"))
        assertEquals("i do not know", EnglishSpeaking.spokenEnglish("I don't know."))
    }

    @Test fun extra_words_are_not_a_perfect_sentence() {
        assertTrue(states("My name is Olena.", "My name is Olena and Oliver", true).any { it == Retry })
    }

    @Test fun a_one_letter_slip_in_one_content_word_is_accepted() {
        assertTrue(accepted("Can I pay by card?", "Can I pay by cards"))
        assertTrue(accepted("I work at the hospital.", "I work at the hospitel"))
        assertTrue(states("Can I pay by card?", "can i pay by cards", true).all { it == Correct })
    }

    @Test fun numbers_negations_and_short_grammar_words_are_never_relaxed() {
        assertFalse(accepted("I do not like coffee.", "I do like coffee"))
        assertFalse(accepted("I cannot hear you.", "I can hear you"))
        assertFalse(accepted("Our teacher has two cats.", "Our teacher has three cats"))
        assertFalse(accepted("These tomatoes are 2 pounds a kilo.", "These tomatoes are 3 pounds a kilo"))
        assertFalse(accepted("She is from Japan.", "She was from Japan"))
        assertFalse(accepted("Are you from Brazil?", "Is you from Brazil"))
        assertFalse(accepted("My dog is big.", "My dig is big"))
        assertFalse(accepted("I like the park.", "I like the dark"))
    }

    @Test fun near_misses_are_limited_per_sentence_and_a_different_sentence_never_passes() {
        assertTrue(accepted("The keys are under the green chair.", "The keys are under the green chairs"))
        assertFalse(accepted("I can pay by card now.", "I can pay by cards new"))
        assertFalse(accepted("I would like two tickets, please.", "I would like two tickets"))
        assertFalse(accepted("Please open the door.", "Please close the door"))
    }

    @Test fun annotations_and_the_invented_thank_you_at_the_edges_are_ignored() {
        assertTrue(accepted("What is your name?", "What is your name? Thank you."))
        assertTrue(accepted("What is your name?", "[BLANK_AUDIO] What is your name?"))
        assertTrue(accepted("What is your name?", "Uh, what is your name"))
        assertTrue(accepted("I see you.", "I see you"))
        assertTrue(accepted("Thank you for the help.", "Thank you for the help"))
        assertFalse(accepted("What is your name?", "What is your name and thank you very much"))
        assertFalse(accepted("What is your name?", "Thank you."))
        assertFalse(accepted("What is your name?", ""))
    }

    @Test fun the_unstressed_article_a_and_of_are_the_one_allowed_short_word_confusion() {
        assertTrue(accepted("These tomatoes are 2 pounds a kilo.", "These tomatoes are 2 pounds of kilo"))
        assertTrue(accepted("It is a book.", "It is of book"))
        assertFalse(accepted("It is a book.", "It is the book"))
        assertFalse(accepted("I have a car.", "I have of cars here"))
    }

    @Test fun sounds_alike_the_model_confuses_are_accepted() {
        assertTrue(accepted("Are you from Brazil?", "Air you from Brazil."))
        assertEquals(listOf(Correct, Correct, Correct, Correct), states("Are you from Brazil?", "Air you from Brazil.", true))
        assertTrue(accepted("I want to go.", "I want too go"))
        assertTrue(accepted("I want to go.", "I want two go"))
        assertTrue(accepted("Where is your bag?", "Wear is your bag"))
        assertTrue(accepted("It is for you.", "it is four you"))
    }

    @Test fun sounds_alike_never_rescue_a_wrong_missing_or_extra_word() {
        assertFalse(accepted("Are you from Brazil?", "Are you from Japan"))
        assertFalse(accepted("Are you from Brazil?", "you from Brazil"))
        assertFalse(accepted("Are you from Brazil?", "Are you from Brazil today"))
        assertFalse(accepted("I have two cats.", "I have three cats"))
        assertFalse(accepted("I do not know.", "I do know"))
    }

    @Test fun spelled_out_numbers_match_the_digits_the_model_writes() {
        assertTrue(accepted("I usually wake up at seven o'clock.", "I usually wake up at 7 o'clock."))
        assertTrue(accepted("I have lived in this city for ten years.", "I have lived in this city for 10 years."))
        assertTrue(accepted("Two pounds of apples, please.", "2 pounds of apples, please."))
    }
}
