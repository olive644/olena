package olenastudy.app

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import olenastudy.app.data.plan.docxText
import olenastudy.app.domain.plan.Material
import olenastudy.app.ui.plan.ChessAccount
import olenastudy.app.ui.screens.ShareFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** O que um teste de invasão no código encontrou em 22/12/2026, para não voltar. */
class SecurityHardeningTest {
    private fun source(path: String) = File("src/main/$path").readText()

    @Test fun so_https_sem_certificado_da_pessoa_e_sem_copia_dos_dados() {
        val manifest = source("AndroidManifest.xml")
        for (rule in listOf("allowBackup=\"false\"", "usesCleartextTraffic=\"false\"", "@xml/network_security", "@xml/data_extraction")) assertTrue(rule, rule in manifest)
        assertEquals("só a tela principal é aberta por fora", 1, Regex("exported=\"true\"").findAll(manifest).count())
        val network = source("res/xml/network_security.xml")
        assertTrue("cleartextTrafficPermitted=\"false\"" in network)
        assertFalse("src=\"user\"" in network)
        val extraction = source("res/xml/data_extraction.xml")
        assertEquals(2, Regex("domain=\"sharedpref\"").findAll(extraction).count())
        assertEquals(2, Regex("domain=\"file\"").findAll(extraction).count())
    }

    private fun zip(vararg parts: Pair<String, ByteArray>) = ByteArrayOutputStream().also { out ->
        ZipOutputStream(out).use { z -> parts.forEach { (name, data) -> z.putNextEntry(ZipEntry(name)); z.write(data); z.closeEntry() } }
    }.toByteArray()

    private val text = "word/document.xml" to "<w:p><w:t>Oi</w:t></w:p>".toByteArray()

    @Test fun word_normal_abre_e_word_bomba_e_recusado() {
        assertEquals("Oi", docxText(ByteArrayInputStream(zip("a.png" to ByteArray(50_000), text))))
        val bomb = zip("a.bin" to ByteArray(5_000_000), text)
        assertTrue("a bomba é pequena por fora", bomb.size < 50_000)
        assertTrue(runCatching { docxText(ByteArrayInputStream(bomb), skipLimit = 1_000_000) }.isFailure)
        assertTrue(runCatching { docxText(ByteArrayInputStream(zip("a" to ByteArray(1), "b" to ByteArray(1), text)), entryLimit = 2) }.isFailure)
    }

    @Test(timeout = 5_000) fun texto_malformado_nao_trava_a_leitura() {
        assertEquals("", Material.docxText("<w:t ".repeat(200_000)))
    }

    @Test fun cada_conta_tem_o_seu_progresso_de_xadrez() {
        assertEquals(ChessAccount.BASE, ChessAccount.fileFor(null, null))
        assertEquals(ChessAccount.BASE, ChessAccount.fileFor("ana", "ana"))
        assertEquals(ChessAccount.BASE, ChessAccount.fileFor("ana", null))
        val bia = ChessAccount.fileFor("ana", "bia")
        assertNotEquals(ChessAccount.BASE, bia)
        assertNotEquals(bia, ChessAccount.fileFor("ana", "caio"))
        assertFalse("o identificador da conta não vira nome de arquivo", "bia" in bia)
    }

    @Test fun imagens_velhas_de_compartilhar_saem_do_aparelho() {
        val dir = File.createTempFile("share", "").apply { delete(); mkdirs() }
        try {
            val now = System.currentTimeMillis()
            val old = File(dir, "resposta.jpg").apply { writeText("x"); setLastModified(now - 25 * 3_600_000L) }
            val fresh = File(dir, "cartao.png").apply { writeText("x") }
            ShareFiles.clean(dir, now)
            assertFalse(old.exists())
            assertTrue(fresh.exists())
        } finally {
            dir.deleteRecursively()
        }
    }
}
