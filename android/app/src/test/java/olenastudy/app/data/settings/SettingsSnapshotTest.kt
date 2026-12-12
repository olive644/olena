package olenastudy.app.data.settings

import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import olenastudy.app.domain.profile.AvatarComposition
import olenastudy.app.domain.profile.ProfileInfo
import olenastudy.app.domain.profile.ProfileLook
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsSnapshotTest {
    @Test fun aSuccessfullyReadEmptyFileUsesTheExistingDefaults() {
        assertEquals(SettingsSnapshot(ThemeMode.System, ProfileLook(), ProfileInfo()), readSettings(emptyPreferences()))
    }

    @Test fun profileAndThemeAreReadFromOneVersionOfTheFile() {
        val saved = preferencesOf(
            stringPreferencesKey("theme_mode") to "Dark",
            stringPreferencesKey("avatar_id") to "helena",
            stringPreferencesKey("profile_name") to "Aluno de teste",
            stringPreferencesKey("profile_username") to "aluno",
            stringPreferencesKey("profile_bio") to "Estudando",
            stringPreferencesKey("profile_pronouns") to "ele/dele",
            stringPreferencesKey("profile_links") to "https://example.com\n\nhttps://example.org",
        )
        val result = readSettings(saved)
        assertEquals(ThemeMode.Dark, result.themeMode)
        assertEquals(ProfileInfo("Aluno de teste", "aluno", "Estudando", "ele/dele", listOf("https://example.com", "https://example.org")), result.info)
        assertEquals("helena", result.look.avatarId)
    }

    @Test fun avatarMontadoNuncaEscolhidoLeNulo() {
        assertEquals(null, readSettings(emptyPreferences()).avatar)
    }

    @Test fun avatarMontadoGuardadoVoltaIgual() {
        val avatar = AvatarComposition(clothes = 2, skin = 9, hair = 16, eyes = 3, brows = 1, nose = 4, mouth = 1, accessory = 0)
        val saved = preferencesOf(stringPreferencesKey("avatar_composition") to avatar.encode())
        assertEquals(avatar, readSettings(saved).avatar)
    }

    @Test fun avatarMontadoInvalidoNaoDerrubaALeituraEVoltaNulo() {
        for (raw in listOf("", "helena", "av1.r26.p0.c0.o0.s0.n0.b0.a1", "av1.r0.p0.c0.o0.s0.n0.b0")) {
            val result = readSettings(preferencesOf(stringPreferencesKey("avatar_composition") to raw))
            assertEquals(raw, null, result.avatar)
            assertEquals(ProfileLook(), result.look)
        }
    }

    @Test fun avatarMontadoNaoMudaOPerfilDaConta() {
        // O avatar por pecas e so deste aparelho: o look (que vai para a conta) continua com o id antigo.
        val saved = preferencesOf(
            stringPreferencesKey("avatar_id") to "oliver",
            stringPreferencesKey("avatar_composition") to AvatarComposition.Default.encode(),
        )
        val result = readSettings(saved)
        assertEquals("oliver", result.look.avatarId)
        assertEquals(AvatarComposition.Default, result.avatar)
    }
}
