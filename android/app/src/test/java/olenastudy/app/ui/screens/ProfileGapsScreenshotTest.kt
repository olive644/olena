package olenastudy.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import olenastudy.app.domain.profile.ProfileInfo
import olenastudy.app.domain.profile.ProfileLook
import olenastudy.app.domain.profile.gaps
import olenastudy.app.ui.OlenaTheme
import olenastudy.app.ui.onboarding.HandleState
import olenastudy.app.ui.onboarding.HandleStep
import olenastudy.app.ui.onboarding.OnboardingPage
import org.junit.Rule
import org.junit.Test

/** Os balões do que falta no perfil, a bio de volta e a tela do @. */
class ProfileGapsScreenshotTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false))

    private fun shot(name: String, dark: Boolean, content: @Composable () -> Unit) = paparazzi.snapshot(name) {
        OlenaTheme(darkTheme = dark, reduceMotion = true) { Box(Modifier.fillMaxSize().background(OlenaTheme.colors.page)) { content() } }
    }

    @Composable private fun Cover(info: ProfileInfo) =
        CoverCard(ProfileLook(avatarId = "jairo", coverId = "mathematics"), info, emptyList(), {}, {}, {}, {}, {}, {}, xp = XpDisplay.Unavailable, labels = emptyList(), gaps = info.gaps())

    @Test fun profile() {
        shot("tudo", false) { Cover(ProfileInfo("Caio")) }
        shot("tudo-escuro", true) { Cover(ProfileInfo("Caio")) }
        shot("falta-bio", false) { Cover(ProfileInfo("Caio", "caio.estuda", "", "Ele/dele")) }
        shot("falta-dois", true) { Cover(ProfileInfo("Caio", "caio.estuda")) }
        shot("completo", true) { Cover(ProfileInfo("Caio", "caio.estuda", "Terceiro ano, rumo à federal. Xadrez nas horas vagas.", "Ele/dele")) }
        shot("letra-grande", false) { CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) { Cover(ProfileInfo("Caio")) } }
    }

    @Test fun edit() = listOf(false, true).forEach { dark ->
        shot("editar-$dark", dark) { ProfileEditDialog(ProfileInfo("Caio", "caio.estuda", "Terceiro ano, rumo à federal."), {}, {}, authenticated = true, focus = olenastudy.app.domain.profile.ProfileGap.Pronouns) }
    }

    @Test fun handle() = listOf(HandleState.Thinking to "", HandleState.Mine to "caio.estuda", HandleState.Taken to "caio", HandleState.Failed to "").forEach { (state, handle) ->
        shot(state.name, false) { OnboardingPage { HandleStep(handle, state, false, {}, {}, {}, Modifier.weight(1f)) } }
    }
}
