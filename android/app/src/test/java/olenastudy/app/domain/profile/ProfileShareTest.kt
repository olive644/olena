package olenastudy.app.domain.profile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileShareTest {
    @Test
    fun linkComOArrobaValido() {
        assertEquals("https://www.olenastudy.com.br/perfil?usuario=oliver644", ProfileShare.link("oliver644"))
        assertEquals("https://www.olenastudy.com.br/perfil?usuario=a.b_c", ProfileShare.link("a.b_c"))
    }

    @Test
    fun semArrobaOuComArrobaInvalidoApontaSoParaOSite() {
        assertEquals("https://www.olenastudy.com.br", ProfileShare.link(""))
        assertEquals("https://www.olenastudy.com.br", ProfileShare.link("Nome Com Espaço"))
        assertEquals("https://www.olenastudy.com.br", ProfileShare.link("a".repeat(31)))
        assertEquals("http://localhost", ProfileShare.link("", "http://localhost/"))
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
    fun textoDoCompartilharJuntaFraseELink() {
        assertEquals("Vamos estudar juntos? https://www.olenastudy.com.br", ProfileShare.shareText("Vamos estudar juntos?", "https://www.olenastudy.com.br"))
    }
}

class ProfileShareHostTest {
    @Test
    fun linkApontaParaOHostDoSiteQueAceitaAPIEOAppLink() {
        // Provado em 27/11: olenastudy.app não resolve; o domínio sem www redireciona (308) e a API só aceita www.
        val host = java.net.URI(ProfileShare.BASE_URL).host
        assertEquals("www.olenastudy.com.br", host)
        assertEquals("https", java.net.URI(ProfileShare.BASE_URL).scheme)
    }
}
