package olenastudy.app.domain.profile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileShareTest {
    @Test
    fun oQueSaiDoAppLevaParaOAppENuncaParaOSite() {
        val text = ProfileShare.shareText("Vamos estudar juntos?", "oliver644")
        assertEquals("Vamos estudar juntos? Me procura no app: @oliver644 https://play.google.com/store/apps/details?id=olenastudy.app", text)
        assertFalse(text.contains("olenastudy.com.br"))
        assertEquals("Vamos estudar juntos? https://play.google.com/store/apps/details?id=olenastudy.app", ProfileShare.shareText("Vamos estudar juntos?", ""))
    }

    @Test
    fun validacaoDoArroba() {
        assertTrue(ProfileShare.isValidHandle("a"))
        assertTrue(ProfileShare.isValidHandle("a".repeat(30)))
        assertFalse(ProfileShare.isValidHandle("A"))
        assertFalse(ProfileShare.isValidHandle("a-b"))
        assertFalse(ProfileShare.isValidHandle("a b"))
    }

    @Test
    fun seuPerfilNaoEhNome() {
        listOf("", "  ", "Seu perfil", " seu perfil ").forEach {
            assertTrue(ProfileRules.needsName(it))
            assertEquals("Escreva seu nome.", ProfileRules.validate(ProfileInfo(name = it)))
        }
        assertFalse(ProfileRules.needsName("Ana"))
    }
}
