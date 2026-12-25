package olenastudy.app.ui.onboarding

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import olenastudy.app.ui.OlenaTheme
import org.junit.Rule
import org.junit.Test

/** A cena do xadrez é uma partida possível: o lance existe e termina em xeque-mate. */
class EntryMateTest {
    @Test fun the_shown_move_is_legal_and_mates() {
        val position = entryPosition()
        org.junit.Assert.assertTrue(EntryMate in position.legalMoves())
        val after = position.make(EntryMate)
        org.junit.Assert.assertTrue(after.inCheck() && after.legalMoves().isEmpty())
    }
}

/** Prova visual da entrada: a tela inteira, as páginas do carrossel e uma tela baixa. */
class EntryScreenshotTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false))

    /** A abertura já terminou: é ela que solta o nome no topo. */
    @org.junit.Before fun opened() { olenastudy.app.ui.OpeningState.covering = false }

    @Test fun entry() = paparazzi.snapshot { OlenaTheme(darkTheme = false) { EntryScreen({}, {}) } }

    /** Com o app no tema escuro a entrada continua clara. */
    @Test fun entry_dark() = paparazzi.snapshot { OlenaTheme(darkTheme = true) { EntryScreen({}, {}) } }

    @Test fun slides() = EntrySlide.entries.forEach { slide ->
        paparazzi.snapshot(slide.name) {
            OlenaTheme(darkTheme = false) {
                Box(Modifier.fillMaxSize()) {
                    EntryFacets(Modifier.fillMaxSize())
                    Column {
                        EntryPage(slide, Modifier.fillMaxWidth().height(500.dp))
                        EntryPage(slide, Modifier.fillMaxWidth().height(300.dp))
                    }
                }
            }
        }
    }

    private val look = olenastudy.app.domain.profile.AvatarComposition(clothes = 5, skin = 2, hair = 20)
    private val icons = pickedOptions(listOf("", "Matemática", "Inglês", "Revisar para provas", "Praticando", "", "", "", "15 minutos"))

    /** Com o app no tema escuro, as telas de conta e as perguntas continuam claras. */
    @Test fun account() {
        fun shot(name: String, content: @androidx.compose.runtime.Composable () -> Unit) = paparazzi.snapshot(name) {
            OlenaTheme(darkTheme = true) { OlenaTheme(darkTheme = false) {
                androidx.compose.runtime.CompositionLocalProvider(olenastudy.app.ui.components.LocalOwnAvatar provides look) { Box(Modifier.fillMaxSize()) { content() } }
            } }
        }
        shot("welcome_back") { WelcomeBackScreen(AuthColors, olenastudy.app.data.onboarding.RememberedAccount("Caio", "caio@exemplo.com", true), {}, {}, {}) }
        shot("sign_in") { SignInScreen(AuthColors, "", null, {}, {}) }
        shot("create") { CreateAccountScreen(AuthColors, "Caio", look, icons, {}, {}) }
        shot("create_email") { CreateEmailScreen(AuthColors, "Caio", {}, {}) }
        shot("name") { OnboardingPage(progress = 0.10f, onBack = {}) { WelcomeScreen("name", "Caio", {}, look, {}, false, false, {}) } }
        shot("gender") { OnboardingPage(progress = 0.15f, onBack = {}) { GenderScreen("NonBinary", {}, {}) } }
        shot("avatar") { OnboardingPage(progress = 0.20f, onBack = {}) { WelcomeScreen("avatar", "Caio", {}, look, {}, false, false, {}) } }
        shot("phase") { OnboardingPage(progress = 0.25f, onBack = {}) { PhaseScreen("Ensino superior", {}, {}) } }
        for ((i, level) in LevelOptions.withIndex()) shot("year_$i") { OnboardingPage(progress = .3f, onBack = {}) { PickScreen("Em que ano você está?", 3, yearOptions(level.id), "", {}, {}) } }
    }

    /** O onboarding inteiro escolhe o papel claro sozinho, sem depender do tema do app. */
    @Test fun flow_dark() = paparazzi.snapshot { OlenaTheme(darkTheme = true) { OnboardingFlow(true, { true }, {}, { _, _, _ -> emptyList() }, {}) } }
}
