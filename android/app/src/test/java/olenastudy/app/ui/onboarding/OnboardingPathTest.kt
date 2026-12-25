package olenastudy.app.ui.onboarding

import java.time.LocalDate
import java.time.LocalDateTime
import olenastudy.app.data.notifications.StudyReminder
import olenastudy.app.domain.onboarding.OnboardingConfigurations
import olenastudy.app.domain.profile.DailyStreak
import olenastudy.app.ui.screens.streakGoalLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class OnboardingPathTest {
    private val phases = listOf("", "Ensino médio", "Ensino fundamental", "Ensino superior", "Estudo por conta própria")

    @Test fun the_new_screens_come_in_the_order_the_owner_asked() {
        val path = OnbPath.of("Ensino médio")
        val from = path.indexOf(OnbStep.Wish)
        assertEquals(listOf(OnbStep.Wish, OnbStep.Learn, OnbStep.Commit, OnbStep.Torch, OnbStep.Notify, OnbStep.School, OnbStep.FindSchool, OnbStep.Subject), path.subList(from, from + 8))
    }

    @Test fun only_school_students_see_level_and_year_and_self_study_skips_the_school() {
        assertFalse(OnbStep.Level in OnbPath.of("Ensino superior")); assertTrue(OnbStep.School in OnbPath.of("Ensino superior"))
        OnbPath.of("Estudo por conta própria").let { assertFalse(OnbStep.Year in it || OnbStep.School in it || OnbStep.FindSchool in it) }
        assertTrue(OnbStep.Year in OnbPath.of("Ensino fundamental"))
    }

    @Test fun going_back_never_lands_on_a_scene_and_the_bar_never_shrinks() {
        for (phase in phases) {
            val path = OnbPath.of(phase)
            for (step in path) OnbPath.back(step, phase)?.let { assertFalse("$step", it.scene); assertTrue(path.indexOf(it) < path.indexOf(step)) }
            val bar = path.map { OnbPath.progress(it, phase) }
            assertEquals(bar.sorted(), bar)
            assertTrue(bar.first() > 0f && bar.last() < OnbPath.ACCOUNT)
        }
        assertEquals(null, OnbPath.back(OnbStep.Intro, ""))
        assertEquals(null, OnbPath.next(OnbStep.Prepare, ""))
    }

    @Test fun every_question_offers_only_valid_answers_with_art_and_a_color_of_its_own() {
        for (step in OnbStep.entries.filter { it.answer > 0 }) {
            val options = StepOptions[step.answer]
            assertTrue("$step", options.size >= 2 && options.all { it.id in OnboardingConfigurations.OPTIONS[step.answer] })
            assertEquals("$step", options.size, options.map { it.tone }.toSet().size)
        }
        for (options in listOf(WishOptions, GoalOptions)) assertEquals(options.size, options.map { it.tone }.toSet().size)
        assertTrue((StepOptions.flatten() + WishOptions + GoalOptions).all { it.art != null || it.fire != null })
    }

    @Test fun the_isle_of_the_chosen_subject_comes_last_and_never_repeats() {
        assertEquals("química", islesFor("Química", "Inglês").last().name)
        assertEquals("japonês", islesFor("Idiomas", "Japonês").last().name)
        assertEquals("matemática", islesFor("Ainda estou descobrindo", "").last().name)
        assertEquals(6, islesFor("Química", "").map { it.name }.toSet().size)
    }

    @Test fun scared_olena_never_jumps_nor_raises_her_arms() {
        var before = olenaScared(0f)
        for (i in 1 until 120 * 8) {
            val p = olenaScared(i / 120f)
            assertTrue(p.armLeft in -ARM_IN..ARM_OUT && p.armRight in -ARM_OUT..ARM_IN)
            assertTrue("tranco em $i", abs(p.sway - before.sway) < .6f && abs(p.headX - before.headX) < 3f && abs(p.headTurn - before.headTurn) < 1.5f && abs(p.gazeX - before.gazeX) < 3f)
            before = p
        }
    }

    @Test fun every_question_has_its_own_moves_and_every_answer_gets_a_reply() {
        val steps = listOf(OnbStep.Name, OnbStep.Gender, OnbStep.Phase, OnbStep.Level, OnbStep.Year, OnbStep.Wish, OnbStep.Learn, OnbStep.Commit, OnbStep.FindSchool, OnbStep.Subject, OnbStep.Language, OnbStep.Start, OnbStep.Organize, OnbStep.Rhythm, OnbStep.Code, OnbStep.Time)
        assertEquals(steps.size, steps.map(::movesOf).toSet().size)
        for (option in StepOptions.flatten() + WishOptions + GoalOptions + LevelOptions) assertTrue(option.id, option.id in Reactions)
        assertTrue(Gender.entries.all { it.name in Reactions })
    }

    @Test fun icons_rest_between_turns_and_only_one_moves_at_a_time() {
        for (motion in PaperMotion.entries) for (u in listOf(0f, 1f)) assertEquals(Triple(0f, 0f, 1f), motionPose(motion, u))
        for (i in 0 until 60 * 30) assertTrue((0 until 9).count { tileTurn(i / 60f, it, 9) in .001f..(.999f) } <= 1)
    }

    @Test fun the_hidden_olena_peeks_first_then_climbs_and_never_jumps() {
        assertEquals(0f, peekRise(0f), 0f)
        assertTrue(peekRise(1.6f) in .5f..(.7f)); assertEquals(1f, peekRise(5f), .001f)
        for (i in 1 until 60 * 40) assertTrue("quadro $i", abs(peekRise(i / 60f) - peekRise((i - 1) / 60f)) < .09f)
    }

    @Test fun a_touch_on_her_starts_and_ends_at_rest_with_hands_below_the_shoulder() {
        for (kind in 0..2) for (i in 0..100) olenaPoke(kind, i / 100f).let {
            if (i == 0 || i == 100) assertEquals(0f, listOf(it.hop, it.sway, it.headTurn, it.armLeft, it.tail, it.joy).maxOf { v -> abs(v) }, .001f)
            assertTrue(it.armLeft <= ARM_OUT && it.armRight >= -ARM_OUT)
        }
    }

    @Test fun the_reminder_comes_once_a_day_in_the_evening_and_only_without_study() {
        val today = LocalDate.of(2026, 12, 24)
        fun at(hour: Int) = LocalDateTime.of(2026, 12, 24, hour, 10)
        assertTrue(StudyReminder.due(at(18), DailyStreak(), null))
        assertTrue(StudyReminder.due(at(21), DailyStreak(), today.minusDays(1)))
        assertFalse(StudyReminder.due(at(17), DailyStreak(), null)); assertFalse(StudyReminder.due(at(22), DailyStreak(), null))
        assertFalse(StudyReminder.due(at(19), DailyStreak(), today))
        assertFalse(StudyReminder.due(at(19), DailyStreak(days = setOf(today)), null))
        assertTrue(StudyReminder.text(6).second.contains("7 dias"))
        assertFalse(StudyReminder.text(0).second.contains("0"))
    }

    @Test fun the_goal_says_how_much_is_missing() {
        assertEquals("Sua meta: 7 dias. Faltam 5.", streakGoalLine(2, 7))
        assertEquals("Sua meta: 7 dias. Falta 1.", streakGoalLine(6, 7))
        assertEquals("Sua meta de 7 dias está cumprida!", streakGoalLine(9, 7))
    }
}
