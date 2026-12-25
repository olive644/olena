package olenastudy.app.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class OlenaPoseTest {
    @Test fun blinks_close_fully_and_never_stay_shut() {
        val lids = (0 until 60 * 60).map { olenaBlink(it / 60f) }
        assertTrue(lids.any { it > .98f })
        assertTrue(lids.count { it > .5f } < lids.size / 12)
        assertEquals(0f, olenaBlink(0f), 0f)
    }

    @Test fun nothing_jumps_between_two_frames() {
        fun parts(p: OlenaPose) = listOf(p.hop, p.sway, p.headX, p.headY, p.headTurn, p.armLeft, p.armRight, p.tail, p.gazeX, p.gazeY)
        for (hello in listOf(0f, 1f)) for (i in 0 until 60 * 40) {
            val a = olenaPose(i / 60f, talk = 1f, hello = hello, cheer = (i % 69) / 69f)
            val b = olenaPose((i + 1) / 60f, talk = 1f, hello = hello, cheer = ((i % 69) + 1) / 69f)
            parts(a).zip(parts(b)).forEachIndexed { part, (x, y) -> assertTrue("peça $part no quadro $i: $x para $y", abs(x - y) < 16f) }
        }
    }

    @Test fun hands_never_rise_above_the_shoulder() {
        for (i in 0 until 60 * 70) for (cheer in listOf(1f, (i % 69) / 69f)) {
            val p = olenaPose(i / 60f, hello = (i % 2).toFloat(), cheer = cheer)
            assertTrue(p.armLeft in -ARM_IN..ARM_OUT && p.armRight in -ARM_OUT..ARM_IN)
        }
        assertTrue(ARM_OUT < 45f)
    }

    @Test fun every_move_starts_and_ends_at_rest() {
        for (move in OlenaMove.entries) for (u in listOf(0f, 1f)) assertEquals("$move em $u", 0f, olenaMove(move, u).run { listOf(hop, sway, headX, headTurn, armLeft, armRight, tail, gazeX, joy).maxOf { abs(it) } }, .01f)
    }

    @Test fun the_greeting_comes_forward_without_jumps_or_raised_arms() {
        var before = olenaGreeting(0f); var near = 0f
        for (i in 1 until 120 * 12) {
            val t = i / 120f; val p = olenaGreeting(t)
            assertTrue("volta em $t", greetNear(t) >= near); near = greetNear(t)
            assertTrue("braço em $t", p.armLeft in -ARM_IN..ARM_OUT && p.armRight in -ARM_OUT..ARM_IN)
            assertTrue("tranco em $t", abs(p.hop - before.hop) < 9f && abs(p.sway - before.sway) < 1f && abs(p.headTurn - before.headTurn) < 1.5f && abs(p.headY - before.headY) < 4f)
            before = p
        }
        assertEquals(1f, near, 0f)
    }

    @Test fun who_prefers_not_to_say_leaves_nothing_saved() {
        assertEquals("", genderDetail(""))
        assertEquals("", genderDetail(Gender.Private.name))
        assertEquals(listOf("feminino", "masculino", "nao-binario"), listOf(Gender.Female, Gender.Male, Gender.NonBinary).map { genderDetail(it.name) })
    }

    @Test fun the_scene_lasts_until_she_has_arrived_and_danced() = assertTrue(GREET_SCENE_MS > (GREET_LAND + 3f) * 1000)

    @Test fun each_level_shows_only_its_years_and_every_answer_has_its_own_color() {
        assertEquals(listOf("6º ano", "7º ano", "8º ano", "9º ano"), yearOptions("Ensino fundamental").map { it.id })
        assertEquals(listOf("1º ano do médio", "2º ano do médio", "3º ano do médio"), yearOptions("Ensino médio").map { it.id })
        assertEquals(7, yearOptions("Bacharelado Internacional").size)
        for (options in LevelOptions.map { yearOptions(it.id) } + listOf(LevelOptions)) assertEquals(options.size, options.map { it.tone }.toSet().size)
    }

    @Test fun names_break_into_paper_lines() {
        assertEquals(listOf("Caio!"), greetingLines(" Caio "))
        assertEquals(listOf("Ana Clara", "de Souza!"), greetingLines("Ana Clara de Souza"))
    }

    @Test fun the_feet_only_leave_the_floor_when_cheering() {
        for (i in 0 until 60 * 31) assertTrue(olenaPose(i / 60f).hop >= -11.01f)
        assertTrue((0..100).minOf { olenaPose(1f, cheer = it / 100f).hop } < -30f)
        assertEquals(0f, olenaPose(1f, cheer = 1f).hop, 0f)
    }
}

class OlenaStandingScreenshotTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false))

    @Test fun poses() = paparazzi.snapshot {
        val poses = listOf(
            OlenaPose(), olenaMove(OlenaMove.Rock, .3f), olenaPose(1f, cheer = .35f),
            OlenaPose(lid = .5f), OlenaPose(lid = 1f), OlenaPose(joy = 1f),
            olenaMove(OlenaMove.Curious, .3f), olenaMove(OlenaMove.Lean, .5f), olenaMove(OlenaMove.TailPlay, .5f),
        )
        Column(Modifier.fillMaxSize().background(Color(0xFFFFF9EF))) {
            poses.chunked(3).forEach { row -> Row { row.forEach { pose -> OlenaFigure(Modifier.size(130.dp)) { pose } } } }
        }
    }

    @Test fun large() = paparazzi.snapshot {
        Column(Modifier.fillMaxSize().background(Color(0xFFFFF9EF))) {
            OlenaFigure(Modifier.size(380.dp)) { OlenaPose() }
            OlenaFigure(Modifier.size(380.dp)) { olenaMove(OlenaMove.Lean, .5f) }
        }
    }

    @Test fun speech() = paparazzi.snapshot {
        Column(Modifier.fillMaxSize().background(Color(0xFFFDF1DC)).padding(start = 20.dp, end = 20.dp, top = 30.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val long = "Vou te fazer algumas perguntas rápidas para personalizar seu espaço pessoal."
            OlenaSpeech(long, long.length, 4, key = 1)
            OlenaSpeech(long, 30, 4, key = 2)
            OlenaSpeech("Olá! Eu sou a Olena.", 20, 4, key = 3)
            val name = "Prazer em te conhecer, Maximiliana Albuquerque de Vasconcelos!"
            OlenaSpeech(name, name.length, 4, key = 4)
        }
    }

    @Test fun greeting() {
        for ((id, name) in listOf("curto" to "Caio", "longo" to "Maximiliana de Vasconcelos", "fora" to "Zoë 😺"))
            paparazzi.snapshot("greeting_$id") { OnboardingPage(progress = .1f, onBack = {}) { GreetScreen(name) {} } }
    }
}
