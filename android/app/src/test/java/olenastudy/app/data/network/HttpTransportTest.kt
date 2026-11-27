package olenastudy.app.data.network

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class HttpTransportTest {
    @Test fun `endereco sem HTTPS e recusado antes de abrir conexao`() = runBlocking {
        for (url in listOf("http://www.olenastudy.com.br/api/profile-social", "ftp://x", "file:///etc/passwd", "//host/x")) {
            try {
                UrlConnectionTransport().execute(HttpRequest("GET", url))
                fail("deveria recusar $url")
            } catch (failure: NetworkException) {
                assertEquals(url, NetworkFailure.Insecure, failure.failure)
            }
        }
    }

    @Test fun `resposta acima do limite e recusada`() {
        val big = ByteArray(2_000) { 'a'.code.toByte() }
        try {
            UrlConnectionTransport.readLimited(big.inputStream(), 1_000)
            fail("deveria recusar")
        } catch (failure: NetworkException) {
            assertEquals(NetworkFailure.TooLarge, failure.failure)
        }
    }

    @Test fun `resposta dentro do limite e lida em UTF-8`() {
        val text = "olá, conexão"
        assertEquals(text, UrlConnectionTransport.readLimited(text.toByteArray().inputStream(), 1_000))
    }
}
